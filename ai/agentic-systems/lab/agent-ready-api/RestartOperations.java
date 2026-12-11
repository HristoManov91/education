package edu.agentready;

import java.util.*;
import java.util.function.Function;

/** One in-memory, serialized application operation account. No real deployment. */
public final class RestartOperations {
    public record Actor(String tenant, String user, int app) {}
    public record Snapshot(long desiredRevision, int desiredJava, long appliedRevision, int effectiveJava) {}
    public enum Status { QUEUED, RUNNING, VERIFYING, SUCCEEDED, FAILED, UNKNOWN }
    public record View(UUID id, Status status, long revision, int javaVersion) {}
    public static final class Conflict extends RuntimeException { Conflict(String reason) { super(reason); } }
    private record Intent(Actor actor, String key) {}
    private record Target(String tenant, int app) {}
    private static final class Operation {
        final UUID id = UUID.randomUUID();
        final Actor actor;
        final long revision;
        final int javaVersion;
        Status status = Status.QUEUED;
        Operation(Actor actor, long revision, int javaVersion) {
            this.actor=actor; this.revision=revision; this.javaVersion=javaVersion;
        }
        View view() { return new View(id,status,revision,javaVersion); }
    }

    private final Map<Intent,Operation> requests = new HashMap<>();
    private final Map<UUID,Operation> operations = new HashMap<>();
    private final Map<Target,Operation> active = new HashMap<>();
    private final Function<Actor,Snapshot> observe;
    public RestartOperations(Function<Actor,Snapshot> observe) { this.observe=Objects.requireNonNull(observe); }

    /** Existing exact replay is returned even if the current desired revision has changed. */
    public synchronized View request(Actor actor, long expectedRevision, String key) {
        Objects.requireNonNull(actor);
        if (expectedRevision < 1 || key == null || !key.matches("[A-Za-z0-9_-]{1,48}"))
            throw new IllegalArgumentException("request");
        Intent intent = new Intent(actor,key);
        Operation prior = requests.get(intent);
        if (prior != null) {
            if (prior.revision != expectedRevision) throw new Conflict("key reused with different intent");
            return prior.view();
        }
        Target target = new Target(actor.tenant(),actor.app());
        if (active.containsKey(target) || operations.size() >= 128) throw new Conflict("active or capacity");
        Snapshot current = observe.apply(actor);
        if (current.desiredRevision() != expectedRevision) throw new Conflict("stale revision");
        Operation op = new Operation(actor,expectedRevision,current.desiredJava());
        requests.put(intent,op); operations.put(op.id,op); active.put(target,op);
        return op.view();
    }
    public synchronized View get(Actor actor, UUID id) {
        Operation op = operations.get(id);
        if (op == null || !op.actor.equals(actor)) throw new NoSuchElementException("operation");
        return op.view();
    }
    private Operation owned(UUID id) {
        Operation op=operations.get(id);
        if(op==null)throw new NoSuchElementException("operation");
        return op;
    }
    private void expect(Operation op, Status state) {
        if(op.status!=state)throw new Conflict("invalid transition");
    }

    /** All following methods are trusted worker/reconciliation operations, not agent-facing API. */
    public synchronized View claim(UUID id) {
        Operation op=owned(id); expect(op,Status.QUEUED);
        Snapshot current=observe.apply(op.actor);
        if(current.desiredRevision()!=op.revision || current.desiredJava()!=op.javaVersion) {
            terminal(op,Status.FAILED); return op.view(); // no dispatch in fixture
        }
        op.status=Status.RUNNING; return op.view();
    }
    public synchronized View reportedDone(UUID id) {
        Operation op=owned(id); expect(op,Status.RUNNING);
        op.status=Status.VERIFYING; return op.view();
    }
    public synchronized View uncertain(UUID id) {
        Operation op=owned(id);
        if(op.status!=Status.RUNNING && op.status!=Status.VERIFYING)throw new Conflict("invalid transition");
        op.status=Status.UNKNOWN; return op.view(); // active remains held
    }
    /** Checks an exact previously claimed operation, including a late UNKNOWN worker.
     * Synthetic host contract only; real provider dispatch needs durable fencing.
     */
    public synchronized void applyClaim(Actor actor,View claimed,Runnable localEffect){
        Operation op=operations.get(claimed.id());
        if(op==null||!op.actor.equals(actor)||(op.status!=Status.RUNNING&&op.status!=Status.UNKNOWN)
            ||claimed.status()!=Status.RUNNING||claimed.revision()!=op.revision||claimed.javaVersion()!=op.javaVersion)
            throw new IllegalStateException("unknown or foreign claim");
        // Only a short trusted in-memory effect, never external I/O under this monitor.
        localEffect.run();
    }
    /** Observation is independent from worker's completion claim. Mismatch remains UNKNOWN. */
    public synchronized View reconcileObserved(UUID id) {
        Operation op=owned(id);
        if(op.status!=Status.VERIFYING && op.status!=Status.UNKNOWN)throw new Conflict("invalid transition");
        Snapshot s=observe.apply(op.actor);
        if(s.desiredRevision()==op.revision && s.desiredJava()==op.javaVersion
                && s.appliedRevision()==op.revision && s.effectiveJava()==op.javaVersion)
            terminal(op,Status.SUCCEEDED);
        else op.status=Status.UNKNOWN;
        return op.view();
    }
    /** Host calls only with known terminal no-effect receipt; never from an HTTP timeout. */
    public synchronized View knownNoEffect(UUID id) {
        Operation op=owned(id);
        if(op.status!=Status.RUNNING && op.status!=Status.UNKNOWN)throw new Conflict("invalid transition");
        terminal(op,Status.FAILED); return op.view();
    }
    private void terminal(Operation op, Status status) {
        op.status=status;
        active.remove(new Target(op.actor.tenant(),op.actor.app()),op);
    }
}
