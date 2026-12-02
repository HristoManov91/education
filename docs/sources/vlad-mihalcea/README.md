# Vlad Mihalcea → High-Performance Persistence & SQL

> Източников каталог за нашия Education. 30/30 планирани теми са реализирани и мърджнати (към 2026-11-19), включително ясно обозначени архитектурни бележки; научаването се отчита само след реални упражнения и диагностика.

## Завършен първи тематичен обхват

- **30/30 VM теми са в `main`** с Bulgarian README, оригинални източници, decision contract и директни препратки към код/test или ясно обозначен concept-only материал.
- Реалните PostgreSQL и Hibernate тестове са проверени чрез dedicated CI. Част от Oracle 19c SQL сравнението е **manual-only**; CDC/Debezium е разгледан архитектурно, не като демонстрирана end-to-end система.
- Публичните статии на Vlad Mihalcea са много повече от селекцията ни. Каталогът остава **curated**, не твърдим 100% изчерпване на цялото му творчество.
- **Мърджнат материал ≠ усвоено знание.** Индивидуалното обучение следва [learning assessment протокола](../../learning/ASSESSMENT-PROTOCOL.md).

## Защо този каталог съществува

Vlad Mihalcea публикува стотици статии за JDBC, SQL, JPA/Hibernate и Spring Data. Не създаваме отделен Maven модул за всяка статия. **Организираме знанията според проблема и зависимостите**, обединяваме припокриващи се източници и разширяваме наличните лаборатории, когато има смисъл.

- [Карта на темите, пропуските и реда на реализация](TOPIC-MAP.md)
- [Проверени оригинални статии и тематични индекси](catalog.yaml)
- Инвентари на публикациите: [Hibernate](HIBERNATE-INDEX-INVENTORY.md) · [SQL](SQL-INDEX-INVENTORY.md) · [Spring](SPRING-INDEX-INVENTORY.md)
- [Стандарт за всеки учебен модул](../../LEARNING-MODULE-TEMPLATE.md)
- [План за системно учене (DB-01–DB-16)](../../learning/ROADMAP.md)

## Оригинални източници

- [Hibernate tutorials](https://vladmihalcea.com/tutorials/hibernate/)
- [SQL tutorials](https://vladmihalcea.com/tutorials/sql/)
- [Spring tutorials](https://vladmihalcea.com/tutorials/spring/)
- [High-Performance Java Persistence — съдържание на книгата](https://vladmihalcea.com/books/high-performance-java-persistence/)
- [Официален GitHub repository с примери](https://github.com/vladmihalcea/high-performance-java-persistence)
- [Курсове — за ориентация по теми, не като включени материали](https://vladmihalcea.com/courses/)

Публичните статии са достатъчни за стартиране. **Не препечатваме платени книги/видеа**, не представяме уроци от платен курс като достъпни без лиценз; изготвяме самостоятелни обяснения и реални тестове с линкове към първоизточника.

## Следващ изпълним блок — VM-11–VM-14 и VM-16–VM-17

- [High-Performance Hibernate: идентификатори, N+1, fetch, pagination, batching, bulk SQL и Spring Data](../../../persistence/hibernate-performance/README.md)
- [QueryDSL vs Specification: explicit COUNT / count-free Slice и bind safety](../../../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md)
- [Fast + PostgreSQL CI, only changed paths](../../../.github/workflows/vlad-hibernate-performance.yml)

**Статус:** VM-11–VM-14 и VM-16–VM-17 са реализирани и тестувани в PR #103. VM-15 остава за отделен Spring propagation/AOP блок. Сливането на PR не означава доказано усвояване.

## VM-15 — Spring transaction propagation и AOP (implementation in review)

- [Учебна глава и decision guide: REQUIRED, REQUIRES_NEW, NESTED и rollback правила](../../../persistence/repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md)
- [6 изпълними Spring Boot tests](../../../persistence/repository-unit-of-work/src/test/java/bg/hristomanov/education/uow/VladSpringTransactionsTest.java), [упражнения](../../../persistence/repository-unit-of-work/VM-15-EXERCISES.md), [NotebookLM](../../../persistence/repository-unit-of-work/NOTEBOOKLM-VLAD-VM15.md)
- [CI: в съществуващия PostgreSQL/JPA workflow с нов guard](../../../.github/workflows/vlad-transactions.yml), без още един отделен CI job.

## P1 — VM-19 Hibernate Cache

- [Second-level entity cache, Query Cache, update timestamps, external JDBC stale-data example](../../../persistence/hibernate-performance/docs/VM-19-HIBERNATE-CACHE.md).
- [Изпълнимите JCache/H2 тестове](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-VM19.md).

## P1 — VM-20 Oracle / PostgreSQL portability

- [SQL semantics, CBO plans, NULL/empty-string, sequences, JSON, paging and locking comparison](../../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md).
- [4 real PostgreSQL tests](../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresSqlLabIT.java) и [Oracle 19c manual scripts](../../../database/sql-labs/sql/oracle/vm20-dialect-lab.sql) — без недоказани Oracle CI claims.

## P1 — VM-26 Resource budgets

- [Connection pool tuning, bounded admission control и read-only routing pitfalls](../../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md).
- [Hikari in-process lab](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PoolAdmissionGateTest.java) и [PostgreSQL read-only test](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java).

## VM-27–VM-30 — Финален блок

- [VM-27 Envers revisions, CDC и Outbox](../../../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md) — JPA audit proof, CDC като архитектурен контекст
- [VM-28 Entity inheritance](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) — JOINED entity tests
- [VM-29 PostgreSQL recursion/analytic windows](../../../database/sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md) — cycle-safe PG tests, Oracle manual
- [VM-30 Hibernate upgrades и dialect compatibility](../../../persistence/hibernate-performance/docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) — version guard, H2+PG dialect tests
- [NotebookLM аудио материал](NOTEBOOKLM-VM27-30.md) · [практически упражнения](EXERCISES-VM27-30.md)

## VM-24–25 — атомарни writes и schema evolution

- [VM-24: PostgreSQL UPSERT + Oracle MERGE](../../../database/sql-labs/docs/VM-24-ATOMIC-UPSERT.md) с concurrency и отрицателни PostgreSQL tests.
- [VM-25: Flyway schema migrations](../../../database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md) с checksum failure test.
- [NotebookLM](../../../database/sql-labs/VM-24-25-NOTEBOOKLM-PROMPT.md) — комбиниран аудио урок.

## VM-22–23 — Advanced mappings и Native SQL

- [VM-22 Hibernate JSONB / enum / timestamp mapping](../../../persistence/hibernate-performance/docs/VM-22-ADVANCED-TYPES.md) с real PostgreSQL тестове.
- [VM-23 Native SQL / функции и DTO mapping](../../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md) с PostgreSQL тестове.

## P1 — VM-21 Observability

- [SQL/ORM observability runbook: Hibernate statements, JDBC batching, Hikari pool and database plans](../../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md). Това е концептуална диагностична глава, свързана с работещите лаборатории.

## Продължение — VM-05–VM-10

- [JDBC, MVCC, isolation, optimistic/pessimistic locking, deadlocks — Java + PostgreSQL Testcontainers](../../../database/transaction-labs/README.md)
- [VM-08: entity lifecycle, merge, identity](../../../persistence/repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md)
- [VM-09: dirty checking и AUTO flush](../../../persistence/repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md)
- [VM-10: JPA mapping, cascade, LAZY, orphanRemoval](../../../persistence/repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md)
- [Targeted PostgreSQL/JPA CI](../../../.github/workflows/vlad-transactions.yml)

**Статус:** VM-01..10 са мърджнати с успешни тестове, но не са автоматично „усвоени“.

## Първи изпълним блок (VM-01–VM-04)

- [SQL labs: 4 учебни глави, JDBC implementation и tests](../../../database/sql-labs/README.md)
- [Практически задачи и checkpoint](../../../database/sql-labs/EXERCISES.md)
- [NotebookLM аудио материал](../../../database/sql-labs/NOTEBOOKLM-PROMPT.md)
- [PostgreSQL CI — само на промени в SQL lab](../../../.github/workflows/vlad-sql-labs.yml)

**Статус:** `implemented` — VM-01..04 са мърджнати след зелени GitHub unit/PG tests. Това не означава, че темите са усвоени.

## Налични лаборатории — преизползваме, не дублираме

| Съществуващ материал | Покритие | Нашето следващо действие |
| --- | --- | --- |
| [Repository & Unit of Work](../../../persistence/repository-unit-of-work/README.md) | Repository, Identity Map, entity states, flush | Разширяване с explicit merge/detach, flush ordering и SQL assert тестове |
| [When ORM Becomes OMG](../../../persistence/jpa-performance/README.md) | Hikari, OSIV, N+1, DTO, transaction boundaries | Собствени интеграционни lab-ове и измервания на Hibernate SQL |
| [Specification & QueryDSL](../../../persistence/specification-querydsl/README.md) | Dynamic filtering и композируеми predicates | SQL планове, count queries, pagination, query-plan caching |
| [Testcontainers](../../../spring/testing/testcontainers/README.md) | Контейнеризирани integration tests | PostgreSQL доказателства; Oracle скриптове/тестове само при осигурена среда |

Покритие на част от концепцията **не означава завършен модул**; това се отбелязва като `partial` в картата.

## Работен ред

1. **Проверка на източника:** намираме оригинална статия и релевантната официална документация; отбелязваме версии и дали препоръката още е валидна.
2. **Gap analysis:** сравняваме с вече съществуващите README, Java/SQL код, тестове и DB-микротеми.
3. **Обогатяване или нов lab:** един проблем → един ясен учебен модул, без да създаваме копия на вече реализирана тема.
4. **Обяснение и решение:** production сценарий → защо naive подходът изглежда разумен → root cause → bad/good → trade-offs → по-проста алтернатива.
5. **Доказателство:** реални SQL statements/query counts/locks/plan/connection metrics, negative tests и ясна команда за стартиране. Никакви недоказани performance числа.
6. **Преговор:** `README → код`, упражнения, NotebookLM prompt, директни оригинални източници, диагностика и checklist за code review.
7. **Merge:** след проверка на tests/links, PR и преглед; не отбелязваме курса за усвоен при merge.

## Технологични граници

- Основната executable линия е **Java 25** и съвместимият Spring Boot **4.x**, със dependency версии от Maven, а не наизуст от стара статия.
- Примерите по SQL и concurrency разграничават **PostgreSQL** и **Oracle**, включително различия в SQL syntax, MVCC/isolation, драйвери, locking, sequence generation и query planning.
- H2 може да е полезен за базова семантика, но **не е доказателство** за специфично поведение на Oracle или PostgreSQL. За DB-specific claims ползваме истинската база (например Testcontainers за PostgreSQL) или ясно обозначаваме неподкрепения test.
- Отделяме измерените резултати от примерни числа. Разграничаваме JVM/framework ефектите от DB ефектите.
- Hypersistence Utils е open-source инструментариум; Hypersistence Optimizer е отделен продукт. Не добавяме платен dependency като изискване за курса.

## Какво значат статусите

`existing-partial` = има свързан стар материал, но не пълно покритие; `new` = липсва тематичен собствен lab; `implemented` = README, runnable код, tests и доказателство са прегледани; `verified` = допълнителна независима проверка; `learned` = само след реална диагностика в учебната система.

**Следваща стъпка:** реализиране на P0 секциите от [TOPIC-MAP.md](TOPIC-MAP.md) по правилото *основи → ORM поведение → измерване → оптимизация*.


## Issue #116 — source audit, first SQL block (2026-11-30)

[Audit evidence / remaining scope](AUDIT-116.md) · [advanced SQL chapters](../../../database/sql-labs/README.md). Baseline 30 merged lessons; four extensions (VM-03/04/07/18) and new VM-31 in review, 7 additional direct sources in catalog. Full article-level inventory and Hibernate/Spring gaps remain open; see issue #116.


## Phase B — advanced correctness and diagnostics

[SQL index snapshot](SQL-INDEX-INVENTORY.md) · [audit](AUDIT-116.md) · [SQL lab](../../../database/sql-labs/README.md). 31 VM identifiers (unchanged), 64 curated sources including explicit partial-source entries; 108 indexed articles are not 108 reviewed articles. Phase B extensions in review.

## DB portability requirement

Follow the [advanced PostgreSQL 17 / Oracle 19c comparison](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md) and [learning-module contract](../../LEARNING-MODULE-TEMPLATE.md) in all subsequent source reviews, including Hibernate and Spring Data. Oracle-specific semantics and equivalent examples are mandatory where material differences exist; mark unexecuted Oracle tests manual-only. No extrapolation from PostgreSQL/H2.

## Retrospective Oracle / PostgreSQL coverage (#116)

[Индекс по DB теми](../../../database/README.md) is a navigation layer independent of Vlad's author catalogue. VM-01–31 now have a short in-topic database comparison and direct links to detailed [transactions](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md), [SQL](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md), [advanced SQL](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md), [ORM/JDBC](../../../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md) and [distributed persistence](../../../spring/messaging/POSTGRESQL-ORACLE-DISTRIBUTED-PERSISTENCE.md). Oracle manual scripts and two-session exercises supplement existing PG evidence; they have not run against Oracle. No new VM IDs or claim of personally learned material. The article audit continues separately.

## Phase C — advanced ORM mappings

[Five mapping extensions and executable evidence](../../../persistence/hibernate-performance/README.md) (VM-10/14/19/22/27); 11 additional original sources (75 total), 31 VM IDs, Oracle comparison and manual script. See [audit](AUDIT-116.md). Phase A/B merged; this block in review. Remaining SQL/Hibernate/Spring source-level audit is open.

## Phase D — advanced Hibernate performance

[Five extensions and tests](../../../persistence/hibernate-performance/README.md) (VM-09/12/14/15/17), 10 added source records, 85 total / 31 VM IDs. Hibernate 7.4 enhancement, fetching, read-only, ORM query plan cache/padding, versioned bulk. Phase C merged via #128. Current block in review; Oracle manual-only; remaining source audit [#116](AUDIT-116.md).

## Phase E — Spring & Spring Data performance

[Six extensions](../../../persistence/hibernate-performance/README.md), [Spring index inventory](SPRING-INDEX-INVENTORY.md), [audit](AUDIT-116.md). 9 additional curated records (94 total, 31 VM IDs); 8 shared H2/PG tests, 1 PG-only, 3 memo tests, CI pending. Oracle/PG comparisons linked locally. Phase D merged via #129; this block in review. Remaining individual source audit is not complete.

## Phase F — domain types and source reconciliation

[VM-22 temporal and converters](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) · [VM-11 UUID/key width](../../../persistence/hibernate-performance/docs/VM-11-UUID-AND-KEY-STORAGE.md) · [Hibernate topic triage](HIBERNATE-INDEX-TRIAGE.md). 109 curated sources / 31 VM IDs; 15 additional records including 2 explicitly partial. SQL/Spring inventory states reconciled to merged prior blocks. [Audit and limits](AUDIT-116.md).

## Phase G — advanced JPA locking and aggregate versions

[VM-07 lock modes and aggregate](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [versionless and retry](../../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) · [audit](AUDIT-116.md). 11 additional reviewed public sources (120 total, 31 VM IDs); 9 common and 1 PG-only test, CI pending. Oracle 19c manual exercises, no runtime claim. Phase F merged in #131; article-level audit remains open.

## Phase H — multi-tenancy and database isolation

[VM-32](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) · [audit](AUDIT-116.md). Three reviewed public sources added (123 curated total, 32 VM IDs), five common + five PG-only methods. Oracle EE VPD manual-only. Phase G merged in #132 after correcting native optimistic exception assertion. Full remaining source audit stays open.

## Phase I — advanced HQL, JPQL and projections

[VM-12](../../../persistence/hibernate-performance/docs/VM-12-MULTIPLE-COLLECTION-FETCH.md) · [VM-13](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md) · [VM-17](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md) · [audit](AUDIT-116.md). 11 additional original source records (134 curated total, 32 VM IDs), nine common + two PG-only methods. Oracle manual and in-topic comparisons. #133 merged. Remaining source audit open.

## Phase J — lifecycle auditing

[VM-27](../../../persistence/hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md) · [audit](AUDIT-116.md). 139 curated records, 32 VM IDs; 13 intended test executions. Oracle manual-only; remaining source audit open.

## Phase K — Oracle execution diagnostics (2026-11-30)

#135 merged with all three CI workflows successful; #116 reopened after premature automatic closure. Reopened VM-SRC-020 and individually inspected VM-SRC-140 (140 curated original records, 32 VM IDs). Oracle 19c DBMS_XPLAN, V$SQL/V$SESSION/V$SQL_PLAN_STATISTICS_ALL, DBMS_STATS, ACS, histograms and licensing; PG17 EXPLAIN/PREPARE; Hibernate 7.4 Query API. [VM-04/18/21](../../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) extends existing topics without new module. Manual Oracle script (10k synthetic rows, explicit correctness assertions), matching PG script, three PG17 integration tests for real skew cardinality and statistics, date boundaries and per-loop row semantics; CI pending. No new dependencies, no Oracle runtime proof, no Hibernate-on-Oracle integration claim or performance benchmark. Remaining article inventory and partial-source verification stay open.

## Phase L — transaction source audit and correctness gaps (2026-11-30)

#136 merged after all three CI workflows succeeded. Reviewed 11 additional accessible Vlad article sections, re-reviewed VM-SRC-056, and recorded 3 partial HTTP 429 entries (VM-SRC-143/149/151); not counted as reviewed. 154 curated source records / 32 VM IDs (including partial entries). [VM-06/07](../../../database/transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md) expands conditional debit and credit rollback, RC vs transaction-snapshot phantoms/read skew, RU behavior, failed statements/savepoints, low-precision timestamp vs numeric version. Seven PG17 integration tests, Oracle19c manual SQL and two-session exercises, no new dependencies. PG/Oracle comparison near each concept; official versioned docs; no Oracle runtime/benchmark claim. CI pending. SQL 55 indexed-only, 8 partial; Spring 38 indexed-only, 2 partial. Hibernate full inventory still outstanding. Issue #116 remains open.

## Phase M — Stored Procedures, Functions & JDBC integration (2026-11-30)

#137 merged with three successful workflows. Reopened the public SQL index, read selected sections of six routine articles (VM-SRC-155/157–161); SQL Server jOOQ article returned HTTP 429 (VM-SRC-156 partial). Current pgJDBC docs, PG17 CALL/cursors/transaction management, Oracle19c JDBC extensions/AUTHID/packages, Jakarta Persistence 3.2 and Hibernate 7.4 ProcedureCall API checked. Historical PG-only FUNCTION claim predates PG11. [VM-23](../../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md) extends existing topics with seven PG17 JDBC and two PG17 Hibernate tests (nine intended executions), manual Oracle package/REF CURSOR/IN OUT/transaction ownership and Java snippets, negative late-commit watermark control, exercises and NotebookLM. No new dependencies, Oracle runtime, jOOQ/Redis/CDC runtime or performance claim. SQL Server/MySQL notes reviewed only for shared contract. Source catalog: 161 unique records including partial entries, 32 VM IDs. Corrected SQL index inventory from 108 to 116 entries (eight omitted rows added as indexed-only); SQL 56 indexed-only, 9 partial. Spring unchanged, Hibernate full article inventory outstanding. CI pending. Keep #116 open.

## Phase N — JDBC statement caching and connection budgets (2026-11-30)

#138 merged after four successful workflows. Reopened SQL/Spring indexes, inspected seven original Vlad articles (VM-SRC-162–168, SQL and Spring cross-list counted once); one earlier catalog URL VM-SRC-027 could not be retrieved, retained as unresolved rather than claiming current review. Verified actual pgJDBC server-prepare/property docs, PG17 PREPARE/views/connection limits, Oracle19c JDBC statement-and-resultset-caching/OPEN_CURSORS/SESSION_CACHED_CURSORS/V$OPEN_CURSOR/V$RESOURCE_LIMIT/cursor sharing, Hikari docs and OWASP. Corrected old Oracle JDBC documentation URL. [VM-05/18/21/26](../../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) extends existing topics: seven PG17 integration tests for driver threshold, same-physical Hikari reuse, disabled cache, safe binds, parameter types, DDL result-shape failure and rollback, returned lease cleanup. Oracle manual standalone Java + read-only SQL; explicit cache and logging/attribution reviewed conceptually. No new dependencies, VM IDs, Oracle execution, MySQL runtime, Hypersistence Utils runtime or benchmark. 168 distinct catalog source records including partial/unresolved, 32 VM IDs. SQL 50 indexed-only, 9 partial; Spring 36 indexed-only, 2 partial. Hibernate full inventory still outstanding. CI pending. Keep #116 open.

## Phase O — Advanced Pagination & correct counts (2026-11-30)

#139 merged after four successful workflows. Reviewed four original public Vlad articles (VM-SRC-169–172; dates and canonical URLs checked), PG17 LIMIT/SELECT/row comparison/index docs, Oracle19c SELECT/ROWNUM/comparison/concurrency docs, Spring Data 4.1 scrolling/query methods. [VM-03/04/13/17 advanced pagination](../../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) reuses existing DTO/WindowIterator/Page/Slice/collection fetch material and extends only gaps: eight actual PG17 integration tests (fixed Top-N vs ties, mixed nullable seek, backwards traversal, separate-session insert/delete, mutable sort keys, 10k-row offset vs seek plan, correct parent/group/window count, RC vs RR count consistency). Two additional Spring/H2 QueryDSL tests of the internal typed PaymentCursor/PaymentSeekPage path, tied timestamp/filters/no count/last returned cursor/exact-size/empty/invalid size. PG real plans observe rows delivered to Limit, not physical scan or speed claim. Oracle19c manual PL/SQL assertions and two-session exercises with explicit OR predicates, FETCH FIRST/ROWNUM and READ ONLY; Oracle not executed. No new dependency/VM ID, no Blaze keyset runtime, no signed external cursor codec, no Oracle QueryDSL runtime claim. Exercises and NotebookLM prompt. 172 catalog source records including partial/unresolved, 32 VM IDs. SQL 47 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial. Hibernate full inventory still outstanding. CI pending. Keep #116 open.

## Phase P — Advanced JSON & relational integration (2026-11-30)

#140 initially had a QueryDSL invalid-page assertion failure because Spring repository exception translation wrapped IllegalArgumentException. Moved validation to service boundary, kept repository defensive check, all four workflows then succeeded and #140 merged. Opened SQL JSON index and Hibernate JSON category. Read selected sections of eight additional original Vlad articles (VM-SRC-173–180; exact dates from source), re-read existing VM-SRC-069 DynamicUpdate section, two follow-up source retrievals returned HTTP429 (VM-SRC-181/182 remain partial, not individually reviewed). Primary docs: PG17 JSON types and SQL/JSON functions, Oracle19c storage/strict keys/JSON_VALUE/QUERY/EXISTS/TABLE/indexes/mergepatch, Hibernate 7.4 JSON mapping. [VM-22/23/04](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) extends existing topics with seven PG17 JDBC contracts (JSON vs JSONB, missing/null/empty, typed/error policy, JSON_TABLE/lateral, controlled index eligibility, required domain constraints and idempotent backfill, stale replacement/patch/CAS) and three Hibernate PG17 tests (typed record/list round trip and defensive value, dynamic update SQL, native patch stale entity/refresh/rollback). Oracle19c manual script with strict/unique keys, CLOB, JSON_VALUE/TABLE, virtual column/function-based index, versioned backfill, MERGEPATCH null deletion and CAS. Oracle not executed; no Oracle ORM runtime, MySQL/SQL Server runtime, Hypersistence Utils dependency or benchmark. Exercises/NotebookLM and cross-topic links; 182 catalog records including partial/unresolved, 32 VM IDs. SQL 43 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; complete Hibernate URL inventory still outstanding. CI pending. Keep #116 open.

## Phase Q — Change Data Capture, audit and recovery (2026-11-30)

#141 merged after all four green workflows. Inspected four original Vlad articles (VM-SRC-183–186; dates and exact URLs from source), repeated PG audit trigger source VM-SRC-060 HTTP429, kept partial. Primary docs PG17 logical decoding/test_decoding/SQL functions/slots, Oracle19c LogMiner and DBMS_LOGMNR, current official Debezium PG/Oracle connector docs. [VM-27](../../../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) expands prior audit/CDC architecture note with five PG17 WAL tests (non-streaming committed DML only, shared business/outbox XID and rollback, replica identity before-image, peek/get and temporary slot lifecycle, commit order vs ID order); two real local SQL sink tests of complete versioned projection, durable inbox/duplicate fingerprint, tombstone and rollback/replay; one real PG multi-row audit/actor context test. [Operations runbook](../../../database/sql-labs/docs/VM-27-CDC-OPERATIONS-RUNBOOK.md) compares WAL/LSN/slots and Oracle redo/SCN/LogMiner, supplemental logging, snapshots, retention/heartbeat, failover and restart; config snippets and bounded Oracle mining are manual-only. Oracle sandbox trigger/outbox assertions and session actor reset, no Oracle runtime claim. No end-to-end Debezium/Kafka or Oracle connector execution, no new dependencies/VM ID, no benchmark. Exercises/NotebookLM and cross-topic navigation. 186 catalog records including partial/unresolved, 32 VM IDs. SQL 39 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; complete Hibernate URL inventory still outstanding. CI pending. Keep #116 open.

## Phase R — Advanced UPSERT, MERGE and bulk import/export (2026-11-30)

#142 merged after all three green workflows including eight CDC tests. Reopened SQL index and clicked articles VM-SRC-187–191, inspected selected sections and confirmed posted dates. Primary docs PG17 INSERT/MERGE/COPY, pgJDBC CopyManager API, Oracle19c MERGE/standard JDBC batching/PLSQL bulk SQL/SQL*Loader, Hibernate7.4 HQL. [VM-14/23/24/25](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) extends existing topics: eight PG17 JDBC contracts for conditional conflict/RETURNING, duplicate input 21000, PG17 MERGE actions and explicit complete-snapshot tenant deletion, actual observed competing unique-key lock with ON CONFLICT vs MERGE 23505, client CSV round-trip preserving null/empty/quotes/comma/newline/Unicode, COPY ON_ERROR conversion versus CHECK/rollback, bounded stage/dedupe/guard/receipt replay, input and target revision conflict and injected failure rollback. Receipt and target in one local TX; cooperating tenant owner required for precheck. Oracle19c manual MERGE/duplicate stage/PLSQL FORALL SAVE EXCEPTIONS assertions and two-session absent-key schedule, Oracle runtime not executed. MySQL/SQL Server batch, HQL conflict, Oracle loader/external tables and multi-chunk architecture described, no new runtime claim for them. No new dependencies/VM ID/benchmark. Exercises and NotebookLM plus cross-topic links. 191 catalog records including partial/unresolved, 32 VM IDs. SQL 34 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; full Hibernate URL inventory still outstanding. CI pending. Keep #116 open.

## Phase S — Advanced relational semantics and report cardinality (2026-11-30)

#143 merged after all four green workflows. Inspected selected public sections of seven new original articles VM-SRC-192–198 (dates and URLs verified), re-read existing EXISTS VM-SRC-025 and LATERAL VM-SRC-040; follow-up ANY and all-children articles HTTP429, retained historical evidence and explicit recheck limitations. Primary docs PG17 table expressions/subqueries/SELECT, Oracle19c SELECT/APPLY/USING/SAMPLE/scalar and correlated subqueries, Hibernate7.4 HQL. [VM-01/03](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md) extends existing topics with eight PG17 JDBC contracts: bounded CROSS grid/full composite tenant join, USING versus NATURAL, FULL reconciliation and null-safe equality, independent child fanout and preaggregation, scalar 0/1/many/chained LATERAL and empty aggregate, unqualified outer-column capture/NOT IN versus EXISTS, derived LAG rate and reset/zero time, random exact top-N versus seeded approximate sample. Oracle19c manual SQL assertions and dialect comparison; no Oracle runtime, HQL/jOOQ execution, benchmark, dependency or new VM ID. Exercises and NotebookLM plus cross-topic navigation. 198 catalog records including unresolved, 32 VM IDs. SQL 27 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; full Hibernate URL inventory outstanding. CI pending. Keep #116 open.

## Phase T — Database modeling and integrity (2026-12-01)

#144 merged after three successful workflows. Three original Vlad sources: MySQL CHECK, MariaDB native sequences, one-to-one relational design (VM-SRC-199–201, publication dates from accessible results/page). Default key indexing VM-SRC-053 search excerpt available; full article retrieval HTTP429, retained partial. PG17 constraints/CREATE TABLE/ALTER TABLE and Oracle19c constraint/data-integrity official docs verified. [Advanced modeling and integrity](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) extends VM-02/07/10/11/20/25/28 with eight PG17 JDBC contracts: FK alone vs unique/shared PK and optional reverse; MATCH SIMPLE/FULL partial-null; CASCADE/SET NULL(author_id)/restriction rollback; SINGLE_TABLE weak UNKNOWN vs explicit discriminator check; JOINED typed composite FK wrong subtype and missing base-child; deferred unique swap and commit rejection / ON CONFLICT arbiter error; NOT VALID new-write guard/legacy repair/validation; composite FK index metadata coverage. Oracle19c manual assertions, separate optional author FK pair and CHECK, ENABLE NOVALIDATE/VALIDATE, deferred uniqueness exercise and index metadata. Existing ORM mapping/identifier tests linked, no new ORM runtime, Oracle/MariaDB/MySQL runtime, benchmark, dependency or VM ID. Exercises, NotebookLM and topic-local navigation. 201 catalog records including unresolved, 32 VM IDs. SQL 24 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; full Hibernate URL inventory outstanding. CI pending. Keep #116 open.

## Phase U — Database integration testing & Testcontainers (2026-12-01)

#145 merged after all four green workflows. Initial SQL CI failure was an older CDC race: JDBC disconnect did not synchronously prove temporary replication slot removal. Fixed by checking existence and polling actual absence with a bounded 5-second deadline; all eight integrity tests had already passed. Four accessible original Vlad articles reviewed (VM-SRC-202–204 and existing VM-SRC-094); SP-062 previously HTTP429 now retrieved, shared SQL/Spring source deduplicated. Source publication dates confirmed. Official Spring Boot/TestContext lifecycle, Testcontainers reusable/Oracle Free and Docker tmpfs docs consulted. [VM-21/25](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) adds six PG17 JDBC contracts with one disposable container, independently owned schemas, real engine/settings, separate-connection commit surviving rollback, session-local temp table lifecycle, V1→V2 Flyway existing-data upgrade and failing V3 transactional DDL/data rollback, H2 Oracle-mode engine distinction. Dedicated opt-in tmpfs run verifies actual mount and settings, same six contracts; CI report guards for normal and tmpfs (12 executions, 6 distinct tests). Historical author speed claims not reproduced; explicit fsync/synchronous_commit/full_page_writes enabled in new lab, not a crash-durability proof on tmpfs. Oracle19c manual JDBC harness with explicit approved schema/version guard and generated owned tables; Oracle Free/XE newer versions do not prove 19c. No Oracle runtime, new Spring context test, driver/dependency, VM ID or benchmark. Exercises, NotebookLM and topic-local navigation. 204 catalog records including unresolved, 32 VM IDs. SQL 20 indexed-only/9 partial; Spring 35 indexed-only/1 partial; full Hibernate URL inventory outstanding. CI pending. Keep #116 open.

## Phase V — Database Monitoring, Diagnostics & Performance Tuning
[VM-21/26 runbook](../../../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md) · [PG17 integration tests](../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresMonitoringIT.java) · [Oracle19c manual SQL](../../../database/sql-labs/sql/oracle/vm116-monitoring.sql) · [Audit](AUDIT-116.md). Phase U merged (#146); 212 catalog records, 32 VM IDs. Phase V CI pending; Oracle manual-only. No commercial tool dependency.

## Phase W — Distributed SQL / distributed databases
[SD-09/11/12](../../../system-design/08-DISTRIBUTED-SQL.md) · [manual cluster workshop](../../../system-design/DISTRIBUTED-SQL-LAB.md) · [Quorum Java model tests](../../../system-design/capacity-lab/src/test/java/bg/hristomanov/education/systemdesign/QuorumPlacementTest.java) · [PG17 prepared tests](../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java) · [Audit](AUDIT-116.md). Phase V merged (#147); 220 catalog records, 32 VM IDs. New evidence pending CI; YugabyteDB and Oracle19c manual-only.

## Phase X — Nested SQL read models, physical layout and transaction identity
[Chapter](../../../database/sql-labs/docs/VM-13-NESTED-SQL-AND-IDENTITY.md) · [six PG17 tests](../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresNestedReadAndIdentityIT.java) · [Oracle19c manual lab](../../../database/sql-labs/sql/oracle/vm116-nested-sql-identity.sql) · [SQL inventory](SQL-INDEX-INVENTORY.md) · [Audit](AUDIT-116.md). Phase W merged (#148); 227 source records, 32 VM IDs. Seven remaining indexed-only SQL articles inspected, ten previous partial rechecked; five direct HTTP429 follow-ups despite substantive indexed content review. No unreviewed INDEXED_ONLY SQL rows. New evidence pending CI; Oracle manual-only; no vendor runtime or benchmark. Next: Spring inventory and Hibernate URL-level review.

## Phase Y — Spring Configuration & Dependency Injection
[Chapter](../../../spring/boot4/06-CONFIGURATION-AND-DI.md) · [10 Spring configuration tests](../../../spring/boot4/src/test/java/bg/hristomanov/education/configuration/ConfigurationContractsTest.java) · [Exercises](../../../spring/boot4/EXERCISES-CONFIGURATION-AND-DI.md) · [NotebookLM](../../../spring/boot4/NOTEBOOKLM-CONFIGURATION-AND-DI.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md) · [Audit](AUDIT-116.md). Phase X merged (#149), 233 source records / 32 VM IDs. Six directly reviewed configuration sources; existing migrations, Builder and build-time enhancement reused. CI pending; runtime LTW concept/manual only.

## Phase Z — Spring Data JPA Repository Design
[Chapter](../../../persistence/hibernate-performance/docs/VM-16-REPOSITORY-DESIGN.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/RepositoryDesignContract.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-16-ORACLE-REPOSITORY-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-REPOSITORY-DESIGN.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-REPOSITORY-DESIGN.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md). Phase Y merged (#150), 238 unique source records / 32 VM IDs. Eight source articles examined (one partial direct retrieval), seven shared test methods / 14 intended H2+PG executions; CI pending. Jakarta Data/Hypersistence concept-only, no new dependencies.

## Phase AA — Association lifecycle and delete strategies
[Chapter](../../../persistence/hibernate-performance/docs/VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-10-ORACLE-DELETE-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-ASSOCIATION-LIFECYCLE.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-ASSOCIATION-LIFECYCLE.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md). Phase Z merged (#151), 242 unique source records / 32 VM IDs. Four direct source reviews, eight H2/PG shared test methods, 16 intended executions; CI pending. MySQL historical batching workaround reviewed but not executed; Oracle manual, no new dependencies.

## Phase AB — Advanced Spring Data queries and read contracts
[Chapter](../../../persistence/hibernate-performance/docs/VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/querycontracts/AdvancedSpringQueryContract.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-17-18-ORACLE-QUERY-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-ADVANCED-SPRING-QUERIES.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-ADVANCED-SPRING-QUERIES.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md). Phase AA merged (#152), 247 unique source records / 32 VM IDs. Five direct source reviews, nine shared H2/PG methods / 18 intended executions; CI pending. Oracle manual-only, no new dependencies or benchmark claims.

## Phase AC — Schema lifecycle and validation
[Chapter](../../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) · [PG17 integration tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-25-ORACLE-MIGRATION-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-SCHEMA-LIFECYCLE.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-SCHEMA-LIFECYCLE.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md). Phase AB merged (#153), 249 unique source records / 32 VM IDs. Two direct source reviews, seven intended real PG17 methods; CI pending. Oracle manual-only. Flyway test dependencies reused; no production dependency or benchmark claim.

## Phase AD — Advanced Spring transaction boundaries
[Chapter](../../../persistence/hibernate-performance/docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) · [seven Spring PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/transactionboundaries/PostgresSpringTransactionBoundaryIT.java) · [two raw XA PG17 tests](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresXaResourceIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-15-ORACLE-TRANSACTION-BOUNDARY-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-TRANSACTION-BOUNDARIES.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-TRANSACTION-BOUNDARIES.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md). Phase AC merged (#154), 254 unique source records / 32 VM IDs. Five direct source reviews, nine intended PG17 executions; CI pending. XA participant evidence only, no JTA coordinator or Oracle runtime, no new dependencies.

## Phase AE — Spring closing pass: safe diagnostics and local integration
[Chapter](../../../spring/boot4/07-SAFE-DIAGNOSTICS-AND-LOCAL-INTEGRATION.md) · [five Actuator/Security MVC tests](../../../spring/security/bootiful-security/src/test/java/bg/hristomanov/education/actuatorcontracts/ActuatorExposureTest.java) · [four PG17 MDC tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/observabilitycontracts/PostgresTransactionMdcIT.java) · [Exercises](../../../spring/boot4/EXERCISES-SAFE-DIAGNOSTICS.md) · [NotebookLM](../../../spring/boot4/NOTEBOOKLM-SAFE-DIAGNOSTICS.md) · [Spring inventory](SPRING-INDEX-INVENTORY.md). Phase AD merged (#155), 257 unique sources / 32 VM IDs. Four remaining plus six previously catalogued articles directly rechecked; all 65 Spring rows classified, two pending CI, none indexed-only/partial/catalogued. Oracle manual-only; no public tunnel, deployed endpoint or paid optimizer. Next: Hibernate URL inventory; #116 remains open.


**Phase AE final:** #156 merged after five green workflows; Spring 65/65 content-disposition complete (38 extended, 11 reviewed existing, 16 reviewed notes). SQL still has 102 reviewed, 9 catalogued without individual recheck, 5 partial. Do not equate 111 non-partial entries with 111 individually reviewed sources.


## Phase AF — Hibernate inventory and Spring merge reconciliation (2026-12-01)

[Hibernate article inventory](HIBERNATE-INDEX-INVENTORY.md) enumerates 354 visible positions in 30 groups. 154 existing catalog candidates (19 exact destination confirmations, 3 exact destinations returning HTTP429, 129 title/concept candidates and 3 historically partial candidates), 42 newly resolved article destinations, 157 still unresolved positions, one duplicate alias. A visible JSON tree label resolves to the existing EAV source VM-SRC-178; the JSONB parameter error and query parameter guide share one destination. Existing catalog remains at 257 unique sources and 32 VM IDs; no unreviewed sources added to the catalog. All basic types, JSON and arrays destinations are resolved, with the three prior 429 retries recorded separately. Equality/association candidates still need exact-link reconciliation where not explicitly confirmed. This is inventory coverage, not content or full canonical URL coverage. Direct HTML and WP API retrieval unavailable; web link target limit means more index entries must be resolved individually. Next: AG1 typed parameters, advanced domain/JSON/array/temporal mapping with version-specific current Hibernate contracts and PostgreSQL runtime plus Oracle manual comparisons; then associations/generators, internals, advanced performance, caching, locking and final reconciliation. No new runtime tests or production dependencies in this documentation-only phase. #116 remains open.


## Phase AG1a — Domain values, JSON collections, SQL ARRAY and native binding (2026-12-01)

#157 merged after Verify passed. [Chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [7 PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-DOMAIN-TYPE-BINDING.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-DOMAIN-TYPE-BINDING.md) · [Hibernate inventory](HIBERNATE-INDEX-INVENTORY.md). Five public original articles' selected sections inspected (VM-SRC-181/182 refreshed after previous HTTP429, VM-SRC-258–260 new); native parameter article VM-SRC-261 and custom enum article VM-SRC-103 still partial after direct HTTP429. JPA 3.2 EnumeratedValue, built-in Hibernate 7.4 JSON/ARRAY, NativeQuery typed bind API, PG17 and Oracle19c official docs checked. Isolated PG17 fixture: physical JSONB vs array types; in-place Map/List JSON changes with dynamic/versioned SQL; equal replacement no-op; basic List/Integer[] mutation and null/empty; stable enum code and HQL parameter; native varchar-vs-jsonb negative/positive controls and invalid JSON rollback. Seven intended tests and mandatory report guard; CI pending. No new dependency, production entity, native named enum, custom Type/POJO bind, Hypersistence Utils runtime, Oracle runtime or plan/benchmark claim. 261 unique catalog records, 32 VM IDs. 354 Hibernate visible positions retained; 5 EXTENDED_PENDING_CI, 1 new PARTIAL_SOURCE, 157 INDEXED_ONLY. Further AG1b: remaining type/temporal/advanced JSON articles and gaps, then AG2 mapping. Keep #116 open.


## Phase AG1b1 — Custom UserType, native range, INET and interval (2026-12-01)

#158 merged after Verify and Hibernate Performance/PostgreSQL & QueryDSL workflows passed (including all seven PG17 methods and report guard). Five AG1a articles now EXTENDED; both catalog implementation-in-review statuses reconciled. [Chapter](../../../persistence/hibernate-performance/docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) · [7 PG17 test methods](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-NATIVE-DOMAIN-TYPES.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-NATIVE-DOMAIN-TYPES.md) · [Inventory](HIBERNATE-INDEX-INVENTORY.md). Three original articles' selected sections inspected (VM-SRC-262/263/265: historical UserType, inet and interval examples), one partial HTTP429 range article (VM-SRC-264); independent official Hibernate 7.4 UserType/JavaType/JdbcType/SqlTypes and PG17/Oracle19c docs supply current technical evidence. Mutable BitSet UserType with canonical bounded codec, explicit deep copy/cache value/replace contract (not L2 runtime), dirty SQL and version/no-op, empty vs NULL; immutable finite nonempty int4range UserType using typed PGobject and canonicalization/containment/overlap, DB rejection of empty; built-in host-only InetAddress with native INET predicates and prefix constraints, IPv4/IPv6; built-in fixed-second Duration/INTERVAL at tested microsecond precision. Seven integration methods and mandatory report guard; CI pending. No new dependency, global type registry, Oracle runtime, full prefix/range/interval mapping, named enum runtime or benchmark. 265 unique catalog records, 32 VM IDs, 354 Hibernate visible positions retained. AG1b2 remaining: temporal/money, native enum/specialized arrays and advanced JSON; then AG2. Keep #116 open.


## AG1b2 — focused calendar and money pass; reuse canonical material (2026-12-01)

#159 merged after Verify and Hibernate Performance/PostgreSQL & QueryDSL passed, including all seven new PG methods and report guard. AG1b1 status reconciled. Directly inspected eight original article sections (VM-SRC-096/097/098 rechecked, VM-SRC-266–270 new). Four REVIEWED_EXISTING (date/timestamp, Java time, converter, offset), two REVIEWED_NOTE (Oracle region JDBC manual, current Year/Month API); two extensions only (YearMonth and money). Three newly attempted URLs returned HTTP429 (VM-SRC-271–273); custom enum retry also unavailable (VM-SRC-103). All partial states explicit. Updated [existing VM-22 chapter](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md), [existing TypeExamples and shared H2/PG test contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java), existing [Oracle SQL](../../../database/sql-labs/sql/oracle/vm116-domain-types.sql), exercises and NotebookLM; added a navigation table in canonical VM-22. No new lesson file, test suite, dependency or VM ID. New contracts: bounded first-day YearMonth DATE conversion + CHECK and cross-year bound half-open query; exact signed NUMERIC(19,4) and EUR/USD embeddable, group by currency, no silent Java rounding/overflow; direct SQL invalid month/currency rejection. Three shared methods (six H2/PG executions), guard 8 H2/10 PG; CI pending. Oracle manual-only; no Moneta/CompositeType runtime, provider-wide or benchmark claim. 273 unique catalog records, 32 VM IDs. 354 Hibernate visible positions retained. Continue selective remaining advanced JSON/named enum/array review, then AG2. #116 remains open.


## AG1b3 — selective specialized JSON/ENUM/ARRAY review (2026-12-01)

#160 merged after all three workflows passed, including the updated version-applicability policy. Calendar/money statuses reconciled. Nine new JSON/array URLs checked: five articles' selected sections directly reviewed (VM-SRC-274/275/277/279/281), four HTTP429 (276/278/280/282). Five existing JSON source sections directly rechecked (024/069/177/179/180); EAV retry 429, prior Phase P review retained without fresh-read claim. Reuse [VM-22/17 chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md), [existing PG contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java), Oracle manual, exercises and NotebookLM. Add only three new methods: explicit logical JSON kind/known subtypes and unknown-kind rejection (Jackson3), scalar Hibernate named enum plus typed JDBC enum-array ANY bind, SQL multidimensional shape/rectangularity/explicit CHECK. Original enum-array article partial; independent official docs support scalar/JDBC contract, not ORM enum-array. Encryption, custom ObjectMapper and historical native scalar mapping are reviewed notes only. Version matrix: Hibernate 6.0 built-in JSON/basic arrays; 6.3 NAMED_ENUM; 6.5 global preference; current 7.4 and Jackson2/3 API difference, PG17/Oracle19c. 10 total methods in existing suite, mandatory guard updated, CI pending. No new chapter/file/dependency, no Oracle runtime, benchmark or crypto implementation. 282 unique catalog records, 32 VM IDs, 354 visible Hibernate positions. Next AG2 mapping/association/equality gap review. #116 stays open; remaining partial/indexed sources tracked.


## AG2a — candidate keys and derived associations (2026-12-01)

#161 merged after Verify, SQL Labs PostgreSQL and Hibernate Performance/PostgreSQL & QueryDSL all passed. Specialized type status reconciled. Twelve original association/equality article sections reviewed (11 directly opened, non-PK article from substantive indexed content after direct 429); two further URLs partial after HTTP429. Four existing-topic decisions, five notes and three sources extended with shared evidence (VM-SRC-283–296). [Existing VM-10 chapter](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md), [MappingExamples](../../../persistence/hibernate-performance/src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [existing MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java), existing [Oracle SQL](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql), exercises and NotebookLM updated in place. Three shared methods (six H2/PG executions), 11/11 report guards; CI pending. Stable business-key equality, non-PK unique FK integrity, deterministic latest-child JoinFormula with tie-break/missing child and stale managed association until reload. JPA 3.2 non-PK support optional, historical 2017 native formula, Hibernate 6.0+ DialectOverride, current Hibernate 7.4 and PG17/Oracle19c syntax. No new module/chapter/suite/dependency, no Oracle runtime, benchmark or blanket provider compatibility. 296 unique source records, 32 VM IDs, 354 visible Hibernate positions. Remaining AG2 topics and partial sources tracked, not automatically treated as covered. #116 open.


## AG2b — physical naming, same-table entities and versioned logical deletion (2026-12-01)

#162 merged after all three workflows passed; HIB-084/097/105 -> EXTENDED. Fifteen original article sections opened and reviewed: nine new catalog sources (VM-SRC-297–305) plus six rechecks (068/071/072/135/136/295, including immutable article after earlier 429). Four sources extend three concrete contracts, four are REVIEWED_EXISTING and seven REVIEWED_NOTE. Reuse [same-table read models](../../../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md), [versioned soft delete](../../../persistence/hibernate-performance/docs/VM-27-SOFT-DELETE.md), [naming and schema validation](../../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md), [existing MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java), existing exercises and Oracle manual script. Three shared H2/PG17 methods (six intended executions), guard 14 per database. Same-row independent managed identities and reload; explicit versioned custom SQLDelete with row-count verification and both stale edit/remove cases; Hibernate 7.0+ PhysicalNamingStrategySnakeCaseImpl with physical names and quoted name preservation. Hibernate 6.3 SQLRestriction, 6.4 SoftDelete, 6.5 deprecated SQLDelete.check and 7.0 deprecated CamelCaseToUnderscoresNamingStrategy specified; current 7.4 tests await CI. No native SoftDelete versioning proof, Oracle runtime, benchmark, global naming change, new dependency or lesson. Historical fluent style, XML mappings, encryption, immutable bulk mode and wrong-column-type advice remain notes; audit/dynamic-update/unversioned soft delete use existing evidence. #116 open; next AG3 identifiers/inheritance after CI.


## AG3a — identifier generation and embeddable inheritance (2026-12-01)

#163 merged after Verify, SQL Labs PG and Hibernate PG/QueryDSL passed. AG2b evidence reconciled. Resumed saved branch with three existing Java/CI commits rather than duplicating work. Six original article sections reviewed directly: pooled/pooled-lo, sequence mapping, GenericGenerator replacement, embeddable inheritance, hilo migration and composite key; partially generated composite identifier direct access returned 429, indexed content and independent official Hibernate 7.4 documentation support a portability note only. Three article extensions share three additional H2/PG17 test methods (17 per database): explicit pooled-lo disjoint allocation with two SessionFactories and direct JDBC writer, typed IdGeneratorType/BeforeExecutionGenerator reference, singular polymorphic Embedded owner lifecycle and subtype switch. Existing sequence timing and composite identity/FK material reused; migration and partially generated keys are notes, not runtime proof. [VM-11](../../../persistence/hibernate-performance/docs/VM-11-IDENTIFIERS.md) · [VM-28](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) · [existing MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql). Version specifics: Hibernate 6.0 implicit sequence naming and IdGeneratorType, 6.5 deprecated GenericGenerator, 6.6 embeddable inheritance, current 7.4 APIs; PostgreSQL17 and Oracle19c sequence/DDL differences. No new lesson/suite/dependency, TSID runtime, Oracle runtime, benchmark or live migration. 310 unique source records, 32 VM IDs. CI pending. Remaining AG3 identifier/inheritance sources will be triaged against existing evidence before AH1. Keep #116 open.


## AG3b — identity import and entity inheritance (2026-12-02)

#164 merged after Verify, SQL Labs PG and Hibernate PG/QueryDSL passed (17 H2/17 PG mapping tests and mandatory report guard). AG3a evidence reconciled. The current public Hibernate index was reopened and selected original sections of 23 remaining identifier/inheritance articles inspected: 17 newly cataloged URLs (VM-SRC-311–327) and six existing source rechecks (070/100/104/107/199/200). The previous partial UUID article VM-SRC-104 was accessible; review is now a decision note, not a DB UUID runtime claim. Four new source extensions share only two new test methods: native PG17 SERIAL/BY DEFAULT/ALWAYS import rules (explicit ID 100 does not advance sequence, NULL and ALWAYS rejection, OVERRIDING SYSTEM VALUE), and H2/PG SINGLE_TABLE integer discriminator with TYPE filter, explicit CASE business priority and ID tie-breaker, physical subtype columns. Reuse earlier IDENTITY/SEQUENCE, pooled-lo, UUID, natural-ID, JOINED, MappedSuperclass and subtype CHECK/FK evidence. TABLE generator transaction/pool cost, batch sequence fetch (distinct from pooled allocation), TSID library compatibility, mixed IDs and historical XML/SPI are decision notes, not duplicate runtime labs. Version boundaries: PG10 identity columns, Oracle19c BY DEFAULT ON NULL, Hibernate 5-to-6 sequence naming, 6.5 allowAssignedIdentifiers and 7.0 conditional before-execution API; actual project Hibernate 7.4. [VM-11](../../../persistence/hibernate-performance/docs/VM-11-IDENTIFIERS.md) · [VM-28](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) · [shared mapping test](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [PG-only test](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresMappingAuditIT.java). 18 H2/19 PG guarded tests (three extra executions), CI pending. Oracle SQL manual-only. No new lesson/suite/dependency, benchmark, third-party generator runtime or live import migration. 327 unique source records, 32 VM IDs. Identifier/inheritance positions HIB-117–146 classified; HIB-125 remains explicitly partial from AG3a, not falsely closed. Next AH1 persistence-context internals. Keep #116 open.


## AH1 — persistence context internals (2026-12-02)

#165 merged after Verify, SQL Labs PG and Hibernate PG/QueryDSL passed (18 H2/19 PG mapping report guard); AG3b evidence reconciled. Reopened the original Hibernate index and resolved all HIB-156–172 URLs. Sixteen articles' relevant sections inspected this pass (12 new catalog records VM-SRC-328–339 and four rechecks 002/003/004/005); HIB-159 retains earlier scoped-listener review VM-SRC-242, not counted as new content review. Four source extensions share only three new shared test methods: ordinary INSERT-before-DELETE immediate UNIQUE failure and rollback, in-place update or explicit intermediate flush; synchronized native query with NO_FLUSH/AUTO/COMMIT/FLUSH and query-local override; validated managed collection replacement, one insert/update/delete, unchanged child and foreign/duplicate-ID rejection before mutation. [VM-08](../../../persistence/repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md) · [VM-09](../../../persistence/repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md) · [VM-10](../../../persistence/repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md) · [mapping contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [association contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java). Version boundaries: Hibernate 6 legacy lifecycle methods deprecated, 7.0 save/update/saveOrUpdate and native SAVE_UPDATE/DELETE cascade removed; 7.0 QueryFlushMode with later 7.4 Javadoc deprecation note for Jakarta Persistence 4.0 equivalent, current stack 7.4 and JPA 3.2. Existing identity, merge, cascade, event and enhancement evidence reused; clone and custom dirtiness SPI are decision notes, no new runtime. Oracle19c manual SQL only, no global config, new lesson/suite/dependency or benchmark. Mapping guards 20 H2/21 PG; association 9 per engine; six additional executions await CI. 339 unique source records, 32 VM IDs. Next AH2 fetching; #116 remains open.

## AH2a — fetch graphs, multi-ID and proxy lifecycle (2026-12-02)

#166 merged after all three workflows passed, including the 20 H2/21 PG mapping and nine-per-engine association guards. Fixed the lazy proxy field identity assertion using PersistenceUnitUtil.getIdentifier; no weakened ownership check. AH1 evidence reconciled. AH2a deliberately addresses only five of the 36 fetching/enhancement positions (HIB-176/177/180/183/203). Five original articles directly opened and relevant sections inspected, VM-SRC-340–344. [Existing VM-12 chapter](../../../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [exercises](../../../persistence/hibernate-performance/EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-ORM-PERFORMANCE.md). Three added shared methods: default and explicit query plan, empty fetchgraph and selected association loadgraph/fetchgraph; ordered findMultiple with missing and duplicate keys, identity and fewer SQL than find loop; uninitialized reference, identifier without SELECT, unproxy, collection initialization and detached failure. JPA 2.1/3.0/3.2 and Hibernate 5.2.10/5.5/6.3/7.0/7.4 differences stated. PG17 array vs Oracle19c IN limit and manual diagnostic exercise; no Oracle runtime, benchmark, global setting, new lesson, suite or dependency. Existing N+1, projection, pagination, enhancement and batch/subselect lessons reused. Ten performance tests per engine guarded; CI pending. 344 unique catalog records, 32 VM IDs, 354 inventory positions. Remaining fetching/enhancement positions (31, including existing catalog candidates) require further source reconciliation; AH2b before AI1. Keep #116 open.
