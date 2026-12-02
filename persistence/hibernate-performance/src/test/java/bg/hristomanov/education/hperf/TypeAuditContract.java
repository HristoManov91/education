package bg.hristomanov.education.hperf;

import bg.hristomanov.education.typeaudit.BusinessTime;
import bg.hristomanov.education.typeaudit.TypeExamples.*;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.*;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class TypeAuditContract {
    private SessionFactory factory;
    static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    static final OffsetDateTime FIRST = OffsetDateTime.parse("2026-10-25T03:30:00+03:00");
    static final OffsetDateTime SECOND = OffsetDateTime.parse("2026-10-25T03:30:00+02:00");
    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config = new Configuration().addAnnotatedClass(TimedRecord.class)
                .addAnnotatedClass(BillingRecord.class)
                .addAnnotatedClass(OptionalFieldNote.class)
                .addAnnotatedClass(OptionalPropertyNote.class);
        config.addAttributeConverter(StateConverter.class);
        config.addAttributeConverter(MonthDayConverter.class);
        config.addAttributeConverter(BillingMonthConverter.class);
        config.setProperty("hibernate.connection.url", jdbcUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.jdbc.time_zone", "UTC");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        factory = config.buildSessionFactory();
    }

    @AfterAll void close() {
        if (factory != null) factory.close();
    }

    @Test void generatedUuidAndStableStateCodeRoundTripAcrossSessions() {
        UUID id = create(State.NEW, null, FIRST);
        assertThat(id).isNotNull();
        assertThat(id.version()).isEqualTo(4);
        tx(s -> {
            var record = s.find(TimedRecord.class, id);
            assertThat(record.getState()).isEqualTo(State.NEW);
            assertThat(record.getRenewalDay()).isNull();
            record.complete();
            return null;
        });
        tx(s -> {
            assertThat(s.find(TimedRecord.class,id).getState()).isEqualTo(State.COMPLETED);
            assertThat(s.createQuery("select r.id from AuditTimedRecord r where r.state=:state and r.id=:id",
                            UUID.class)
                    .setParameter("state", State.COMPLETED).setParameter("id",id)
                    .getSingleResult()).isEqualTo(id);
            s.doWork(connection -> {
                try (var ps = connection.prepareStatement(
                        "select state_code from type_audit_record where id=?")) {
                    ps.setObject(1,id);
                    try (var rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getString(1)).isEqualTo("C");
                    }
                }
            });
            return null;
        });
    }

    @Test void unexpectedCodeIsRejectedByConverterAndDatabaseConstraint() throws SQLException {
        var converter = new StateConverter();
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThatThrownBy(() -> converter.convertToEntityAttribute("X"))
                .isInstanceOf(IllegalArgumentException.class);
        UUID id = create(State.NEW,null,FIRST);
        try (var connection = DriverManager.getConnection(jdbcUrl(), username(), password());
             var ps = connection.prepareStatement("update type_audit_record set state_code='X' where id=?")) {
            connection.setAutoCommit(false);
            ps.setObject(1,id);
            assertThatThrownBy(ps::executeUpdate).isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException)e).getSQLState())
                            .isIn("23513", "23514")); // H2 / PostgreSQL CHECK violation
            connection.rollback();
        }
        State state = tx(s -> s.find(TimedRecord.class,id).getState());
        assertThat(state).isEqualTo(State.NEW);
    }

    @Test void leapDayConverterPreservesFebruary29AndNull() {
        MonthDay leapDay = MonthDay.of(2,29);
        // Java adjusts Feb 29 to Feb 28 when atYear targets a non-leap year.
        assertThat(leapDay.atYear(1)).isEqualTo(LocalDate.of(1,2,28));
        var converter = new MonthDayConverter();
        assertThat(converter.convertToDatabaseColumn(leapDay)).isEqualTo(LocalDate.of(2000,2,29));
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThatThrownBy(() -> converter.convertToEntityAttribute(LocalDate.of(2024,2,29)))
                .isInstanceOf(IllegalArgumentException.class);
        UUID id = create(State.NEW,leapDay,FIRST);
        tx(s -> {
            assertThat(s.find(TimedRecord.class,id).getRenewalDay()).isEqualTo(leapDay);
            s.doWork(connection -> {
                try (var ps = connection.prepareStatement(
                        "select renewal_day from type_audit_record where id=?")) {
                    ps.setObject(1,id);
                    try (var rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getObject(1,LocalDate.class)).isEqualTo(LocalDate.of(2000,2,29));
                    }
                }
            });
            return null;
        });
    }

    @Test void twoOverlappingLocalTimesRetainDistinctInstantsAndOffsets() {
        UUID firstId = create(State.NEW,null,FIRST);
        UUID secondId = create(State.NEW,null,SECOND);
        tx(s -> {
            var a = s.find(TimedRecord.class,firstId);
            var b = s.find(TimedRecord.class,secondId);
            assertThat(a.getOccurredAt()).isEqualTo(FIRST.toInstant());
            assertThat(b.getOccurredAt()).isEqualTo(SECOND.toInstant());
            assertThat(Duration.between(a.getOccurredAt(),b.getOccurredAt())).isEqualTo(Duration.ofHours(1));
            assertThat(a.getObservedAt()).isEqualTo(FIRST);
            assertThat(b.getObservedAt()).isEqualTo(SECOND);
            assertThat(a.getZoneName()).isEqualTo(SOFIA.getId());
            assertThat(b.getZoneName()).isEqualTo(SOFIA.getId());
            return null;
        });
    }

    @Test void localCalendarDayUsesZoneRulesNotFixed24Hours() {
        var spring = BusinessTime.dayRange(LocalDate.of(2026,3,29),SOFIA);
        var autumn = BusinessTime.dayRange(LocalDate.of(2026,10,25),SOFIA);
        assertThat(Duration.between(spring.startInclusive(),spring.endExclusive())).isEqualTo(Duration.ofHours(23));
        assertThat(Duration.between(autumn.startInclusive(),autumn.endExclusive())).isEqualTo(Duration.ofHours(25));
        assertThatThrownBy(() -> BusinessTime.resolve(LocalDateTime.of(2026,3,29,3,30),SOFIA,null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BusinessTime.resolve(FIRST.toLocalDateTime(),SOFIA,null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(BusinessTime.resolve(FIRST.toLocalDateTime(),SOFIA,FIRST.getOffset())).isEqualTo(FIRST.toInstant());
        assertThat(BusinessTime.resolve(SECOND.toLocalDateTime(),SOFIA,SECOND.getOffset())).isEqualTo(SECOND.toInstant());
    }


    @Test void billingMonthUsesFirstCivilDayAndSupportsBoundQueriesAcrossYearBoundary() {
        var december = YearMonth.of(2026, 12);
        var january = YearMonth.of(2027, 1);
        var february = YearMonth.of(2027, 2);
        tx(s -> {
            s.persist(new BillingRecord(101L, december, money("10", "EUR")));
            s.persist(new BillingRecord(102L, january, money("20", "EUR")));
            s.persist(new BillingRecord(103L, february, money("30", "EUR")));
            return null;
        });
        tx(s -> {
            assertThat(s.find(BillingRecord.class, 102L).getBillingMonth()).isEqualTo(january);
            assertThat(s.createQuery("""
                            select b.id from AuditBillingRecord b
                            where b.id between 101 and 103
                              and b.billingMonth >= :start and b.billingMonth < :end
                            order by b.billingMonth
                            """, Long.class)
                    .setParameter("start", december).setParameter("end", february)
                    .getResultList()).containsExactly(101L, 102L);
            s.doWork(c -> {
                try (var q = c.prepareStatement("select billing_month from type_audit_billing where id=101");
                     var r = q.executeQuery()) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getObject(1, LocalDate.class)).isEqualTo(LocalDate.of(2026, 12, 1));
                }
            });
            return null;
        });
    }

    @Test void exactMoneyUsesSeparateColumnsAndAggregatesOnlyWithinCurrency() {
        var month = YearMonth.of(2030, 1);
        tx(s -> {
            s.persist(new BillingRecord(201L, month, money("0.1", "EUR")));
            s.persist(new BillingRecord(202L, month, money("0.2", "EUR")));
            s.persist(new BillingRecord(203L, month, money("-0.05", "EUR")));
            s.persist(new BillingRecord(204L, month, money("0.3", "USD")));
            return null;
        });
        tx(s -> {
            assertThat(s.find(BillingRecord.class, 201L).getPrice()).isEqualTo(money("0.1000", "EUR"));
            var totals = s.createQuery("""
                    select b.price.currency, sum(b.price.amount)
                    from AuditBillingRecord b where b.id between 201 and 204
                    group by b.price.currency order by b.price.currency
                    """, Object[].class).getResultList();
            assertThat(totals).hasSize(2);
            assertThat(totals.get(0)[0]).isEqualTo("EUR");
            assertThat((BigDecimal) totals.get(0)[1]).isEqualByComparingTo("0.2500");
            assertThat(totals.get(1)[0]).isEqualTo("USD");
            assertThat((BigDecimal) totals.get(1)[1]).isEqualByComparingTo("0.3000");
            s.doWork(c -> {
                try (var q = c.prepareStatement("""
                        select price_amount, price_currency from type_audit_billing where id=204
                        """); var r = q.executeQuery()) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getBigDecimal(1)).isEqualByComparingTo("0.3000");
                    assertThat(r.getString(2)).isEqualTo("USD");
                }
            });
            return null;
        });
        assertThat(money("0.1", "EUR").plus(money("0.2", "EUR")))
                .isEqualTo(money("0.3", "EUR"));
        assertThatThrownBy(() -> money("0.1", "EUR").plus(money("0.2", "USD")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void billingDomainRejectsBadDatesCurrencyAndSilentPrecisionLoss() throws SQLException {
        var converter = new BillingMonthConverter();
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThatThrownBy(() -> converter.convertToEntityAttribute(LocalDate.of(2027, 1, 2)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> converter.convertToDatabaseColumn(YearMonth.of(1899, 12)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> money("1.23456", "EUR")).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> money("1000000000000000", "EUR")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> money("1", "XYZ")).isInstanceOf(IllegalArgumentException.class);

        tx(s -> {
            s.persist(new BillingRecord(301L, YearMonth.of(2027, 1), money("1", "EUR")));
            return null;
        });
        // Isolate each failed statement: PostgreSQL aborts a failed transaction.
        for (String update : List.of(
                "update type_audit_billing set billing_month=date '2027-01-02' where id=301",
                "update type_audit_billing set price_currency='XYZ' where id=301")) {
            try (var c = DriverManager.getConnection(jdbcUrl(), username(), password());
                 var stmt = c.createStatement()) {
                c.setAutoCommit(false);
                assertThatThrownBy(() -> stmt.executeUpdate(update)).isInstanceOf(SQLException.class)
                        .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isIn("23513", "23514"));
                c.rollback();
            }
        }
        tx(s -> {
            var record = s.find(BillingRecord.class, 301L);
            assertThat(record.getBillingMonth()).isEqualTo(YearMonth.of(2027, 1));
            assertThat(record.getPrice()).isEqualTo(money("1", "EUR"));
            return null;
        });
    }

    @Test void optionalAccessorDoesNotChangePersistentTypeOrNullSemantics() {
        tx(s -> {
            s.persist(new OptionalFieldNote(1L, null));
            s.persist(new OptionalFieldNote(2L, "present"));
            s.persist(new OptionalPropertyNote(1L, null));
            s.persist(new OptionalPropertyNote(2L, "present"));
            return null;
        });
        tx(s -> {
            var fieldNull = s.find(OptionalFieldNote.class, 1L);
            var fieldPresent = s.find(OptionalFieldNote.class, 2L);
            var propertyNull = s.find(OptionalPropertyNote.class, 1L);
            var propertyPresent = s.find(OptionalPropertyNote.class, 2L);
            assertThat(fieldNull.getNote()).isEmpty();
            assertThat(fieldPresent.getNote()).contains("present");
            assertThat(propertyNull.getNote()).isNull();
            assertThat(propertyNull.getOptionalNote()).isEmpty();
            assertThat(propertyPresent.getOptionalNote()).contains("present");

            var metamodel = s.getSessionFactory().getMetamodel();
            var fieldType = metamodel.entity(OptionalFieldNote.class);
            var propertyType = metamodel.entity(OptionalPropertyNote.class);
            assertThat(fieldType.getAttribute("note").getJavaType()).isEqualTo(String.class);
            assertThat(propertyType.getAttribute("note").getJavaType()).isEqualTo(String.class);
            assertThatThrownBy(() -> propertyType.getAttribute("optionalNote"))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThat(s.createQuery(
                    "select n.id from AuditOptionalFieldNote n where n.note is null", Long.class)
                    .getResultList()).containsExactly(1L);
            assertThat(s.createQuery(
                    "select n.id from AuditOptionalPropertyNote n where n.note=:note", Long.class)
                    .setParameter("note", "present").getResultList()).containsExactly(2L);

            fieldNull.changeNote("changed");
            fieldPresent.changeNote(null);
            propertyNull.setNote("changed");
            propertyPresent.setNote(null);
            return null;
        });
        tx(s -> {
            assertThat(s.find(OptionalFieldNote.class, 1L).getNote()).contains("changed");
            assertThat(s.find(OptionalFieldNote.class, 2L).getNote()).isEmpty();
            assertThat(s.find(OptionalPropertyNote.class, 1L).getOptionalNote()).contains("changed");
            assertThat(s.find(OptionalPropertyNote.class, 2L).getOptionalNote()).isEmpty();
            // Independent relational check of the committed String and SQL NULL values.
            s.doWork(c -> {
                for (String table : List.of("type_audit_optional_field", "type_audit_optional_property")) {
                    try (var ps = c.prepareStatement("select id, note_text from " + table + " order by id");
                         var rs = ps.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getLong(1)).isEqualTo(1L);
                        assertThat(rs.getString(2)).isEqualTo("changed");
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getLong(1)).isEqualTo(2L);
                        assertThat(rs.getString(2)).isNull();
                        assertThat(rs.next()).isFalse();
                    }
                }
            });
            return null;
        });
    }

    private static MoneyAmount money(String amount, String currency) {
        return new MoneyAmount(new BigDecimal(amount), currency);
    }

    protected UUID create(State state, MonthDay renewal, OffsetDateTime time) {
        return tx(s -> {
            var record = new TimedRecord(state,renewal,time,SOFIA);
            s.persist(record);
            s.flush();
            return record.getId();
        });
    }

    private <T> T tx(Function<Session,T> action) {
        try (Session session = factory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                T result = action.apply(session);
                transaction.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                if (transaction.isActive()) transaction.rollback();
                throw failure;
            }
        }
    }
}
