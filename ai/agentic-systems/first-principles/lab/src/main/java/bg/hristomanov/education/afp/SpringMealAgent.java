package bg.hristomanov.education.afp;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.ai.chat.client.*;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.*;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.*;
import org.springframework.ai.tool.annotation.Tool;
import static bg.hristomanov.education.afp.MealWorkflow.*;
import static bg.hristomanov.education.afp.ConstraintChecks.*;

public final class SpringMealAgent {
    public record Shortlist(List<String> ids) {}
    public record JudgeReply(Status status) {}
    public enum PlanStatus { READY, NO_VERIFIED_RESULT, BUDGET_EXHAUSTED, STALE }
    public record PlanResult(PlanStatus status,int attempts,int modelCalls,int toolCalls,int preferenceLoads) {}
    private final MealWorkflow workflow;
    private final PreferenceStore preferences;
    private final Clock clock;
    public SpringMealAgent(MealWorkflow workflow,PreferenceStore preferences,Clock clock){
        this.workflow=Objects.requireNonNull(workflow);this.preferences=Objects.requireNonNull(preferences);
        this.clock=Objects.requireNonNull(clock);
    }
    /** Called only by the explicit edit-message path. Model patch cannot confirm or book. */
    public Snapshot extract(Actor actor,String id,String message,ChatModel model) {
        if(message==null||message.isBlank()||message.length()>4000) throw new IllegalArgumentException("Invalid message");
        Snapshot before=workflow.snapshot(actor,id);
        if(before.phase()==Phase.BOOKED) throw new IllegalStateException("Terminal");
        Patch patch=ChatClient.create(model).prompt().system("Extract only requested changes. Null means retain. Never infer consent.")
                .user("Today: "+LocalDate.now(clock)+"; current: "+before.requirements()+"; user data: "+message)
                .call().entity(Patch.class);
        return workflow.edit(actor,id,before.revision(),Objects.requireNonNull(patch));
    }
    /** Independent hybrid prefilter + actual structured model call, advisory only. */
    public Status advisory(Restaurant restaurant,String purpose,ChatModel model) {
        return advisoryFit(restaurant,purpose,(mains,goal)->{
            try{
                JudgeReply reply=ChatClient.create(model).prompt().system("Assess soft meal-purpose fit only. Return UNSURE if evidence insufficient.")
                        .user("Purpose: "+goal+"; main-course names: "+mains).call().entity(JudgeReply.class);
                return reply==null?Status.UNSURE:reply.status();
            }catch(RuntimeException invalid){return Status.UNSURE;}
        });
    }
    private static final class Budget {
        final int maxModel,maxTool;
        final AtomicInteger models=new AtomicInteger(),tools=new AtomicInteger(),loads=new AtomicInteger();
        volatile boolean exhausted;
        Budget(int model,int tool){maxModel=model;maxTool=tool;}
        void consume(AtomicInteger counter,int max){
            if(counter.getAndIncrement()>=max){
                counter.decrementAndGet();exhausted=true;throw new IllegalStateException("Budget exhausted");
            }
        }
    }
    /** Tool-aware scripted or provider ChatModel; counter across all attempts. */
    private record BoundedModel(ChatModel delegate,Budget budget) implements ChatModel {
        @Override public ToolCallingChatOptions getOptions(){return ToolCallingChatOptions.builder().build();}
        @Override public ChatResponse call(Prompt p){budget.consume(budget.models,budget.maxModel);return delegate.call(p);}
    }
    public static final class PlanningTools {
        private final MealWorkflow workflow;private final Actor actor;private final Ticket ticket;private final Budget budget;
        private final Set<String> searched=new HashSet<>(),checked=new HashSet<>();
        PlanningTools(MealWorkflow workflow,Actor actor,Ticket ticket,Budget budget){
            this.workflow=workflow;this.actor=actor;this.ticket=ticket;this.budget=budget;
        }
        @Tool(name="findAvailableRestaurants",description="Read synthetic available restaurant IDs")
        public synchronized List<String> search(){
            budget.consume(budget.tools,budget.maxTool);
            List<String> ids=workflow.available(actor,ticket);searched.addAll(ids);return ids;
        }
        @Tool(name="checkRestaurantCandidate",description="Read hard constraint evidence for a searched ID")
        public synchronized Evidence check(String restaurantId){
            budget.consume(budget.tools,budget.maxTool);
            if(!searched.contains(restaurantId)) throw new IllegalArgumentException("Not in search evidence");
            Evidence result=workflow.check(actor,ticket,restaurantId);checked.add(restaurantId);return result;
        }
        synchronized Set<String> observed(){return Set.copyOf(checked);}
    }
    /** Actor closure from application; never read model-provided identity. One load per outer attempt. */
    private record PreferenceAdvisor(PreferenceStore store,Actor actor,Budget budget) implements CallAdvisor {
        @Override public String getName(){return "afp-preferences";}
        @Override public int getOrder(){return ToolCallingAdvisor.DEFAULT_ORDER-1;}
        @Override public ChatClientResponse adviseCall(ChatClientRequest req,CallAdvisorChain chain){
            budget.loads.incrementAndGet();
            Prompt enriched=req.prompt().augmentUserMessage(message->message.mutate()
                    .text(message.getText()+"\nAdvisory favorites (never override current constraints): "+store.favorites(actor)).build());
            return chain.nextCall(req.mutate().prompt(enriched).build());
        }
    }
    public PlanResult plan(Actor actor,String session,long revision,ChatModel model,int maxAttempts,int modelLimit,int toolLimit){
        if(maxAttempts<1||maxAttempts>3||modelLimit<1||modelLimit>30||toolLimit<1||toolLimit>30)
            throw new IllegalArgumentException("Invalid limits");
        Objects.requireNonNull(model);
        Ticket ticket=workflow.beginPlan(actor,session,revision);
        Budget budget=new Budget(modelLimit,toolLimit);
        int attempts=0;PlanStatus status=PlanStatus.NO_VERIFIED_RESULT;
        try{
            for(int i=1;i<=maxAttempts;i++){
                if(!workflow.isCurrent(actor,ticket)){status=PlanStatus.STALE;break;}
                if(budget.exhausted||budget.models.get()>=modelLimit||budget.tools.get()>=toolLimit){
                    status=PlanStatus.BUDGET_EXHAUSTED;break;
                }
                attempts=i;
                PlanningTools tools=new PlanningTools(workflow,actor,ticket,budget);
                try{
                    var manager=ToolCallingManager.builder().resolutionFallbackEnabled(false)
                            .maxTotalToolCalls(toolLimit).maxCallsPerTool(toolLimit)
                            .toolExecutionExceptionProcessor(ex->{throw new IllegalStateException("Tool execution failed");}).build();
                    ChatClient client=ChatClient.builder(new BoundedModel(model,budget)).defaultTools(tools)
                            .defaultAdvisors(new PreferenceAdvisor(preferences,actor,budget),
                                    ToolCallingAdvisor.builder().toolCallingManager(manager).build()).build();
                    Shortlist shortlist=client.prompt().system("Search available IDs, check each, then return only verified IDs. Do not book.")
                            .user("Confirmed requirements: "+ticket.requirements()+"; attempt "+i)
                            .call().entity(Shortlist.class);
                    if(!budget.exhausted&&shortlist!=null&&workflow.publish(actor,ticket,shortlist.ids(),tools.observed())){
                        status=PlanStatus.READY;break;
                    }
                }catch(RuntimeException invalid){
                    // No raw prompt/error data in report. Invalid response/failed tool cannot publish.
                }
                if(!workflow.isCurrent(actor,ticket)){status=PlanStatus.STALE;break;}
                if(budget.exhausted||budget.models.get()>=modelLimit||budget.tools.get()>=toolLimit){
                    status=PlanStatus.BUDGET_EXHAUSTED;break;
                }
            }
        }finally{
            if(status!=PlanStatus.READY) workflow.abandon(actor,ticket);
        }
        return new PlanResult(status,attempts,budget.models.get(),budget.tools.get(),budget.loads.get());
    }
}
