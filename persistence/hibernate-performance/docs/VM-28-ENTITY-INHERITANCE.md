# VM-28 — Hibernate entity inheritance и polymorphic SQL cost

### Бърза справка: PostgreSQL и Oracle

Inheritance strategies са JPA concepts. Oracle NUMBER/CHAR/DATE/Boolean conventions, FK/constraints, discriminator mapping и actual JOIN plans могат да се различават от PG. Не копирай H2 schema or plan assumptions; сравни generated DDL, bind types, constraints и actual plan за JOINED/SINGLE_TABLE при реален workload.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#orm) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Входен казус

Транспортна система съхранява VAN и DRONE с общи id/code, но различни специфични атрибути. Избираме JPA inheritance механично и след месец polymorphic `findAll` се оказва бавен: ORM прави JOIN към subtype таблици или широк SELECT с много nullable колони. Това не е проблем на Java inheritance сама по себе си, а на **relational mapping и query workload**.

## Mental model

| Стратегия | Физическа схема | При polymorphic reads | Trade-off |
|---|---|---|---|
| `SINGLE_TABLE` | Една таблица + discriminator, subtype колони nullable | Без joins между subtypes | Широка таблица, subtype constraints са по-трудни |
| `JOINED` | Base table + subtype table | JOIN към нужни subtype данни; polymorphic query може да е скъп | Релационна нормализация, DB constraints |
| `TABLE_PER_CLASS` | Отделна цяла таблица на subtype | UNION/polymorphic query complexity | Повторени колони, ID generation/query cost |
| `@MappedSuperclass` | Няма queryable base entity | Няма polymorphic base query | Много просто споделяне на fields |

Няма универсален победител: решението зависи от cardinality, subtype ratios, write/read и SQL execution plan.

## Good изпълним пример

[TransportAsset](../src/main/java/bg/hristomanov/education/hperf/domain/TransportAsset.java) е `@Inheritance(strategy=JOINED)` с общ `code`, а [FleetVan](../src/main/java/bg/hristomanov/education/hperf/domain/FleetVan.java) и [FleetDrone](../src/main/java/bg/hristomanov/education/hperf/domain/FleetDrone.java) имат отделни subclass таблици. [AuditingAndInheritanceTest](../src/test/java/bg/hristomanov/education/hperf/AuditingAndInheritanceTest.java) прави две операции `persist`, чете polymorphic `TransportAsset` query и проверява реалните base/subtype SQL таблици и subtype-specific стойности.

## Bad → root cause

**Bad:** добавяме `@Inheritance` по подразбиране, без SQL plan и schema review; позволяваме `@Data`/Lombok да включи lazy subtype relationships в `equals/hashCode/toString`, или прехвърляме цял entity graph към REST.

**Good:** избираме strategy според реалната схема и query shape, преглеждаме actual SQL plan, предпочитаме DTO projections за read-only API, изрично проверяваме subtype identity и ограничения.

## Decision contract

| Въпрос | Отговор |
|---|---|
| Проблем | Сложен mapping, overfetch, неочаквани JOIN/UNION заявки |
| Кога JOINED | Подтиповете имат ясно различни колони и искаме relational constraints |
| Кога НЕ | Силно polymorphic read-heavy списъци с минимални subtype различия |
| Печелим | Нормализирана схема, subtype-specific schema и polymorphic model |
| Губим | Повече tables/joins и сложни queries/migrations |
| По-проста алтернатива | Composition или отделни entities с explicit read DTO |
| Доказваме | [H2 JPA integration tests](../src/test/java/bg/hristomanov/education/hperf/AuditingAndInheritanceTest.java) |

`mvn -pl persistence/hibernate-performance test`

**Граници:** H2 tests доказват JPA semantics, а не Oracle/PostgreSQL execution plans. За рефакторинг на реална база ползвай `EXPLAIN`/DBMS_XPLAN и реален dataset.

## Оригинални източници

- [Vlad Mihalcea — Hibernate tutorials](https://vladmihalcea.com/tutorials/hibernate/)
- [Hibernate ORM 7.4 — Inheritance](https://docs.hibernate.org/orm/7.4/userguide/html_single/#entity-inheritance)
- [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/)

## Database-enforced subtype invariants

[Advanced modeling](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) proves weak SINGLE_TABLE CHECK accepts UNKNOWN, strong explicit branches reject missing/incompatible subtype data, JOINED discriminator-aware composite FK rejects wrong subtype but permits base-only row. Native PG17 SQL tests, Oracle19c manual-only; this schema is a deliberate design, not an automatic Hibernate DDL guarantee.


## AG3a — Embeddable inheritance (Hibernate 6.6+)

### Различно от entity inheritance

Канал за доставка е value object на DeliveryPlan: имаме общ label и различни атрибути за EMAIL и SMS. Ако каналът няма собствен identity, repository и независим lifecycle, не го превръщай в отделна entity само заради полиморфизма. [DeliveryPlan/Destination](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) използват root @Embeddable, @DiscriminatorColumn(name="delivery_kind") и два @Embeddable subclasses с explicit @DiscriminatorValue. В owner table се записват discriminator, общи и subtype-specific колони.

~~~mermaid
flowchart TD
  O["DeliveryPlan: entity identity"] --> D["Destination: embedded value"]
  D --> E["EmailDestination / EMAIL"]
  D --> S["SmsDestination / SMS"]
  E --> T["audit_delivery_plan: delivery_kind, label, email, phone"]
  S --> T
~~~

[Shared test](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) polymorphicEmbeddableHasDiscriminatorAndOwnerLifecycle проверява две subtype instances при fresh load, физическия EMAIL discriminator и NULL phone, подмяната на EMAIL със SMS, flush/clear/reload и SQL row със SMS discriminator, NULL email и нов phone. След remove на owner няма самостоятелен destination record за намиране; вторият owner остава. H2/PG17 intended tests, CI pending. Това е singular @Embedded вариант, не тест на оригиналната @ElementCollection mapping, query type()/treat() или всички mutable combinations.

| Версия | Поведение и препоръка |
| --- | --- |
| Hibernate преди 6.6 | Няма същия discriminator-based embeddable contract; обикновена composition, отделни columns с explicit kind или entity inheritance |
| Hibernate 6.6+ | Hibernate-specific polymorphic @Embedded и @ElementCollection values; @DiscriminatorColumn / @DiscriminatorValue |
| Hibernate 7.4 | Текущият учебен mapping, explicit names, no independent identity; проверяваме конкретния owner lifecycle |
| JPA 3.2 portability | Не приемай Hibernate embeddable hierarchy за общ стандарт; entity inheritance е отделна концепция |

Не използвай тази функционалност за @EmbeddedId, embeddable @IdClass или custom @CompositeType — 7.4 guide изключва тези случаи. При две embedded properties с една hierarchy, explicit root discriminator name може да се сблъска; per-property overrides включително {discriminator} се проверяват според текущия API. Не копирай Hibernate 6.6 workaround към стари версии. [Vlad — 2024-09-10](https://vladmihalcea.com/embeddable-inheritance-jpa-hibernate/) · [6.6 migration guide](https://docs.hibernate.org/orm/6.6/migration-guide/) · [7.4 user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/).

### PostgreSQL17 ↔ Oracle19c

Схемата е single-row value, не JOINED entity mapping. EMAIL/SMS column types, discriminator length, NULL handling и constraints трябва да се контролират в migration. PG empty string е стойност, Oracle VARCHAR2 empty string става NULL. CHECK може да приеме UNKNOWN; при задължителни values използвай explicit IS NOT NULL и NOT NULL discriminator, не разчитай само на Java constructor. [Existing subtype integrity lab](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) вече обяснява тази SQL семантика. [Oracle manual example](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) добавя discriminator CHECK и subtype transition; не е Oracle ORM runtime или автоматично генериран Hibernate DDL.

**Кога:** ограничен набор от value subtypes, обвързан с един owner. **Кога не:** независими entity identities, споделени values, множество динамични subtypes или portable provider requirement. **Алтернативи:** composition + explicit type, separate entity association или versioned JSON с безопасен logical kind. Цената е nullable subtype columns, migration complexity и provider coupling. Не създаваме нова VM тема за вече изучаваното entity inheritance.
