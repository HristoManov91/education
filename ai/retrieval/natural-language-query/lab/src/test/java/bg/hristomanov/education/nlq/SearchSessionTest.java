package bg.hristomanov.education.nlq;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.nlq.FilterDsl.*;
import static bg.hristomanov.education.nlq.SearchSession.*;
import static bg.hristomanov.education.nlq.FixtureModel.*;

class SearchSessionTest {
    static Plan berlin(){return normalize(decode(ExtractorTest.STRUCT),LocalDate.of(2026,12,7));}
    static Reader reader(AtomicInteger calls){return (a,p,e,after,size)->{calls.incrementAndGet();assertEquals(ALICE,a);return new Page(List.of(1L),null);};}
    @Test void proposalDoesNotExecuteUntilExactReviewIsConfirmed(){
        var s=new SearchSession(ALICE);var calls=new AtomicInteger();var ticket=s.begin(ALICE,"Berlin");var shown=s.publish(ALICE,ticket,berlin());
        assertThrows(IllegalStateException.class,()->s.execute(ALICE,null,reader(calls),Engine.SPECIFICATION,0,10));
        assertThrows(IllegalStateException.class,()->s.confirm(ALICE,new Review(shown.revision(),shown.plan())));
        assertEquals(0,calls.get());
        var permit=s.confirm(ALICE,shown);assertEquals(List.of(1L),s.execute(ALICE,permit,reader(calls),Engine.SPECIFICATION,0,10).ids());
        assertEquals(1,calls.get());
    }
    @Test void staleAsyncResultAndOldApprovalRejectedAfterNewRequest(){
        var s=new SearchSession(ALICE);var calls=new AtomicInteger();var old=s.begin(ALICE,"Berlin");var fresh=s.begin(ALICE,"Munich");
        assertThrows(IllegalStateException.class,()->s.publish(ALICE,old,berlin()));
        var shown=s.publish(ALICE,fresh,berlin());var permit=s.confirm(ALICE,shown);
        s.begin(ALICE,"new request");assertFalse(s.isCurrent(ALICE,permit.revision()));
        assertThrows(IllegalStateException.class,()->s.execute(ALICE,permit,reader(calls),Engine.QUERYDSL,0,10));
        assertThrows(IllegalStateException.class,()->s.confirm(ALICE,shown));assertEquals(0,calls.get());
    }
    @Test void emptyProposalCannotResetAndExplicitBrowseStillRequiresApproval(){
        var s=new SearchSession(ALICE);var calls=new AtomicInteger();var t=s.begin(ALICE,"Berlin");
        assertThrows(IllegalStateException.class,()->s.publish(ALICE,t,browse()));
        var review=s.browseAll(ALICE);assertTrue(review.plan().groups().isEmpty());
        assertThrows(IllegalStateException.class,()->s.execute(ALICE,null,reader(calls),Engine.QUERYDSL,0,10));
        var p=s.confirm(ALICE,review);assertEquals(List.of(1L),s.execute(ALICE,p,reader(calls),Engine.QUERYDSL,0,10).ids());
        assertEquals(1,calls.get());
    }
    @Test void crossActorAndCrossSessionPermitAndPageBudgetFailBeforeRead(){
        var s=new SearchSession(ALICE);var other=new SearchSession(ALICE);var calls=new AtomicInteger();
        var permit=s.confirm(ALICE,s.publish(ALICE,s.begin(ALICE,"Berlin"),berlin()));
        var otherPermit=other.confirm(ALICE,other.browseAll(ALICE));
        assertThrows(SecurityException.class,()->s.execute(BOB,permit,reader(calls),Engine.SPECIFICATION,0,10));
        assertThrows(IllegalStateException.class,()->s.execute(ALICE,otherPermit,reader(calls),Engine.SPECIFICATION,0,10));
        assertThrows(IllegalArgumentException.class,()->s.execute(ALICE,permit,reader(calls),Engine.SPECIFICATION,0,21));
        assertThrows(IllegalArgumentException.class,()->s.execute(ALICE,permit,reader(calls),Engine.SPECIFICATION,-1,10));assertEquals(0,calls.get());
    }
    @Test void exactSetAndLeakageMetricsIncludeEmptyAndWrongResults(){
        var allowed=Set.of(1L,2L,3L);
        assertEquals(new ResultMetrics(true,1,1,0),ResultMetrics.measure(List.of(),List.of(),allowed));
        assertEquals(new ResultMetrics(false,.5,.5,1),ResultMetrics.measure(List.of(1L,2L),List.of(1L,7L),allowed));
        assertEquals(new ResultMetrics(false,0,0,0),ResultMetrics.measure(List.of(1L),List.of(),allowed));
        assertThrows(IllegalArgumentException.class,()->ResultMetrics.measure(List.of(1L),List.of(1L,1L),allowed));
    }
}
