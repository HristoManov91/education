# VM-22 — Temporal semantics, stable enum codes and AttributeConverter (P1)

> [Основен VM-22](VM-22-ADVANCED-TYPES.md) · [Database index](../../../database/README.md). Java 25 / Hibernate 7.4. [TypeExamples](../src/main/java/bg/hristomanov/education/typeaudit/TypeExamples.java), [BusinessTime](../src/main/java/bg/hristomanov/education/typeaudit/BusinessTime.java), [test contract](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java). Original H2/PG contracts merged; three additional shared methods for billing month and money passed in #160. Oracle19c manual-only.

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
Converter maps known codes both ways, null explicitly, rejects unknown values; database CHECK + NOT NULL protects other writers. Don't combine @Enumerated and @Convert on same field. New code rollout: expand allowed DB codes and compatible readers before producers write them, then contract later. Do not make unknown values silently mean NEW. JPA 3.2 @EnumeratedValue is a standard alternative; see [verified code/HQL contract in #158](VM-22-17-DOMAIN-TYPES-JSON-BINDING.md). Choose converter for explicit domain↔basic relational value conversion; native DB types and custom JDBC bind/extract may need Hibernate-specific types. Avoid global autoApply when same Java type has different column contracts. No claim converter works on IDs/version/relationships.

## 5. Recurring dates and leap day

The 2020 AttributeConverter article illustrates a fixed sentinel year. Its specific year 1 is not leap; MonthDay.atYear(1) maps February 29 to February 28. Our adaptation uses leap year 2000, LocalDate and explicit sentinel validation. Null remains null. Storage sentinel does NOT decide renewal behavior on a non-leap year; choose February 28, March 1 or skip in domain scheduling policy. A two-column month/day with validated range or explicit MM-DD representation may be simpler if SQL needs month/day queries. Oracle DATE includes time; enforce midnight and sentinel in migration when using this design. Java converter alone doesn't protect direct SQL.

| Choice | Use | Avoid / cost |
| --- | --- | --- |
| Instant + business zone day range | actual event and calendar filtering | storing only local time; precision/zone rules |
| Offset/region retention | real audit or future schedule requirement | unnecessary extra columns; representation vs instant equality |
| Explicit stable converter | long-lived domain code/recurring date | simple string mapping sufficient; migration and validation |
| Native DB type | required native operators/indexes | portable schema is priority; dialect and driver coupling |

## 6. Отчетен период и парична стойност — само новите domain contracts

Production case: отчетният месец не е timestamp или ежегодна дата; фактурата има сума и валута. Няма нужда от нов UserType за всяка value class.

**YearMonth:** използваме DATE с първия ден на месеца, без timezone. Converter и CHECK пазят canonical representation и ограничения бизнес диапазон 1900–9999. Виж [BillingMonthConverter](../src/main/java/bg/hristomanov/education/typeaudit/TypeExamples.java). За HQL използваме YearMonth параметри и half-open граници:

```java
where b.billingMonth >= :start and b.billingMonth < :end
```

Декември 2026 до февруари 2027 exclusive включва декември и януари. SQL колоната остава DATE и не е нужно да я обвиваме във функция за този predicate. Това не е доказателство за конкретен execution plan. При integer YYYYMM първо валидирай month 1–12; YYYYMM+1 не е валидна календарна аритметика при декември. DATE може да е удобен за DB календарни операции, INTEGER за изричен period key; storage size и index cost зависят от DB, а не само от Java типа. Не създаваме date/time лаборатория отначало.

**Year/Month:** старите статии за JPA 2.2 и Hibernate 5 изискват custom Year mapping. Jakarta Persistence 3.2 вече стандартизира Year (INTEGER/SMALLINT) и Instant. Не копирай historical UserType само за Year. Month е enum: ordinal е 0–11, а Month.getValue() е 1–12. Избери STRING или изричен converter към 1–12, ако SQL contract изисква календарния номер; не прилагай @Enumerated едновременно с converter. Това е review note, не нов тест за generic enum conversion.

**Money:** Article MonetaryAmount използва JavaMoney/Moneta + Hibernate CompositeType. За нашия bounded domain предпочитаме JPA @Embeddable с BigDecimal amount и String currency: две SQL колони с отделни constraints, без нова библиотека. Не използваме floating-point, Java serialization или един string за стойност и валута.

```java
@Embeddable
class MoneyAmount {
    @Column(precision = 19, scale = 4, nullable = false)
    BigDecimal amount;
    @Column(length = 3, nullable = false)
    String currency;
}
```

Учебният fixture допуска подписани суми в EUR/USD, нормализира scale=4 с RoundingMode.UNNECESSARY, проверява precision=19 и отказва смесени валути при събиране. Това НЕ е универсална ISO 4217 политика (различните валути/изчисления имат различни precision и rounding requirements). За production финансови правила избери rounding point, допустими валути, FX rate/source/date и размер на агрегати. SQL NUMERIC/NUMBER може да закръгли при INSERT до зададения scale; CHECK върху вече преобразуваната стойност не доказва, че всички writers са избегнали закръгляването. Constructor validation пази този Java write path, не всички възможни direct SQL writers.

```sql
SELECT price_currency, SUM(price_amount)
FROM type_audit_billing
GROUP BY price_currency;
```

Дори и точна сума без GROUP BY currency не е валиден общ финансов резултат при различни валути. Новият тест проверява EUR 0.1 + 0.2 - 0.05 = 0.2500 и USD 0.3000, като отделни totals, както и physical columns. За съвкупна стойност в EUR първо дефинирай explicit conversion contract; не добавяй FX API в type mapping.

| Contract | PostgreSQL 17 / H2 fixture | Oracle 19c |
| --- | --- | --- |
| YearMonth canonical day | DATE, EXTRACT(DAY FROM ...) = 1 и bounded year | DATE включва час; billing_month = TRUNC(billing_month,'MM') и bounded range |
| Money | NUMERIC(19,4) + VARCHAR(3) | NUMBER(19,4) + VARCHAR2(3 CHAR) |
| DB constraints | NOT NULL и CHECK за allowed currency/period | NOT NULL, CHECK; empty VARCHAR2 = NULL |
| Query | half-open month range, SUM per currency | същата relational semantics; Oracle SQL manual |

Три нови метода в съществуващия TypeAuditContract (6 H2/PG executions в CI), без нова suite или глава. Проверяват bound month range/physical DATE, exact grouped money/physical columns и rejection на неканонична дата, unsupported currency и silent precision loss по Java write path. [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-domain-types.sql) е разширен в същия файл. Oracle runtime остава manual-only; няма runtime MonetaryAmount/Moneta/CompositeType claim.

### Source decisions — без дублиране

- [Date/Timestamp (2020)](https://vladmihalcea.com/date-timestamp-jpa-hibernate/) и [JPA 2.2 Java time (2017)](https://vladmihalcea.com/whats-new-in-jpa-2-2-java-8-date-and-time-types/): REVIEWED_EXISTING — sections 1–3 и предходните tests покриват актуалната date/time semantics; не възпроизвеждаме legacy Timestamp/SimpleDateFormat примерите.
- [AttributeConverter (2020)](https://vladmihalcea.com/jpa-attributeconverter/), [offset column (2024)](https://vladmihalcea.com/offsetdatetime-zoneoffset-hibernate-timezonecolumn/) и [Oracle TSTZ (2025)](https://vladmihalcea.com/oracle-timestamp-with-time-zone-jpa/): rechecked; no duplicate labs. Oracle exact JDBC region mapping remains manual/concept-only.
- [YearMonth (2018)](https://vladmihalcea.com/java-yearmonth-jpa-hibernate/) и [MonetaryAmount (2022)](https://vladmihalcea.com/monetaryamount-jpa-hibernate/): new calendar/amount domain invariants above.
- [Year/Month (2018)](https://vladmihalcea.com/java-time-year-month-jpa-hibernate/): REVIEWED_NOTE; compare current Jakarta Persistence 3.2.
- [Jakarta Persistence 3.2 spec](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [PostgreSQL 17 numeric](https://www.postgresql.org/docs/17/datatype-numeric.html), [Oracle19c TRUNC(date)](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/TRUNC-date.html), [Oracle19c Data Types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html).


## Evidence
[Shared tests](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) verify UUID/stable code round trip and JPQL bind, invalid code, leap day/null, distinct overlap instants and exact source offset, business-day range and gaps; AG1b2 adds three calendar/money methods (passed #160). [PG-only tests](../src/test/java/bg/hristomanov/education/hperf/PostgresTypeAuditIT.java) verify native UUID and timezone display. Test expectations, not measured performance. Oracle manual-only.

## Sources
- [Vlad JDBC UTC (2017)](https://vladmihalcea.com/how-to-store-date-time-and-timestamps-in-utc-time-zone-with-jdbc-and-hibernate/), [offset storage](https://vladmihalcea.com/offsetdatetime-zoneoffset-hibernate-timezonecolumn/), [Oracle timestamp mapping](https://vladmihalcea.com/oracle-timestamp-with-time-zone-jpa/), [web timezones](https://vladmihalcea.com/time-zones-java-web-application/) (historical fixed offset example; region policy is our extension).
- [Vlad AttributeConverter (2020)](https://vladmihalcea.com/jpa-attributeconverter/). [Custom enum codes](https://vladmihalcea.com/java-enum-custom-values/) article link resolved but full review blocked by HTTP 429; converter implementation grounded in official JPA/Hibernate and our own fixture.
- [Hibernate 7.4 timezone strategy](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/TimeZoneStorageType.html), [Hibernate user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/), [Java MonthDay](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/time/MonthDay.html), [PG17 datetime](https://www.postgresql.org/docs/17/datatype-datetime.html), [Oracle19c types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html).

## AJ4 — Java Time директно през JDBC и Optional API

[Оригиналът за JAVA_TIME_USE_DIRECT_JDBC (2024-06-18)](https://vladmihalcea.com/hibernate-type-java_time_use_direct_jdbc/) вече е директно достъпен. Legacy mapping може да bind/extract чрез Timestamp и Calendar; директният път използва typed JDBC setObject/getObject. [Hibernate 7.4 MappingSettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/MappingSettings.html#JAVA_TIME_USE_DIRECT_JDBC): `hibernate.type.java_time_use_direct_jdbc` е incubating от 6.5, default false; не включва Instant, за който има отделен preferred JDBC type. Не е глобално решение за timezone или driver compatibility. [pgJDBC typed temporal support](https://jdbc.postgresql.org/documentation/query/) различава LocalDate, LocalTime, LocalDateTime и OffsetDateTime; не приемай директен Instant/ZonedDateTime за стандартна поддръжка. Oracle19c TIMESTAMP WITH TIME ZONE и LOCAL TIME ZONE са различни договори; провери конкретния ojdbc/JDK/server. Преди промяна: изолиран SessionFactory, еднаква schema, сравни round-trip на leap day/DST overlap/NULL/precision и независим JDBC read; тествай driver и generated SQL/binds. Запази по-простия legacy path, ако typed driver support не е доказан. [TypeAuditContract](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) доказва domain semantics, не direct JDBC setting runtime.

[Optional mapping (2016)](https://vladmihalcea.com/the-best-way-to-map-a-java-1-8-optional-entity-attribute-with-jpa-and-hibernate/) остава partial (съдържателни индексирани секции). При field access съхранявай nullable T, а Java accessor може да връща Optional.ofNullable(field). При property access mapped getter запазва реалния persisted тип; отделен @Transient helper може да дава Optional. Optional не гарантира, че LAZY relation е заредена, не е Serializable и не замества DB NOT NULL/FK или DTO. Концептуална бележка, без нов proxy/serialization test. [Custom enum codes (2024-06-24)](https://vladmihalcea.com/java-enum-custom-values/) също остава partial; индексираният converter пример е съпоставен със съществуващия explicit converter и JPA 3.2 EnumeratedValue. Не заменяй unknown codes със случайна валидна стойност. PG17/Oracle19c manual distinction остава.

## Финален пример — Optional е Java API, не SQL тип

Реален казус: nullable поле „бележка“ има стойност или отсъства. Клиентът иска API, което прави липсата явна, но SQL, JPQL, schema validation и dirty checking трябва да работят с действителния тип, без нов JDBC mapping.

**Bad:** mapped field/property с тип Optional<String> без изричен поддържан mapping contract. Optional не е стандартен JPA basic type. При PROPERTY access не сменяй само return type на mapped getter; това нарушава договора на property access.

**Good:** при FIELD access mapped String field остава nullable, а getNote() може да връща Optional.ofNullable(note). При PROPERTY access mapped getter/setter запазват String, а отделен Optional accessor е @Transient. Виж [OptionalFieldNote и OptionalPropertyNote](../src/main/java/bg/hristomanov/education/typeaudit/TypeExamples.java). Това моделира липсата в Java, но не променя SQL NULL, DB constraints или fetch plan.

[Shared test](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) optionalAccessorDoesNotChangePersistentTypeOrNullSemantics проверява null/nonnull round-trip, persistent metamodel (String и липса на optionalNote mapping), JPQL IS NULL и параметър, update в двете посоки и независимо JDBC четене след commit. Двете нови изпълнения са H2/PG17; [CI в #179](https://github.com/HristoManov91/education/actions/runs/46865471475) е успешен. Oracle 19c manual-only: empty string във VARCHAR2 се третира като NULL, затова не обещавай различими Optional.of("") и Optional.empty() между двигателите. Примерът умишлено използва null и непразни стойности.

| Решение | Кога | Кога не / trade-off |
| --- | --- | --- |
| Nullable field + Optional accessor | Domain API иска явна липса | Допълнителен API/JavaBeans tooling договор; не доказва lazy relation initialization |
| Property getter + @Transient helper | PROPERTY access или framework изисква стандартни accessors | Helper не е JPQL attribute; JSON/serialization проверяват отделно |
| Обикновен nullable String + DTO | ORM entity остава вътрешна, API е отделен | Нужен е explicit mapping; по-прост при стандартни getters |

Преди code review провери access mode, JPA metamodel, null policy в schema, generated SQL и DB round-trip. Не използвай Optional като заместител на FK/NOT NULL, не приемай lazy proxy за зареден обект и не твърди Java serialization или Jackson compatibility от този тест. Оригиналната [Optional статия (2016)](https://vladmihalcea.com/the-best-way-to-map-a-java-1-8-optional-entity-attribute-with-jpa-and-hibernate/) е проверена по индексираните съдържателни секции; директният URL все още не се отваря в използвания reader. [Jakarta Persistence 3.2 §2.2–2.3](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) е независимият стандарт. Няма нова Maven зависимост, mapping на Optional като persistent type, lazy association test или Oracle runtime.
