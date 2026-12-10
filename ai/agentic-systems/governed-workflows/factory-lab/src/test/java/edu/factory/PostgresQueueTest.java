package edu.factory;

import org.junit.jupiter.api.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import static edu.factory.Fixtures.*;
import static edu.factory.Readiness.Risk;
import static edu.factory.SpecQueue.State;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(45)
class PostgresQueueTest extends DbFixture {
    @Test void concurrentClaimersReceiveExactlyOneCommittedLease()throws Exception{
        setup("demo",Risk.LOW,spec("A"),spec("B"));
        var candidate=queue.peek("demo").orElseThrow();
        var go=new CountDownLatch(1);
        try(var workers=Executors.newFixedThreadPool(2)){
            Callable<Optional<SpecQueue.Lease>> attempt=()->{
                assertTrue(go.await(5,TimeUnit.SECONDS));
                return new SpecQueue(db).claim(candidate,candidate.spec(),CONFIG,NOW,TTL);
            };
            var a=workers.submit(attempt);var b=workers.submit(attempt);go.countDown();
            var results=List.of(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
            assertEquals(1L,results.stream().filter(Optional::isPresent).count());
            var winner=results.stream().flatMap(Optional::stream).findFirst().orElseThrow();
            assertEquals(1,winner.epoch());
            assertEquals(State.STARTING,queue.snapshot("demo","A").state());
            assertEquals(State.QUEUED,queue.snapshot("demo","B").state());
            assertTrue(queue.peek("demo").isEmpty());
            assertEquals(1L,queue.audit("demo").stream().filter(e->e.kind().equals("CLAIMED")).count());
        }
    }
    @Test void lockedProjectIsSkippedWhileIndependentProjectCanProgress()throws Exception{
        setup("P",Risk.LOW,spec("A"));setup("Q",Risk.LOW,spec("A"));
        var p=queue.peek("P").orElseThrow();var q=queue.peek("Q").orElseThrow();
        try(Connection holder=db.getConnection()){
            holder.setAutoCommit(false);
            try(var lock=holder.prepareStatement("SELECT project_id FROM sf_project WHERE project_id=? FOR UPDATE")){
                lock.setString(1,"P");try(var rows=lock.executeQuery()){assertTrue(rows.next());}
            }
            assertTrue(queue.claim(p,p.spec(),CONFIG,NOW,TTL).isEmpty(),"real SKIP LOCKED");
            assertEquals("Q",queue.claim(q,q.spec(),CONFIG,NOW,TTL).orElseThrow().project());
            holder.rollback();
        }
        assertEquals("P",queue.claim(p,p.spec(),CONFIG,NOW,TTL).orElseThrow().project());
    }
    @Test void dependencyWaitsForExactObservedIntegrationNotOnlyCompletion()throws Exception{
        setup("demo",Risk.LOW,spec("B","A"),spec("A"),spec("C","B"));
        assertEquals("A",queue.peek("demo").orElseThrow().item());
        var lease=claim("demo");
        assertTrue(queue.started(lease,"run-a",NOW.plusSeconds(1)));
        assertTrue(queue.completed(lease,"run-a",HEAD));
        assertEquals(State.AWAITING_REVIEW,queue.snapshot("demo","A").state());
        assertTrue(queue.peek("demo").isEmpty(),"candidate is not integrated");
        var waiting=queue.awaiting("demo","A").orElseThrow();
        assertFalse(queue.integrated(waiting,observed(lease,OTHER_HEAD)));
        assertTrue(queue.peek("demo").isEmpty());
        assertTrue(queue.integrated(waiting,observed(lease,HEAD)));
        assertFalse(queue.integrated(waiting,observed(lease,HEAD)),"no duplicate local integration");
        var next=queue.peek("demo").orElseThrow();
        assertEquals("B",next.item());assertEquals(NEW_BASE,next.base());
        assertEquals(State.DONE,queue.snapshot("demo","A").state());
        assertEquals("observed-merge-1",queue.snapshot("demo","A").receipt());
    }
    @Test void expiredStartSurvivesReopenAndHoldsProjectWithoutDuplicateDispatch()throws Exception{
        setup("P",Risk.LOW,spec("A"),spec("B"));setup("Q",Risk.LOW,spec("A"));
        var lease=claim("P");
        var reopened=new SpecQueue(db); // no in-memory state carried over
        assertEquals(State.STARTING,reopened.snapshot("P","A").state());
        assertFalse(reopened.expireStart("P",lease.deadline().minusSeconds(1)));
        assertTrue(reopened.expireStart("P",lease.deadline()));
        assertEquals(State.RECONCILE,reopened.snapshot("P","A").state());
        assertTrue(reopened.project("P").orElseThrow().halted());
        assertTrue(reopened.peek("P").isEmpty());
        assertFalse(reopened.expireStart("P",lease.deadline().plusSeconds(1)));
        assertEquals("Q",claim("Q").project());
        assertEquals(List.of("QUEUED","QUEUED","CLAIMED","START_UNKNOWN"),
            reopened.audit("P").stream().map(SpecQueue.Audit::kind).toList());
    }
    @Test void acceptedReconciliationRequiresExactEpochIndependentScopedReviewer()throws Exception{
        setup("demo",Risk.LOW,spec("A"));
        var lease=claim("demo");
        assertFalse(queue.started(lease,"late-run",lease.deadline()),"late acknowledgement cannot silently reopen");
        assertEquals(State.RECONCILE,queue.snapshot("demo","A").state());
        var accepted=new SpecQueue.Accepted(lease,"existing-run");
        assertFalse(queue.reconcile(reviewer("other"),accepted));
        assertFalse(queue.reconcile(operator("demo"),accepted));
        assertFalse(queue.reconcile(new PolicyClient.Actor("author-a","approver",Set.of("demo")),accepted));
        var wrong=new SpecQueue.Lease(lease.project(),lease.item(),lease.spec(),lease.config(),lease.base(),lease.epoch()+1,lease.deadline());
        assertFalse(queue.reconcile(reviewer("demo"),new SpecQueue.Accepted(wrong,"existing-run")));
        assertTrue(queue.reconcile(reviewer("demo"),accepted));
        assertEquals(State.RUNNING,queue.snapshot("demo","A").state());
        assertEquals("existing-run",queue.snapshot("demo","A").runId());
        assertFalse(queue.project("demo").orElseThrow().halted());
        assertTrue(queue.peek("demo").isEmpty());
        assertFalse(queue.reconcile(reviewer("demo"),accepted));
        assertFalse(queue.completed(lease,"different-run",HEAD));
        assertTrue(queue.completed(lease,"existing-run",HEAD));
        assertEquals("RECONCILED_ACCEPTED",queue.audit("demo").get(3).kind());
    }
    @Test void authoritativeNoEffectAllowsNewEpochAndFencesLateReceipts()throws Exception{
        setup("demo",Risk.LOW,spec("A"));
        var first=claim("demo");
        assertTrue(queue.startUnknown(first));
        assertTrue(queue.peek("demo").isEmpty());
        assertFalse(queue.reconcile(reviewer("demo"),new SpecQueue.NoEffect(first,"")));
        assertTrue(queue.reconcile(reviewer("demo"),new SpecQueue.NoEffect(first,"reviewed-no-effect")));
        assertEquals(State.QUEUED,queue.snapshot("demo","A").state());
        var second=claim("demo");
        assertEquals(first.epoch()+1,second.epoch());
        assertFalse(queue.started(first,"late-run",NOW.plusSeconds(1)));
        assertFalse(queue.startUnknown(first));
        assertFalse(queue.reconcile(reviewer("demo"),new SpecQueue.Accepted(first,"late-run")));
        assertTrue(queue.started(second,"new-run",NOW.plusSeconds(1)));
        assertFalse(queue.completed(first,"new-run",HEAD));
        assertTrue(queue.completed(second,"new-run",HEAD));
        assertEquals(List.of("QUEUED","CLAIMED","START_UNKNOWN","RECONCILED_NO_EFFECT","CLAIMED","STARTED","CANDIDATE_READY"),
            queue.audit("demo").stream().map(SpecQueue.Audit::kind).toList());
        assertEquals("reviewed-no-effect",queue.audit("demo").get(3).observation());
    }
    @Test void pauseBlocksNewClaimsButDoesNotPretendToCancelActiveWork()throws Exception{
        setup("demo",Risk.LOW,spec("A"),spec("B"));
        var candidate=queue.peek("demo").orElseThrow();
        queue.pause("demo",true);
        assertTrue(queue.peek("demo").isEmpty());
        assertTrue(queue.claim(candidate,candidate.spec(),CONFIG,NOW,TTL).isEmpty());
        queue.pause("demo",false);var lease=claim("demo");
        queue.pause("demo",true);
        assertTrue(queue.started(lease,"run-a",NOW.plusSeconds(1)));
        assertTrue(queue.completed(lease,"run-a",HEAD));
        queue.pause("demo",false);
        assertTrue(queue.peek("demo").isEmpty(),"held candidate still needs review");
    }
    @Test void specConfigurationAndStaleCandidateDriftDoNotAcquireLease()throws Exception{
        setup("demo",Risk.LOW,spec("A"));
        var candidate=queue.peek("demo").orElseThrow();
        assertTrue(queue.claim(candidate,"0".repeat(64),CONFIG,NOW,TTL).isEmpty());
        assertTrue(queue.claim(candidate,candidate.spec(),NEW_CONFIG,NOW,TTL).isEmpty());
        queue.configChanged("demo",NEW_CONFIG);
        assertTrue(queue.claim(candidate,candidate.spec(),CONFIG,NOW,TTL).isEmpty());
        assertEquals(State.QUEUED,queue.snapshot("demo","A").state());
        assertEquals(1,queue.audit("demo").size());
    }
    @Test void partialUniqueIndexIndependentlyRejectsSecondHeldItem()throws Exception{
        setup("demo",Risk.LOW,spec("A"),spec("B"));
        claim("demo");
        try(Connection c=db.getConnection();PreparedStatement p=c.prepareStatement("""
                UPDATE sf_item SET state='STARTING',epoch=1,lease_until=?,attempt_base=?
                WHERE project_id='demo' AND item_id='B'
                """)){
            p.setObject(1,java.time.OffsetDateTime.ofInstant(NOW.plus(TTL),java.time.ZoneOffset.UTC));
            p.setString(2,BASE);
            var error=assertThrows(SQLException.class,p::executeUpdate);
            assertEquals("23505",error.getSQLState(),"real PostgreSQL unique partial index");
        }
        assertEquals(State.QUEUED,queue.snapshot("demo","B").state());
    }
    @Test void journalFailureRollsBackStateAndClaimAtomically()throws Exception{
        setup("demo",Risk.LOW,spec("A"));
        var candidate=queue.peek("demo").orElseThrow();
        try(Connection c=db.getConnection();Statement st=c.createStatement()){
            st.execute("ALTER TABLE sf_event ADD CONSTRAINT fixture_reject_claim CHECK (kind <> 'CLAIMED')");
        }
        var error=assertThrows(SQLException.class,()->queue.claim(candidate,candidate.spec(),CONFIG,NOW,TTL));
        assertEquals("23514",error.getSQLState());
        var reopened=new SpecQueue(db);
        assertEquals(State.QUEUED,reopened.snapshot("demo","A").state());
        assertEquals(0,reopened.snapshot("demo","A").epoch());
        assertEquals(List.of("QUEUED"),reopened.audit("demo").stream().map(SpecQueue.Audit::kind).toList());
        try(Connection c=db.getConnection();Statement st=c.createStatement()){
            st.execute("ALTER TABLE sf_event DROP CONSTRAINT fixture_reject_claim");
        }
        assertEquals(1,claim("demo").epoch());
    }
    @Test void attemptCeilingHoldsInsteadOfReleasingThirdAmbiguousStart()throws Exception{
        setup("demo",Risk.LOW,spec("A"));
        for(int epoch=1;epoch<=3;epoch++){
            var lease=claim("demo");assertEquals(epoch,lease.epoch());
            assertTrue(queue.startUnknown(lease));
            boolean accepted=queue.reconcile(reviewer("demo"),new SpecQueue.NoEffect(lease,"no-effect-"+epoch));
            assertEquals(epoch<3,accepted);
        }
        assertEquals(State.RECONCILE,queue.snapshot("demo","A").state());
        assertTrue(queue.project("demo").orElseThrow().halted());
        assertTrue(queue.peek("demo").isEmpty());
        assertEquals(3L,queue.audit("demo").stream().filter(e->e.kind().equals("CLAIMED")).count());
    }
}
