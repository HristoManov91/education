package bg.hristomanov.education.ai.budget;

import java.math.BigInteger;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static bg.hristomanov.education.ai.budget.BudgetLedger.*;
import static org.junit.jupiter.api.Assertions.*;

class BudgetLedgerTest {
    private static final Subject ALICE = new Subject("alice", "backend", "billing");
    private static final Subject BOB = new Subject("bob", "backend", "billing");
    private static final Scope USER = new Scope(Kind.USER, "alice");
    private static final Scope OTHER = new Scope(Kind.USER, "bob");
    private static final Scope TEAM = new Scope(Kind.TEAM, "backend");
    private static final Scope PROJECT = new Scope(Kind.PROJECT, "billing");

    private BudgetLedger ledger(long user, long team, long project) {
        return new BudgetLedger(Map.of(USER, user, OTHER, user, TEAM, team, PROJECT, project),
                Set.of("finance", "alice"));
    }

    private void balance(BudgetLedger ledger, Scope scope, long limit, long spent, long reserved) {
        Balance actual = ledger.balance(scope);
        assertEquals(BigInteger.valueOf(limit), actual.limit());
        assertEquals(BigInteger.valueOf(spent), actual.spent());
        assertEquals(BigInteger.valueOf(reserved), actual.reserved());
    }

    @Test void admissionHoldsAllThreeScopesAndSettlementReturnsRemainder() {
        BudgetLedger ledger = ledger(100, 200, 300);
        assertTrue(ledger.reserve("r1", ALICE, 70));
        balance(ledger, USER, 100, 0, 70);
        balance(ledger, TEAM, 200, 0, 70);
        balance(ledger, PROJECT, 300, 0, 70);
        assertTrue(ledger.markDispatched("r1"));
        ledger.settle("r1", 45);
        balance(ledger, USER, 100, 45, 0);
        balance(ledger, TEAM, 200, 45, 0);
        balance(ledger, PROJECT, 300, 45, 0);
        assertEquals(State.SETTLED, ledger.state("r1"));
        assertTrue(ledger.reserve("r2", ALICE, 55));
    }

    @Test void insufficientUserBudgetDoesNotChangeTeamOrProject() {
        BudgetLedger ledger = ledger(10, 100, 100);
        assertFalse(ledger.reserve("r1", ALICE, 11));
        balance(ledger, USER, 10, 0, 0);
        balance(ledger, TEAM, 100, 0, 0);
        balance(ledger, PROJECT, 100, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> ledger.state("r1"));
    }

    @Test void teamExhaustionBlocksDifferentUserWithoutPartialReservation() {
        BudgetLedger ledger = ledger(100, 80, 200);
        assertTrue(ledger.reserve("r1", ALICE, 60));
        assertFalse(ledger.reserve("r2", BOB, 21));
        balance(ledger, OTHER, 100, 0, 0);
        balance(ledger, TEAM, 80, 0, 60);
        balance(ledger, PROJECT, 200, 0, 60);
    }

    @Test void projectExhaustionBlocksOtherwiseFundedUserAndTeam() {
        BudgetLedger ledger = ledger(100, 200, 25);
        assertFalse(ledger.reserve("r1", ALICE, 26));
        balance(ledger, USER, 100, 0, 0);
        balance(ledger, TEAM, 200, 0, 0);
        balance(ledger, PROJECT, 25, 0, 0);
    }

    @Test void unknownAccountFailsClosedWithoutPartialHold() {
        BudgetLedger ledger = ledger(100, 200, 300);
        Subject unknown = new Subject("alice", "backend", "unknown");
        assertThrows(IllegalArgumentException.class, () -> ledger.reserve("r1", unknown, 20));
        balance(ledger, USER, 100, 0, 0);
        balance(ledger, TEAM, 200, 0, 0);
    }

    @Test void competingReservationsCannotBothSpendSameTeamBalance() throws Exception {
        BudgetLedger ledger = ledger(100, 100, 200);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Boolean> first = executor.submit(() -> compete(ledger, "a", ALICE, ready, start));
            Future<Boolean> second = executor.submit(() -> compete(ledger, "b", BOB, ready, start));
            try {
                assertTrue(ready.await(5, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            boolean a = first.get(5, TimeUnit.SECONDS);
            boolean b = second.get(5, TimeUnit.SECONDS);
            assertNotEquals(a, b);
            balance(ledger, TEAM, 100, 0, 60);
            balance(ledger, PROJECT, 200, 0, 60);
            balance(ledger, USER, 100, 0, a ? 60 : 0);
            balance(ledger, OTHER, 100, 0, b ? 60 : 0);
        }
    }

    private boolean compete(BudgetLedger ledger, String id, Subject subject,
                            CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
        return ledger.reserve(id, subject, 60);
    }

    @Test void onlyKnownPreDispatchCancellationReleasesHold() {
        BudgetLedger ledger = ledger(100, 100, 100);
        assertTrue(ledger.reserve("r1", ALICE, 90));
        ledger.releaseBeforeDispatch("r1");
        ledger.releaseBeforeDispatch("r1");
        assertEquals(State.RELEASED, ledger.state("r1"));
        balance(ledger, TEAM, 100, 0, 0);
        assertFalse(ledger.markDispatched("r1"));
        assertThrows(IllegalStateException.class, () -> ledger.settle("r1", 10));
        assertTrue(ledger.reserve("r2", ALICE, 100));
    }

    @Test void timeoutAfterDispatchRetainsBudgetUntilVerifiedSettlement() {
        BudgetLedger ledger = ledger(100, 100, 100);
        assertTrue(ledger.reserve("r1", ALICE, 90));
        assertTrue(ledger.markDispatched("r1"));
        assertThrows(IllegalStateException.class, () -> ledger.releaseBeforeDispatch("r1"));
        assertFalse(ledger.reserve("r2", BOB, 11));
        balance(ledger, TEAM, 100, 0, 90);
        ledger.settle("r1", 30);
        assertTrue(ledger.reserve("r2", BOB, 70));
    }

    @Test void repeatedDispatchOrReservationCannotCreateSecondCharge() {
        BudgetLedger ledger = ledger(100, 100, 100);
        assertTrue(ledger.reserve("r1", ALICE, 30));
        assertThrows(IllegalStateException.class, () -> ledger.reserve("r1", ALICE, 30));
        assertTrue(ledger.markDispatched("r1"));
        assertFalse(ledger.markDispatched("r1"));
        ledger.settle("r1", 22);
        ledger.settle("r1", 22);
        assertThrows(IllegalStateException.class, () -> ledger.settle("r1", 23));
        balance(ledger, TEAM, 100, 22, 0);
    }

    @Test void overrunIsAccountedForAndBlocksNewAdmissions() {
        BudgetLedger ledger = ledger(100, 100, 100);
        assertTrue(ledger.reserve("r1", ALICE, 70));
        assertTrue(ledger.markDispatched("r1"));
        ledger.settle("r1", 120);
        balance(ledger, TEAM, 100, 120, 0);
        assertEquals(BigInteger.valueOf(-20), ledger.balance(TEAM).available());
        assertFalse(ledger.reserve("r2", BOB, 0));
        assertFalse(ledger.reserve("r3", ALICE, 1));
    }

    @Test void approvalIsScopedAndGrantCannotBeReplayedOrSelfApproved() {
        BudgetLedger ledger = ledger(50, 60, 200);
        assertThrows(SecurityException.class, () -> ledger.extend("g1", USER, 50, "bob", "task"));
        assertThrows(SecurityException.class, () -> ledger.extend("g1", USER, 50, "alice", "task"));
        assertThrows(IllegalArgumentException.class, () -> ledger.extend("g1", USER, 0, "finance", "task"));
        assertThrows(IllegalArgumentException.class, () -> ledger.extend("g1", USER, 50, "finance", " "));
        ledger.extend("g1", USER, 50, "finance", "Approved task");
        assertThrows(IllegalStateException.class,
                () -> ledger.extend("g1", USER, 50, "finance", "Approved task"));
        balance(ledger, USER, 100, 0, 0);
        assertFalse(ledger.reserve("r1", ALICE, 61));
        ledger.extend("g2", TEAM, 10, "finance", "Approved team cap");
        assertTrue(ledger.reserve("r1", ALICE, 70));
        balance(ledger, PROJECT, 200, 0, 70);
    }

    @Test void invalidAmountsAndSettlementBeforeDispatchAreRejected() {
        BudgetLedger ledger = ledger(100, 100, 100);
        assertThrows(IllegalArgumentException.class, () -> ledger.reserve("r1", ALICE, -1));
        assertTrue(ledger.reserve("r1", ALICE, 10));
        assertThrows(IllegalStateException.class, () -> ledger.settle("r1", 5));
        assertTrue(ledger.markDispatched("r1"));
        assertThrows(IllegalArgumentException.class, () -> ledger.settle("r1", -1));
        balance(ledger, TEAM, 100, 0, 10);
    }
}
