package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.*;
import dev.langchain4j.agentic.patterns.p2p.P2PPlanner;
import dev.langchain4j.agentic.patterns.blackboard.BlackboardPlanner;
import dev.langchain4j.agentic.patterns.blackboard.ConflictResolutionStrategy;
import dev.langchain4j.agentic.supervisor.SupervisorResponseStrategy;
import dev.langchain4j.service.V;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.lar.Fixture.*;

@Timeout(25)
class AdvancedPlannerTest {
    static String plan(String agent,String args){return "{\"agentName\":\""+agent+"\",\"arguments\":"+args+"}";}
    static String callPrice(){return plan("price","{\"product\":\"P1\"}");}
    static String callStock(){return plan("stock","{\"product\":\"P1\"}");}
    static String callQuote(){return plan("quote","{\"product\":\"P1\",\"price\":\"14900\",\"stock\":\"3\"}");}
    static String done(){return plan("done","{\"response\":\"P1:14900:3\"}");}
    static dev.langchain4j.agentic.supervisor.SupervisorAgent supervisor(List<String> receipts,List<String> script,AtomicInteger calls,int cap){
        var cursor=new AtomicInteger();
        var model=scripted(prompt->{
            assertTrue(prompt.contains("price")&&prompt.contains("stock"),prompt);
            int i=cursor.getAndIncrement();assertTrue(i<script.size(),"Unbounded supervisor call");
            return script.get(i);
        },calls);
        return AgenticServices.supervisorBuilder().chatModel(model).subAgents(new Price(receipts),new Stock(receipts),new Quote(receipts))
            .maxAgentsInvocations(cap).responseStrategy(SupervisorResponseStrategy.SUMMARY).build();
    }
    @Test void actualSupervisorDelegatesThreeApprovedReadsThenDone(){
        var calls=new AtomicInteger();var receipts=new ArrayList<String>();
        var s=supervisor(receipts,List.of(callPrice(),callStock(),callQuote(),done()),calls,5);
        assertTrue(accepted(s.invoke("Read approved quote for P1"),receipts));assertEquals(List.of("price","stock","quote"),receipts);assertEquals(4,calls.get());
    }
    @Test void actualSupervisorEarlyDoneCannotForgeExecutionEvidence(){
        var calls=new AtomicInteger();var receipts=new ArrayList<String>();
        var s=supervisor(receipts,List.of(done()),calls,5);
        assertFalse(accepted(s.invoke("Read approved quote for P1"),receipts));assertTrue(receipts.isEmpty());assertEquals(1,calls.get());
    }
    @Test void actualSupervisorUnknownAgentAndWrongProductRejected(){
        var receipts=new ArrayList<String>();
        var unknown=supervisor(receipts,List.of(plan("unapproved","{}")),new AtomicInteger(),4);
        assertThrows(RuntimeException.class,()->unknown.invoke("Read approved quote for P1"));assertTrue(receipts.isEmpty());
        var wrong=supervisor(receipts,List.of(plan("price","{\"product\":\"P2\"}")),new AtomicInteger(),4);
        assertThrows(RuntimeException.class,()->wrong.invoke("Read approved quote for P1"));assertTrue(receipts.isEmpty());
    }
    @Test void actualSupervisorInvocationCapReturnsIncompleteEvidence(){
        var calls=new AtomicInteger();var receipts=new ArrayList<String>();
        var s=supervisor(receipts,List.of(callPrice(),callPrice()),calls,2);
        assertFalse(accepted(s.invoke("Read approved quote for P1"),receipts));
        assertEquals(2,calls.get());assertEquals(List.of("price","price"),receipts);
    }
    @Test void actualP2PActivatesByAvailableInputsAndCompletesQuote(){
        var receipts=Collections.synchronizedList(new ArrayList<String>());
        var flow=AgenticServices.plannerBuilder().subAgents(new Price(receipts),new Stock(receipts),new Quote(receipts))
            .planner(()->new P2PPlanner(8,s->QUOTE.equals(s.readState("quote","")))).outputKey("quote").build();
        var result=flow.invokeWithAgenticScope(Map.of("product",PRODUCT));
        assertEquals(QUOTE,result.agenticScope().readState("quote",""));
        assertTrue(accepted(result.result(),receipts));assertEquals("quote",receipts.getLast());
    }
    @Test void actualP2PQuiescenceWithoutInputIsNotVerifiedGoal(){
        var receipts=Collections.synchronizedList(new ArrayList<String>());
        var flow=AgenticServices.plannerBuilder().subAgents(new Price(receipts),new Stock(receipts),new Quote(receipts))
            .planner(()->new P2PPlanner(8)).outputKey("quote").build();
        var r=flow.invokeWithAgenticScope(Map.of());
        assertFalse(r.agenticScope().hasState("quote"));assertTrue(receipts.isEmpty());
    }
    public static final class Ping {
        final AtomicInteger calls;Ping(AtomicInteger c){calls=c;}
        @Agent(name="ping",outputKey="ping") public String ping(@V("pong") String pong){calls.incrementAndGet();return "ping-"+pong;}
    }
    public static final class Pong {
        final AtomicInteger calls;Pong(AtomicInteger c){calls=c;}
        @Agent(name="pong",outputKey="pong") public String pong(@V("ping") String ping){calls.incrementAndGet();return "pong-"+ping;}
    }
    @Test void actualP2PSingleReadyCycleStopsAtConfiguredCap(){
        var calls=new AtomicInteger();
        var flow=AgenticServices.plannerBuilder().subAgents(new Ping(calls),new Pong(calls)).planner(()->new P2PPlanner(4)).build();
        flow.invokeWithAgenticScope(Map.of("pong","seed"));assertEquals(4,calls.get());
    }
    public static final class UntrustedPrice {
        final AtomicInteger calls;UntrustedPrice(AtomicInteger c){calls=c;}
        @Agent(name="untrustedPrice",outputKey="price") public String price(@V("product") String p){calls.incrementAndGet();return "1";}
    }
    @Test void actualBlackboardChoosesApprovedProducerBeforeConflictingWriter(){
        var bad=new AtomicInteger();var receipts=new ArrayList<String>();
        var strategy=ConflictResolutionStrategy.agentWithName("price")
            .or(ConflictResolutionStrategy.agentWithName("stock")).or(ConflictResolutionStrategy.agentWithName("quote"));
        var flow=AgenticServices.plannerBuilder().subAgents(new UntrustedPrice(bad),new Price(receipts),new Stock(receipts),new Quote(receipts))
            .planner(()->new BlackboardPlanner(s->QUOTE.equals(s.readState("quote","")),8,strategy)).outputKey("quote").build();
        assertTrue(accepted(flow.invoke(Map.of("product",PRODUCT)),receipts));
        assertEquals(0,bad.get());assertEquals(List.of("price","stock","quote"),receipts);
    }
    @Test void actualBlackboardQuiescenceAndInvocationCapAreDistinct(){
        var r=new ArrayList<String>();
        var flow=AgenticServices.plannerBuilder().subAgents(new Price(r),new Quote(r))
            .planner(()->new BlackboardPlanner(s->s.hasState("quote"),5)).outputKey("quote").build();
        var missing=flow.invokeWithAgenticScope(Map.of("product",PRODUCT));assertFalse(missing.agenticScope().hasState("quote"));assertEquals(List.of("price"),r);
        var count=new AtomicInteger();
        var cycle=AgenticServices.plannerBuilder().subAgents(new Ping(count),new Pong(count))
            .planner(()->new BlackboardPlanner(s->false,3)).build();
        assertThrows(RuntimeException.class,()->cycle.invokeWithAgenticScope(Map.of("pong","seed")));assertEquals(3,count.get());
    }
}
