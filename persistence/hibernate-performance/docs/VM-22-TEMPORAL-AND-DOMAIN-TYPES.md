# VM-22 — Temporal semantics, stable enum codes and AttributeConverter (P1)

> [Основен VM-22](VM-22-ADVANCED-TYPES.md) · [Database index](../../../database/README.md). Java 25 / Hibernate 7.4. [TypeExamples](../src/main/java/bg/hristomanov/education/typeaudit/TypeExamples.java), [BusinessTime](../src/main/java/bg/hristomanov/education/typeaudit/BusinessTime.java), [test contract](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java). H2/PG tests written; runtime evidence only after CI. Oracle19c manual-only.

## 1. Production case — absolute event vs local calendar

An incident occurs at 03:30 Sofia local time on 25 October 2026. A second event occurs at the same local wall-clock value after the clock goes back. They differ by one hour. If we store only LocalDateTime, ordering, elapsed time and legal audit may be wrong. Reports filtered by business calendar date have another trap: a local day is not always 24 hours.

| Java concept | Meaning | Example |
| --- | --- | --- |
| Instant | absolute point on timeline | payment committed at time T |
| OffsetDateTime | local date-time + fixed offset | preserve the offset reported by a device |
| ZonedDateTime | date-time with region rules | appointment/display in Europe/Sofia |
| LocalDateTime | wall clock without zone/offset | input requiring explicit business zone policy |
| LocalDate | civil date, not a moment | birthday/accounting date |
| MonthDay | recurring month/day without year | annual anniversary |

Store absolute events as Instant. Store original offset/zone separately when required by audit or scheduling contract. Region rules change with tzdb; an offset alone is not the region, and a previously captured offset is not a permanent DST rule. For future appointments store intended local time, region and explicit ambiguity/rescheduling policy. For already-observed event persist actual instant, optionally offset and region. Do not silently use server/JVM/session default. A zone identifier supplied by a caller must be validated; UI formatting is not authorization or authoritative event time.

```java
var range = BusinessTime.dayRange(day, ZoneId.of("Europe/Sofia"));
// WHERE occurred_at >= :startInclusive AND occurred_at < :endExclusive
```

[BusinessTime](../src/main/java/bg/hristomanov/education/typeaudit/BusinessTime.java) derives start of each consecutive civil day using the zone rules, not start.plusHours(24). For local input explicitly reject gaps and require a valid offset at overlaps. Tests cover 23-hour spring day, 25-hour autumn day, gap and ambiguous local time. No global TimeZone.setDefault mutation. For zones with unusual transitions or skipped dates define whether empty day ranges are allowed.

## 2. Hibernate mapping and JDBC time zone

```java
@Column(name = "occurred_at", nullable = false)
private Instant occurredAt;

@TimeZoneStorage(TimeZoneStorageType.COLUMN)
@TimeZoneColumn(name = "observed_offset")
@Column(name = "observed_at", nullable = false)
private OffsetDateTime observedAt;
```

Fixture stores the instant, a separate source offset (seconds), and a region name. It intentionally duplicates the absolute moment to illustrate alternative mapping contracts; do not duplicate data in production without an invariant. COLUMN preserves the tested OffsetDateTime representation on both H2/PG. Region name is stored explicitly and not assumed to survive offset-only mapping. Hibernate 7.4 DEFAULT uses NATIVE for dialects that preserve zone/offset, otherwise NORMALIZE_UTC; AUTO can select COLUMN fallback, NATIVE depends on dialect, NORMALIZE_UTC preserves instant only. Choose explicitly and test exact driver/version. hibernate.jdbc.time_zone=UTC configures applicable legacy JDBC timestamp/time bindings; it is not a blanket conversion of LocalDateTime, dates, session timezone, JVM default or direct JDBC calls. Legacy Timestamp/Calendar example in the 2017 article is historical; JDBC 4.2 typed temporal bindings may have different code paths.

## 3. PostgreSQL 17 ↔ Oracle 19c

| Contract | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Civil date | DATE (date only) | DATE includes hours/minutes/seconds; enforce date-only policy |
| Local date-time | timestamp without time zone | TIMESTAMP(p) |
| Absolute event | timestamptz, microsecond precision | TIMESTAMP WITH TIME ZONE or reviewed UTC storage convention |
| Original offset/region | timestamptz stores instant, displays in session zone; original representation not retained | TIMESTAMP WITH TIME ZONE can store region or offset; JDBC/Hibernate retrieval may normalize or return offset only |
| Session-dependent display | SET TIME ZONE affects native timestamptz output | TIMESTAMP WITH LOCAL TIME ZONE normalizes to DB zone and returns in session zone; not original zone |
| Precision | p up to 6 | TIMESTAMP p up to 9; default 6; test truncation/rounding |

For Oracle specific region-preserving mapping, the author's example uses Hibernate ZonedDateTimeJdbcType explicitly; do not copy it before verifying Oracle JDBC support and actual Hibernate version. OffsetDateTime is not ZonedDateTime. Native PG tests change only the disposable session timezone and assert same instant and different extracted offsets. Use typed binds or explicit format with timezone, avoid session NLS-dependent TO_DATE conversions. Keep interval predicates half-open. See [Oracle SQL types](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types). [Oracle manual fixture](../../../database/sql-labs/sql/oracle/vm116-domain-types.sql) illustrates type storage and date semantics, not Oracle Hibernate execution.

## 4. Stable enum codes

Ordinal is sensitive to reordering; STRING stores enum names, so renaming needs a migration. Stable business code is useful for independent schema/API contracts:
```java
@Convert(converter = StateConverter.class)
@Column(name = "state_code", nullable = false, length = 1)
private State state;
```
Converter maps known codes both ways, null explicitly, rejects unknown values; database CHECK + NOT NULL protects other writers. Don't combine @Enumerated and @Convert on same field. New code rollout: expand allowed DB codes and compatible readers before producers write them, then contract later. Do not make unknown values silently mean NEW. JPA 3.2 @EnumeratedValue is another standard option for supported enum code mappings; compare current provider behavior separately, not used in our test. Choose converter for explicit domain↔basic relational value conversion; native DB types and custom JDBC bind/extract may need Hibernate-specific types. Avoid global autoApply when same Java type has different column contracts. No claim converter works on IDs/version/relationships.

## 5. Recurring dates and leap day

The 2020 AttributeConverter article illustrates a fixed sentinel year. Its specific year 1 is not leap; MonthDay.atYear(1) maps February 29 to February 28. Our adaptation uses leap year 2000, LocalDate and explicit sentinel validation. Null remains null. Storage sentinel does NOT decide renewal behavior on a non-leap year; choose February 28, March 1 or skip in domain scheduling policy. A two-column month/day with validated range or explicit MM-DD representation may be simpler if SQL needs month/day queries. Oracle DATE includes time; enforce midnight and sentinel in migration when using this design. Java converter alone doesn't protect direct SQL.

| Choice | Use | Avoid / cost |
| --- | --- | --- |
| Instant + business zone day range | actual event and calendar filtering | storing only local time; precision/zone rules |
| Offset/region retention | real audit or future schedule requirement | unnecessary extra columns; representation vs instant equality |
| Explicit stable converter | long-lived domain code/recurring date | simple string mapping sufficient; migration and validation |
| Native DB type | required native operators/indexes | portable schema is priority; dialect and driver coupling |

## Evidence
[Shared tests](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) verify UUID/stable code round trip and JPQL bind, invalid code, leap day/null, distinct overlap instants and exact source offset, business-day range and gaps. [PG-only tests](../src/test/java/bg/hristomanov/education/hperf/PostgresTypeAuditIT.java) verify native UUID and timezone display. Test expectations, not measured performance. Oracle manual-only.

## Sources
- [Vlad JDBC UTC (2017)](https://vladmihalcea.com/how-to-store-date-time-and-timestamps-in-utc-time-zone-with-jdbc-and-hibernate/), [offset storage](https://vladmihalcea.com/offsetdatetime-zoneoffset-hibernate-timezonecolumn/), [Oracle timestamp mapping](https://vladmihalcea.com/oracle-timestamp-with-time-zone-jpa/), [web timezones](https://vladmihalcea.com/time-zones-java-web-application/) (historical fixed offset example; region policy is our extension).
- [Vlad AttributeConverter (2020)](https://vladmihalcea.com/jpa-attributeconverter/). [Custom enum codes](https://vladmihalcea.com/java-enum-custom-values/) article link resolved but full review blocked by HTTP 429; converter implementation grounded in official JPA/Hibernate and our own fixture.
- [Hibernate 7.4 timezone strategy](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/TimeZoneStorageType.html), [Hibernate user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/), [Java MonthDay](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/time/MonthDay.html), [PG17 datetime](https://www.postgresql.org/docs/17/datatype-datetime.html), [Oracle19c types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html).
