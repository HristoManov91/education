package bg.hristomanov.education.securityengineering;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Single-process processing-time fixed-window model. Not a durable audit or blocking rule. */
public final class SecurityEventDetector {
    public enum Kind { LOGIN_FAILURE, LOGIN_SUCCESS, ACCESS_DENIED, ROLE_CHANGED }
    public enum Outcome { NO_ALERT, ALERT, DUPLICATE, CAPACITY_EXCEEDED }

    public record Event(String tenant, String subject, String eventId, Kind kind) {
        public Event {
            // Use opaque pseudonymous IDs, never raw request data or credentials.
            validId(tenant);
            validId(subject);
            validId(eventId);
            Objects.requireNonNull(kind);
        }
    }

    private record Key(String tenant, String subject, Kind kind) {}

    private static final class Bucket {
        final Set<String> eventIds = new HashSet<>();
        boolean alerted;
    }

    private final long windowSeconds;
    private final int threshold;
    private final int maxKeys;
    private final Map<Key, Bucket> buckets = new HashMap<>();
    private Instant lastTime;
    private long windowNumber;

    public SecurityEventDetector(Duration window, int threshold, int maxKeys) {
        Objects.requireNonNull(window);
        if (window.isNegative() || window.isZero() || window.getNano() != 0
                || threshold < 2 || maxKeys < 1) {
            throw new IllegalArgumentException("positive whole-second window, threshold >= 2, maxKeys >= 1");
        }
        this.windowSeconds = window.getSeconds();
        this.threshold = threshold;
        this.maxKeys = maxKeys;
    }

    public synchronized Outcome accept(Event event, Instant processingTime) {
        Objects.requireNonNull(event);
        Objects.requireNonNull(processingTime);
        if (lastTime != null && processingTime.isBefore(lastTime)) {
            throw new IllegalArgumentException("processing time must not move backwards");
        }
        long currentWindow = Math.floorDiv(processingTime.getEpochSecond(), windowSeconds);
        if (lastTime == null || currentWindow != windowNumber) {
            buckets.clear();
            windowNumber = currentWindow;
        }
        lastTime = processingTime;
        // A successful login is not evidence that previous failures were harmless.
        if (event.kind() != Kind.LOGIN_FAILURE && event.kind() != Kind.ACCESS_DENIED) {
            return Outcome.NO_ALERT;
        }

        Key key = new Key(event.tenant(), event.subject(), event.kind());
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            if (buckets.size() >= maxKeys) {
                // Capacity exhaustion itself needs an operational signal, not silent loss.
                return Outcome.CAPACITY_EXCEEDED;
            }
            bucket = new Bucket();
            buckets.put(key, bucket);
        }
        if (bucket.eventIds.contains(event.eventId())) return Outcome.DUPLICATE;
        if (bucket.alerted) return Outcome.NO_ALERT; // bounded memory after threshold

        bucket.eventIds.add(event.eventId());
        if (bucket.eventIds.size() >= threshold) {
            bucket.alerted = true;
            return Outcome.ALERT;
        }
        return Outcome.NO_ALERT;
    }

    private static void validId(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("expected opaque bounded identifier");
        }
    }
}
