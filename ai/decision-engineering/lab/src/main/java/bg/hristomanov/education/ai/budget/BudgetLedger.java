package bg.hristomanov.education.ai.budget;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Single-process teaching ledger. Identity/approver IDs must come from trusted runtime. */
public final class BudgetLedger {
    public enum Kind { USER, TEAM, PROJECT }
    public enum State { RESERVED, DISPATCHED, SETTLED, RELEASED }

    public record Scope(Kind kind, String id) {
        public Scope {
            Objects.requireNonNull(kind);
            requireText(id);
        }
    }

    public record Subject(String user, String team, String project) {
        public Subject {
            requireText(user);
            requireText(team);
            requireText(project);
        }
        public List<Scope> scopes() {
            return List.of(new Scope(Kind.USER, user), new Scope(Kind.TEAM, team),
                    new Scope(Kind.PROJECT, project));
        }
    }

    public record Balance(BigInteger limit, BigInteger spent, BigInteger reserved) {
        public BigInteger available() { return limit.subtract(spent).subtract(reserved); }
    }

    private static final class Account {
        private BigInteger limit;
        private BigInteger spent = BigInteger.ZERO;
        private BigInteger reserved = BigInteger.ZERO;
        private Account(long limit) { this.limit = nonNegative(limit); }
    }

    private static final class Reservation {
        private final Subject subject;
        private final BigInteger amount;
        private State state = State.RESERVED;
        private BigInteger actual;
        private Reservation(Subject subject, BigInteger amount) {
            this.subject = subject;
            this.amount = amount;
        }
    }

    private final Map<Scope, Account> accounts = new HashMap<>();
    private final Map<String, Reservation> reservations = new HashMap<>();
    private final Set<String> approvers;
    private final Set<String> appliedGrants = new HashSet<>();

    public BudgetLedger(Map<Scope, Long> limits, Set<String> approvers) {
        Map.copyOf(limits).forEach((scope, limit) -> accounts.put(scope, new Account(limit)));
        this.approvers = Set.copyOf(approvers);
        this.approvers.forEach(BudgetLedger::requireText);
    }

    // tag::reserve-budget[]
    public synchronized boolean reserve(String id, Subject subject, long maximumMicros) {
        requireText(id);
        BigInteger amount = nonNegative(maximumMicros);
        if (reservations.containsKey(id)) {
            throw new IllegalStateException("Reservation ID already used");
        }
        List<Account> affected = resolve(subject);
        if (affected.stream().anyMatch(a ->
                a.limit.subtract(a.spent).subtract(a.reserved).compareTo(amount) < 0)) {
            return false;
        }
        affected.forEach(a -> a.reserved = a.reserved.add(amount));
        reservations.put(id, new Reservation(subject, amount));
        return true;
    }
    // end::reserve-budget[]

    /** Claim permission to dispatch exactly once in this process, before I/O. */
    public synchronized boolean markDispatched(String id) {
        Reservation r = reservation(id);
        if (r.state != State.RESERVED) return false;
        r.state = State.DISPATCHED;
        return true;
    }

    /** Only known pre-dispatch cancellation can release a hold. */
    public synchronized void releaseBeforeDispatch(String id) {
        Reservation r = reservation(id);
        if (r.state == State.RELEASED) return;
        if (r.state != State.RESERVED) throw new IllegalStateException("Cannot release after dispatch");
        resolve(r.subject).forEach(a -> a.reserved = a.reserved.subtract(r.amount));
        r.state = State.RELEASED;
    }

    /** Verified actual bill, including overrun; never hide debt by clipping to reservation. */
    public synchronized void settle(String id, long actualMicros) {
        Reservation r = reservation(id);
        BigInteger actual = nonNegative(actualMicros);
        if (r.state == State.SETTLED && actual.equals(r.actual)) return;
        if (r.state != State.DISPATCHED) throw new IllegalStateException("Invalid settlement");
        resolve(r.subject).forEach(a -> {
            a.reserved = a.reserved.subtract(r.amount);
            a.spent = a.spent.add(actual);
        });
        r.actual = actual;
        r.state = State.SETTLED;
    }

    /** Approved, one-time grant. Scope and reason must also be audited durably in production. */
    public synchronized void extend(String grantId, Scope scope, long extraMicros,
                                    String approver, String reason) {
        requireText(grantId);
        requireText(reason);
        if (!approvers.contains(approver)
                || (scope.kind() == Kind.USER && scope.id().equals(approver))) {
            throw new SecurityException("Not an independent authorized approver");
        }
        if (extraMicros <= 0) throw new IllegalArgumentException("Non-positive extension");
        Account account = account(scope);
        if (!appliedGrants.add(grantId)) throw new IllegalStateException("Grant already used");
        account.limit = account.limit.add(BigInteger.valueOf(extraMicros));
    }

    public synchronized Balance balance(Scope scope) {
        Account a = account(scope);
        return new Balance(a.limit, a.spent, a.reserved);
    }

    public synchronized State state(String id) { return reservation(id).state; }

    private List<Account> resolve(Subject subject) {
        return Objects.requireNonNull(subject).scopes().stream().map(this::account).toList();
    }

    private Account account(Scope scope) {
        Account a = accounts.get(scope);
        if (a == null) throw new IllegalArgumentException("Unknown budget scope");
        return a;
    }

    private Reservation reservation(String id) {
        Reservation r = reservations.get(id);
        if (r == null) throw new IllegalArgumentException("Unknown reservation");
        return r;
    }

    static void requireText(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Blank ID/text");
    }

    private static BigInteger nonNegative(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative amount");
        return BigInteger.valueOf(amount);
    }
}
