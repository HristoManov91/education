package bg.hristomanov.education.agentic;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static bg.hristomanov.education.agentic.WorkflowEngine.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowEngineTest {
    private static final State START = new State(Map.of(Key.PRODUCT, "P1"));
    private Worker price() { return new Worker("price", Set.of(Key.PRODUCT), Set.of(Key.PRICE), 2,
            s -> Map.of(Key.PRICE, "14900")); }
    private Worker stock() { return new Worker("stock", Set.of(Key.PRODUCT), Set.of(Key.STOCK), 3,
            s -> Map.of(Key.STOCK, "true")); }
    private Worker quote() { return new Worker("quote", Set.of(Key.PRICE, Key.STOCK), Set.of(Key.QUOTE), 1,
            s -> Map.of(Key.QUOTE, s.value(Key.PRICE) + ":" + s.value(Key.STOCK))); }
    private WorkflowEngine engine() { return new WorkflowEngine(List.of(price(), stock(), quote())); }
    private static final Set<Key> GOAL = Set.of(Key.QUOTE);

    @Test void sequenceCreatesExpectedQuoteAndNewPlannerPerInvocation() {
        WorkflowEngine engine = engine();
        java.util.function.Supplier<Planner> factory = sequence(List.of("price", "stock", "quote"));
        for (int i = 0; i < 2; i++) {
            Result r = engine.execute(START, GOAL, factory, 3, 6);
            assertEquals(Status.GOAL_REACHED, r.status());
            assertEquals("14900:true", r.state().value(Key.QUOTE));
            assertEquals(List.of("price", "stock", "quote"), r.invocations());
            assertEquals(6, r.spent());
        }
    }

    @Test void independentWorkersActuallyRunConcurrentlyBeforeJoin() {
        CountDownLatch both = new CountDownLatch(2);
        java.util.function.Function<Key, java.util.function.Function<State, Map<Key, String>>> work = key -> state -> {
            both.countDown();
            try {
                if (!both.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Not parallel");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(interrupted);
            }
            return Map.of(key, key == Key.PRICE ? "14900" : "true");
        };
        WorkflowEngine e = new WorkflowEngine(List.of(
                new Worker("price", Set.of(Key.PRODUCT), Set.of(Key.PRICE), 2, work.apply(Key.PRICE)),
                new Worker("stock", Set.of(Key.PRODUCT), Set.of(Key.STOCK), 3, work.apply(Key.STOCK)), quote()));
        assertEquals("14900:true", e.execute(START, GOAL, readyWave(), 3, 6).state().value(Key.QUOTE));
    }

    @Test void conditionalSelectsOnlyApprovedBranch() {
        Worker standard = new Worker("standard", Set.of(Key.PRODUCT), Set.of(Key.DISCOUNT), 1,
                s -> Map.of(Key.DISCOUNT, "0"));
        Worker loyalty = new Worker("loyalty", Set.of(Key.CUSTOMER), Set.of(Key.DISCOUNT), 1,
                s -> Map.of(Key.DISCOUNT, "5"));
        WorkflowEngine engine = new WorkflowEngine(List.of(standard, loyalty));
        java.util.function.Supplier<Planner> planner = conditional(s -> s.facts().containsKey(Key.CUSTOMER), "loyalty", "standard");
        assertEquals("0", engine.execute(START, Set.of(Key.DISCOUNT), planner, 1, 1).state().value(Key.DISCOUNT));
        assertEquals("5", engine.execute(new State(Map.of(Key.PRODUCT, "P1", Key.CUSTOMER, "loyal")),
                Set.of(Key.DISCOUNT), planner, 1, 1).state().value(Key.DISCOUNT));
    }

    @Test void supervisorProposalCannotInvokeUnknownOrPrematureWorker() {
        for (String id : List.of("delete-database", "quote")) {
            Result r = engine().execute(START, GOAL, () -> (s, ws) -> List.of(id), 3, 6);
            assertEquals(Status.INVALID_PLAN, r.status());
            assertEquals(START, r.state());
            assertEquals(0, r.spent());
        }
    }

    @Test void simultaneousWritersRejectedBeforeAnyWorkerExecutes() {
        AtomicInteger called = new AtomicInteger();
        Worker competing = new Worker("other", Set.of(Key.PRODUCT), Set.of(Key.PRICE), 1,
                s -> { called.incrementAndGet(); return Map.of(Key.PRICE, "0"); });
        Result result = new WorkflowEngine(List.of(price(), competing)).execute(START, Set.of(Key.PRICE),
                () -> (s, ws) -> List.of("price", "other"), 2, 4);
        assertEquals(Status.INVALID_PLAN, result.status());
        assertEquals(0, called.get());
        assertEquals(0, result.spent());
    }

    @Test void batchFailureDoesNotPublishPartialFactsButConsumesBudget() {
        Worker broken = new Worker("stock", Set.of(Key.PRODUCT), Set.of(Key.STOCK), 3,
                s -> { throw new IllegalStateException("fixture"); });
        Result result = new WorkflowEngine(List.of(price(), broken)).execute(START, Set.of(Key.PRICE, Key.STOCK),
                readyWave(), 2, 5);
        assertEquals(Status.WORKER_FAILED, result.status());
        assertEquals(START, result.state());
        assertEquals(5, result.spent());
    }

    @Test void unexpectedOutputKeysAreNotCommitted() {
        Worker broken = new Worker("price", Set.of(Key.PRODUCT), Set.of(Key.PRICE), 1,
                s -> Map.of(Key.QUOTE, "unvalidated"));
        Result result = new WorkflowEngine(List.of(broken)).execute(START, Set.of(Key.PRICE), blackboard(), 2, 2);
        assertEquals(Status.WORKER_FAILED, result.status());
        assertEquals(START, result.state());
    }

    @Test void budgetAndCallLimitRejectEntireBatchBeforeDispatch() {
        for (Result r : List.of(engine().execute(START, GOAL, readyWave(), 1, 6),
                engine().execute(START, GOAL, readyWave(), 3, 4))) {
            assertEquals(Status.BUDGET_EXHAUSTED, r.status());
            assertTrue(r.invocations().isEmpty());
            assertEquals(0, r.spent());
        }
    }

    @Test void goalPlanSkipsKnownPriceAndSelectsLeastCostPath() {
        Worker expensive = new Worker("direct", Set.of(Key.PRODUCT), Set.of(Key.QUOTE), 10,
                s -> Map.of(Key.QUOTE, "expensive"));
        State withPrice = new State(Map.of(Key.PRODUCT, "P1", Key.PRICE, "14900"));
        List<Worker> catalog = List.of(price(), stock(), quote(), expensive);
        List<String> plan = goalPlan(withPrice.facts().keySet(), GOAL, catalog).orElseThrow();
        assertEquals(List.of("stock", "quote"), plan);
        assertEquals(4, new WorkflowEngine(catalog).execute(withPrice, GOAL, sequence(plan), 3, 10).spent());
    }

    @Test void unreachableGoalAndNoReadyActionAreNotSuccess() {
        assertTrue(goalPlan(Set.of(Key.PRODUCT), GOAL, List.of(price(), quote())).isEmpty());
        Result result = new WorkflowEngine(List.of(price(), quote())).execute(START, GOAL, blackboard(), 3, 10);
        assertEquals(Status.NO_PLAN, result.status());
        assertFalse(result.state().has(GOAL));
    }

    @Test void blackboardResolvesReadyWorkersDeterministically() {
        Result r = engine().execute(START, GOAL, blackboard(), 3, 6);
        assertEquals(Status.GOAL_REACHED, r.status());
        assertEquals(List.of("price", "stock", "quote"), r.invocations());
    }

    @Test void alreadySatisfiedGoalNeedsNoCalls() {
        State done = new State(Map.of(Key.QUOTE, "14900:true"));
        Result r = engine().execute(done, GOAL, blackboard(), 0, 0);
        assertEquals(Status.GOAL_REACHED, r.status());
        assertTrue(r.invocations().isEmpty());
    }
}
