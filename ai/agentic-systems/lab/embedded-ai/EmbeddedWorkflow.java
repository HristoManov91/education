package edu.embeddedai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** Application-owned workflow and immutable evidence. All data and model replies are synthetic. */
public final class EmbeddedWorkflow {
    public enum Code { FORBIDDEN, WRONG_SCOPE, BAD_REFERENCE, INVALID_INPUT,
        NO_ELIGIBLE_MODEL, BUSY, RETRYABLE_READ, MODEL_REJECTED, UNKNOWN, REVIEW }
    public static final class Rejected extends RuntimeException {
        public final Code code;
        Rejected(Code code) { super(code.name()); this.code = code; }
    }
    private static void require(boolean condition, Code code) {
        if (!condition) throw new Rejected(code);
    }
    public record Item(String tenant, int number) {
        public Item {
            if (tenant == null || !tenant.matches("[A-Za-z0-9-]{1,48}") || number < 1)
                throw new IllegalArgumentException("item");
        }
    }
    private record RunItem(String run, Item item) {}
    public record Ref(UUID id, int version, String digest) {}
    private record Stored(Item item, String run, Ref ref, String source) {}
    public record ModelInput(Ref reference, String source) {}
    // Shape and provenance are not truth. The model can generate any Proposal.
    public record Proposal(Ref reference, Event event) {}
    public enum Severity { INFO, WARN, ERROR }
    public record Event(Instant instant, Severity severity, String ip, String message) {}
    public record Model(String id, int costUnits, int evalBasisPoints, boolean approved, int estimatedTokens) {}
    public sealed interface Reply permits Success, Failure { int actualTokens(); }
    public record Success(Proposal proposal, int actualTokens) implements Reply {}
    public record Failure(Code code, int actualTokens) implements Reply {}
    @FunctionalInterface public interface ModelPort {
        Reply parse(Model selected, ModelInput input) throws Exception;
    }
    public enum Status { VERIFIED, REVIEW, HELD, DENIED }
    public record Outcome(Status status, Verified verified, Code reason, UUID unknownId) {}

    /** Host-created run/item authority, not a generated argument. Identity matters. */
    public static final class Scope {
        private final String actor, run;
        private final Item item;
        private Scope(String actor, String run, Item item) {
            this.actor = actor; this.run = run; this.item = item;
        }
    }
    public static final class Verified {
        private final Scope scope;
        private final Ref ref;
        private final Event event;
        private Verified(Scope scope, Ref ref, Event event) {
            this.scope = scope; this.ref = ref; this.event = event;
        }
        public Event event() { return event; }
        public Ref source() { return ref; }
    }

    private final Map<String, Set<Item>> permissions;
    private final Set<Scope> scopes = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<Scope, Set<Ref>> grants = new IdentityHashMap<>();
    private final Map<UUID, Stored> registry = new HashMap<>();
    private final Map<RunItem, Ref> current = new HashMap<>();
    private final Map<RunItem, Verified> published = new HashMap<>();
    private final Map<UUID, QuotaGate.Lease> unknown = new HashMap<>();
    private final QuotaGate quota;
    private final List<Model> catalog;
    private final ModelPort port;

    public EmbeddedWorkflow(Map<String, Set<Item>> permissions, QuotaGate quota,
                            List<Model> catalog, ModelPort port) {
        var copy = new HashMap<String, Set<Item>>();
        permissions.forEach((actor, items) -> copy.put(actor, Set.copyOf(items)));
        this.permissions = Map.copyOf(copy);
        this.quota = Objects.requireNonNull(quota);
        this.catalog = List.copyOf(catalog);
        this.port = Objects.requireNonNull(port);
        var ids = new HashSet<String>();
        for (Model m : this.catalog) {
            if (m.id() == null || m.id().isBlank() || !ids.add(m.id()) || m.costUnits() < 0
                    || m.evalBasisPoints() < 0 || m.evalBasisPoints() > 10_000
                    || m.estimatedTokens() < 1) throw new IllegalArgumentException("model catalog");
        }
    }

    private void authorize(String actor, Item item) {
        require(permissions.getOrDefault(actor, Set.of()).contains(item), Code.FORBIDDEN);
    }
    public synchronized Scope open(String actor, String run, Item item) {
        require(actor != null && item != null, Code.FORBIDDEN);
        authorize(actor, item);
        require(run != null && run.matches("[A-Za-z0-9-]{1,48}"), Code.INVALID_INPUT);
        require(scopes.size() < 128, Code.BUSY);
        Scope s = new Scope(actor, run, item);
        scopes.add(s); grants.put(s, new HashSet<>());
        return s;
    }
    private static RunItem key(Scope s) { return new RunItem(s.run, s.item); }
    private void check(Scope scope, Item requested) {
        require(scope != null && scopes.contains(scope), Code.FORBIDDEN);
        require(requested != null, Code.FORBIDDEN);
        authorize(scope.actor, requested); // broad authorization is necessary, not sufficient
        require(scope.item.equals(requested), Code.WRONG_SCOPE);
    }
    private static String hash(String source) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(source.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /** New source version invalidates the previous grant and verified result. Host only. */
    public synchronized Ref register(Scope scope, String source) {
        require(scope != null, Code.FORBIDDEN);
        check(scope, scope.item);
        require(source != null && source.length() <= 512 && !source.isBlank()
                && source.chars().allMatch(c -> c >= 32 && c <= 126), Code.INVALID_INPUT);
        require(registry.size() < 512, Code.BUSY);
        Ref old = current.get(key(scope));
        int version = old == null ? 1 : old.version() + 1;
        Ref ref = new Ref(UUID.randomUUID(), version, hash(source));
        registry.put(ref.id(), new Stored(scope.item, scope.run, ref, source));
        current.put(key(scope), ref);
        grants.get(scope).clear();
        grants.get(scope).add(ref);
        return ref;
    }
    /** Explicit handoff for a separately created, matching child scope, not a model self-grant. */
    public synchronized void handoff(Scope parent, Scope child, Ref ref) {
        String source = read(parent, ref).source();
        require(child != null, Code.FORBIDDEN);
        check(child, child.item);
        require(parent.actor.equals(child.actor) && parent.run.equals(child.run)
                && parent.item.equals(child.item), Code.WRONG_SCOPE);
        require(ref.digest().equals(hash(source)), Code.BAD_REFERENCE);
        require(ref.equals(current.get(key(child))), Code.BAD_REFERENCE);
        grants.get(child).clear();
        grants.get(child).add(ref);
    }
    public synchronized void revoke(Scope scope) {
        if (scopes.contains(scope)) grants.get(scope).clear();
    }
    public synchronized ModelInput read(Scope scope, Ref ref) {
        require(scope != null && scopes.contains(scope), Code.FORBIDDEN);
        check(scope, scope.item);
        require(ref != null && grants.get(scope).contains(ref)
                && ref.equals(current.get(key(scope))), Code.BAD_REFERENCE);
        Stored stored = registry.get(ref.id());
        require(stored != null && stored.ref().equals(ref) && stored.item().equals(scope.item)
                && stored.run().equals(scope.run) && hash(stored.source()).equals(ref.digest()), Code.BAD_REFERENCE);
        return new ModelInput(ref, stored.source());
    }

    private static final Pattern REGULAR = Pattern.compile("([^|]+)\\|([^|]+)\\|([^|]+)\\|([^|]+)");
    private static final Pattern ALT = Pattern.compile("at=([^ ]+) level=([^ ]+) ip=([^ ]+) msg=(.+)");
    private static Event fields(String time, String level, String ip, String message) {
        try {
            var instant = Instant.parse(time);
            require(time.equals(instant.toString()), Code.INVALID_INPUT);
            require(ip.matches("(0|[1-9][0-9]{0,2})(\\.(0|[1-9][0-9]{0,2})){3}"), Code.INVALID_INPUT);
            for (String part : ip.split("\\.")) require(Integer.parseInt(part) <= 255, Code.INVALID_INPUT);
            require(message != null && !message.isBlank() && message.length() <= 120
                    && message.chars().allMatch(c -> c >= 32 && c <= 126), Code.INVALID_INPUT);
            return new Event(instant, Severity.valueOf(level), ip, message);
        } catch (Rejected e) { throw e; }
        catch (RuntimeException e) { throw new Rejected(Code.INVALID_INPUT); }
    }
    private static Event parse(Pattern pattern, String source) {
        var match = pattern.matcher(source);
        require(match.matches(), Code.INVALID_INPUT);
        return fields(match.group(1), match.group(2), match.group(3), match.group(4));
    }

    /** Trusted catalog uses prior independent task-specific eval evidence (synthetic here). */
    public Optional<Model> route() {
        return catalog.stream().filter(m -> m.approved() && m.evalBasisPoints() >= 9500)
                .min(Comparator.comparingInt(Model::costUnits).thenComparing(Model::id));
    }
    private Outcome result(Status status, Code reason) { return new Outcome(status, null, reason, null); }
    private synchronized Outcome verify(Scope s, Ref ref, Event event) {
        try { read(s, ref); }
        catch (Rejected e) { return result(Status.DENIED, e.code); }
        return new Outcome(Status.VERIFIED, new Verified(s, ref, event), null, null);
    }
    private synchronized Outcome hold(QuotaGate.Lease lease) {
        lease.unknown();
        UUID id = UUID.randomUUID();
        unknown.put(id, lease);
        return new Outcome(Status.HELD, null, Code.UNKNOWN, id);
    }
    /** Called only by trusted reconciliation after proof of provider termination and usage. */
    public synchronized void reconcile(UUID id, int actual) {
        var lease = unknown.get(id);
        require(lease != null, Code.BAD_REFERENCE);
        lease.complete(actual);
        unknown.remove(id);
    }

    private synchronized void startDispatch(Scope s, Ref ref, QuotaGate.Lease lease) {
        read(s, ref);
        lease.dispatch();
    }

    public Outcome process(Scope s, Ref ref, Duration wait) {
        final ModelInput input;
        try { input = read(s, ref); }
        catch (Rejected e) { return result(Status.DENIED, e.code); }
        // Known format invalid -> reject, not a model bypass of deterministic rules.
        if (input.source().contains("|")) {
            try { return verify(s, ref, parse(REGULAR, input.source())); }
            catch (Rejected e) { return result(Status.REVIEW, e.code); }
        }
        var selected = route();
        if (selected.isEmpty()) return result(Status.REVIEW, Code.NO_ELIGIBLE_MODEL);
        for (int attempt = 0; attempt < 2; attempt++) {
            QuotaGate.Lease lease;
            try { lease = quota.acquire(selected.get().estimatedTokens(), wait); }
            catch (QuotaGate.Denied e) { return result(Status.HELD, Code.BUSY); }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt(); return result(Status.HELD, Code.BUSY);
            }
            if (Thread.currentThread().isInterrupted()) {
                lease.cancelBeforeDispatch(); return result(Status.HELD, Code.BUSY);
            }
            try { startDispatch(s, ref, lease); }
            catch (Rejected e) {
                lease.cancelBeforeDispatch(); return result(Status.DENIED, e.code);
            }
            Reply reply;
            try { reply = port.parse(selected.get(), input); }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt(); return hold(lease);
            } catch (Exception e) { return hold(lease); }
            if (reply == null || reply.actualTokens() < 0) return hold(lease);
            lease.complete(reply.actualTokens());
            if (reply instanceof Failure failure) {
                // Only an observed terminal, read-only retryable outcome permits a new attempt.
                if (failure.code() == Code.RETRYABLE_READ && attempt == 0) continue;
                if (failure.code() == Code.FORBIDDEN) return result(Status.DENIED, Code.FORBIDDEN);
                return result(Status.REVIEW, Code.MODEL_REJECTED);
            }
            Proposal proposal = ((Success) reply).proposal();
            if (proposal == null || !ref.equals(proposal.reference())) return result(Status.REVIEW, Code.BAD_REFERENCE);
            // Independent, intentionally narrow evidence oracle. Truly novel grammar -> human review.
            try {
                Event expected = parse(ALT, input.source());
                if (expected.equals(proposal.event())) return verify(s, ref, expected);
            } catch (Rejected e) { /* insufficient source evidence */ }
            return result(Status.REVIEW, Code.REVIEW);
        }
        throw new AssertionError("bounded attempts");
    }

    /** Explicit trusted, reviewed publication. Not reachable through ModelPort. No DB here. */
    public synchronized boolean publish(Scope s, Item requested, Verified verified) {
        check(s, requested);
        require(verified != null && verified.scope == s, Code.WRONG_SCOPE);
        read(s, verified.ref);
        RunItem key = key(s);
        Verified old = published.get(key);
        if (old != null) {
            require(old.ref.equals(verified.ref) && old.event.equals(verified.event), Code.BAD_REFERENCE);
            return false; // exact replay, no duplicate effect
        }
        published.put(key, verified);
        return true;
    }
    public synchronized int effects() { return published.size(); }
}
