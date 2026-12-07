package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.*;
import dev.langchain4j.agentic.declarative.K;
import dev.langchain4j.agentic.declarative.TypedKey;
import dev.langchain4j.agentic.declarative.SequenceAgent;
import dev.langchain4j.agentic.agent.ErrorRecoveryResult;
import dev.langchain4j.agentic.agent.MissingArgumentException;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.lar.Fixture.*;

@Timeout(25)
class WorkflowRuntimeTest {
    public static class ProductId implements TypedKey<String>{}
    public static class PriceCents implements TypedKey<Integer>{}
    public static class TypedQuoteKey implements TypedKey<String>{}
    public interface TypedPrice {
        @UserMessage("typed-price {{ProductId}}")
        @Agent(typedOutputKey=PriceCents.class)
        Integer price(@K(ProductId.class) String p);
    }
    public interface TypedQuote {
        @UserMessage("typed-quote {{ProductId}} {{PriceCents}}")
        @Agent(typedOutputKey=TypedQuoteKey.class)
        String quote(@K(ProductId.class) String p,@K(PriceCents.class) Integer cents);
    }
    public interface TypedFlow {
        @SequenceAgent(typedOutputKey=TypedQuoteKey.class,subAgents={TypedPrice.class,TypedQuote.class})
        String run(@K(ProductId.class) String p);
    }
    @Test void actualTypedDeclarativeSequenceUsesTypedInputsAndOutputs(){
        var calls=new AtomicInteger();
        var flow=AgenticServices.createAgenticSystem(TypedFlow.class,scripted(p->{
            if(p.contains("typed-price P1"))return PRICE;
            assertTrue(p.contains("typed-quote P1 14900"),p);return QUOTE;
        },calls));
        assertEquals(QUOTE,flow.run(PRODUCT));assertEquals(2,calls.get());
    }
    @Test void actualParallelBuilderJoinsOnlyAfterBothWorkersOverlap(){
        var receipts=Collections.synchronizedList(new ArrayList<String>());var latch=new CountDownLatch(2);
        try(var pool=Executors.newFixedThreadPool(2)){
            var parallel=AgenticServices.parallelBuilder().subAgents(new Price(receipts,latch),new Stock(receipts,latch))
                .executor(pool).outputKey("quote").output(Fixture::verified).build();
            assertEquals(QUOTE,parallel.invoke(Map.of("product",PRODUCT)));
            assertEquals(0,latch.getCount());assertEquals(Set.of("price","stock"),Set.copyOf(receipts));assertEquals(2,receipts.size());
        }
    }
    public static class BrokenStock {
        @Agent(name="brokenStock",outputKey="stock") public String stock(@V("product") String p){throw new IllegalStateException("fixture unavailable");}
    }
    @Test void actualFailedParallelCannotReachVerifiedJoin(){
        var join=new AtomicInteger();var receipts=Collections.synchronizedList(new ArrayList<String>());
        try(var pool=Executors.newFixedThreadPool(2)){
            var parallel=AgenticServices.parallelBuilder().subAgents(new Price(receipts),new BrokenStock()).executor(pool)
                .outputKey("quote").output(s->{join.incrementAndGet();return verified(s);}).build();
            assertThrows(RuntimeException.class,()->parallel.invoke(Map.of("product",PRODUCT)));
            assertEquals(0,join.get());
        }
    }
    public static final class ReviewRoute {
        final AtomicInteger calls;ReviewRoute(AtomicInteger c){calls=c;}
        @Agent(name="reviewRoute",outputKey="routeResult") public String review(@V("product") String p){trustedProduct(p);calls.incrementAndGet();return "REVIEW";}
    }
    public static final class NormalRoute {
        final AtomicInteger calls;NormalRoute(AtomicInteger c){calls=c;}
        @Agent(name="normalRoute",outputKey="routeResult") public String normal(@V("product") String p){trustedProduct(p);calls.incrementAndGet();return "NORMAL";}
    }
    @Test void actualConditionalSelectsExclusiveTrustedRouteAndMissingRouteAbstains(){
        var high=new AtomicInteger();var low=new AtomicInteger();
        var flow=AgenticServices.conditionalBuilder()
            .subAgents(s->"REVIEW".equals(s.readState("route","")),new ReviewRoute(high))
            .subAgents(s->"NORMAL".equals(s.readState("route","")),new NormalRoute(low))
            .outputKey("routeResult").output(s->s.readState("routeResult",UNKNOWN)).build();
        assertEquals("REVIEW",flow.invoke(Map.of("product",PRODUCT,"route","REVIEW")));
        assertEquals("NORMAL",flow.invoke(Map.of("product",PRODUCT,"route","NORMAL")));
        assertEquals(UNKNOWN,flow.invoke(Map.of("product",PRODUCT,"route","UNTRUSTED")));
        assertEquals(1,high.get());assertEquals(1,low.get());
    }
    public static final class Draft {
        final AtomicInteger calls;final boolean improves;
        Draft(AtomicInteger c,boolean improves){calls=c;this.improves=improves;}
        @Agent(name="draft",outputKey="candidate") public String draft(@V("product") String p){
            trustedProduct(p);int n=calls.incrementAndGet();return improves&&n>=2?QUOTE:"P1:1:3";
        }
    }
    public static final class Review {
        final AtomicInteger calls;Review(AtomicInteger c){calls=c;}
        @Agent(name="review",outputKey="verified") public Boolean check(@V("candidate") String c){calls.incrementAndGet();return QUOTE.equals(c);}
    }
    static UntypedAgent loop(AtomicInteger d,AtomicInteger r,boolean improves,int max){
        return AgenticServices.loopBuilder().subAgents(new Draft(d,improves),new Review(r)).maxIterations(max)
            .testExitAtLoopEnd(true).exitCondition(s->Boolean.TRUE.equals(s.readState("verified",false)))
            .outputKey("candidate").build();
    }
    @Test void actualLoopStopsEarlyOnlyOnVerifiedCandidate(){
        var d=new AtomicInteger();var r=new AtomicInteger();
        assertEquals(QUOTE,loop(d,r,true,4).invoke(Map.of("product",PRODUCT)));assertEquals(2,d.get());assertEquals(2,r.get());
    }
    @Test void actualLoopExhaustionCannotBecomeVerifiedSuccess(){
        var d=new AtomicInteger();var r=new AtomicInteger();
        var result=loop(d,r,false,3).invokeWithAgenticScope(Map.of("product",PRODUCT));
        assertEquals(3,d.get());assertEquals(3,r.get());assertNotEquals(QUOTE,result.result());assertEquals(false,result.agenticScope().readState("verified",false));
    }
    public interface OptionalNote {
        @UserMessage("format-note {{note}}") @Agent(name="formatNote",outputKey="formatted")
        String note(@V("note") String note);
    }
    @Test void actualOptionalSkipsOnlyMissingInputInThisContract(){
        var calls=new AtomicInteger();
        var optional=AgenticServices.agentBuilder(OptionalNote.class).chatModel(scripted(p->"formatted",calls)).optional(true).build();
        var flow=AgenticServices.sequenceBuilder().subAgents(optional).outputKey("formatted")
            .output(s->s.readState("formatted",UNKNOWN)).build();
        assertEquals(UNKNOWN,flow.invoke(Map.of()));assertEquals(0,calls.get());
        assertEquals("formatted",flow.invoke(Map.of("note","fixture")));assertEquals(1,calls.get());
    }
    @Test void actualRequiredMissingInputPropagatesWithoutModelCall(){
        var calls=new AtomicInteger();
        var required=AgenticServices.agentBuilder(OptionalNote.class).chatModel(scripted(p->"formatted",calls)).build();
        var flow=AgenticServices.sequenceBuilder().subAgents(required).outputKey("formatted").build();
        assertThrows(RuntimeException.class,()->flow.invoke(Map.of()));assertEquals(0,calls.get());
    }
    @Test void actualRetryRepairsKnownMissingFixtureInputOnce(){
        var calls=new AtomicInteger();var recovery=new AtomicInteger();
        var required=AgenticServices.agentBuilder(OptionalNote.class).chatModel(scripted(p->{assertTrue(p.contains("fixture"));return "formatted";},calls)).build();
        var flow=AgenticServices.sequenceBuilder().subAgents(required).outputKey("formatted").errorHandler(e->{
            if(e.exception() instanceof MissingArgumentException m&&m.argumentName().equals("note")&&recovery.getAndIncrement()==0){
                e.agenticScope().writeState("note","fixture");return ErrorRecoveryResult.retry();
            }
            return ErrorRecoveryResult.throwException();
        }).build();
        assertEquals("formatted",flow.invoke(Map.of()));assertEquals(1,recovery.get());assertEquals(1,calls.get());
    }
    @Test void actualFallbackResultIsExplicitUnknownNotSuccess(){
        var calls=new AtomicInteger();
        var required=AgenticServices.agentBuilder(OptionalNote.class).chatModel(scripted(p->"formatted",calls)).build();
        var flow=AgenticServices.sequenceBuilder().subAgents(required).outputKey("formatted")
            .errorHandler(e->ErrorRecoveryResult.result(UNKNOWN)).build();
        assertEquals(UNKNOWN,flow.invoke(Map.of()));assertEquals(0,calls.get());
    }
    public interface AsyncPrice {
        @UserMessage("async-price {{product}}") @Agent(name="asyncPrice",outputKey="price") String price(@V("product") String p);
    }
    public interface AsyncStock {
        @UserMessage("async-stock {{product}}") @Agent(name="asyncStock",outputKey="stock") String stock(@V("product") String p);
    }
    @Test void actualAsyncLeavesOverlapInsideSequenceAndConsumerWaits(){
        var latch=new CountDownLatch(2);var pc=new AtomicInteger();var sc=new AtomicInteger();
        var price=AgenticServices.agentBuilder(AsyncPrice.class).chatModel(scripted(p->{assertTrue(p.contains("async-price P1"));overlap(latch);return PRICE;},pc)).async(true).build();
        var stock=AgenticServices.agentBuilder(AsyncStock.class).chatModel(scripted(p->{assertTrue(p.contains("async-stock P1"));overlap(latch);return STOCK;},sc)).async(true).build();
        var receipts=Collections.synchronizedList(new ArrayList<String>());
        var flow=AgenticServices.sequenceBuilder().subAgents(price,stock,new Quote(receipts)).outputKey("quote").build();
        assertEquals(QUOTE,flow.invoke(Map.of("product",PRODUCT)));assertEquals(0,latch.getCount());assertEquals(1,pc.get());assertEquals(1,sc.get());assertEquals(List.of("quote"),receipts);
    }
    public interface RiskText {
        @UserMessage("describe {{product}}") @Agent(name="describe",outputKey="description") String describe(@V("product") String p);
    }
    @Test void actualDynamicChatModelSupplierReadsTrustedRiskAndSelectsAllowlistedModel(){
        var baseCalls=new AtomicInteger();var strongCalls=new AtomicInteger();
        var cheap=scripted(p->"BASE",baseCalls);var strong=scripted(p->"REVIEW",strongCalls);
        var agent=AgenticServices.agentBuilder(RiskText.class).chatModel(s->{
            String risk=s.readState("risk","");
            return switch(risk){case "LOW"->cheap;case "HIGH"->strong;default->throw new IllegalArgumentException("Unknown risk");};
        }).build();
        var flow=AgenticServices.sequenceBuilder().subAgents(agent).outputKey("description").build();
        assertEquals("BASE",flow.invoke(Map.of("product",PRODUCT,"risk","LOW")));
        assertEquals("REVIEW",flow.invoke(Map.of("product",PRODUCT,"risk","HIGH")));
        assertThrows(RuntimeException.class,()->flow.invoke(Map.of("product",PRODUCT,"risk","MODEL_PICKED")));
        assertEquals(1,baseCalls.get());assertEquals(1,strongCalls.get());
    }
}
