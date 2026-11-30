package bg.hristomanov.education.typeaudit;

import java.time.*;
import java.util.Objects;

/** Explicit business-zone calendar policy; not dependent on JVM default zone. */
public final class BusinessTime {
    private BusinessTime() {}

    public record DayRange(Instant startInclusive, Instant endExclusive) {}

    public static DayRange dayRange(LocalDate day, ZoneId zone) {
        Objects.requireNonNull(day);
        Objects.requireNonNull(zone);
        return new DayRange(day.atStartOfDay(zone).toInstant(),
                day.plusDays(1).atStartOfDay(zone).toInstant());
    }

    /** Reject nonexistent times and require a valid explicit offset for overlap. */
    public static Instant resolve(LocalDateTime local, ZoneId zone, ZoneOffset preferred) {
        Objects.requireNonNull(local);
        Objects.requireNonNull(zone);
        var offsets = zone.getRules().getValidOffsets(local);
        if (offsets.isEmpty()) throw new IllegalArgumentException("Local time is in a gap");
        if (preferred != null && !offsets.contains(preferred))
            throw new IllegalArgumentException("Offset is not valid for local time");
        if (offsets.size() != 1 && preferred == null)
            throw new IllegalArgumentException("Ambiguous local time requires offset");
        return local.toInstant(preferred == null ? offsets.getFirst() : preferred);
    }
}
