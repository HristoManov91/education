package bg.hristomanov.education.agentic;

import org.junit.jupiter.api.Test;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import static bg.hristomanov.education.agentic.RemoteBoundary.*;
import static org.junit.jupiter.api.Assertions.*;

class RemoteBoundaryTest {
    private static final Interface CARD = new Interface(URI.create("https://agent.example.invalid/a2a"), "tenant-a", "1.0");
    private static final Identity USER = new Identity("alice", "tenant-a", Set.of(Operation.GET));
    private static final Task TASK = new Task("task-1", "alice", "tenant-a");

    @Test void routingTenantIsNotAuthorization() {
        assertTrue(permitted(CARD, CARD, USER, TASK, Operation.GET));
        assertFalse(permitted(CARD, CARD, new Identity("alice", "tenant-b", Set.of(Operation.GET)), TASK, Operation.GET));
        assertFalse(permitted(CARD, CARD, new Identity("bob", "tenant-a", Set.of(Operation.GET)), TASK, Operation.GET));
        assertFalse(permitted(CARD, CARD, USER, TASK, Operation.CANCEL));
    }

    @Test void changedAgentInterfaceAndProtocolAreRejected() {
        assertFalse(permitted(CARD, new Interface(CARD.url(), "tenant-b", "1.0"), USER, TASK, Operation.GET));
        assertFalse(permitted(CARD, new Interface(CARD.url(), "tenant-a", "0.3"), USER, TASK, Operation.GET));
        Interface http = new Interface(URI.create("http://agent.example.invalid/a2a"), "tenant-a", "1.0");
        assertFalse(permitted(http, http, USER, TASK, Operation.GET));
    }

    @Test void knownTransientReadRetriesAndRecordsAttemptsWithoutPayload() {
        AtomicInteger count = new AtomicInteger();
        ReadResult<String> r = read(() -> {
            if (count.incrementAndGet() == 1) throw new TransientReadFailure();
            return "fixture";
        }, () -> "fallback", 3);
        assertEquals("fixture", r.value());
        assertFalse(r.fallback());
        assertEquals(List.of(new Trace(1, "TRANSIENT_FAILURE"), new Trace(2, "SUCCESS")), r.trace());
    }

    @Test void exhaustedReadUsesExplicitFallbackButAuthorizationDoesNotRetry() {
        ReadResult<String> result = read(() -> { throw new TransientReadFailure(); }, () -> "UNAVAILABLE", 2);
        assertTrue(result.fallback());
        assertEquals("UNAVAILABLE", result.value());
        assertEquals(3, result.trace().size());
        AtomicInteger calls = new AtomicInteger();
        assertThrows(SecurityException.class, () -> read(() -> {
            calls.incrementAndGet(); throw new SecurityException("denied");
        }, () -> "fallback", 3));
        assertEquals(1, calls.get());
    }
}
