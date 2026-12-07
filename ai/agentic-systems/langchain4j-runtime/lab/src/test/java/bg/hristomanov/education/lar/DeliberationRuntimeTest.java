package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.*;
import dev.langchain4j.agentic.patterns.voting.VotingPlanner;
import dev.langchain4j.agentic.patterns.debate.DebatePlanner;
import dev.langchain4j.agentic.patterns.bdi.BDIPlanner;
import dev.langchain4j.agentic.patterns.bdi.Desire;
import dev.langchain4j.service.V;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.lar.Fixture.*;

@Timeout(25)
class DeliberationRuntimeTest {
    public static final class VoterA {
        final String value;VoterA(String v){value=v;}
        @Agent(name="voteA",outputKey="voteA") public String vote(@V("product") String p){trustedProduct(p);return value;}
    }
    public static final class VoterB {
        final String value;VoterB(String v){value=v;}
        @Agent(name="voteB",outputKey="voteB") public String vote(@V("product") String p){trustedProduct(p);return value;}
    }
    public static final class VoterC {
        final String value;VoterC(String v){value=v;}
        @Agent(name="voteC",outputKey="voteC") public String vote(@V("product") String p){trustedProduct(p);return value;}
    }
    @Test void actualVotingMajorityAndCustomVetoUseRealPlanner(){
        var major=AgenticServices.plannerBuilder().subAgents(new VoterA("YES"),new VoterB("YES"),new VoterC("NO"))
            .planner(VotingPlanner::new).outputKey("verdict").build();
        assertEquals("YES",major.invoke(Map.of("product",PRODUCT)));
        var veto=AgenticServices.plannerBuilder().subAgents(new VoterA("YES"),new VoterB("YES"),new VoterC("NO"))
            .planner(()->new VotingPlanner(votes->{assertEquals(3,votes.size());return votes.contains("NO")?"NO":"YES";}))
            .outputKey("verdict").build();
        assertEquals("NO",veto.invoke(Map.of("product",PRODUCT)));
    }
    @Test void actualWrongUnanimityDoesNotSatisfyIndependentQuoteOracle(){
        var flow=AgenticServices.plannerBuilder().subAgents(new VoterA("P1:1:3"),new VoterB("P1:1:3"),new VoterC("P1:1:3"))
            .planner(VotingPlanner::new).outputKey("verdict").build();
        Object result=flow.invoke(Map.of("product",PRODUCT));assertEquals("P1:1:3",result);assertNotEquals(QUOTE,result);
    }
    public static final class DebaterA {
        final AtomicInteger calls;DebaterA(AtomicInteger c){calls=c;}
        @Agent(name="debaterA",outputKey="positionA") public String argue(@V("product") String p,@V("debateContext") String context){
            trustedProduct(p);int n=calls.incrementAndGet();
            if(n==1){assertTrue(context.isEmpty());return "A-first";}
            assertTrue(context.contains("B-first"));return "A-second";
        }
    }
    public static final class DebaterB {
        final AtomicInteger calls;DebaterB(AtomicInteger c){calls=c;}
        @Agent(name="debaterB",outputKey="positionB") public String argue(@V("product") String p,@V("debateContext") String context){
            trustedProduct(p);int n=calls.incrementAndGet();
            if(n==1){assertTrue(context.isEmpty());return "B-first";}
            assertTrue(context.contains("A-first"));return "B-second";
        }
    }
    public static final class Judge {
        final AtomicInteger calls;final String result;final boolean checkSecond;
        Judge(AtomicInteger c,String r,boolean second){calls=c;result=r;checkSecond=second;}
        @Agent(name="judge",outputKey="judgment") public String judge(@V("debateContext") String context){
            calls.incrementAndGet();
            if(checkSecond){assertTrue(context.contains("A-second")&&context.contains("B-second"));assertFalse(context.contains("A-first")||context.contains("B-first"));}
            return result;
        }
    }
    @Test void actualDebateBoundAndLastRoundContextAndJudge(){
        var a=new AtomicInteger();var b=new AtomicInteger();var j=new AtomicInteger();
        var flow=AgenticServices.plannerBuilder().subAgents(new DebaterA(a),new DebaterB(b),new Judge(j,QUOTE,true))
            .planner(()->new DebatePlanner(2)).outputKey("judgment").build();
        assertEquals(QUOTE,flow.invoke(Map.of("product",PRODUCT)));assertEquals(2,a.get());assertEquals(2,b.get());assertEquals(1,j.get());
    }
    @Test void actualDebateConvergenceStillInvokesJudgeAndWrongResultRejected(){
        var j=new AtomicInteger();
        var flow=AgenticServices.plannerBuilder().subAgents(new VoterA("P1:1:3"),new VoterB("P1:1:3"),new Judge(j,"P1:1:3",false))
            .planner(()->new DebatePlanner(4)).outputKey("judgment").build();
        assertEquals("P1:1:3",flow.invoke(Map.of("product",PRODUCT)));assertEquals(1,j.get());
        assertNotEquals(QUOTE,"P1:1:3");
    }
    public static final class RiskReview {
        final List<String> log;RiskReview(List<String> r){log=r;}
        @Agent(name="riskReview",outputKey="riskChecked") public String review(@V("price") String price){assertEquals(PRICE,price);log.add("risk");return "OK";}
    }
    public static final class ReviewedQuote {
        final List<String> log;ReviewedQuote(List<String> r){log=r;}
        @Agent(name="reviewedQuote",outputKey="quote") public String quote(@V("product") String p,@V("price") String price,@V("stock") String stock,@V("riskChecked") String risk){
            assertEquals("OK",risk);String q=verified(p,price,stock);log.add("quote");return q;
        }
    }
    static List<Desire> desires(){
        return List.of(Desire.of("quote",30,s->s.hasState("product")&&s.hasState("stock"),s->QUOTE.equals(s.readState("quote","")),Price.class,ReviewedQuote.class),
            Desire.of("risk",100,s->s.hasState("price"),s->"OK".equals(s.readState("riskChecked","")),RiskReview.class));
    }
    @Test void actualBDIPreemptsAtStepBoundaryAndResumesWithoutRepeatingCompletedRead(){
        var log=new ArrayList<String>();
        var flow=AgenticServices.plannerBuilder().subAgents(new Price(log),new ReviewedQuote(log),new RiskReview(log))
            .planner(()->new BDIPlanner(desires(),6)).outputKey("quote").build();
        assertEquals(QUOTE,flow.invoke(Map.of("product",PRODUCT,"stock",STOCK)));
        assertEquals(List.of("price","risk","quote"),log);
    }
    @Test void actualBDIInvocationBudgetAndUnsatisfiedIntentionFail(){
        var log=new ArrayList<String>();
        var capped=AgenticServices.plannerBuilder().subAgents(new Price(log),new ReviewedQuote(log),new RiskReview(log))
            .planner(()->new BDIPlanner(desires(),1)).outputKey("quote").build();
        assertThrows(RuntimeException.class,()->capped.invoke(Map.of("product",PRODUCT,"stock",STOCK)));assertEquals(List.of("price"),log);
        var never=Desire.of("unmet",1,s->true,s->false,Price.class);
        var unmet=AgenticServices.plannerBuilder().subAgents(new Price(new ArrayList<>())).planner(()->new BDIPlanner(List.of(never),4)).build();
        assertThrows(RuntimeException.class,()->unmet.invokeWithAgenticScope(Map.of("product",PRODUCT)));
    }
}
