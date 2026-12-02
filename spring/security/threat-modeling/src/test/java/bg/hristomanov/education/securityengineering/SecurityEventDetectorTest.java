package bg.hristomanov.education.securityengineering;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

import static bg.hristomanov.education.securityengineering.SecurityEventDetector.Kind.*;
import static bg.hristomanov.education.securityengineering.SecurityEventDetector.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

class SecurityEventDetectorTest {
    private final Instant start = Instant.parse("2026-01-01T00:00:00Z");
    private final SecurityEventDetector detector = new SecurityEventDetector(Duration.ofSeconds(60), 3, 2);

    private SecurityEventDetector.Event event(String tenant, String subject, String id, SecurityEventDetector.Kind kind) {
        return new SecurityEventDetector.Event(tenant, subject, id, kind);
    }

    @Test
    void thresholdAlertsOnceThenSuppressesAdditionalAlertsInSameWindow() {
        for (int i = 1; i <= 4; i++) {
            var expected = i == 3 ? ALERT : NO_ALERT;
            assertEquals(expected, detector.accept(event("t", "a", "e" + i, LOGIN_FAILURE), start.plusSeconds(i)));
        }
    }

    @Test
    void duplicateDoesNotInflateCountBeforeThreshold() {
        var e = event("t", "a", "e1", LOGIN_FAILURE);
        assertEquals(NO_ALERT, detector.accept(e, start));
        assertEquals(DUPLICATE, detector.accept(e, start));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e2", LOGIN_FAILURE), start));
        assertEquals(ALERT, detector.accept(event("t", "a", "e3", LOGIN_FAILURE), start));
    }

    @Test
    void tenantsAreSeparateEvenWithSameSubject() {
        assertEquals(NO_ALERT, detector.accept(event("t1", "a", "e1", LOGIN_FAILURE), start));
        assertEquals(NO_ALERT, detector.accept(event("t2", "a", "e2", LOGIN_FAILURE), start));
        assertEquals(NO_ALERT, detector.accept(event("t1", "a", "e3", LOGIN_FAILURE), start));
        assertEquals(ALERT, detector.accept(event("t1", "a", "e4", LOGIN_FAILURE), start));
    }

    @Test
    void exactWindowBoundaryStartsFreshState() {
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e1", LOGIN_FAILURE), start.plusSeconds(58)));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e2", LOGIN_FAILURE), start.plusSeconds(59)));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e3", LOGIN_FAILURE), start.plusSeconds(60)));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e4", LOGIN_FAILURE), start.plusSeconds(61)));
        assertEquals(ALERT, detector.accept(event("t", "a", "e5", LOGIN_FAILURE), start.plusSeconds(62)));
    }

    @Test
    void capacityIsExplicitAndExpiresWithWindow() {
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e1", LOGIN_FAILURE), start));
        assertEquals(NO_ALERT, detector.accept(event("t", "b", "e2", LOGIN_FAILURE), start));
        assertEquals(CAPACITY_EXCEEDED, detector.accept(event("t", "c", "e3", LOGIN_FAILURE), start));
        assertEquals(NO_ALERT, detector.accept(event("t", "c", "e3", LOGIN_FAILURE), start.plusSeconds(60)));
    }

    @Test
    void successfulLoginDoesNotResetSuspiciousFailureCount() {
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e1", LOGIN_FAILURE), start));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e2", LOGIN_SUCCESS), start));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e3", LOGIN_FAILURE), start));
        assertEquals(ALERT, detector.accept(event("t", "a", "e4", LOGIN_FAILURE), start));
    }

    @Test
    void eventTypesAreSeparateAndUnsafeIdentifiersRejected() {
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e1", ACCESS_DENIED), start));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e2", LOGIN_FAILURE), start));
        assertEquals(NO_ALERT, detector.accept(event("t", "a", "e3", ACCESS_DENIED), start));
        assertThrows(IllegalArgumentException.class, () -> event("t", "raw\nvalue", "e4", LOGIN_FAILURE));
    }

    @Test
    void processingTimeCannotRegress() {
        detector.accept(event("t", "a", "e1", LOGIN_FAILURE), start);
        assertThrows(IllegalArgumentException.class, () ->
                detector.accept(event("t", "a", "e2", LOGIN_FAILURE), start.minusSeconds(1)));
    }
}
