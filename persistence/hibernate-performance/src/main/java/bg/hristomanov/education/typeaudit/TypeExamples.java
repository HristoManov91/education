package bg.hristomanov.education.typeaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.TimeZoneColumn;
import org.hibernate.annotations.TimeZoneStorage;
import org.hibernate.annotations.TimeZoneStorageType;

import java.time.*;
import java.util.Objects;
import java.util.UUID;

/** Isolated mapping fixture, deliberately outside the existing Spring entity scan. */
public final class TypeExamples {
    private TypeExamples() {}

    public enum State {
        NEW("N"), COMPLETED("C");
        private final String code;
        State(String code) { this.code = code; }
        public String code() { return code; }
    }

    /** Storage codes are part of the schema contract, not Java names or ordinals. */
    @Converter
    public static class StateConverter implements AttributeConverter<State, String> {
        @Override public String convertToDatabaseColumn(State state) {
            return state == null ? null : state.code();
        }

        @Override public State convertToEntityAttribute(String value) {
            if (value == null) return null;
            return switch (value) {
                case "N" -> State.NEW;
                case "C" -> State.COMPLETED;
                default -> throw new IllegalArgumentException("Unrecognized state code");
            };
        }
    }

    /**
     * A leap-year sentinel preserves every valid MonthDay including February 29.
     * The year has no business meaning. Reject an unexpected stored sentinel year.
     */
    @Converter
    public static class MonthDayConverter implements AttributeConverter<MonthDay, LocalDate> {
        @Override public LocalDate convertToDatabaseColumn(MonthDay value) {
            return value == null ? null : value.atYear(2000);
        }

        @Override public MonthDay convertToEntityAttribute(LocalDate value) {
            if (value == null) return null;
            if (value.getYear() != 2000) throw new IllegalArgumentException("Invalid MonthDay sentinel");
            return MonthDay.from(value);
        }
    }

    @Entity(name = "AuditTimedRecord")
    @Table(name = "type_audit_record")
    @Check(constraints = "state_code in ('N','C')")
    public static class TimedRecord {
        @Id
        @GeneratedValue(strategy = GenerationType.UUID)
        private UUID id;

        @Convert(converter = StateConverter.class)
        @Column(name = "state_code", nullable = false, length = 1)
        private State state;

        @Convert(converter = MonthDayConverter.class)
        @Column(name = "renewal_day")
        private MonthDay renewalDay;

        @Column(name = "occurred_at", nullable = false)
        private Instant occurredAt;

        @TimeZoneStorage(TimeZoneStorageType.COLUMN)
        @TimeZoneColumn(name = "observed_offset")
        @Column(name = "observed_at", nullable = false)
        private OffsetDateTime observedAt;

        @Column(name = "zone_name", nullable = false, length = 80)
        private String zoneName;

        protected TimedRecord() {}

        public TimedRecord(State state, MonthDay renewalDay, OffsetDateTime observedAt, ZoneId zone) {
            this.state = Objects.requireNonNull(state);
            this.renewalDay = renewalDay;
            this.observedAt = Objects.requireNonNull(observedAt);
            this.occurredAt = observedAt.toInstant();
            this.zoneName = Objects.requireNonNull(zone).getId();
        }

        public UUID getId() { return id; }
        public State getState() { return state; }
        public MonthDay getRenewalDay() { return renewalDay; }
        public Instant getOccurredAt() { return occurredAt; }
        public OffsetDateTime getObservedAt() { return observedAt; }
        public String getZoneName() { return zoneName; }
        public void complete() { state = State.COMPLETED; }
    }
}
