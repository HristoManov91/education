package edu.embeddedai;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/**
 * One trusted local quota account. No network or provider call while holding the lock.
 * Conservative 60s accounting: pending reservations and unknown requests never age
 * out; settled actual usage counts for 60s FROM termination. Not a provider emulator.
 */
public final class QuotaGate {
    private static final long WINDOW = TimeUnit.MINUTES.toNanos(1);
    public enum State { RESERVED, DISPATCHED, UNKNOWN, COMPLETED, CANCELLED }
    public enum Reason { TOO_LARGE, BUSY, QUEUE_FULL, DEADLINE }
    public static final class Denied extends Exception {
        public final Reason reason;
        Denied(Reason reason) { super(reason.name()); this.reason = reason; }
    }
    public record Snapshot(int requests, long tokens, int inFlightOrReserved,
                           int queued, int unknown, boolean cooldown) {}
    private record Charge(long completedAt, int actual) {}
    private record Waiter(int estimate) {}
    private final int rpm, tpm, concurrent, queueLimit;
    private final LongSupplier clock;
    private final ReentrantLock lock = new ReentrantLock(true);
    private final Condition changed = lock.newCondition();
    private final Map<Lease, Integer> active = new IdentityHashMap<>();
    private final ArrayDeque<Charge> charges = new ArrayDeque<>();
    private final ArrayDeque<Waiter> queue = new ArrayDeque<>();
    private long blockedAt;
    private long blockedFor;

    public QuotaGate(int rpm, int tpm, int concurrent, int queueLimit, LongSupplier clock) {
        if (rpm < 1 || rpm > 10_000 || tpm < 1 || concurrent < 1 || concurrent > rpm
                || queueLimit < 0 || queueLimit > 10_000) throw new IllegalArgumentException("limits");
        this.rpm = rpm; this.tpm = tpm; this.concurrent = concurrent;
        this.queueLimit = queueLimit; this.clock = Objects.requireNonNull(clock);
    }

    private void prune(long now) {
        while (!charges.isEmpty() && now - charges.getFirst().completedAt() >= WINDOW)
            charges.removeFirst();
    }
    private long cooldownRemaining(long now) {
        return blockedFor == 0 ? 0 : Math.max(0, blockedFor - (now - blockedAt));
    }
    private long chargedTokens() {
        long n = 0;
        for (int estimate : active.values()) n += estimate;
        for (Charge charge : charges) n += charge.actual();
        return n;
    }
    private boolean fits(int estimate, long now) {
        return cooldownRemaining(now) == 0 && active.size() < concurrent
            && active.size() + charges.size() < rpm && chargedTokens() + estimate <= tpm;
    }
    private Lease allocate(int estimate) {
        var lease = new Lease(estimate);
        active.put(lease, estimate);
        return lease;
    }

    /** FIFO waiters; strict head-of-line policy, no partial reservation while waiting. */
    public Lease acquire(int estimate, Duration wait) throws Denied, InterruptedException {
        Objects.requireNonNull(wait);
        if (estimate < 1 || estimate > tpm) throw new Denied(Reason.TOO_LARGE);
        if (wait.isNegative() || wait.compareTo(Duration.ofSeconds(30)) > 0)
            throw new IllegalArgumentException("wait must be 0..30s");
        long budget = wait.toNanos(), start = System.nanoTime();
        if (!lock.tryLock(budget, TimeUnit.NANOSECONDS)) throw new Denied(Reason.DEADLINE);
        Waiter waiter = null;
        try {
            long now = clock.getAsLong();
            prune(now);
            if (budget > 0 && System.nanoTime() - start >= budget) throw new Denied(Reason.DEADLINE);
            if (queue.isEmpty() && fits(estimate, now)) return allocate(estimate);
            if (budget == 0) throw new Denied(Reason.BUSY);
            if (queue.size() >= queueLimit) throw new Denied(Reason.QUEUE_FULL);
            // Identity comparison in the queue is important when estimates are equal.
            waiter = new Waiter(estimate);
            queue.addLast(waiter);
            changed.signalAll();
            while (true) {
                if (Thread.interrupted()) throw new InterruptedException();
                long left = budget - (System.nanoTime() - start);
                if (left <= 0) throw new Denied(Reason.DEADLINE);
                now = clock.getAsLong();
                prune(now);
                if (queue.peekFirst() == waiter && fits(estimate, now)) {
                    queue.removeFirst();
                    var lease = allocate(estimate);
                    waiter = null;
                    changed.signalAll();
                    return lease;
                }
                // Wake at expiry/cooldown or on settlement/cancellation. No polling retry of provider.
                long untilChange = left;
                if (!charges.isEmpty()) untilChange = Math.min(untilChange,
                        Math.max(1, WINDOW - (now - charges.getFirst().completedAt())));
                long cooldown = cooldownRemaining(now);
                if (cooldown > 0) untilChange = Math.min(untilChange, cooldown);
                changed.awaitNanos(untilChange);
            }
        } finally {
            if (waiter != null) {
                Waiter target = waiter;
                queue.removeIf(w -> w == target);
                changed.signalAll();
            }
            lock.unlock();
        }
    }

    /** Trusted provider adapter supplies validated Retry-After; never shortens an existing hold. */
    public void cooldown(Duration delay) {
        if (delay.isNegative() || delay.compareTo(Duration.ofMinutes(10)) > 0)
            throw new IllegalArgumentException("cooldown");
        lock.lock();
        try {
            long now = clock.getAsLong();
            blockedFor = Math.max(cooldownRemaining(now), delay.toNanos());
            blockedAt = now;
            changed.signalAll();
        } finally { lock.unlock(); }
    }

    /** Test-clock advance notification. Real clock expiry also wakes waiters naturally. */
    public void clockAdvanced() {
        lock.lock();
        try { changed.signalAll(); } finally { lock.unlock(); }
    }

    public Snapshot snapshot() {
        lock.lock();
        try {
            long now = clock.getAsLong();
            prune(now);
            int unknown = (int) active.keySet().stream().filter(l -> l.state == State.UNKNOWN).count();
            return new Snapshot(active.size() + charges.size(), chargedTokens(), active.size(),
                    queue.size(), unknown, cooldownRemaining(now) > 0);
        } finally { lock.unlock(); }
    }

    /** Only the trusted host gets a lease; never expose it as a model-callable tool. */
    public final class Lease {
        private final int estimate;
        private State state = State.RESERVED;
        private Lease(int estimate) { this.estimate = estimate; }
        public int estimate() { return estimate; }
        public State state() {
            lock.lock();
            try { return state; } finally { lock.unlock(); }
        }
        private void expect(State expected) {
            if (state != expected || !active.containsKey(this))
                throw new IllegalStateException("lease transition");
        }
        public void dispatch() {
            lock.lock();
            try { expect(State.RESERVED); state = State.DISPATCHED; }
            finally { lock.unlock(); }
        }
        public void cancelBeforeDispatch() {
            lock.lock();
            try {
                expect(State.RESERVED);
                active.remove(this); state = State.CANCELLED; changed.signalAll();
            } finally { lock.unlock(); }
        }
        public void unknown() {
            lock.lock();
            try { expect(State.DISPATCHED); state = State.UNKNOWN; }
            finally { lock.unlock(); }
        }
        /** Known termination AND trusted actual units, not a local cancellation receipt. */
        public void complete(int actual) {
            if (actual < 0) throw new IllegalArgumentException("actual");
            lock.lock();
            try {
                if ((state != State.DISPATCHED && state != State.UNKNOWN) || !active.containsKey(this))
                    throw new IllegalStateException("lease transition");
                long now = clock.getAsLong();
                prune(now);
                active.remove(this);
                charges.addLast(new Charge(now, actual)); // never discard an overrun
                state = State.COMPLETED;
                changed.signalAll();
            } finally { lock.unlock(); }
        }
    }
}
