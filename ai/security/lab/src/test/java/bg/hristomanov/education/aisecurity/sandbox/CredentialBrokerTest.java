package bg.hristomanov.education.aisecurity.sandbox;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static bg.hristomanov.education.aisecurity.sandbox.CredentialBroker.*;
import static org.junit.jupiter.api.Assertions.*;

class CredentialBrokerTest {
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Route READ = route("education", Operation.READ_ISSUES, "GET", "/repos/education/issues");
    private static final Route PR = route("education", Operation.CREATE_PR, "POST", "/repos/education/pulls");
    private static final Route ISSUE = route("education", Operation.CREATE_ISSUE, "POST", "/repos/education/issues");
    private static final Session REVIEWER = new Session("reviewer", "task-1");
    private static final Session IMPLEMENTER = new Session("implementer", "task-1");
    private static final Session PLANNER = new Session("planner", "task-1");

    private static Route route(String repo, Operation op, String method, String path) {
        return new Route("github", repo, op, method, URI.create("https://api.example.invalid" + path));
    }

    private Grant grant(Session session, Set<Route> routes, int calls, Instant expires) {
        return new Grant(session.id(), session.task(), "education", routes, expires, calls, "fixture-key");
    }

    private CredentialBroker broker(HostSecrets secrets, HostTransport transport, int calls) {
        return new CredentialBroker(CLOCK, secrets, transport, Set.of(
                grant(REVIEWER, Set.of(READ), calls, NOW.plusSeconds(60)),
                grant(IMPLEMENTER, Set.of(READ, PR), calls, NOW.plusSeconds(60)),
                grant(PLANNER, Set.of(READ, ISSUE), calls, NOW.plusSeconds(60))));
    }

    @Test void injectsFixtureCredentialOnlyInsideTrustedTransport() {
        AtomicReference<HttpRequest> observed = new AtomicReference<>();
        CredentialBroker broker = broker(id -> {
            assertEquals("fixture-key", id);
            return "fixture-only-token";
        }, request -> {
            observed.set(request);
            return 201;
        }, 1);
        Outcome outcome = broker.dispatch(IMPLEMENTER, new Proposal(PR, "{\"title\":\"fixture\"}"));
        assertEquals(201, outcome.status());
        assertEquals(PR.uri(), observed.get().uri());
        assertEquals("POST", observed.get().method());
        assertEquals("Bearer fixture-only-token", observed.get().headers().firstValue("Authorization").orElseThrow());
        assertFalse(outcome.toString().contains("fixture-only-token"));
    }

    @Test void roleMatrixDeniesWriteBeforeSecretLookup() {
        AtomicInteger lookups = new AtomicInteger();
        CredentialBroker broker = broker(id -> {
            lookups.incrementAndGet();
            return "fixture";
        }, request -> 200, 3);
        assertThrows(SecurityException.class, () -> broker.dispatch(REVIEWER, new Proposal(PR, "{}")));
        assertThrows(SecurityException.class, () -> broker.dispatch(PLANNER, new Proposal(PR, "{}")));
        assertThrows(SecurityException.class, () -> broker.dispatch(IMPLEMENTER, new Proposal(ISSUE, "{}")));
        assertEquals(0, lookups.get());
        assertEquals(200, broker.dispatch(REVIEWER, new Proposal(READ, "")).status());
        assertEquals(200, broker.dispatch(PLANNER, new Proposal(ISSUE, "{}")).status());
        assertEquals(2, lookups.get());
    }

    @Test void sameHostDoesNotAuthorizeDifferentPathRepositoryOrServer() {
        CredentialBroker broker = broker(id -> { fail("unexpected credential lookup"); return ""; },
                request -> { fail("unexpected network operation"); return 0; }, 3);
        Route otherPath = route("education", Operation.READ_ISSUES, "GET", "/repos/education/private");
        Route otherRepo = route("other", Operation.READ_ISSUES, "GET", "/repos/other/issues");
        Route otherServer = new Route("other", "education", Operation.READ_ISSUES, "GET", READ.uri());
        Route otherHost = new Route("github", "education", Operation.READ_ISSUES, "GET",
                URI.create("https://api.other.invalid/repos/education/issues"));
        for (Route route : Set.of(otherPath, otherRepo, otherServer, otherHost)) {
            assertThrows(SecurityException.class, () -> broker.dispatch(REVIEWER, new Proposal(route, "")));
        }
    }

    @Test void rejectsUncanonicalAndInsecureDestinations() {
        for (String value : Set.of("http://api.example.invalid/repos/education/issues",
                "https://api.example.invalid:444/repos/education/issues",
                "https://user@api.example.invalid/repos/education/issues",
                "https://api.example.invalid/repos/education/issues?redirect=x",
                "https://api.example.invalid/repos/education/issues#other",
                "https://api.example.invalid/repos/education/%2e%2e/issues",
                "https://api.example.invalid/repos//education/issues",
                "https://api.example.invalid/repos/../issues")) {
            assertThrows(IllegalArgumentException.class, () ->
                    new Route("github", "education", Operation.READ_ISSUES, "GET", URI.create(value)), value);
        }
        assertThrows(IllegalArgumentException.class, () ->
                new Route("github", "education", Operation.CREATE_PR, "GET", PR.uri()));
    }

    @Test void unknownSessionWrongTaskAndRevokedSessionFailClosed() {
        CredentialBroker broker = broker(id -> { fail("unexpected credential lookup"); return ""; },
                request -> 200, 2);
        assertThrows(SecurityException.class, () ->
                broker.dispatch(new Session("unknown", "task-1"), new Proposal(READ, "")));
        assertThrows(SecurityException.class, () ->
                broker.dispatch(new Session("reviewer", "different-task"), new Proposal(READ, "")));
        broker.revoke(REVIEWER.id());
        assertThrows(SecurityException.class, () -> broker.dispatch(REVIEWER, new Proposal(READ, "")));
    }

    @Test void exactExpiryIsDeniedWithoutDispatch() {
        CredentialBroker broker = new CredentialBroker(CLOCK, id -> { fail("lookup"); return ""; },
                request -> 200, Set.of(grant(REVIEWER, Set.of(READ), 1, NOW)));
        assertThrows(SecurityException.class, () -> broker.dispatch(REVIEWER, new Proposal(READ, "")));
    }

    @Test void timeoutAndProviderFailureDoNotRefundCallBudgetOrLeakMessage() {
        CredentialBroker broker = broker(id -> "fixture-only-token",
                request -> { throw new java.io.IOException("fixture-only-token"); }, 1);
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> broker.dispatch(REVIEWER, new Proposal(READ, "")));
        assertEquals("Host operation failed", failure.getMessage());
        assertNull(failure.getCause());
        assertThrows(SecurityException.class, () -> broker.dispatch(REVIEWER, new Proposal(READ, "")));
    }

    @Test void redirectStatusIsNotFollowedAndMissingSecretIsNotExposed() {
        AtomicInteger calls = new AtomicInteger();
        CredentialBroker broker = broker(id -> "fixture", request -> {
            calls.incrementAndGet(); return 302;
        }, 1);
        assertEquals(302, broker.dispatch(REVIEWER, new Proposal(READ, "")).status());
        assertEquals(1, calls.get());
        CredentialBroker missing = broker(id -> null, request -> { fail("unexpected call"); return 0; }, 1);
        assertEquals("Host operation failed", assertThrows(IllegalStateException.class,
                () -> missing.dispatch(REVIEWER, new Proposal(READ, ""))).getMessage());
    }

    @Test void bodyPolicyRejectsUnboundedOrUnexpectedReadPayload() {
        CredentialBroker broker = broker(id -> { fail("lookup"); return ""; }, request -> 200, 1);
        assertThrows(SecurityException.class, () -> broker.dispatch(REVIEWER, new Proposal(READ, "{}")));
        assertThrows(SecurityException.class, () -> broker.dispatch(IMPLEMENTER, new Proposal(PR, "x".repeat(4097))));
    }

    @Test void concurrentCallsCannotSpendTheSameLastPermit() throws Exception {
        AtomicInteger dispatched = new AtomicInteger();
        CredentialBroker broker = broker(id -> "fixture", request -> {
            dispatched.incrementAndGet(); return 200;
        }, 1);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Boolean> attempt = () -> {
                start.await();
                try {
                    broker.dispatch(REVIEWER, new Proposal(READ, ""));
                    return true;
                } catch (SecurityException denied) {
                    return false;
                }
            };
            Future<Boolean> one = pool.submit(attempt);
            Future<Boolean> two = pool.submit(attempt);
            start.countDown();
            assertNotEquals(one.get(5, TimeUnit.SECONDS), two.get(5, TimeUnit.SECONDS));
        }
        assertEquals(1, dispatched.get());
    }

    @Test void grantsCannotCombineRepositoriesOrDuplicateSessionIdentity() {
        Route foreign = route("other", Operation.READ_ISSUES, "GET", "/repos/other/issues");
        assertThrows(IllegalArgumentException.class, () -> grant(REVIEWER, Set.of(foreign), 1, NOW));
        assertThrows(IllegalArgumentException.class, () -> new CredentialBroker(CLOCK, id -> "fixture",
                request -> 200, Set.of(grant(REVIEWER, Set.of(READ), 1, NOW),
                grant(REVIEWER, Set.of(READ), 2, NOW))));
    }
}
