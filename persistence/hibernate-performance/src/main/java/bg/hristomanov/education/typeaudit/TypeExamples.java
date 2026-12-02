package bg.hristomanov.education.typeaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.TimeZoneColumn;
import org.hibernate.annotations.TimeZoneStorage;
import org.hibernate.annotations.TimeZoneStorageType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.Objects;
import java.util.Optional;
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

    // Persist nullable values, not Optional containers. These fixtures isolate access strategy.
    @Entity(name = "AuditOptionalFieldNote")
    @Table(name = "type_audit_optional_field")
    @Access(AccessType.FIELD)
    public static class OptionalFieldNote {
        @Id private Long id;
        @Column(name = "note_text", length = 120)
        private String note;

        protected OptionalFieldNote() {}

        public OptionalFieldNote(long id, String note) {
            this.id = id;
            this.note = note;
        }

        public Long getId() { return id; }
        public Optional<String> getNote() { return Optional.ofNullable(note); }
        public void changeNote(String note) { this.note = note; }
    }

    @Entity(name = "AuditOptionalPropertyNote")
    @Table(name = "type_audit_optional_property")
    @Access(AccessType.PROPERTY)
    public static class OptionalPropertyNote {
        private Long id;
        private String note;

        protected OptionalPropertyNote() {}

        public OptionalPropertyNote(long id, String note) {
            this.id = id;
            this.note = note;
        }

        @Id
        public Long getId() { return id; }
        protected void setId(Long id) { this.id = id; }

        @Column(name = "note_text", length = 120)
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }

        // Property access would otherwise consider this getter a persistent property.
        @Transient
        public Optional<String> getOptionalNote() { return Optional.ofNullable(note); }
    }

    /** Calendar month, represented by the first civil day; intentionally bounded billing domain. */
    @Converter
    public static class BillingMonthConverter implements AttributeConverter<YearMonth, LocalDate> {
        @Override public LocalDate convertToDatabaseColumn(YearMonth value) {
            if (value == null) return null;
            if (value.getYear() < 1900 || value.getYear() > 9999) {
                throw new IllegalArgumentException("Billing year outside supported range");
            }
            return value.atDay(1);
        }

        @Override public YearMonth convertToEntityAttribute(LocalDate value) {
            if (value == null) return null;
            var month = YearMonth.from(value);
            if (!value.equals(convertToDatabaseColumn(month))) {
                throw new IllegalArgumentException("Expected first day of billing month");
            }
            return month;
        }
    }

    /** Teaching domain: signed amount in EUR/USD, scale 4, precision 19. No implicit FX or rounding. */
    @Embeddable
    public static class MoneyAmount {
        @Column(name = "price_amount", nullable = false, precision = 19, scale = 4)
        private BigDecimal amount;

        @Column(name = "price_currency", nullable = false, length = 3)
        private String currency;

        protected MoneyAmount() {}

        public MoneyAmount(BigDecimal amount, String currency) {
            if (!"EUR".equals(currency) && !"USD".equals(currency)) {
                throw new IllegalArgumentException("Unsupported billing currency");
            }
            this.amount = Objects.requireNonNull(amount).setScale(4, RoundingMode.UNNECESSARY);
            if (this.amount.precision() > 19) {
                throw new IllegalArgumentException("Amount outside NUMERIC(19,4)");
            }
            this.currency = currency;
        }

        public BigDecimal getAmount() { return amount; }
        public String getCurrency() { return currency; }

        public MoneyAmount plus(MoneyAmount other) {
            if (!currency.equals(other.currency)) {
                throw new IllegalArgumentException("Currency mismatch");
            }
            return new MoneyAmount(amount.add(other.amount), currency);
        }

        @Override public boolean equals(Object other) {
            return other instanceof MoneyAmount value
                    && amount.equals(value.amount) && currency.equals(value.currency);
        }

        @Override public int hashCode() { return Objects.hash(amount, currency); }
    }

    @Entity(name = "AuditBillingRecord")
    @Table(name = "type_audit_billing")
    @Check(constraints = "extract(day from billing_month) = 1"
            + " and extract(year from billing_month) between 1900 and 9999"
            + " and price_currency in ('EUR','USD')")
    public static class BillingRecord {
        @Id private Long id;

        @Convert(converter = BillingMonthConverter.class)
        @Column(name = "billing_month", nullable = false)
        private YearMonth billingMonth;

        @Embedded
        private MoneyAmount price;

        protected BillingRecord() {}

        public BillingRecord(long id, YearMonth billingMonth, MoneyAmount price) {
            this.id = id;
            this.billingMonth = Objects.requireNonNull(billingMonth);
            this.price = Objects.requireNonNull(price);
        }

        public YearMonth getBillingMonth() { return billingMonth; }
        public MoneyAmount getPrice() { return price; }
    }
}
