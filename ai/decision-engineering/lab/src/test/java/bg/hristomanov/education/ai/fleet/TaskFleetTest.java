package bg.hristomanov.education.ai.fleet;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.Optional;
import static bg.hristomanov.education.ai.fleet.TaskFleet.*;
import static org.junit.jupiter.api.Assertions.*;

class TaskFleetTest {
    private Task task(String id, Set<String> dependencies, String resource) {
        return new Task(id, dependencies, Set.of(resource));
    }

    private Integration valid(String base) {
        return new Integration("head", base, base, "head", "head", true, true, true);
    }

    private void merge(TaskFleet fleet, Lease lease, String resource) {
        fleet.reportCandidate(lease, new Candidate("head", "base"), Set.of(resource));
        fleet.recordMerge(lease, valid("base"));
    }

    @Test void rejectsCyclesAndUnknownDependencies() {
        assertThrows(IllegalArgumentException.class, () -> new TaskFleet(
                List.of(task("a", Set.of("b"), "x"), task("b", Set.of("a"), "y")), 2, 2));
        assertThrows(IllegalArgumentException.class, () -> new TaskFleet(
                List.of(task("a", Set.of("missing"), "x")), 2, 2));
    }

    @Test void rejectsDuplicateTasksAndInvalidLimits() {
        Task a = task("a", Set.of(), "x");
        assertThrows(IllegalArgumentException.class, () -> new TaskFleet(List.of(a, a), 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new TaskFleet(List.of(a), 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new TaskFleet(List.of(a), 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Task("empty", Set.of(), Set.of()));
    }

    @Test void independentTasksFillCapacityAndReviewCountsAsWorkInProgress() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x"),
                task("b", Set.of(), "y"), task("c", Set.of(), "z")), 2, 1);
        Lease a = fleet.startNext().orElseThrow();
        assertEquals("a", a.taskId());
        assertEquals("b", fleet.startNext().orElseThrow().taskId());
        fleet.reportCandidate(a, new Candidate("head", "base"), Set.of("x"));
        assertTrue(fleet.startNext().isEmpty());
        fleet.recordMerge(a, valid("base"));
        assertEquals("c", fleet.startNext().orElseThrow().taskId());
    }

    @Test void overlappingResourcesSerializeEvenAcrossWorktrees() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "pom.xml"),
                task("b", Set.of(), "pom.xml"), task("c", Set.of(), "docs")), 3, 1);
        Lease a = fleet.startNext().orElseThrow();
        assertEquals("c", fleet.startNext().orElseThrow().taskId());
        assertTrue(fleet.startNext().isEmpty());
        merge(fleet, a, "pom.xml");
        assertEquals("b", fleet.startNext().orElseThrow().taskId());
    }

    @Test void dependencyWaitsForVerifiedMergeNotJustGreenCandidate() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x"),
                task("b", Set.of("a"), "y")), 2, 1);
        Lease a = fleet.startNext().orElseThrow();
        fleet.reportCandidate(a, new Candidate("head", "base"), Set.of("x"));
        assertTrue(fleet.startNext().isEmpty());
        fleet.recordMerge(a, valid("base"));
        assertEquals("b", fleet.startNext().orElseThrow().taskId());
    }

    @Test void permanentFailureBlocksTransitiveDependentsButNotIndependentWork() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x"),
                task("b", Set.of("a"), "y"), task("c", Set.of("b"), "z"),
                task("d", Set.of(), "other")), 2, 2);
        fleet.stopAttempt(fleet.startNext().orElseThrow(), true, false);
        assertEquals(State.FAILED, fleet.snapshot().get("a"));
        assertEquals(State.BLOCKED, fleet.snapshot().get("b"));
        assertEquals(State.BLOCKED, fleet.snapshot().get("c"));
        assertEquals("d", fleet.startNext().orElseThrow().taskId());
    }

    @Test void exhaustedRetriesAndStaleLeaseAreRejected() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x")), 1, 2);
        Lease first = fleet.startNext().orElseThrow();
        fleet.stopAttempt(first, true, true);
        Lease second = fleet.startNext().orElseThrow();
        assertEquals(2, second.attempt());
        assertThrows(IllegalStateException.class, () -> fleet.stopAttempt(first, true, true));
        fleet.stopAttempt(second, true, true);
        assertEquals(State.FAILED, fleet.snapshot().get("a"));
        assertTrue(fleet.startNext().isEmpty());
    }

    @Test void uncertainTimeoutCannotReleaseResource() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x"),
                task("b", Set.of(), "x")), 2, 2);
        Lease a = fleet.startNext().orElseThrow();
        assertThrows(IllegalStateException.class, () -> fleet.stopAttempt(a, false, true));
        assertTrue(fleet.startNext().isEmpty());
        assertEquals(State.RUNNING, fleet.snapshot().get("a"));
    }

    @Test void outOfScopeWritesKeepLeaseUnresolved() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x")), 1, 1);
        Lease a = fleet.startNext().orElseThrow();
        assertThrows(IllegalArgumentException.class, () ->
                fleet.reportCandidate(a, new Candidate("head", "base"), Set.of("x", "secret")));
        assertEquals(State.RUNNING, fleet.snapshot().get("a"));
    }

    @Test void staleHeadBaseReviewAndMissingApprovalCannotIntegrate() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x")), 1, 2);
        Lease a = fleet.startNext().orElseThrow();
        fleet.reportCandidate(a, new Candidate("head", "base"), Set.of("x"));
        assertFalse(fleet.mayIntegrate(a, new Integration("head", "base", "new", "head", "head", true, true, false)));
        assertFalse(fleet.mayIntegrate(a, new Integration("head", "base", "base", "old", "head", true, true, false)));
        assertFalse(fleet.mayIntegrate(a, new Integration("head", "base", "base", "head", "old", true, true, false)));
        assertFalse(fleet.mayIntegrate(a, new Integration("head", "base", "base", "head", "head", false, true, false)));
        assertFalse(fleet.mayIntegrate(a, new Integration("head", "base", "base", "head", "head", true, false, false)));
        assertThrows(IllegalStateException.class, () -> fleet.recordMerge(a,
                new Integration("head", "base", "base", "head", "head", true, true, false)));
        assertEquals(State.REVIEW, fleet.snapshot().get("a"));
    }

    @Test void concurrentStartsCannotDoubleClaimSharedScope() throws Exception {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x"),
                task("b", Set.of(), "x")), 2, 1);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Optional<Lease>> one = pool.submit(() -> { start.await(); return fleet.startNext(); });
            Future<Optional<Lease>> two = pool.submit(() -> { start.await(); return fleet.startNext(); });
            start.countDown();
            assertNotEquals(one.get(5, TimeUnit.SECONDS).isPresent(), two.get(5, TimeUnit.SECONDS).isPresent());
        }
    }

    @Test void freshAttemptCanIntegrateAfterRevalidationAgainstNewBase() {
        TaskFleet fleet = new TaskFleet(List.of(task("a", Set.of(), "x")), 1, 2);
        Lease first = fleet.startNext().orElseThrow();
        fleet.reportCandidate(first, new Candidate("head", "old"), Set.of("x"));
        fleet.stopAttempt(first, true, true);
        Lease second = fleet.startNext().orElseThrow();
        fleet.reportCandidate(second, new Candidate("head", "new"), Set.of("x"));
        assertThrows(IllegalStateException.class, () -> fleet.recordMerge(first, valid("old")));
        fleet.recordMerge(second, valid("new"));
        assertEquals(State.MERGED, fleet.snapshot().get("a"));
    }
}
