package bg.hristomanov.education.agentic;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Pure, monotonic teaching facts. Workers only compute; never perform external writes. */
public final class WorkflowEngine {
    public enum Key { PRODUCT, CUSTOMER, PRICE, STOCK, DELIVERY, QUOTE, DISCOUNT }
    public enum Status { GOAL_REACHED, NO_PLAN, BUDGET_EXHAUSTED, INVALID_PLAN, WORKER_FAILED }

    public record State(Map<Key, String> facts) {
        public State { facts = Map.copyOf(facts); }
        public boolean has(Set<Key> keys) { return facts.keySet().containsAll(keys); }
        public String value(Key key) { return Objects.requireNonNull(facts.get(key), "Missing " + key); }
    }

    public record Worker(String id, Set<Key> requires, Set<Key> produces, int cost,
                         Function<State, Map<Key, String>> run) {
        public Worker {
            if (id == null || id.isBlank() || cost <= 0) throw new IllegalArgumentException("Invalid worker");
            requires = Set.copyOf(requires);
            produces = Set.copyOf(produces);
            if (produces.isEmpty() || !java.util.Collections.disjoint(requires, produces)) {
                throw new IllegalArgumentException("Only monotonic output allowed");
            }
            Objects.requireNonNull(run);
        }
        boolean applicable(State state) {
            return state.has(requires) && java.util.Collections.disjoint(state.facts().keySet(), produces);
        }
    }

    @FunctionalInterface public interface Planner {
        List<String> next(State state, List<Worker> workers);
    }

    public record Result(Status status, State state, List<String> invocations, long spent) {}

    private final Map<String, Worker> catalog;

    public WorkflowEngine(List<Worker> workers) {
        Map<String, Worker> map = new HashMap<>();
        for (Worker worker : workers) {
            if (map.putIfAbsent(worker.id(), worker) != null) throw new IllegalArgumentException("Duplicate worker");
        }
        catalog = Map.copyOf(map);
    }

    public Result execute(State initial, Set<Key> goal, Supplier<Planner> factory, int maxCalls, long budget) {
        if (maxCalls < 0 || budget < 0 || goal.isEmpty()) throw new IllegalArgumentException("Invalid limits/goal");
        Planner planner = Objects.requireNonNull(factory.get());
        State state = initial;
        List<String> invoked = new ArrayList<>();
        long spent = 0;
        List<Worker> workers = catalog.values().stream().sorted(java.util.Comparator.comparing(Worker::id)).toList();
        while (!state.has(goal)) {
            if (invoked.size() == maxCalls) return result(Status.BUDGET_EXHAUSTED, state, invoked, spent);
            List<String> selected = List.copyOf(planner.next(state, workers));
            if (selected.isEmpty()) return result(Status.NO_PLAN, state, invoked, spent);
            List<Worker> batch = new ArrayList<>();
            Set<Key> outputs = new HashSet<>();
            long cost = 0;
            for (String id : selected) {
                Worker worker = catalog.get(id);
                if (worker == null || !worker.applicable(state)
                        || !java.util.Collections.disjoint(outputs, worker.produces())) {
                    return result(Status.INVALID_PLAN, state, invoked, spent);
                }
                outputs.addAll(worker.produces());
                batch.add(worker);
                cost += worker.cost();
            }
            if (batch.size() > maxCalls - invoked.size() || cost > budget - spent) {
                return result(Status.BUDGET_EXHAUSTED, state, invoked, spent);
            }
            spent += cost;
            invoked.addAll(selected);
            State snapshot = state;
            Map<Key, String> next = new EnumMap<>(Key.class);
            next.putAll(snapshot.facts());
            // Only independent pure workers share this immutable snapshot. Publish batch atomically.
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<Map<Key, String>>> futures = new ArrayList<>();
                for (Worker worker : batch) futures.add(pool.submit(() -> Map.copyOf(worker.run().apply(snapshot))));
                for (int i = 0; i < batch.size(); i++) {
                    Map<Key, String> values = futures.get(i).get();
                    if (!values.keySet().equals(batch.get(i).produces())) {
                        return result(Status.WORKER_FAILED, state, invoked, spent);
                    }
                    next.putAll(values);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return result(Status.WORKER_FAILED, state, invoked, spent);
            } catch (ExecutionException failed) {
                return result(Status.WORKER_FAILED, state, invoked, spent);
            }
            state = new State(next);
        }
        return result(Status.GOAL_REACHED, state, invoked, spent);
    }

    private static Result result(Status status, State state, List<String> ids, long spent) {
        return new Result(status, state, List.copyOf(ids), spent);
    }

    public static Supplier<Planner> sequence(List<String> order) {
        List<String> fixed = List.copyOf(order);
        return () -> new Planner() {
            private int cursor;
            public List<String> next(State state, List<Worker> workers) {
                return cursor < fixed.size() ? List.of(fixed.get(cursor++)) : List.of();
            }
        };
    }

    public static Supplier<Planner> conditional(Predicate<State> predicate, String yes, String no) {
        return () -> (state, workers) -> List.of(predicate.test(state) ? yes : no);
    }

    /** Blackboard: explicit stable conflict resolution among ready workers. */
    public static Supplier<Planner> blackboard() {
        return () -> (state, workers) -> workers.stream().filter(w -> w.applicable(state))
                .map(Worker::id).findFirst().map(List::of).orElse(List.of());
    }

    /** Peer readiness: batch independent producers; one immutable snapshot per wave. */
    public static Supplier<Planner> readyWave() {
        return () -> (state, workers) -> {
            Set<Key> occupied = new HashSet<>();
            List<String> selected = new ArrayList<>();
            for (Worker worker : workers) {
                if (worker.applicable(state) && java.util.Collections.disjoint(occupied, worker.produces())) {
                    occupied.addAll(worker.produces());
                    selected.add(worker.id());
                }
            }
            return List.copyOf(selected);
        };
    }

    private record Search(Set<Key> facts, List<String> path, long cost) {}

    /** Finite monotonic fact-space uniform-cost search, not an unrestricted GOAP implementation. */
    public static Optional<List<String>> goalPlan(Set<Key> initial, Set<Key> goal, List<Worker> workers) {
        PriorityQueue<Search> queue = new PriorityQueue<>(java.util.Comparator.comparingLong(Search::cost)
                .thenComparing(node -> String.join("/", node.path())));
        Map<Set<Key>, Long> cheapest = new HashMap<>();
        queue.add(new Search(Set.copyOf(initial), List.of(), 0));
        cheapest.put(Set.copyOf(initial), 0L);
        List<Worker> sorted = workers.stream().sorted(java.util.Comparator.comparing(Worker::id)).toList();
        while (!queue.isEmpty()) {
            Search node = queue.remove();
            if (node.cost() != cheapest.get(node.facts())) continue;
            if (node.facts().containsAll(goal)) return Optional.of(node.path());
            for (Worker worker : sorted) {
                if (!node.facts().containsAll(worker.requires())
                        || !java.util.Collections.disjoint(node.facts(), worker.produces())) continue;
                Set<Key> next = new HashSet<>(node.facts());
                next.addAll(worker.produces());
                Set<Key> key = Set.copyOf(next);
                long cost = node.cost() + worker.cost();
                if (cost >= cheapest.getOrDefault(key, Long.MAX_VALUE)) continue;
                cheapest.put(key, cost);
                List<String> path = new ArrayList<>(node.path());
                path.add(worker.id());
                queue.add(new Search(key, List.copyOf(path), cost));
            }
        }
        return Optional.empty();
    }
}
