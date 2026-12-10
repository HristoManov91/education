package edu.embeddedai;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.LockSupport;

import static edu.embeddedai.EmbeddedWorkflow.*;

public final class EmbeddedContracts {
    private static final Duration NOW = Duration.ZERO;
    private static final Duration WAIT = Duration.ofSeconds(4);
    private static final Item I17 = new Item("tenant-a", 17), I23 = new Item("tenant-a", 23),
        FOREIGN = new Item("tenant-b", 17);
    private static final String REG = "2026-10-01T10:00:00Z|WARN|192.0.2.17|link degraded";
    private static final String ALT = "at=2026-10-01T10:00:00Z level=WARN ip=192.0.2.17 msg=link degraded";
    // Independent expected values: do not derive expected event from the production parser.
    private static final Event EVENT = new Event(Instant.parse("2026-10-01T10:00:00Z"),
            Severity.WARN, "192.0.2.17", "link degraded");
    private static final Event WRONG = new Event(EVENT.instant(), Severity.ERROR, EVENT.ip(), EVENT.message());
    private static final List<Model> CATALOG = List.of(
            new Model("unapproved", 1, 9999, false, 10),
            new Model("low-quality", 2, 9499, true, 10),
            new Model("large", 20, 9900, true, 40),
            new Model("small", 4, 9700, true, 20));
    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError("expected " + expected + " but was " + actual);
    }
    private static void yes(boolean value) {
        if (!value) throw new AssertionError("expected true");
    }
    @FunctionalInterface interface Action { void run() throws Exception; }
    private static <T extends Throwable> T expect(Class<T> type, Action action) throws Exception {
        try { action.run(); }
        catch (Throwable t) {
            if (type.isInstance(t)) return type.cast(t);
            throw new AssertionError("wrong exception", t);
        }
        throw new AssertionError("missing " + type.getSimpleName());
    }
    private static void deny(QuotaGate.Reason reason, Action action) throws Exception {
        eq(reason, expect(QuotaGate.Denied.class, action).reason);
    }
    private static void denied(Code code, Action action) throws Exception {
        eq(code, expect(Rejected.class, action).code);
    }
    private static final class Clock {
        private final AtomicLong now = new AtomicLong(-1_000_000_000L);
        long now() { return now.get(); }
        void advance(long seconds, QuotaGate gate) {
            now.addAndGet(TimeUnit.SECONDS.toNanos(seconds)); gate.clockAdvanced();
        }
    }
    private static QuotaGate gate(Clock clock, int rpm, int tpm, int max, int queue) {
        return new QuotaGate(rpm, tpm, max, queue, clock::now);
    }
    private static void usage(QuotaGate g, int requests, long tokens, int inFlight, int queued, int unknown) {
        var s = g.snapshot();
        eq(requests, s.requests()); eq(tokens, s.tokens()); eq(inFlight, s.inFlightOrReserved());
        eq(queued, s.queued()); eq(unknown, s.unknown());
    }
    private static void queued(QuotaGate g, int count) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (g.snapshot().queued() != count && System.nanoTime() - deadline < 0)
            LockSupport.parkNanos(100_000);
        eq(count, g.snapshot().queued());
    }
    private static <T> T get(Future<T> f) throws Exception { return f.get(5, TimeUnit.SECONDS); }
    private static void stop(Thread t) throws InterruptedException {
        t.interrupt(); t.join(3000); yes(!t.isAlive());
    }

    static void testOversizedAndNegativeEstimateNeverReserve() throws Exception {
        var g = gate(new Clock(), 3, 100, 2, 2);
        deny(QuotaGate.Reason.TOO_LARGE, () -> g.acquire(101, NOW));
        deny(QuotaGate.Reason.TOO_LARGE, () -> g.acquire(0, NOW));
        deny(QuotaGate.Reason.TOO_LARGE, () -> g.acquire(-1, NOW));
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testRpmIndependentOfTokensAndConcurrency() throws Exception {
        var clock = new Clock(); var g = gate(clock, 1, 100, 1, 1);
        var l = g.acquire(10, NOW); l.dispatch(); l.complete(1);
        usage(g, 1, 1, 0, 0, 0);
        deny(QuotaGate.Reason.BUSY, () -> g.acquire(1, NOW));
        clock.advance(59, g); deny(QuotaGate.Reason.BUSY, () -> g.acquire(1, NOW));
        clock.advance(1, g); var next = g.acquire(1, NOW); next.cancelBeforeDispatch();
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testTpmIndependentOfFreeRequestSlots() throws Exception {
        var g = gate(new Clock(), 5, 100, 3, 1);
        var l = g.acquire(80, NOW);
        deny(QuotaGate.Reason.BUSY, () -> g.acquire(21, NOW));
        var b = g.acquire(20, NOW); usage(g, 2, 100, 2, 0, 0);
        l.cancelBeforeDispatch(); b.cancelBeforeDispatch();
    }
    static void testConcurrencyIndependentOfQuota() throws Exception {
        var g = gate(new Clock(), 10, 1000, 1, 1);
        var l = g.acquire(1, NOW);
        deny(QuotaGate.Reason.BUSY, () -> g.acquire(1, NOW));
        l.cancelBeforeDispatch(); usage(g, 0, 0, 0, 0, 0);
    }
    static void testConcurrentContendersCannotOverbook() throws Exception {
        var g = gate(new Clock(), 8, 100, 8, 0);
        var barrier = new CyclicBarrier(8);
        var wins = new ConcurrentLinkedQueue<QuotaGate.Lease>();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> fs = new ArrayList<>();
            for (int i = 0; i < 8; i++) fs.add(pool.submit(() -> {
                yes(Thread.currentThread().isVirtual());
                barrier.await(2, TimeUnit.SECONDS);
                try { wins.add(g.acquire(60, Duration.ofSeconds(1))); return true; }
                catch (QuotaGate.Denied e) { eq(QuotaGate.Reason.QUEUE_FULL, e.reason); return false; }
            }));
            int admitted = 0;
            for (var f : fs) if (get(f)) admitted++;
            eq(1, admitted);
            usage(g, 1, 60, 1, 0, 0);
        } finally { wins.forEach(QuotaGate.Lease::cancelBeforeDispatch); }
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testPredispatchCancelReleasesEveryDimension() throws Exception {
        var g = gate(new Clock(), 1, 10, 1, 0);
        var l = g.acquire(10, NOW); l.cancelBeforeDispatch();
        eq(QuotaGate.State.CANCELLED, l.state());
        var next = g.acquire(10, NOW); next.cancelBeforeDispatch();
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testKnownSettlementReleasesEstimateDifferenceButNotRpm() throws Exception {
        var g = gate(new Clock(), 3, 100, 1, 1);
        var l = g.acquire(80, NOW); l.dispatch(); l.complete(30);
        usage(g, 1, 30, 0, 0, 0);
        var b = g.acquire(70, NOW); usage(g, 2, 100, 1, 0, 0); b.cancelBeforeDispatch();
    }
    static void testActualOverrunIsVisibleAndBlocksNewWork() throws Exception {
        var c = new Clock(); var g = gate(c, 4, 100, 3, 1);
        var l = g.acquire(50, NOW); l.dispatch(); l.complete(120);
        usage(g, 1, 120, 0, 0, 0);
        deny(QuotaGate.Reason.BUSY, () -> g.acquire(1, NOW));
        c.advance(60, g); var next = g.acquire(100, NOW); next.cancelBeforeDispatch();
    }
    static void testUnknownRetainsTokensAndConcurrencyAcrossWindow() throws Exception {
        var c = new Clock(); var g = gate(c, 2, 100, 1, 1);
        var l = g.acquire(90, NOW); l.dispatch(); l.unknown();
        c.advance(180, g);
        usage(g, 1, 90, 1, 0, 1);
        deny(QuotaGate.Reason.BUSY, () -> g.acquire(1, NOW));
        expect(IllegalStateException.class, l::cancelBeforeDispatch);
        l.complete(10); usage(g, 1, 10, 0, 0, 0);
        c.advance(60, g); usage(g, 0, 0, 0, 0, 0);
    }
    static void testInvalidTransitionsCannotDoubleRelease() throws Exception {
        var g = gate(new Clock(), 2, 100, 2, 1);
        var l = g.acquire(30, NOW);
        expect(IllegalStateException.class, () -> l.complete(1));
        l.dispatch(); expect(IllegalStateException.class, l::dispatch);
        expect(IllegalArgumentException.class, () -> l.complete(-1));
        l.complete(10); expect(IllegalStateException.class, () -> l.complete(10));
        expect(IllegalStateException.class, l::cancelBeforeDispatch);
        usage(g, 1, 10, 0, 0, 0);
    }
    static void testCooldownDoesNotShortenAndExpires() throws Exception {
        var c = new Clock(); var g = gate(c, 3, 100, 2, 1);
        yes(!g.snapshot().cooldown());
        g.cooldown(Duration.ofSeconds(10)); c.advance(3, g); g.cooldown(Duration.ofSeconds(1));
        c.advance(6, g);
        deny(QuotaGate.Reason.BUSY, () -> g.acquire(1, NOW));
        yes(g.snapshot().cooldown()); c.advance(1, g);
        var l = g.acquire(10, NOW); l.cancelBeforeDispatch();
    }
    static void testFifoAndBoundedQueueNoPartialHolds() throws Exception {
        var g = gate(new Clock(), 5, 100, 1, 2);
        var blocker = g.acquire(100, NOW);
        var a = new FutureTask<>(() -> g.acquire(50, WAIT));
        var b = new FutureTask<>(() -> g.acquire(50, WAIT));
        Thread one = Thread.ofVirtual().start(a);
        Thread two = null;
        QuotaGate.Lease la = null, lb = null;
        try {
            queued(g, 1);
            two = Thread.ofVirtual().start(b); queued(g, 2);
            usage(g, 1, 100, 1, 2, 0);
            deny(QuotaGate.Reason.QUEUE_FULL, () -> g.acquire(1, WAIT));
            blocker.cancelBeforeDispatch();
            la = get(a); yes(!b.isDone()); usage(g, 1, 50, 1, 1, 0);
            la.cancelBeforeDispatch(); la = null;
            lb = get(b); usage(g, 1, 50, 1, 0, 0);
            lb.cancelBeforeDispatch(); lb = null;
        } finally {
            if (blocker.state() == QuotaGate.State.RESERVED) blocker.cancelBeforeDispatch();
            if (la != null) la.cancelBeforeDispatch();
            if (lb != null) lb.cancelBeforeDispatch();
            stop(one); if (two != null) stop(two);
        }
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testWaitingCancellationAndDeadlineRemoveOnlyOwnWaiter() throws Exception {
        var g = gate(new Clock(), 5, 100, 1, 2);
        var blocker = g.acquire(100, NOW);
        var task = new FutureTask<>(() -> {
            expect(InterruptedException.class, () -> g.acquire(1, WAIT));
            return true;
        });
        Thread t = Thread.ofVirtual().start(task);
        try {
            queued(g, 1); t.interrupt(); yes(get(task));
            usage(g, 1, 100, 1, 0, 0);
            deny(QuotaGate.Reason.DEADLINE, () -> g.acquire(1, Duration.ofMillis(40)));
            usage(g, 1, 100, 1, 0, 0);
        } finally { blocker.cancelBeforeDispatch(); stop(t); }
    }
    static void testWindowWakeAdmitsQueuedTaskWithoutProviderRetry() throws Exception {
        var c = new Clock(); var g = gate(c, 1, 100, 1, 1);
        var l = g.acquire(20, NOW); l.dispatch(); l.complete(10);
        var task = new FutureTask<>(() -> g.acquire(90, WAIT));
        Thread t = Thread.ofVirtual().start(task);
        try {
            queued(g, 1); usage(g, 1, 10, 0, 1, 0);
            c.advance(60, g); var next = get(task); usage(g, 1, 90, 1, 0, 0);
            next.cancelBeforeDispatch();
        } finally { stop(t); }
    }

    private static EmbeddedWorkflow app(QuotaGate g, ModelPort port) {
        return app(g, CATALOG, port);
    }
    private static EmbeddedWorkflow app(QuotaGate g, List<Model> catalog, ModelPort port) {
        return new EmbeddedWorkflow(Map.of("operator", Set.of(I17, I23), "foreign", Set.of(FOREIGN)),
                g, catalog, port);
    }
    private static ModelPort noModel() { return (m,i) -> { throw new AssertionError("model called"); }; }
    private static Reply good(Model m, ModelInput i) { return new Success(new Proposal(i.reference(), EVENT), 12); }
    private static Scope open(EmbeddedWorkflow a) { return a.open("operator", "run-1", I17); }
    private static QuotaGate defaultGate() { return gate(new Clock(), 20, 1000, 4, 4); }

    static void testKnownParserNeverCallsModelAndPublicationIsSeparate() {
        var g = defaultGate(); var a = app(g, noModel()); var s = open(a); var ref = a.register(s, REG);
        var out = a.process(s, ref, NOW);
        eq(Status.VERIFIED, out.status()); eq(EVENT, out.verified().event()); eq(ref, out.verified().source());
        eq(0, a.effects()); yes(a.publish(s, I17, out.verified()));
        yes(!a.publish(s, I17, out.verified())); eq(1, a.effects());
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testKnownInvalidRecordNeverFallsBack() {
        var a = app(defaultGate(), noModel()); var s = open(a);
        for (String invalid : List.of("2026-10-01T10:00:00Z|WARN|999.0.0.1|x", "bad|WARN|192.0.2.17|x",
                "2026-10-01T10:00:00Z|MADEUP|192.0.2.17|x", "missing|fields")) {
            eq(Status.REVIEW, a.process(s, a.register(s, invalid), NOW).status());
        }
        eq(0, a.effects());
    }
    static void testAuthorizedOtherItemStillOutsideExecutionScope() throws Exception {
        var a = app(defaultGate(), noModel()); var s = open(a);
        var s23 = a.open("operator", "run-1", I23);
        var ref = a.register(s, REG);
        var verified = a.process(s, ref, NOW).verified();
        denied(Code.WRONG_SCOPE, () -> a.publish(s, I23, verified));
        denied(Code.WRONG_SCOPE, () -> a.publish(s23, I23, verified));
        denied(Code.FORBIDDEN, () -> a.publish(s, FOREIGN, verified));
        denied(Code.FORBIDDEN, () -> a.open("foreign", "run-1", I17));
        eq(0, a.effects());
    }
    static void testArtifactReferenceRequiresExactVersionDigestAndGrant() throws Exception {
        var a = app(defaultGate(), noModel()); var s = open(a);
        var ref = a.register(s, REG);
        eq(REG, a.read(s, ref).source());
        denied(Code.BAD_REFERENCE, () -> a.read(s, new Ref(ref.id(), 2, ref.digest())));
        denied(Code.BAD_REFERENCE, () -> a.read(s, new Ref(ref.id(), 1, "0".repeat(64))));
        denied(Code.BAD_REFERENCE, () -> a.read(s, new Ref(UUID.randomUUID(), 1, ref.digest())));
        var other = a.open("operator", "run-2", I17);
        denied(Code.BAD_REFERENCE, () -> a.read(other, ref));
        denied(Code.WRONG_SCOPE, () -> a.handoff(s, other, ref));
        eq(0, a.effects());
    }
    static void testTrustedHandoffPreservesExactSourceAndRevocation() throws Exception {
        var a = app(defaultGate(), noModel()); var parent = open(a); var child = open(a);
        var ref = a.register(parent, REG);
        denied(Code.BAD_REFERENCE, () -> a.read(child, ref));
        a.handoff(parent, child, ref);
        eq(a.read(parent, ref), a.read(child, ref));
        a.revoke(child); denied(Code.BAD_REFERENCE, () -> a.read(child, ref));
        eq(REG, a.read(parent, ref).source());
    }
    static void testNewVersionInvalidatesChildAndOldVerifiedPublication() throws Exception {
        var a = app(defaultGate(), noModel()); var parent = open(a); var child = open(a);
        var first = a.register(parent, REG); a.handoff(parent, child, first);
        var v = a.process(child, first, NOW).verified();
        var second = a.register(parent, REG.replace("degraded", "down"));
        eq(2, second.version()); yes(!first.digest().equals(second.digest()));
        denied(Code.BAD_REFERENCE, () -> a.read(child, first));
        denied(Code.BAD_REFERENCE, () -> a.publish(child, I17, v));
        a.handoff(parent, child, second); eq(2, a.read(child, second).reference().version());
        eq(0, a.effects());
    }
    static void testModelRouterChoosesOnlyEligibleTaskSpecificCandidate() {
        var g = defaultGate(); var calls = new AtomicInteger();
        var a = app(g, (m,i) -> { eq("small", m.id()); calls.incrementAndGet(); return good(m,i); });
        var s = open(a); var ref = a.register(s, ALT);
        var out = a.process(s, ref, NOW);
        eq(Status.VERIFIED, out.status()); eq(EVENT, out.verified().event()); eq(1, calls.get());
        eq(0, a.effects()); usage(g, 1, 12, 0, 0, 0);
    }
    static void testNoEligibleModelFailsClosed() {
        var g = defaultGate(); var a = app(g, CATALOG.subList(0, 2), noModel());
        var s = open(a); var out = a.process(s, a.register(s, ALT), NOW);
        eq(Status.REVIEW, out.status()); eq(Code.NO_ELIGIBLE_MODEL, out.reason());
        usage(g, 0, 0, 0, 0, 0);
    }
    static void testFabricatedButWellTypedProposalCannotBecomeFact() {
        var g = defaultGate(); var a = app(g, (m,i) -> new Success(new Proposal(i.reference(), WRONG), 5));
        var s = open(a); var out = a.process(s, a.register(s, ALT), NOW);
        eq(Status.REVIEW, out.status()); eq(null, out.verified()); eq(0, a.effects());
        usage(g, 1, 5, 0, 0, 0);
    }
    static void testNovelFormatWithoutIndependentOracleRequiresReview() {
        var a = app(defaultGate(), EmbeddedContracts::good);
        var s = open(a);
        var out = a.process(s, a.register(s, "unrecognized vendor format"), NOW);
        eq(Status.REVIEW, out.status()); eq(null, out.verified()); eq(0, a.effects());
    }
    static void testWrongArtifactReferenceCannotBeVerified() {
        var a = app(defaultGate(), (m,i) -> new Success(new Proposal(
                new Ref(i.reference().id(), 99, i.reference().digest()), EVENT), 8));
        var s = open(a); var out = a.process(s, a.register(s, ALT), NOW);
        eq(Code.BAD_REFERENCE, out.reason()); eq(Status.REVIEW, out.status()); eq(0, a.effects());
    }
    static void testDeniedAdmissionNeverCallsModel() throws Exception {
        var g = gate(new Clock(), 1, 100, 1, 1);
        var l = g.acquire(100, NOW);
        try {
            var a = app(g, noModel()); var s = open(a);
            var out = a.process(s, a.register(s, ALT), NOW);
            eq(Status.HELD, out.status()); eq(Code.BUSY, out.reason()); eq(null, out.unknownId());
            usage(g, 1, 100, 1, 0, 0);
        } finally { l.cancelBeforeDispatch(); }
    }
    static void testRetryableReadReacquiresQuotaAndCountsBothAttempts() {
        var g = defaultGate(); var calls = new AtomicInteger();
        var a = app(g, (m,i) -> calls.incrementAndGet() == 1
                ? new Failure(Code.RETRYABLE_READ, 3) : good(m,i));
        var s = open(a); var out = a.process(s, a.register(s, ALT), NOW);
        eq(Status.VERIFIED, out.status()); eq(2, calls.get());
        usage(g, 2, 15, 0, 0, 0); eq(0, a.effects());
    }
    static void testPermanentFailureAndRetryCap() {
        for (Code code : List.of(Code.FORBIDDEN, Code.MODEL_REJECTED, Code.RETRYABLE_READ)) {
            var g = defaultGate(); var calls = new AtomicInteger();
            var a = app(g, (m,i) -> { calls.incrementAndGet(); return new Failure(code, 1); });
            var s = open(a); var out = a.process(s, a.register(s, ALT), NOW);
            eq(code == Code.FORBIDDEN ? Status.DENIED : Status.REVIEW, out.status()); eq(0, a.effects());
            int expected = code == Code.RETRYABLE_READ ? 2 : 1;
            eq(expected, calls.get()); usage(g, expected, expected, 0, 0, 0);
        }
    }
    static void testRetryCannotBypassRpmGate() {
        var g = gate(new Clock(), 1, 100, 1, 0); var calls = new AtomicInteger();
        var a = app(g, (m,i) -> { calls.incrementAndGet(); return new Failure(Code.RETRYABLE_READ, 1); });
        var s = open(a); var out = a.process(s, a.register(s, ALT), NOW);
        eq(Status.HELD, out.status()); eq(1, calls.get()); usage(g, 1, 1, 0, 0, 0);
    }
    static void testUnexpectedOrMissingUsageHoldsUntilTrustedReconciliation() throws Exception {
        for (ModelPort port : List.<ModelPort>of((m,i) -> { throw new java.io.IOException("local synthetic failure"); },
                (m,i) -> null, (m,i) -> new Success(new Proposal(i.reference(), EVENT), -1))) {
            var g = defaultGate(); var a = app(g, port); var s = open(a);
            var out = a.process(s, a.register(s, ALT), NOW);
            eq(Status.HELD, out.status()); eq(Code.UNKNOWN, out.reason()); yes(out.unknownId()!=null);
            usage(g, 1, 20, 1, 0, 1); eq(0, a.effects());
            a.reconcile(out.unknownId(), 6); usage(g, 1, 6, 0, 0, 0);
            denied(Code.BAD_REFERENCE, () -> a.reconcile(out.unknownId(), 6));
        }
    }
    static void testRealTimeoutRequestsInterruptButDoesNotReleaseQuota() throws Exception {
        var started = new CountDownLatch(1); var interrupted = new CountDownLatch(1);
        var blocker = new CountDownLatch(1);
        var g = defaultGate();
        var adapter = new TimedModelPort((m,i) -> {
            yes(Thread.currentThread().isVirtual()); started.countDown();
            try { blocker.await(); return good(m,i); }
            catch (InterruptedException e) { interrupted.countDown(); throw e; }
        }, Duration.ofMillis(500));
        var a = app(g, adapter); var s = open(a);
        try {
            var out = a.process(s, a.register(s, ALT), NOW);
            yes(started.await(2, TimeUnit.SECONDS)); yes(interrupted.await(2, TimeUnit.SECONDS));
            eq(Status.HELD, out.status()); usage(g, 1, 20, 1, 0, 1);
            // Even cooperative local interruption does not establish remote termination.
            eq(0, a.effects()); a.reconcile(out.unknownId(), 4);
            usage(g, 1, 4, 0, 0, 0);
        } finally { blocker.countDown(); }
    }
    static void testScopeRevokedWhileQueuedPreventsDispatchAndReleasesReservation() throws Exception {
        var g = gate(new Clock(), 5, 100, 1, 2); var block = g.acquire(100, NOW);
        var a = app(g, noModel()); var s = open(a); var ref = a.register(s, ALT);
        var task = new FutureTask<>(() -> a.process(s, ref, WAIT));
        Thread t = Thread.ofVirtual().start(task);
        try {
            queued(g, 1); a.revoke(s); block.cancelBeforeDispatch();
            var out = get(task); eq(Status.DENIED, out.status()); eq(Code.BAD_REFERENCE, out.reason());
            usage(g, 0, 0, 0, 0, 0);
        } finally {
            if (block.state() == QuotaGate.State.RESERVED) block.cancelBeforeDispatch();
            stop(t);
        }
    }
    static void testInFlightScopeRevocationPreventsPublicationNotRemoteUse() throws Exception {
        var g = defaultGate(); var entered = new CountDownLatch(1); var release = new CountDownLatch(1);
        var a = app(g, (m,i) -> { entered.countDown(); yes(release.await(3, TimeUnit.SECONDS)); return good(m,i); });
        var s = open(a); var ref = a.register(s, ALT);
        var task = new FutureTask<>(() -> a.process(s, ref, NOW));
        Thread t = Thread.ofVirtual().start(task);
        try {
            yes(entered.await(2, TimeUnit.SECONDS)); usage(g, 1, 20, 1, 0, 0);
            // Model call is not under application lock; another trusted host operation can revoke.
            a.revoke(s); release.countDown();
            eq(Status.DENIED, get(task).status()); usage(g, 1, 12, 0, 0, 0);
            eq(0, a.effects());
        } finally { release.countDown(); stop(t); }
    }
    static void testIntegratedBatchUsesParserBeforeModelAndPublishesOnlyVerified() {
        var g = defaultGate(); var calls = new AtomicInteger();
        var a = app(g, (m,i) -> { calls.incrementAndGet(); return good(m,i); });
        var regular = open(a); var alternate = a.open("operator", "run-1", I23);
        var unknown = a.open("operator", "run-2", I17);
        var results = List.of(a.process(regular, a.register(regular, REG), NOW),
                a.process(alternate, a.register(alternate, ALT), NOW),
                a.process(unknown, a.register(unknown, "unrecognized"), NOW));
        eq(List.of(Status.VERIFIED, Status.VERIFIED, Status.REVIEW), results.stream().map(Outcome::status).toList());
        eq(2, calls.get()); eq(0, a.effects());
        yes(a.publish(regular, I17, results.get(0).verified()));
        yes(a.publish(alternate, I23, results.get(1).verified()));
        eq(2, a.effects()); usage(g, 2, 24, 0, 0, 0);
    }
    private static final ScopedValue<Scope> BOUND_SCOPE = ScopedValue.newInstance();
    static void testScopedValueRestoresBindingAndDoesNotAuthorizeChild() throws Exception {
        var a = app(defaultGate(), noModel()); var parent = open(a);
        var other = a.open("operator", "run-1", I23);
        yes(!BOUND_SCOPE.isBound());
        var rawChildBound = new AtomicBoolean(true);
        ScopedValue.where(BOUND_SCOPE, parent).run(() -> {
            yes(BOUND_SCOPE.get() == parent);
            ScopedValue.where(BOUND_SCOPE, other).run(() -> yes(BOUND_SCOPE.get() == other));
            yes(BOUND_SCOPE.get() == parent);
            Thread t = Thread.ofVirtual().start(() -> rawChildBound.set(BOUND_SCOPE.isBound()));
            try { t.join(2000); yes(!t.isAlive()); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AssertionError(e); }
        });
        yes(!rawChildBound.get()); yes(!BOUND_SCOPE.isBound());
        // Binding is context convenience; the tool still checks an explicit host-issued capability.
        var ref = a.register(parent, REG);
        denied(Code.BAD_REFERENCE, () -> a.read(other, ref));
    }

    // Independent expected inventory: fail if any named case is missing, renamed or not executed.
    private static final List<String> EXPECTED = List.of(
        "testOversizedAndNegativeEstimateNeverReserve",
        "testRpmIndependentOfTokensAndConcurrency",
        "testTpmIndependentOfFreeRequestSlots",
        "testConcurrencyIndependentOfQuota",
        "testConcurrentContendersCannotOverbook",
        "testPredispatchCancelReleasesEveryDimension",
        "testKnownSettlementReleasesEstimateDifferenceButNotRpm",
        "testActualOverrunIsVisibleAndBlocksNewWork",
        "testUnknownRetainsTokensAndConcurrencyAcrossWindow",
        "testInvalidTransitionsCannotDoubleRelease",
        "testCooldownDoesNotShortenAndExpires",
        "testFifoAndBoundedQueueNoPartialHolds",
        "testWaitingCancellationAndDeadlineRemoveOnlyOwnWaiter",
        "testWindowWakeAdmitsQueuedTaskWithoutProviderRetry",
        "testKnownParserNeverCallsModelAndPublicationIsSeparate",
        "testKnownInvalidRecordNeverFallsBack",
        "testAuthorizedOtherItemStillOutsideExecutionScope",
        "testArtifactReferenceRequiresExactVersionDigestAndGrant",
        "testTrustedHandoffPreservesExactSourceAndRevocation",
        "testNewVersionInvalidatesChildAndOldVerifiedPublication",
        "testModelRouterChoosesOnlyEligibleTaskSpecificCandidate",
        "testNoEligibleModelFailsClosed",
        "testFabricatedButWellTypedProposalCannotBecomeFact",
        "testNovelFormatWithoutIndependentOracleRequiresReview",
        "testWrongArtifactReferenceCannotBeVerified",
        "testDeniedAdmissionNeverCallsModel",
        "testRetryableReadReacquiresQuotaAndCountsBothAttempts",
        "testPermanentFailureAndRetryCap",
        "testRetryCannotBypassRpmGate",
        "testUnexpectedOrMissingUsageHoldsUntilTrustedReconciliation",
        "testRealTimeoutRequestsInterruptButDoesNotReleaseQuota",
        "testScopeRevokedWhileQueuedPreventsDispatchAndReleasesReservation",
        "testInFlightScopeRevocationPreventsPublicationNotRemoteUse",
        "testIntegratedBatchUsesParserBeforeModelAndPublishesOnlyVerified",
        "testScopedValueRestoresBindingAndDoesNotAuthorizeChild");
    public static void main(String[] args) throws Exception {
        var found = new HashSet<String>();
        for (var m : EmbeddedContracts.class.getDeclaredMethods())
            if (m.getName().startsWith("test") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 0)
                found.add(m.getName());
        eq(EXPECTED.size(), found.size()); eq(Set.copyOf(EXPECTED), found);
        for (String name : EXPECTED) {
            try { EmbeddedContracts.class.getDeclaredMethod(name).invoke(null); }
            catch (InvocationTargetException e) { throw new AssertionError(name, e.getCause()); }
            System.out.println("PASS " + name);
        }
        System.out.println("AI_S50_NAMED_CONTRACTS_PASS " + EXPECTED.size());
    }
}
