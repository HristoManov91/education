# VM-22 — JSON, ARRAY, enum, time zone и Hibernate type mapping

### Бърза справка: PostgreSQL и Oracle

Oracle 19c няма общ SQL BOOLEAN или native PostgreSQL JSONB equivalent: NUMBER(1)/CHAR с explicit mapping; VARCHAR2/CLOB/BLOB + IS JSON, JSON_VALUE/JSON_EXISTS/JSON_TABLE. Oracle DATE включва час до секунди, PG date — само дата. TIMESTAMP WITH TIME ZONE и LOCAL TIME ZONE имат различен offset/session contract от PG timestamptz. NUMBER precision, RAW UUID, VARRAY/nested tables и LOB APIs изискват Oracle round-trip; не копирай PG @JdbcTypeCode mapping без dialect check.

[Подробно сравнение, примери и доказателства](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Карта на VM-22 — къде да търся

| Ако търся | Канонична глава |
| --- | --- |
| Основен JSON/enum/time mapping, избор на SQL type | Тази глава |
| Date/time, DST, converters, YearMonth, money | [Temporal and domain types](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) |
| Formula, Generated, immutable read model | [Calculated and read models](VM-22-CALCULATED-AND-READ-MODELS.md) |
| SQL/JSON schema, indexing, patch | [Advanced JSON SQL](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) |
| JSON/ARRAY ORM, mutable/no-op, stable/native enum, polymorphic JSON, native bind, array shape | [Domain types and JSON binding](VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) |
| Custom UserType/JavaType/JdbcType, INET/RANGE/INTERVAL | [Custom and native domain types](VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) |

Това са разширения на един VM модул, не отделни курсове. Новите източници се прикачват към каноничната глава; не се дублират определения и tests, ако няма нов contract.

## Production казус

В REST API записваме metadata за риск assessment и времето на събитието. На Java страната metadata е `Map<String,Object>`, статусът е enum, а времето е `Instant`. След миграция от Oracle към PostgreSQL сериализацията изглежда същата, но JSON query операторите, индексирането и timezone semantics не са идентични.

**Цел:** да докажем целия pipeline `Java object → JDBC/Hibernate → database type → обратно към Java`, не просто че annotation компилира.

## README → код

- [DocumentMetadata](../src/main/java/bg/hristomanov/education/hperf/domain/DocumentMetadata.java) — `@JdbcTypeCode(SqlTypes.JSON)`, `EnumType.STRING`, `Instant`, explicit replacement of JSON attributes.
- [DocumentState](../src/main/java/bg/hristomanov/education/hperf/domain/DocumentState.java) — enum вместо ordinal persistence.
- [PostgresAdvancedTypesIT](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedTypesIT.java) — **истински PostgreSQL 17**: column `jsonb`, JSON `->>` query, update/dirty tracking, enum and timestamp roundtrip, SQL JSON null distinction.
- [PostgresNativeSqlIT](../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresNativeSqlIT.java) — PostgreSQL array containment and timezone type retrieval.

## Bad → root cause → good

**Bad:** сериализираме JSON в обикновен `VARCHAR`, пишем SQL `LIKE '%status%'`, очакваме ефективно JSON indexing; enum записваме по ordinal — добавяне на enum constant може да промени значенията; `LocalDateTime` за абсолютно timestamp и предполагаме, че съдържа UTC offset.

**Good:** Hibernate `SqlTypes.JSON` за JSON column, `EnumType.STRING` (с внимателна миграционна policy при rename), `Instant` за абсолютен момент, explicit reference timezone contract, DB-specific expression/index. Заместваме целия attributes `Map` с нов immutable map, вместо да разчитаме на незабелязана вътрешна mutable промяна.

```java
@JdbcTypeCode(SqlTypes.JSON)
@Column(nullable = false)
private Map<String, Object> attributes;

@Enumerated(EnumType.STRING)
private DocumentState state;
private Instant createdAt;
```

Това е кратък excerpt от [реалния Entity](../src/main/java/bg/hristomanov/education/hperf/domain/DocumentMetadata.java).

## SQL JSON null не е SQL NULL

PostgreSQL `'null'::jsonb` е JSON scalar и **не е** SQL NULL. JSONB и `text` не са взаимозаменяеми; формата, query operators и индекси зависят от DB. H2 JSON не е пълно доказателство за PG operators. Oracle 19c използва друг SQL/JSON модел — не твърдим автоматично проверено Oracle поведение.

## Decision contract

| Въпрос | Избор |
|---|---|
| Проблем | Нееднозначен JSON storage, нестабилни enum ordinals, timezone и mutable dirty tracking |
| Кога | Полуструктурирани metadata, рядко променящи се attributes, ясна schema и query contract |
| Кога НЕ | Силно релационни и често филтрирани бизнес полета, които заслужават нормализирани таблици |
| Печалба | Коректен тип, explicit mapping, database JSON filtering |
| Загуба | Dialect dependence, JSON serialization/config, сложни migration/index стратегии |
| По-просто | Нормализирани SQL колони и `@Embeddable` за стабилна структура |
| Доказваме | [PostgreSQL интеграционен тест](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedTypesIT.java), не H2-only предположения |

## Упражнения

1. Защо enum ordinal е опасен при reorder? Какво става при rename на STRING enum?
2. Как се различава JSON `null` от SQL `NULL`?
3. Защо `Instant` е подходящ за абсолютен момент, а `LocalDateTime` не носи timezone?
4. Промени `risk` атрибута, flush/clear и покажи новото JSONB в DB.

## Оригинални източници

- [Vlad — Hibernate JSON mapping](https://vladmihalcea.com/how-to-map-json-objects-using-generic-hibernate-types/)
- [Hibernate ORM 7.4 basic types](https://docs.hibernate.org/orm/7.4/userguide/html_single/#basic)
- [PostgreSQL 17 JSON types](https://www.postgresql.org/docs/17/datatype-json.html)
- [PostgreSQL 17 datetime](https://www.postgresql.org/docs/17/datatype-datetime.html)

`mvn -pl persistence/hibernate-performance -Ppostgres-integration verify`

## Практическо надграждане

[Formula, generated values and immutable read models](VM-22-CALCULATED-AND-READ-MODELS.md) — actual ORM test contracts, decision trade-offs and PostgreSQL/Oracle comparison.

## Практическо надграждане — temporal and domain types

[Time zones, DST, stable enum codes, converters, billing month and money](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) — Java/ORM/DB contracts, H2/PG tests and Oracle19c SQL comparison.

## Практическо надграждане — Advanced JSON

[VM-22/23/04](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) adds versioned JSON schema, strict validation, SQL/JSON extraction and indexes, typed record/list mapping with @JdbcTypeCode, @DynamicUpdate and native patch refresh/version. [Isolated entity fixture](../src/test/java/bg/hristomanov/education/jsonlab/JsonRiskDocument.java), [3 real PG17 Hibernate tests](../src/test/java/bg/hristomanov/education/hperf/PostgresJsonMappingIT.java). Oracle19c storage and query differences with manual examples; no Oracle runtime claim.

## Практическо надграждане — JSON collections, SQL ARRAY и native parameter binding

[VM-22/17](VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) — built-in Hibernate types, dirty/no-op SQL и version, stable JPA 3.2 enum codes, native JSONB binding и rollback. [7 PG17 contracts](../src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) (PR #158 passed), [Oracle19c manual](../VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md).

## Практическо надграждане — UserType, native RANGE, INET и INTERVAL

[VM-22 Custom and Native Domain Types](VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) — JavaType/JdbcType/UserType decision, mutable snapshot and copy/cache contract, finite half-open int4range, built-in InetAddress host mapping и fixed-second Duration. [7 PG17 integration methods](../src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) (PR #159 passed), [Oracle19c manual](../VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md).
