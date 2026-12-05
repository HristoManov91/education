package bg.hristomanov.education.adp;

import com.google.adk.agents.*;
import com.google.adk.events.*;
import com.google.adk.runner.InMemoryRunner;
import com.google.adk.planner.goap.*;
import com.google.genai.types.*;
import com.google.common.collect.ImmutableList;
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class AdkWorkflowTest {
    static class Leaf extends BaseAgent {
        final Function<InvocationContext,Map<String,Object>> work;
        final boolean escalate;
        Leaf(String name,Function<InvocationContext,Map<String,Object>> work){this(name,work,false);}
        Leaf(String name,Function<InvocationContext,Map<String,Object>> work,boolean escalate){
            super(name,"offline fixture",List.of(),null,null);this.work=work;this.escalate=escalate;
        }
        @Override protected Flowable<Event> runAsyncImpl(InvocationContext ctx){
            return Flowable.fromCallable(()->Event.builder().author(name()).invocationId(ctx.invocationId())
                .branch(ctx.branch().orElse(null)).content(Content.fromParts(Part.fromText(name())))
                .actions(EventActions.builder().stateDelta(work.apply(ctx)).escalate(escalate).build()).build());
        }
        @Override protected Flowable<Event> runLiveImpl(InvocationContext ctx){throw new UnsupportedOperationException();}
    }
    record Run(List<Event> events,Map<String,Object> state){}
    static Run run(InMemoryRunner runner,String user,String session,Map<String,Object> initial){
        runner.sessionService().createSession("adp",user,initial,session).blockingGet();
        var events=runner.runAsync(user,session,Content.fromParts(Part.fromText("fixture")))
            .timeout(12,TimeUnit.SECONDS).toList().blockingGet();
        var stored=runner.sessionService().getSession("adp",user,session,Optional.empty()).blockingGet();
        return new Run(events,Map.copyOf(stored.state()));
    }
    static Run run(BaseAgent agent,Map<String,Object> initial){
        var runner=new InMemoryRunner(agent,"adp");
        try{return run(runner,"alice","s",initial);}finally{agent.close().blockingAwait();}
    }
    static Leaf price(AtomicInteger calls){return new Leaf("price",c->{assertEquals("P1",c.session().state().get("product"));calls.incrementAndGet();return Map.of("price","14900");});}
    static Leaf stock(AtomicInteger calls){return new Leaf("stock",c->{assertEquals("P1",c.session().state().get("product"));calls.incrementAndGet();return Map.of("stock","3");});}
    static Leaf quote(){return new Leaf("quote",c->{
        var state=c.session().state();
        assertEquals("14900",state.get("price"));assertEquals("3",state.get("stock"));
        return Map.of("quote",state.get("product")+":"+state.get("price")+":"+state.get("stock"));
    });}
    @Test void actualSequentialParallelJoinWithOverlappingWorkers(){
        var entered=new CountDownLatch(2);
        try(var pool=Executors.newFixedThreadPool(2)){
            var collect=new Leaf("collect",c->Map.of("product","P1"));
            var p=new Leaf("price",c->{assertEquals("P1",c.session().state().get("product"));overlap(entered);return Map.of("price","14900");});
            var s=new Leaf("stock",c->{assertEquals("P1",c.session().state().get("product"));overlap(entered);return Map.of("stock","3");});
            var parallel=ParallelAgent.builder().name("parallel").subAgents(p,s).scheduler(Schedulers.from(pool)).build();
            var root=SequentialAgent.builder().name("root").subAgents(collect,parallel,quote()).build();
            var result=run(root,Map.of());
            assertEquals("P1:14900:3",result.state().get("quote"));assertEquals(0,entered.getCount());
            var authors=result.events().stream().map(Event::author).toList();
            assertTrue(authors.indexOf("collect")<authors.indexOf("price"));assertTrue(authors.indexOf("stock")<authors.indexOf("quote"));
        }
    }
    static void overlap(CountDownLatch latch){
        latch.countDown();try{assertTrue(latch.await(5,TimeUnit.SECONDS),"workers did not overlap");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
    }
    @Test void actualRunnerSeparateSessionsKeepStateIsolated(){
        var leaf=new Leaf("read",c->Map.of("result",c.session().state().get("input")));
        var runner=new InMemoryRunner(leaf,"adp");
        try{
            assertEquals("alpha",run(runner,"alice","a",Map.of("input","alpha")).state().get("result"));
            assertEquals("beta",run(runner,"bob","b",Map.of("input","beta")).state().get("result"));
            var a=runner.sessionService().getSession("adp","alice","a",Optional.empty()).blockingGet();
            assertEquals("alpha",a.state().get("result"));
        }finally{leaf.close().blockingAwait();}
    }
    @Test void actualLoopStopsAtConfiguredBound(){
        var count=new AtomicInteger();
        var step=new Leaf("step",c->Map.of("attempt",count.incrementAndGet()));
        var loop=LoopAgent.builder().name("loop").subAgents(step).maxIterations(3).build();
        var r=run(loop,Map.of());assertEquals(3,count.get());assertEquals(3,r.state().get("attempt"));assertFalse(r.state().containsKey("verified"));
    }
    @Test void actualEscalationStopsLoopBeforeMaximum(){
        var count=new AtomicInteger();
        var step=new Leaf("step",c->Map.of("attempt",count.incrementAndGet()),true);
        var loop=LoopAgent.builder().name("loop").subAgents(step).maxIterations(4).build();
        var r=run(loop,Map.of());assertEquals(1,count.get());assertFalse(r.state().containsKey("verified"));
    }
    static List<AgentMetadata> metadata(){
        return List.of(new AgentMetadata("price",ImmutableList.of("product"),"price"),
            new AgentMetadata("stock",ImmutableList.of("product"),"stock"),
            new AgentMetadata("quote",ImmutableList.of("product","price","stock"),"quote"));
    }
    static PlannerAgent goal(String goal,AtomicInteger p,AtomicInteger s,SearchStrategy strategy,boolean missing){
        return PlannerAgent.builder().name("goap")
            .subAgents(missing?new Leaf("price",c->{p.incrementAndGet();return Map.of();}):price(p),stock(s),quote())
            .planner(new GoalOrientedPlanner(goal,metadata(),strategy,new ReplanPolicy.FailStop())).maxIterations(6).build();
    }
    @Test void actualGoapFullQuoteAndPrefilledPriceSkipProducer(){
        var p=new AtomicInteger();var s=new AtomicInteger();
        assertEquals("P1:14900:3",run(goal("quote",p,s,new DfsSearchStrategy(),false),Map.of("product","P1")).state().get("quote"));
        assertEquals(1,p.get());assertEquals(1,s.get());
        assertEquals("P1:14900:3",run(goal("quote",p,s,new DfsSearchStrategy(),false),Map.of("product","P1","price","14900")).state().get("quote"));
        assertEquals(1,p.get());assertEquals(2,s.get());
    }
    @Test void actualAStarDifferentGoalDoesNotRunQuoteOrStock(){
        var p=new AtomicInteger();var s=new AtomicInteger();
        var r=run(goal("price",p,s,new AStarSearchStrategy(),false),Map.of("product","P1"));
        assertEquals("14900",r.state().get("price"));assertEquals(1,p.get());assertEquals(0,s.get());assertFalse(r.state().containsKey("quote"));
    }
    @Test void actualGoapImpossibleGoalNeverPublishesQuote(){
        var p=new AtomicInteger();var s=new AtomicInteger();
        assertThrows(IllegalStateException.class,()->run(goal("quote",p,s,new DfsSearchStrategy(),false),Map.of()));
        assertEquals(0,p.get());assertEquals(0,s.get());
    }
    @Test void actualFailStopMissingOutputCannotReachQuote(){
        var p=new AtomicInteger();var s=new AtomicInteger();
        var r=run(goal("quote",p,s,new DfsSearchStrategy(),true),Map.of("product","P1"));
        assertEquals(1,p.get());assertFalse(r.state().containsKey("quote"));assertFalse(r.events().stream().anyMatch(e->e.author().equals("quote")));
    }
}
