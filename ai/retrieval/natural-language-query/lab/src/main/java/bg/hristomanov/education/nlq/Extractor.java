package bg.hristomanov.education.nlq;

import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.*;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.model.tool.*;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.converter.StructuredOutputConverter;
import tools.jackson.databind.JsonNode;
import static bg.hristomanov.education.nlq.FilterDsl.*;
import static bg.hristomanov.education.nlq.SearchSession.Actor;

public final class Extractor {
    public enum Arm { FLAT,EXTENDED,STRUCTURED,HYBRID }
    public record Extraction(Plan plan,int modelCalls,int toolCalls,Long inputTokens,Long outputTokens,int schemaBytes,long nanos){}
    private final Clock clock;
    private final ZoneId zone;
    public Extractor(Clock clock,ZoneId zone){this.clock=Objects.requireNonNull(clock);this.zone=Objects.requireNonNull(zone);}
    static String toolName(Arm arm){return switch(arm){case FLAT->"flatFilter";case EXTENDED->"extendedFilter";case HYBRID->"hybridFilter";default->throw new IllegalArgumentException();};}
    private static final Set<String> FLAT_KEYS=Set.of("city","minimumCents","period");
    private static final Set<String> EXTENDED_KEYS=Set.of("city","cityOp","cityNegate","revenueCents","revenueOp","revenueNegate","orderDate","orderOp","orderNegate");
    static WirePlan decodeTool(Arm arm,String raw){
        JsonNode n=parse(raw);
        return switch(arm){
            case HYBRID->decode(n);
            case FLAT->{shape(n,FLAT_KEYS,false);yield flat(optionalText(n.get("city")),optionalText(n.get("minimumCents")),optionalText(n.get("period")));}
            case EXTENDED->{
                shape(n,EXTENDED_KEYS,false);
                yield extended(optionalText(n.get("city")),optionalText(n.get("cityOp")),optionalBool(n.get("cityNegate")),
                    optionalText(n.get("revenueCents")),optionalText(n.get("revenueOp")),optionalBool(n.get("revenueNegate")),
                    optionalText(n.get("orderDate")),optionalText(n.get("orderOp")),optionalBool(n.get("orderNegate")));
            }
            default->throw new IllegalArgumentException();
        };
    }
    /** The only tool effects are proposal capture. There is deliberately no DB dependency. */
    public static final class ProposalTools {
        final Actor actor;final LocalDate date;Plan result;int calls;
        ProposalTools(Actor actor,LocalDate date){this.actor=actor;this.date=date;}
        private String capture(WirePlan wire,ToolContext ctx){
            require(ctx!=null&&actor.equals(ctx.getContext().get("actor")),"Trusted tool context required");
            require(++calls==1,"One tool invocation");result=normalize(wire,date);return "FILTER_PROPOSED";
        }
        @Tool(name="flatFilter",description="Propose one city, minimum integer cents and relative date period; never execute",returnDirect=true)
        public String flatFilter(@ToolParam(required=false) String city,@ToolParam(required=false) String minimumCents,
            @ToolParam(required=false) String period,ToolContext ctx){return capture(flat(city,minimumCents,period),ctx);}
        @Tool(name="extendedFilter",description="Propose one scalar value, operator and negation per supported field",returnDirect=true)
        public String extendedFilter(@ToolParam(required=false) String city,@ToolParam(required=false) String cityOp,@ToolParam(required=false) Boolean cityNegate,
            @ToolParam(required=false) String revenueCents,@ToolParam(required=false) String revenueOp,@ToolParam(required=false) Boolean revenueNegate,
            @ToolParam(required=false) String orderDate,@ToolParam(required=false) String orderOp,@ToolParam(required=false) Boolean orderNegate,ToolContext ctx){
            return capture(extended(city,cityOp,cityNegate,revenueCents,revenueOp,revenueNegate,orderDate,orderOp,orderNegate),ctx);
        }
        @Tool(name="hybridFilter",description="Propose bounded OR groups of AND filter conditions, not SQL or query execution",returnDirect=true)
        public String hybridFilter(List<WireGroup> groups,ToolContext ctx){return capture(new WirePlan(groups),ctx);}
    }
    record StrictTool(ToolCallback delegate,Arm arm,ProposalTools capture) implements ToolCallback {
        @Override public ToolDefinition getToolDefinition(){return delegate.getToolDefinition();}
        @Override public ToolMetadata getToolMetadata(){return delegate.getToolMetadata();}
        @Override public String call(String input){return call(input,null);}
        @Override public String call(String input,ToolContext context){
            Plan independentlyDecoded=normalize(decodeTool(arm,input),capture.date);
            String result=delegate.call(input,context);
            require(independentlyDecoded.equals(capture.result),"Tool conversion drift");
            return result;
        }
    }
    static final class BoundedModel implements ChatModel{
        final ChatModel delegate;final Arm arm;int calls;Long input,output;
        BoundedModel(ChatModel delegate,Arm arm){this.delegate=delegate;this.arm=arm;}
        @Override public ChatOptions getOptions(){return arm==Arm.STRUCTURED?StructuredOutputChatOptions.builder().build():ToolCallingChatOptions.builder().build();}
        @Override public ChatResponse call(Prompt p){
            require(calls==0,"Model round budget");calls++;
            ChatResponse response=Objects.requireNonNull(delegate.call(p));
            require(response.getResults().size()==1&&!GuardrailRefusal.isRefusal(response),"Missing/refused generation");
            var msg=response.getResult().getOutput();var tools=msg.getToolCalls();
            if(arm==Arm.STRUCTURED)require(tools==null||tools.isEmpty(),"Unexpected tool");
            else require(tools!=null&&tools.size()==1&&toolName(arm).equals(tools.getFirst().name()),"Exactly one approved tool required");
            var usage=response.getMetadata().getUsage();
            if(usage!=null&&!(usage instanceof EmptyUsage)&&usage.getPromptTokens()!=null&&usage.getCompletionTokens()!=null){
                input=usage.getPromptTokens().longValue();output=usage.getCompletionTokens().longValue();
                require(input>=0&&output>=0,"Invalid usage");
            }
            return response;
        }
    }
    public Extraction extract(Arm arm,Actor actor,String prompt,ChatModel delegate){
        require(prompt!=null&&!prompt.isBlank()&&prompt.length()<=4000,"Message budget");Objects.requireNonNull(actor);Objects.requireNonNull(arm);
        LocalDate today=DatePeriods.today(clock,zone);long start=System.nanoTime();
        var model=new BoundedModel(Objects.requireNonNull(delegate),arm);
        String system="Propose only explicitly requested customer filters. No SQL, no identity, no approval. "
            +"Fields CITY, COMPANY, REVENUE_CENTS (integer cents), LAST_ORDER. "
            +"Use EQ, IN, CONTAINS, STARTS_WITH, ENDS_WITH, GT, GTE, LT, LTE, BETWEEN, RANGE, PERIOD, IS_NULL, IS_NOT_NULL only where compatible. "
            +"OR groups of AND conditions. PERIOD enums TODAY,YESTERDAY,LAST_WEEK,LAST_MONTH,LAST_QUARTER,LAST_YEAR,THIS_MONTH,THIS_YEAR. "
            +"RANGE has exclusive end. Do not invent missing fields or clear filters; unsupported or off-topic must abstain. Date anchor "+today+".";
        Plan plan;int toolCalls=0,schemaBytes;
        if(arm==Arm.STRUCTURED){
            var schema=new BeanOutputConverter<>(WirePlan.class);
            StructuredOutputConverter<Plan> strict=new StructuredOutputConverter<>(){
                @Override public String getFormat(){return schema.getFormat();}
                @Override public String getJsonSchema(){return schema.getJsonSchema();}
                @Override public Plan convert(String text){return normalize(decode(text),today);}
            };
            schemaBytes=schema.getJsonSchema().getBytes(StandardCharsets.UTF_8).length;
            plan=ChatClient.create(model).prompt().system(system).user(prompt).call().entity(strict,x->x.useProviderStructuredOutput());
        }else{
            var capture=new ProposalTools(actor,today);
            var callback=Arrays.stream(MethodToolCallbackProvider.builder().toolObjects(capture).build().getToolCallbacks())
                .filter(c->c.getToolDefinition().name().equals(toolName(arm))).findFirst().orElseThrow();
            var strict=new StrictTool(callback,arm,capture);
            require(callback.getToolMetadata().returnDirect(),"Expected returnDirect");
            schemaBytes=strict.getToolDefinition().inputSchema().getBytes(StandardCharsets.UTF_8).length;
            var manager=ToolCallingManager.builder().resolutionFallbackEnabled(false).maxTotalToolCalls(1).maxCallsPerTool(1)
                .toolExecutionExceptionProcessor(ex->{throw new IllegalStateException("Invalid tool request",ex);}).build();
            ChatClient.builder(model).defaultAdvisors(ToolCallingAdvisor.builder().toolCallingManager(manager).build()).build()
                .prompt().system(system).user(prompt).toolCallbacks(strict).toolContext(Map.of("actor",actor)).call().content();
            toolCalls=capture.calls;require(toolCalls==1,"No executed proposal tool");plan=capture.result;
        }
        require(plan!=null&&!plan.groups().isEmpty(),"No validated filter");
        return new Extraction(plan,model.calls,toolCalls,model.input,model.output,schemaBytes,System.nanoTime()-start);
    }
}
