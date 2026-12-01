# Vlad Mihalcea — тематична карта и implementation backlog

> Дата на одит: 2026-11-18. Това е **план и проверка на пропуски**, не списък с готови лаборатории. Всяка бъдеща тема получава собствена дефиниция за готовност и доказателство.

## Реализирани учебни блокове

[SQL лаборатории](../../../database/sql-labs/README.md) съдържат 4 подробни урока, Fast H2 tests, real PostgreSQL Testcontainers integration suite, Oracle manual comparisons и targeted GitHub Actions workflow. VM-01..04 са **мърджнати в main** с успешно изпълнени unit+PostgreSQL tests. Следващите [VM-05..07 JDBC/MVCC/locking](../../../database/transaction-labs/README.md) и [VM-08..10 Hibernate](../../../persistence/repository-unit-of-work/README.md) имат изпълним код и са в процес на независима CI проверка. VM-11–VM-14 и VM-16–VM-17 са реализирани с H2/PostgreSQL/QueryDSL тестове (PR #103); VM-15 е мърджнат с 6 Spring/JPA теста (PR #104); VM-18 е мърджнат като JDBC streaming лаборатория (PR #105); VM-21 е мърджнат diagnostics runbook с реални предходни тестове (PR #106), а VM-26 е мърджнат с Hikari + PostgreSQL тестове (PR #107); VM-20 е мърджнат с PG runtime tests + Oracle 19c manual comparison (PR #109); VM-19 е мърджнат с JCache/H2 tests (PR #111). VM-22/23 имат Java/PostgreSQL лаборатории в PR за review; VM-24/25 и VM-27–30 остават. Реализираните модули и глави не се смятат за лично усвоени без диагностика. Нито един материал не е автоматично `learned`.

## Обхват след окончателния merge

Всички **30 от 30** планирани VM идентификатора вече са в `main`, с директни source/практически препратки. Това **не** означава, че са проверени на всяка поддържана база или че знанията са лично усвоени. Oracle 19c остава manual-only, CDC/Debezium и част от advanced vendor decisions са architecture notes без локален multi-service end-to-end pipeline. Пълният блог на Vlad има значително повече публикации от текущия curated catalog; одитът за допълнителни източници остава отделна задача.

## P0 — първо механиката на базата и ORM

| ID | Учебна тема / реален проблем | Състояние | Къде се реализира/разширява | Как доказваме |
| --- | --- | --- | --- | --- |
| VM-01 | SQL logical processing, NULL, JOIN cardinality — защо филтърът връща грешни/дублирани редове | implemented | `database/sql-labs` | SQL fixtures + expected result sets, PostgreSQL/Oracle dialect notes |
| VM-02 | Table design, PK/FK, natural/surrogate keys, constraints | implemented | `database/sql-labs` | schema constraints, invalid insert tests, indexing trade-offs |
| VM-03 | JOIN strategies, EXISTS vs JOIN, CTE, recursive CTE, window functions | implemented | `database/sql-labs` | резултати, EXPLAIN/DBMS_XPLAN, query correctness |
| VM-04 | Indexes, composite selectivity, statistics, execution plans | implemented | `database/sql-labs` | EXPLAIN ANALYZE на PostgreSQL, Oracle plan scripts; actual vs estimates |
| VM-05 | JDBC Connection/DataSource, PreparedStatement, pooling, queueing | implemented | `persistence/jpa-performance` + `database/transaction-labs` | active/idle/pending Hikari metrics, hold time, load scenario |
| VM-06 | ACID, MVCC, 2PL, anomalies, isolation boundaries | implemented | `database/transaction-labs` | конкурентни transaction тестове с реален DB; no H2-only claim |
| VM-07 | Optimistic/pessimistic locking, lost updates, deadlocks, SKIP LOCKED/NOWAIT | implemented | `database/transaction-labs` | две конкурентни транзакции, retry/idempotency, lock waits |
| VM-08 | Entity lifecycle: transient/managed/detached/removed, first-level cache | implemented | `persistence/repository-unit-of-work` | identity, detach/merge, query-count integration tests |
| VM-09 | Dirty checking, flush modes, action queue, write-behind | implemented | `persistence/repository-unit-of-work` | SQL order, flush timing, update count and failures |
| VM-10 | Mapping associations, lazy proxies, equals/hashCode, cascades, orphanRemoval | implemented | `persistence/repository-unit-of-work` + mapping lab | mapping matrix, SQL trace, orphan/remove tests |
| VM-11 | Identifier strategies: IDENTITY vs SEQUENCE, pooled/pooled-lo, batching side effects | implemented | `persistence/hibernate-performance` | insert round-trips, sequence tests, dialect/version checks |
| VM-12 | Fetch plans, N+1, EAGER defaults, EntityGraph, JOIN FETCH | implemented | `persistence/jpa-performance` | statement counts that fail before fix and pass after |
| VM-13 | DTO projections, pagination, keyset, collection-fetch pagination | implemented | `persistence/jpa-performance` + `persistence/specification-querydsl` | bounded SQL, deterministic page stability, no in-memory paging |
| VM-14 | Batch INSERT/UPDATE/DELETE, bulk DML, flush/clear, order_inserts | implemented | `persistence/hibernate-performance` | batch statistics, correctness, persistence-context staleness |
| VM-15 | Spring transactions, propagation, self-invocation, OSIV, connections | implementation-in-review | `persistence/repository-unit-of-work` | transaction boundaries and connection lease tests |
| VM-16 | Spring Data repository API traps: findAll, findById, save, exists, projections | implemented | `persistence/repository-unit-of-work` + Spring Data lab | SQL counts, bounded reads, find/getReference behavior |
| VM-17 | QueryDSL/Specification, count queries, query plan caching and parameter binding | implemented | `persistence/specification-querydsl` | same results, SQL plan, count and pagination tests |

## P1 — оптимизация, диагностика и реални production решения

| ID | Учебна тема | Състояние | Дестинация | Критерий за готовност |
| --- | --- | --- | --- | --- |
| VM-18 | JDBC fetch size, streaming, client/server statement cache | implemented | `database/transaction-labs` | memory/round-trip measurements, driver-specific behavior |
| VM-19 | Hibernate L1/L2/query cache: invalidation, consistency, cache strategies | implemented | `persistence/hibernate-performance` + existing `spring/caching` | stale-data counterexample и hit/miss metrics |
| VM-20 | PostgreSQL vs Oracle: plans, sequences, locking, JSON, pagination | implemented | `database/sql-labs` | двуколонни dialect scripts + unsupported feature notes |
| VM-21 | SQL/ORM observability: query counts, logs, pooling, slow query, Hypersistence Utils | implemented | `persistence/jpa-performance` + `persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md` | Existing H2/PG SQL-count, batching, Hikari/plan tests mapped to diagnosis flow |
| VM-22 | JSON/ARRAY/enum mappings, time zones, converters and portable alternatives | implemented | `persistence/hibernate-performance/docs/VM-22-ADVANCED-TYPES.md` | DB round-trip + update tracking + serialization tests |
| VM-23 | Native queries, SQL functions and stored procedures | implemented | `database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md` | parameter binding, result mapping, portability tests |
| VM-24 | Upsert/MERGE, bulk operations, consistency and unique constraints | implemented | `database/sql-labs` | concurrent upsert race reproduction, dialect comparison |
| VM-25 | Schema evolution: Flyway, validation, hbm2ddl safety | implemented | `database/sql-labs` | migration and rollback-failure scenarios |
| VM-26 | Read-only routing, pool sizing, backpressure, DB throughput | implemented | `database/transaction-labs` | saturated pool, bottleneck-shift tests and metrics |

## P2 — специализирани допълнения (без излишна дълбочина в началото)

| ID | Тема | Състояние | Къде / критерий |
| --- | --- | --- | --- |
| VM-27 | Soft delete, Envers/auditing, triggers, CDC/Debezium | implemented | `persistence/hibernate-performance` + existing outbox/CDC case; consistency tests |
| VM-28 | Entity inheritance, polymorphic queries and mapping costs | implemented | `persistence/hibernate-performance`; schema/query trade-offs |
| VM-29 | Hierarchical queries, recursive fetching, SQL window-based reporting | implemented | `database/sql-labs`; correct pagination/recursion tests |
| VM-30 | Vendor-specific extensions, portability boundaries and Hibernate upgrades | implemented | `persistence/hibernate-performance`; versioned migration tests |

## Ред на изпълнение (dependency-aware)

1. **Фаза A — SQL reasoning:** VM-01→04. Това покрива SQL фундаментите преди Hibernate оптимизациите.
2. **Фаза B — transactions и state:** VM-05→10, после VM-15. Без това N+1 и connection tuning се превръщат в механично копиране на настройки.
3. **Фаза C — ефективно четене и писане:** VM-11→14, VM-16→17. Използваме съществуващите лаборатории като отправна точка.
4. **Фаза D — диагностика и database-specific performance:** VM-18→21 и VM-26, с PostgreSQL+Oracle доказателства.
5. **Фаза E — специализирани:** VM-22→25 и VM-27→30 според реални use cases.

## Общ Definition of Done за всяко VM-XX

- [ ] Оригинални публични статии на Vlad + официална документация + версионни бележки.
- [ ] **Реален production казус**; проблемът, кога се използва, кога не, печалби, загуби, алтернативи.
- [ ] Съществуваща тема се *разширява* вместо дублиране; иначе нов Maven/SQL lab на правилното място.
- [ ] README на български с `README → код`, `bad`/`good`, команди за стартиране.
- [ ] Изпълними Java/SQL integration и negative tests, или изрично обозначена концептуална бележка.
- [ ] PostgreSQL/Oracle разграничение; DB-specific claim се доказва на съответната база.
- [ ] SQL counts/locks/plans/connection metrics вместо фиктивни performance цифри.
- [ ] NotebookLM аудио prompt, практически задачи и финален decision checklist.
- [ ] Ревю на целия diff, работещи линкове, зелени релевантни тестове преди merge.

## Граници на текущия одит

Съществуващото repository и официалните три тематични индекса са проверени. Статусите са **ориентировъчна първа класификация по README**, а не построчен анализ на всички тестове или пълно преброяване на стотиците статии. `catalog.yaml` съдържа проверена първа селекция и се разширява при всяка изпълнена тема; не обявяваме '100% coverage' без реално покритие.


## #116 — first SQL extension block (2026-11-30)

[Audit](AUDIT-116.md): VM-03/04/07/18 extensions and VM-31 partitioning (P1) are implementation-in-review, nine PG17 tests. Remaining article-level triage and ORM/Spring blocks not yet completed. Original 30 merged IDs are baseline, not total article coverage.


## Phase B (#116)

[SQL inventory](SQL-INDEX-INVENTORY.md), [audit](AUDIT-116.md): extend VM-03/06/07/14/21/26/27 with six chapters. Ten PG17 tests + manual diagnostic/replica runbook. No new VM ID. VM-31 and phase A are merged via #126. Detailed source verification still ongoing.

## Acceptance gate — dialect differences

For all remaining database-dependent VM lessons compare PostgreSQL 17 vs Oracle 19c syntax and behavior, including DB/driver/Hibernate dialect where relevant. Include official sources and Oracle example/alternative or explicit no direct equivalent; label validation per engine. [Phase A/B comparison](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md). No automatic assumption of portability.

## Cross-engine navigation and acceptance rule

[DB topic index](../../../database/README.md) links each concept to its canonical lesson and detailed Oracle/PG comparison. VM-01–31 have in-topic summaries. Future extensions must add/update the local summary and relevant guide or index when material DB-specific semantics change. Oracle manual-only remains separate from automated PostgreSQL/H2 evidence.

## Phase C (#116) — advanced ORM mapping block

Existing VM-10/14/19/22/27 extended rather than creating duplicate IDs: [identity/shared key/association entity](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md), [dynamic update](../../../persistence/hibernate-performance/docs/VM-14-DYNAMIC-UPDATE.md), [natural ID cache](../../../persistence/hibernate-performance/docs/VM-19-NATURAL-ID-CACHE.md), [calculated and read models](../../../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md), [soft delete](../../../persistence/hibernate-performance/docs/VM-27-SOFT-DELETE.md). Existing module, 8 shared H2/PG17 contracts + cache test; Oracle manual. [Audit and limits](AUDIT-116.md).

## Phase D — performance extensions (#116)

[Bytecode enhancement](../../../persistence/hibernate-performance/docs/VM-09-BYTECODE-ENHANCEMENT.md), [batch/subselect fetching](../../../persistence/hibernate-performance/docs/VM-12-BATCH-SUBSELECT-FETCHING.md), [bulk optimistic locking](../../../persistence/hibernate-performance/docs/VM-14-BULK-OPTIMISTIC-LOCKING.md), [read-only entity](../../../persistence/hibernate-performance/docs/VM-15-READ-ONLY-ENTITIES.md), [plan cache and IN padding](../../../persistence/hibernate-performance/docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md). Seven H2/PG contracts, selective build-only enhancer, Oracle comparisons. Existing VM IDs reused, prior StatelessSession and batching evidence retained. See [audit](AUDIT-116.md).

## Phase E — Spring persistence (#116)

[VM-05](../../../persistence/hibernate-performance/docs/VM-05-SPRING-LAZY-CONNECTIONS.md) · [VM-26](../../../persistence/hibernate-performance/docs/VM-26-SPRING-READ-WRITE-ROUTING.md) · [VM-16](../../../persistence/hibernate-performance/docs/VM-16-EXPLICIT-REPOSITORY-EXISTS.md) · [VM-13](../../../persistence/hibernate-performance/docs/VM-13-SPRING-DATA-WINDOW-ITERATOR.md) · [VM-19](../../../persistence/hibernate-performance/docs/VM-19-REQUEST-MEMOIZATION.md) · [VM-21](../../../persistence/hibernate-performance/docs/VM-21-TRANSACTION-BOUNDARY-TESTING.md). Source inventory, actual Spring JDBC and Spring Data factory contracts; manual Oracle comparisons and exercises. See [audit](AUDIT-116.md) and [Spring inventory](SPRING-INDEX-INVENTORY.md).

## Phase F — types and key storage

[VM-22](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md), [VM-11](../../../persistence/hibernate-performance/docs/VM-11-UUID-AND-KEY-STORAGE.md), [remaining Hibernate groups](HIBERNATE-INDEX-TRIAGE.md). Same canonical VM IDs; practical tests, Oracle manual script, source-specific evidence.

## Phase G — JPA locking (#116)

[Lock modes, FORCE_INCREMENT, aggregate root and Spring Data @Lock](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [Versionless optimistic locking and fresh transaction retry](../../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md). Canonical VM-07 extended, related VM-10/14/15/16 cross-links, Oracle/PG specifics and exercises. No new Maven module.

## Phase H — VM-32 tenant isolation (#116)

[Multi-tenancy: shared tables, separate schemas/databases, RLS/VPD](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) — new independent VM ID, existing Hibernate Maven module, actual tenant-aware tests plus manual Oracle. Prerequisites VM-02 constraints, VM-05 JDBC/pool, VM-07 locks, VM-26 routing and VM-31 partitioning distinction. See [audit](AUDIT-116.md).

## Phase I — advanced query and read-model extensions

[VM-12](../../../persistence/hibernate-performance/docs/VM-12-MULTIPLE-COLLECTION-FETCH.md) · [VM-13](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md) · [VM-17](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md). Existing modules, current JPA/HQL feature boundary, Oracle/PG comparisons, H2/PG contracts. [Audit](AUDIT-116.md).

## Phase J — audit lifecycle

[VM-27 audit fields, callbacks, generators, revision history](../../../persistence/hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md). Existing module, H2/PG and Spring H2 contracts, Oracle manual comparison.

## Phase K — execution diagnostics

[VM-04/18/21](../../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) — detailed actual plan/SQL_ID/child/bind/ACS/statistics/waits and cross-engine comparison; PG17 tests + Oracle 19c manual assertions, CI pending. 140 curated records, no new VM ID.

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


## Phase AF — Hibernate inventory and Spring merge reconciliation (2026-12-01)

[Hibernate article inventory](HIBERNATE-INDEX-INVENTORY.md) enumerates 354 visible positions in 30 groups. 154 existing catalog candidates (19 exact destination confirmations, 3 exact destinations returning HTTP429, 129 title/concept candidates and 3 historically partial candidates), 42 newly resolved article destinations, 157 still unresolved positions, one duplicate alias. A visible JSON tree label resolves to the existing EAV source VM-SRC-178; the JSONB parameter error and query parameter guide share one destination. Existing catalog remains at 257 unique sources and 32 VM IDs; no unreviewed sources added to the catalog. All basic types, JSON and arrays destinations are resolved, with the three prior 429 retries recorded separately. Equality/association candidates still need exact-link reconciliation where not explicitly confirmed. This is inventory coverage, not content or full canonical URL coverage. Direct HTML and WP API retrieval unavailable; web link target limit means more index entries must be resolved individually. Next: AG1 typed parameters, advanced domain/JSON/array/temporal mapping with version-specific current Hibernate contracts and PostgreSQL runtime plus Oracle manual comparisons; then associations/generators, internals, advanced performance, caching, locking and final reconciliation. No new runtime tests or production dependencies in this documentation-only phase. #116 remains open.


## Phase AG1a — Domain values, JSON collections, SQL ARRAY and native binding (2026-12-01)

#157 merged after Verify passed. [Chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [7 PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-DOMAIN-TYPE-BINDING.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-DOMAIN-TYPE-BINDING.md) · [Hibernate inventory](HIBERNATE-INDEX-INVENTORY.md). Five public original articles' selected sections inspected (VM-SRC-181/182 refreshed after previous HTTP429, VM-SRC-258–260 new); native parameter article VM-SRC-261 and custom enum article VM-SRC-103 still partial after direct HTTP429. JPA 3.2 EnumeratedValue, built-in Hibernate 7.4 JSON/ARRAY, NativeQuery typed bind API, PG17 and Oracle19c official docs checked. Isolated PG17 fixture: physical JSONB vs array types; in-place Map/List JSON changes with dynamic/versioned SQL; equal replacement no-op; basic List/Integer[] mutation and null/empty; stable enum code and HQL parameter; native varchar-vs-jsonb negative/positive controls and invalid JSON rollback. Seven intended tests and mandatory report guard; CI pending. No new dependency, production entity, native named enum, custom Type/POJO bind, Hypersistence Utils runtime, Oracle runtime or plan/benchmark claim. 261 unique catalog records, 32 VM IDs. 354 Hibernate visible positions retained; 5 EXTENDED_PENDING_CI, 1 new PARTIAL_SOURCE, 157 INDEXED_ONLY. Further AG1b: remaining type/temporal/advanced JSON articles and gaps, then AG2 mapping. Keep #116 open.
