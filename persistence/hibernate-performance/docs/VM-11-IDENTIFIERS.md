# VM-11 — Hibernate identifiers: IDENTITY, SEQUENCE и pooled allocation

### Бърза справка: PostgreSQL и Oracle

И PostgreSQL 17, и Oracle 19c поддържат SEQUENCE/IDENTITY. Oracle NEXTVAL FROM dual и CACHE/ORDER/NOORDER се различават от PG nextval(); DB sequence cache не е Hibernate allocationSize. При pooled optimizer съгласувай DB INCREMENT BY и allocationSize. ORDER означава ред на allocation requests, не на commits. Нито една sequence не е gap-free. IDENTITY обикновено ограничава regular Hibernate INSERT batching, независимо от DB; провери generated SQL и драйвера.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#identifiers) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Реален казус

Мигрираме масов import от `GenerationType.IDENTITY` към `SEQUENCE`. Старият import записва 10 000 реда, но не групира INSERT-и в JDBC batches. Друг developer сменя само анотацията и очаква автоматично ускорение, без да провери DB sequence DDL или Hibernate конфигурацията.

**Първо разбираме кога ID става известен, после оптимизираме.**

## Mental model: два различни момента

~~~text
IDENTITY: persist(entity) -> INSERT row -> database assigns id -> application knows id
SEQUENCE: persist(entity) -> SELECT sequence / use preallocated block -> id is known
                                             -> queued INSERT -> flush -> SQL INSERT
~~~

За `IDENTITY` Hibernate трябва да изпълни INSERT, за да получи идентификатора. Това ограничава batch INSERT-а за съответната entity. При `SEQUENCE` с `allocationSize=20` генераторът може да резервира блок от IDs и да отложи редовете до flush. Това е **възможност**, а не универсално измерено ускорение.

## README → код

| Съществено понятие | Конкретен файл | Тест |
|---|---|---|
| IDENTITY row-created ID | [IdentityEntry.java](../src/main/java/bg/hristomanov/education/hperf/domain/IdentityEntry.java) | [Sequence vs IDENTITY proof](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) |
| SEQUENCE с `allocationSize=20` | [SequenceEntry.java](../src/main/java/bg/hristomanov/education/hperf/domain/SequenceEntry.java) | [Same test](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) |
| Резултат върху реален PostgreSQL | [PostgresHibernatePerformanceIT](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) | PG 17 / Testcontainers |

В `sequenceDefersInsertUntilFlushButIdentityNeedsRowToObtainId()` използваме **JDBC SELECT без JPA auto-flush** за проверка на реално налични DB rows: след `persist(SequenceEntry)` ID е известен, но INSERT още не е изпратен; след `flush` редът се появява. При `IdentityEntry` INSERT се изпълнява при `persist`, за да стане известен ID.

## Bad → root cause → good

**Bad:** променяме стратегията без промяна в миграцията или настройките на DB.

~~~java
@Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
private Long id; // няма проверка на DB sequence increment и allocation
~~~

В нови проекти най-често избираме explicit `SEQUENCE` (ако DB я поддържа) с конфигурация, синхронизирана със schema migration:

~~~java
@Id
@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "perf_entry_sequence")
@SequenceGenerator(name = "perf_entry_sequence", sequenceName = "perf_entry_sequence",
                   allocationSize = 20)
private Long id;
~~~

**Important:** `allocationSize`, database sequence increment, optimizer (pooled vs pooled-lo), replication/failover и multi-instance usage трябва да са съвместими. Hibernate 7.4 може да конфигурира различни optimizers — от `allocationSize` **не следва**, че автоматично сме избрали точно `pooled-lo`. Празнини в идентификаторите след rollback, crash или reservation са нормални; **ID не е непрекъснат business sequence**.

## Decision contract

| Въпрос | Решение |
|---|---|
| Проблем | Много INSERT round-trips; грешно предположение за identifier lifecycle |
| Кога SEQUENCE | Масови inserts, DB с native sequence и правилно DDL/migration управление |
| Кога НЕ | Legacy schema с фиксиран IDENTITY contract; малко inserts, където допълнителната сложност не си струва |
| Печелим | Предварително налични IDs и възможност за JDBC batch; по-малко sequence round-trips при pooling |
| Губим | Пропуски в ID, внимателни migration/increment настройки, dialect coupling |
| Алтернативи | IDENTITY (прост), UUID/ULID (друг storage/index trade-off), application-assigned IDs |
| Как доказваме | JDBC row-state test + [actual batch execution listener](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) |

## PostgreSQL / Oracle

PostgreSQL 17 поддържа sequences и identity; Oracle 19c също поддържа sequences и identity, но SQL синтаксисът, sequence settings и драйверите са различни. *Oracle execution не е включено в този PR.* Не пренасяй резултатите на Hibernate+H2/PG към Oracle без собствена проверка.

## Завръщаме се към казуса

Import-ът получава обяснение: не „Hibernate е бавен“, а дали ID стратегията позволява групиране на INSERT, дали sequence е правилно настроена и дали DB/driver реално изпълнява batching. **Следва VM-14**, който брои реални JDBC batch events.

### Оригинални източници

- Vlad — [pooled-lo optimizer](https://vladmihalcea.com/hibernate-hidden-gem-the-pooled-lo-optimizer/); [Sequence ID generation](https://vladmihalcea.com/jpa-entity-identifier-sequence/).
- [Hibernate ORM 7.4 User Guide — identifiers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers).
- [PostgreSQL 17 Sequences](https://www.postgresql.org/docs/17/sql-createsequence.html).

## Практическо надграждане — UUID and physical storage

[UUID, numeric key storage, TSID decisions](VM-11-UUID-AND-KEY-STORAGE.md) — PG scalar width evidence, Oracle RAW/NUMBER differences, no index benchmark.

## Historical MariaDB sequence article and current relational key contract

[Advanced modeling](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) links MariaDB 10.3 sequence introduction to existing tested PG/ORM sequence allocation, not legacy dialect-class advice. Stable surrogate and business unique keys, deferrable reorder versus immediate UPSERT arbiter; Oracle19c manual differences. No MariaDB runtime claim.


## AG3a — sequence blocks across writers and typed custom generators

### 1. Pooled vs pooled-lo: кой притежава резервирания блок?

При два application instances и външен JDBC writer една sequence трябва да има договор, който всички спазват. В [PooledEntry](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) използваме explicit allocationSize=5, initialValue=1, а в две изолирани SessionFactory конфигурираме `MappingSettings.PREFERRED_POOLED_OPTIMIZER = "pooled-lo"` (property `hibernate.id.optimizer.pooled.preferred`). Не сменяме общата конфигурация на проекта.

| Optimizer | Интерпретация | Условие |
| --- | --- | --- |
| none | Всяко ID идва от sequence | Няма application-side allocation |
| hilo | Sequence дава номер на блок, от който се изчисляват IDs | Външните writers трябва да познават същия алгоритъм |
| pooled | DB value определя горната граница на блок (има initial-value особености) | Съвместим increment и optimizer |
| pooled-lo | DB value е долната граница; блокът е [value, value + allocationSize) | Съвместим increment и optimizer |

~~~mermaid
flowchart LR
  S["Sequence: START 1, INCREMENT 5"] --> A["Factory A: 1..5"]
  S --> J["JDBC writer: 6 only"]
  S --> B["Factory B: 11..15"]
  S --> C["Factory A next block: 16..20"]
~~~

[Shared test](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) pooledLoReservesDisjointBlocksAcrossFactoriesAndExternalSequenceWriter проверява действителни inserts: A записва 1, JDBC 6, B 11, A използва 2,3,4,5 и след това 16. След commit sorted IDs са 1,2,3,4,5,6,11,16. Това е детерминистичен multi-writer сценарий с две независими factory states, не concurrency stress test или benchmark на round trips. JDBC writer изразходва само 6; 7..10 остават неизползвани. DB sequence CACHE не е Hibernate allocationSize. Не смесвай pooled и pooled-lo върху една и съща sequence без проверен interoperability contract: едни и същи boundary values могат да доведат до припокриване. PK остава задължителен.

| Версия / контекст | Приложимост |
| --- | --- |
| Hibernate 5 historical examples | Старият shared hibernate_sequence и default generation могат да се различават; виж конкретния mapping, не копирай SQL от 2014 г. |
| Hibernate 6.0 | Implicit sequence naming се променя към sequence per hierarchy и implicit allocation size 50; legacy/single naming са compatibility options |
| Hibernate 6.5 | GenericGenerator е deprecated; не го използваме за нов код |
| Hibernate 7.4 / JDK25 / Boot 4.1.1 BOM | Explicit sequence name + allocationSize + isolated pooled-lo setting, shared H2 и PostgreSQL17 tests (passed #164) |

[2014 pooled optimizers](https://vladmihalcea.com/hibernate-hidden-gem-the-pooled-lo-optimizer/), [JPA sequence article](https://vladmihalcea.com/jpa-entity-identifier-sequence/), [6.0 migration guide](https://docs.hibernate.org/orm/6.0/migration-guide/), [7.4 MappingSettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/MappingSettings.html).

### 2. Migration от hilo към pooled — не само промяна на annotation

[2019 migration article](https://vladmihalcea.com/migrate-hilo-hibernate-pooled/) е полезен за разликата между database boundary и in-memory IDs. Преди migration спри всички writers и генератори, включително instances с резервирани блокове; установи maximum used/reserved range и всички други consumers на sequence. Новият start трябва да гарантира disjoint range за конкретния optimizer, включително горната граница при pooled. Не reset-вай sequence само по MAX(id) на активна система. Направи reviewed DDL за increment/start, провери privileges, validation, first generated IDs и rollback/recovery plan преди да пуснеш writers. Hibernate 7.4 sequence mismatch strategy по подразбиране е EXCEPTION; не изключвай проверката като shortcut. Hibernate 6.0 migration guide описва и specific reset policy за implicit pooled sequences, не универсална формула за всички optimizers.

PG17: ALTER SEQUENCE ... INCREMENT BY и RESTART WITH; setval има различна transaction семантика, не се отменя при rollback. Oracle19c: NEXTVAL FROM dual; ALTER SEQUENCE INCREMENT BY / RESTART START WITH според действителната версия, DDL implicit commits. Проверявай точната версия и не прави backwards reset на жива система. [PG17 ALTER SEQUENCE](https://www.postgresql.org/docs/17/sql-altersequence.html) · [Oracle19c ALTER SEQUENCE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/ALTER-SEQUENCE.html). [Oracle manual example](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) показва expected block boundaries без Oracle ORM или migration runtime. Не твърдим, че сме изпълнили migration между два ORM optimizers.

### 3. Custom generator — typed annotation вместо string configuration

При нужда от външен reference с определен формат можем да използваме собствен identifier generator. [GeneratedReference / ReferenceGenerator](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) демонстрират @IdGeneratorType и BeforeExecutionGenerator, INSERT event only, immutable validated prefix и UUID.randomUUID(). Полето е String, не TSID. UUID strategy за обикновен PK или surrogate PK плюс separate UNIQUE external reference често са по-прости. Ако няма нужда от custom формат, използвай standard GenerationType.UUID (JPA 3.1+) или SEQUENCE. Не използвай предвидим ID като credential и не обещавай математическа липса на UUID collisions — DB uniqueness е последна защита.

~~~java
@Id
@GeneratedReference(prefix = "REF")
@Column(length = 43, nullable = false)
private String id;
~~~

Hibernate 6.0 въвежда @IdGeneratorType; 6.5 deprecated @GenericGenerator (в 7.4 е deprecated for removal). Typed annotation конфигурира генератора непосредствено. Не добавяме @GeneratedValue към този custom mapping. BeforeExecutionGenerator генерира стойност за bind в INSERT; OnExecutionGenerator е за DB-generated value, различен договор. Конструкторът и SPI сигнатурите са от 7.4, не пренасяй ги механично към 6.0. [Hibernate 6.0 API](https://docs.hibernate.org/orm/6.0/javadocs/org/hibernate/annotations/IdGeneratorType.html) · [7.4 IdGeneratorType](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/IdGeneratorType.html) · [7.4 BeforeExecutionGenerator](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/generator/BeforeExecutionGenerator.html). [Vlad, 2025-12-02](https://vladmihalcea.com/replace-deprecated-genericgenerator/) предлага typed generator за TSID и optimizer annotation; използваме built-in UUID и configuration property без нова библиотека.

Тестът typedIdGeneratorAssignsReferenceBeforeInsertAndRetainsItOnUpdate проверява generated REF-UUIDv4, различни identifiers, JDBC count=0 преди flush, два физически реда след flush и непроменен identifier след update/fresh find. H2/PG17 passed #164; Oracle VARCHAR2(43 CHAR) може да представи формата, но Oracle driver/mapping не е тестван. Не доказваме TSID locality, monotonicity или mixed assigned/generated IDs.

### 4. Composite identifiers — уточнение, не дублирана лаборатория

[Composite key article](https://vladmihalcea.com/the-best-way-to-map-a-composite-primary-key-with-jpa-and-hibernate/) се свързва със съществуващия [Membership/@EmbeddedId/@MapsId contract](VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) и [composite FK integrity](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md). @IdClass държи key fields в entity и съответните им имена/типове в key class; @EmbeddedId групира стойностите. Съхранявай стабилни key components, value equality и съответстващи DB PK/FK. Association embedded directly in key е Hibernate-specific при някои mappings; предпочитай portable derived identity с @MapsId. Не дублираме вече доказания composite key. Старите изисквания за Serializable не са универсални за новите версии; виж JPA 3.2 и actual Hibernate version.

Partially generated composite IDs: [2017 source](https://vladmihalcea.com/how-to-map-a-composite-identifier-using-an-automatically-generatedvalue-with-jpa-and-hibernate/) беше недостъпен директно; AJ4 вече прегледа оригиналните секции за SEQUENCE и историческия IDENTITY/@SQLInsert workaround. [Hibernate 7.4 user guide, composite identifiers](https://docs.hibernate.org/orm/7.4/userguide/html_single/) документира partial generation при @IdClass, но изрично предупреждава за JPA portability. Не обявяваме старата @SQLInsert/IDENTITY техника за стандарт. Предпочитай surrogate ID + unique business pair, или изрично генерирай стойност преди persist при legacy composite schema. Това е compatibility note, не нов partial-generation runtime test.


## AG3b — DB identity при импорт и избор на генератор

### 1. SERIAL не е същият DDL договор като IDENTITY

При миграция на стари записи трябва да запазим външни identifiers, но след това системата да генерира нови. JPA GenerationType.IDENTITY описва **кога** ID става известен на ORM (след INSERT), а SQL identity mode описва **какво приема базата** от INSERT. Това са различни нива.

| SQL схема | Пропуснат ID / DEFAULT | Изрично ID | Изрично NULL |
| --- | --- | --- | --- |
| PostgreSQL17 BIGSERIAL | nextval от default | Приема | NOT NULL violation |
| PostgreSQL17 GENERATED BY DEFAULT AS IDENTITY | Генерира | Приема | NOT NULL violation |
| PostgreSQL17 GENERATED ALWAYS AS IDENTITY | Генерира | Отказва, освен при OVERRIDING SYSTEM VALUE | Не е начин за автоматично генериране |
| Oracle19c GENERATED ALWAYS AS IDENTITY | Генерира | Отказва | Не е BY DEFAULT ON NULL |
| Oracle19c GENERATED BY DEFAULT AS IDENTITY | Генерира | Приема | NOT NULL violation |
| Oracle19c GENERATED BY DEFAULT ON NULL AS IDENTITY | Генерира | Приема | Генерира |

PG identity е въведен в **PostgreSQL 10**, Oracle identity е наличен от 12c. SQL OVERRIDING SYSTEM VALUE е PostgreSQL вариант в нашия тест, не го копирай към Oracle19c. И в двата случая PK/UNIQUE е отделен инвариант. Explicit insert на ID=100 не премества автоматично generator boundary. Нужен е контролиран import с отделени диапазони или migration при спрени writers и проверени reserved ranges; виж AG3a. Не прави автоматичен reset по MAX(id) на активна система.

[PG-only JDBC test](../src/test/java/bg/hristomanov/education/hperf/PostgresMappingAuditIT.java) postgresSerialAndIdentityDifferInExplicitImportRules използва три TEMP таблици и autocommit. За BIGSERIAL и BY DEFAULT проверява sequence values 1, explicit 100, generated 2 и отказ на NULL (23502). За ALWAYS проверява изричен override, следващ generated 2 и обикновен explicit INSERT rejection (428C9). Това не е нов Hibernate batching тест: съществуващият IDENTITY/SEQUENCE тест вече покрива ORM частта. [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) показва expected differences; Oracle execution не е извършено.

Източници: [Vlad SERIAL/IDENTITY](https://vladmihalcea.com/postgresql-serial-column-hibernate-identity/), [PG10 release notes](https://www.postgresql.org/docs/10/release-10.html), [PG17 identity columns](https://www.postgresql.org/docs/17/ddl-identity-columns.html), [Oracle19c CREATE TABLE identity_clause](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-TABLE.html). Тестът е за PG17, не сравнява скорост или storage с Oracle.

### 2. Останалите генератори — decision notes, не дублирани реализации

| Подход / оригинален източник | Какво добавя към решението |
| --- | --- |
| [Default sequence naming (2023)](https://vladmihalcea.com/hibernate-default-entity-sequence/) | Hibernate 5 -> 6 migration вече е обяснена в AG3a. Explicit generator name/sequenceName/allocationSize правят DDL договора прегледен. |
| [IDENTITY, SEQUENCE, TABLE (2014)](https://vladmihalcea.com/hibernate-identity-sequence-and-table-sequence-generator/) и [TABLE costs](https://vladmihalcea.com/why-you-should-never-use-the-table-identifier-generator-with-jpa-and-hibernate/) | TABLE е persistent counter с row-level locking и отделна allocation transaction (при RESOURCE_LOCAL може да вземе друга connection). Позволява pre-insert ID и batching, но създава contention/pool pressure. Pooling може да намали allocation calls. Не възпроизвеждаме исторически throughput числа; PG17/Oracle19c имат native sequences. |
| [Hi/lo](https://vladmihalcea.com/the-hilo-algorithm/) и [enhanced generators](https://vladmihalcea.com/from-jpa-to-hibernates-legacy-and-enhanced-identifier-generators/) | За hi=1, increment=5, ids 1..5, hi=2 -> 6..10. Source value е block number, не usable PK за произволен външен writer. Не смесвай с pooled-lo. Legacy generator names/settings от Hibernate 4/5 не са препоръка за 7.4. AG3a доказва pooled-lo, не runtime hilo. |
| [AUTO on MySQL](https://vladmihalcea.com/why-should-not-use-the-auto-jpa-generationtype-with-mysql-and-hibernate/) и [portable override](https://vladmihalcea.com/how-to-replace-the-table-identifier-generator-with-either-sequence-or-identity-in-a-portable-way/) | Старият Hibernate 4 -> 5 MySQL fallback към TABLE е конкретна migration история. AUTO е provider/dialect dependent; при PG/Oracle предпочитаме explicit SEQUENCE. XML override per target DB е възможен, но поддържай mapping/DDL/test per engine. Няма MySQL runtime. MariaDB 10.3 sequence support вече е описана в VM-02. |
| [Batch Sequence Generator](https://vladmihalcea.com/hibernate-batch-sequence-generator/) | Важна различна техника при legacy INCREMENT BY 1: fetch на N действителни nextval values с една SQL заявка (PG generate_series), а не математически allocation на блок. JDBC INSERT batching е независимо. Oracle CONNECT BY LEVEL/sequence expression изисква проверен SQL и driver; не обещаваме същия statement или throughput. External library/annotation `@BatchSequence` изисква version compatibility и evaluation. Без нова зависимост и без runtime/benchmark за този генератор. |
| [Assigned or generated (2016)](https://vladmihalcea.com/how-to-combine-the-hibernate-assigned-generator-with-a-sequence-or-an-identity-column/) | Mixed IDs изискват явно разделени ranges, collision policy и ORM new/detached semantics. Hibernate 6.5+ Generator.allowAssignedIdentifiers() позволява custom opt-in; Hibernate 7.0 добавя conditional generatedBeforeExecution(entity, session). Не копирай старите overrides на IdentityGenerator/SequenceStyleGenerator. Няма mixed-generator ORM test; PG SQL import rules са отделен доказуем договор. |
| [String sequence generator (2016)](https://vladmihalcea.com/how-to-implement-a-custom-string-based-sequence-identifier-generator-with-hibernate/) | Prefix + DB sequence е възможен, но изисква width/overflow, stable formatting и DDL policy. AG3a typed reference вече доказва generator SPI с UUID suffix; не твърди DB-sequence String generator runtime. По-просто: numeric PK + UNIQUE external reference. |

Current API: [Hibernate 7.4 Generator](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/generator/Generator.html), [TableGenerator](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/id/enhanced/TableGenerator.html). За portable JPA избери explicit стандартна стратегия. За TABLE/pool pressure виж съществуващите connection/transaction теми. За natural keys, UUID и TSID виж [VM-11 UUID and storage](VM-11-UUID-AND-KEY-STORAGE.md). No new benchmark, MySQL/MariaDB/Oracle runtime or library dependency.

AJ4 clarification: simple-key generation is the portable JPA contract. The 2017 partially generated IdClass example is a Hibernate extension; historical identity workaround omits a column and repurposes a bound parameter, not safe generic versioned mapping or evidence that full generated composite identity is immediately available. Prefer assigned complete key or surrogate ID with UNIQUE business pair, test generated values and identity map in actual provider. PG17 and Oracle19c both support sequences; Oracle manual-only.
