package bg.hristomanov.education.auditlab;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * An explicitly owned, synchronous command context. Populate from a trusted
 * authenticated identity and server clock, not a client's audit fields.
 * Keep the scope open through transaction completion. No implicit async propagation.
 */
public final class AuditScope {
    private AuditScope() {}
    public record Stamp(String actor, Instant time) {
        public Stamp {
            if (actor == null || actor.isBlank() || actor.length() > 64)
                throw new IllegalArgumentException("Invalid audit actor");
            Objects.requireNonNull(time);
        }
    }

    private static final ThreadLocal<Stamp> CURRENT = new ThreadLocal<>();

    public static Stamp require() {
        var stamp = CURRENT.get();
        if (stamp == null) throw new IllegalStateException("Missing trusted audit context");
        return stamp;
    }

    public static <T> T callAs(Stamp stamp, Supplier<T> work) {
        Objects.requireNonNull(stamp);
        Objects.requireNonNull(work);
        Stamp previous = CURRENT.get();
        CURRENT.set(stamp);
        try {
            return work.get();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }
}
