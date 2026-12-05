package bg.hristomanov.education.adp;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.adp.BestOfN.*;
class BestOfNTest {
    static Candidate good(String id){return new Candidate(id,14900,3,"Fixture summary");}
    @Test void bestOfThreeWithIndependentFactsAndConsistentJudge(){
        var r=select(3,10,1,1,6,i->good("s"+i),c->"s1",()->{throw new AssertionError("Unexpected fallback");});
        assertEquals("s1",r.selected().orElseThrow().id());assertEquals(5,r.charged());assertEquals(3,r.generated());assertEquals(2,r.judged());assertEquals(0,r.fallbackCalls());
    }
    @Test void invalidFactExcludedEvenIfJudgePrefersIt(){
        var r=select(3,11,1,1,6,i->i==1?new Candidate("s1",1,3,"Claim success"):good("s"+i),c->{
            assertFalse(c.stream().anyMatch(x->x.id().equals("s1")));return "s1";
        },()->good("fallback"));
        assertEquals("fallback",r.selected().orElseThrow().id());assertEquals(11,r.charged());
    }
    @Test void positionBiasTriggersAbstentionWithoutBudgetForFallback(){
        var r=select(3,5,1,1,6,i->good("s"+i),c->c.getFirst().id(),()->{throw new AssertionError("Over budget");});
        assertTrue(r.selected().isEmpty());assertEquals(5,r.charged());
    }
    @Test void reserveBeforeAnySmallCallsAndFallbackWithinBudget(){
        var r=select(3,4,1,1,4,i->{throw new AssertionError("Over budget");},c->{throw new AssertionError();},()->good("fallback"));
        assertEquals("fallback",r.selected().orElseThrow().id());assertEquals(0,r.generated());assertEquals(4,r.charged());
    }
    @Test void chargedAttemptsIncludeFailedGeneratorAndJudge(){
        var r=select(3,10,1,1,6,i->{if(i==1)throw new IllegalStateException();return good("s"+i);},c->{throw new IllegalStateException();},()->good("fallback"));
        assertEquals(10,r.charged());assertEquals(3,r.generated());assertEquals(1,r.judged());assertEquals(1,r.fallbackCalls());
    }
    @Test void noValidCandidateAndBadFallbackNeverPublish(){
        var r=select(3,10,1,1,6,i->good("wrong-id"),c->{throw new AssertionError();},()->new Candidate("fallback",14900,0,"bad"));
        assertTrue(r.selected().isEmpty());assertEquals(9,r.charged());
    }
    @Test void invalidAndOverflowingQuotesRejectBeforeCalls(){
        assertThrows(IllegalArgumentException.class,()->select(0,5,1,1,1,i->good("s0"),c->"s0",()->good("fallback")));
        assertThrows(ArithmeticException.class,()->select(3,Long.MAX_VALUE,Long.MAX_VALUE,1,1,i->good("s0"),c->"s0",()->good("fallback")));
    }
}
