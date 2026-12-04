package bg.hristomanov.education.ai.fleet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/** Offline coordinator model: no agents, Git writes, or distributed leases. */
public final class TaskFleet {
    public enum State { WAITING, RUNNING, REVIEW, MERGED, FAILED, BLOCKED }

    public record Task(String id, Set<String> dependencies, Set<String> resources) {
        public Task {
            text(id);
            dependencies = Set.copyOf(dependencies);
            resources = Set.copyOf(resources);
            dependencies.forEach(TaskFleet::text);
            resources.forEach(TaskFleet::text);
            if (resources.isEmpty()) throw new IllegalArgumentException("Declare write/resource scope");
        }
    }

    public record Lease(String taskId, int attempt) {}
    public record Candidate(String head, String base) {
        public Candidate { text(head); text(base); }
    }

    /** Evidence must come from trusted orchestration/CI, not from an agent's own summary. */
    public record Integration(String head, String base, String currentBase,
                              String ciHead, String reviewedHead, boolean ciPassed,
                              boolean ownerApproved, boolean mergeConfirmed) {}

    private static final class Entry {
        private final Task task;
        private State state = State.WAITING;
        private int attempts;
        private Candidate candidate;
        private Entry(Task task) { this.task = task; }
    }

    private final Map<String, Entry> entries = new TreeMap<>();
    private final int maximumActive;
    private final int maximumAttempts;

    public TaskFleet(List<Task> tasks, int maximumActive, int maximumAttempts) {
        if (maximumActive < 1 || maximumAttempts < 1) throw new IllegalArgumentException("Invalid limits");
        this.maximumActive = maximumActive;
        this.maximumAttempts = maximumAttempts;
        for (Task task : List.copyOf(tasks)) {
            if (entries.putIfAbsent(task.id(), new Entry(task)) != null) {
                throw new IllegalArgumentException("Duplicate task");
            }
        }
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (String id : entries.keySet()) visit(id, visiting, visited);
    }

    private void visit(String id, Set<String> visiting, Set<String> visited) {
        if (visited.contains(id)) return;
        Entry entry = entry(id);
        if (!visiting.add(id)) throw new IllegalArgumentException("Dependency cycle");
        for (String dependency : entry.task.dependencies()) visit(dependency, visiting, visited);
        visiting.remove(id);
        visited.add(id);
    }

    // tag::fleet-admit[]
    public synchronized Optional<Lease> startNext() {
        List<Entry> active = entries.values().stream().filter(TaskFleet::active).toList();
        if (active.size() >= maximumActive) return Optional.empty();
        Set<String> held = new HashSet<>();
        active.forEach(e -> held.addAll(e.task.resources()));
        for (Entry entry : entries.values()) {
            if (entry.state != State.WAITING || entry.attempts >= maximumAttempts) continue;
            if (!entry.task.dependencies().stream().allMatch(id -> entry(id).state == State.MERGED)) continue;
            if (entry.task.resources().stream().anyMatch(held::contains)) continue;
            entry.state = State.RUNNING;
            entry.attempts++;
            return Optional.of(new Lease(entry.task.id(), entry.attempts));
        }
        return Optional.empty();
    }
    // end::fleet-admit[]

    public synchronized void reportCandidate(Lease lease, Candidate candidate, Set<String> actualWrites) {
        Entry entry = activeLease(lease, State.RUNNING);
        if (!entry.task.resources().containsAll(Set.copyOf(actualWrites))) {
            throw new IllegalArgumentException("Write scope exceeded");
        }
        entry.candidate = Objects.requireNonNull(candidate);
        entry.state = State.REVIEW;
    }

    public synchronized boolean mayIntegrate(Lease lease, Integration evidence) {
        Entry entry = activeLease(lease, State.REVIEW);
        Candidate c = entry.candidate;
        return c.head().equals(evidence.head()) && c.base().equals(evidence.base())
                && c.base().equals(evidence.currentBase())
                && c.head().equals(evidence.ciHead()) && c.head().equals(evidence.reviewedHead())
                && evidence.ciPassed() && evidence.ownerApproved();
    }

    /** Simulate recording a verified merge; real remote merges require server-side CAS/rulesets. */
    public synchronized void recordMerge(Lease lease, Integration evidence) {
        if (!mayIntegrate(lease, evidence) || !evidence.mergeConfirmed()) {
            throw new IllegalStateException("Missing current merge evidence");
        }
        Entry entry = entry(lease.taskId());
        entry.state = State.MERGED;
        entry.candidate = null;
    }

    /** A timeout alone cannot release a lease; require verified worker termination/reconciliation. */
    public synchronized void stopAttempt(Lease lease, boolean workerStopped, boolean retryable) {
        Entry entry = entry(lease.taskId());
        if (!active(entry) || entry.attempts != lease.attempt()) throw new IllegalStateException("Stale lease");
        if (!workerStopped) throw new IllegalStateException("Worker may still be active");
        entry.candidate = null;
        entry.state = retryable && entry.attempts < maximumAttempts ? State.WAITING : State.FAILED;
        propagateBlocked();
    }

    private void propagateBlocked() {
        boolean changed;
        do {
            changed = false;
            for (Entry e : entries.values()) {
                if (e.state == State.WAITING && e.task.dependencies().stream()
                        .anyMatch(id -> entry(id).state == State.FAILED || entry(id).state == State.BLOCKED)) {
                    e.state = State.BLOCKED;
                    changed = true;
                }
            }
        } while (changed);
    }

    public synchronized Map<String, State> snapshot() {
        Map<String, State> states = new TreeMap<>();
        entries.forEach((id, e) -> states.put(id, e.state));
        return Map.copyOf(states);
    }

    private Entry activeLease(Lease lease, State state) {
        Entry e = entry(lease.taskId());
        if (e.state != state || e.attempts != lease.attempt()) throw new IllegalStateException("Stale lease/state");
        return e;
    }

    private Entry entry(String id) {
        Entry e = entries.get(id);
        if (e == null) throw new IllegalArgumentException("Unknown task: " + id);
        return e;
    }

    private static boolean active(Entry e) {
        return e.state == State.RUNNING || e.state == State.REVIEW;
    }

    private static void text(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Blank ID/resource");
    }
}
