# High-Performance SQL — Vlad Mihalcea, VM-01 → VM-04

## SQL на PostgreSQL и Oracle

[SQL fundamentals, types, constraints и migrations](docs/VM-20-SQL-TYPES-CONSTRAINTS.md) · [Advanced SQL comparisons](docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md) · [Transactions and locking](../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). В основните VM глави има директна DB справка. Oracle SQL скриптовете са manual-only до реално изпълнение.


**Изпълним учебен блок**, Java 25 + JDBC + JUnit + H2 (бързи логически тестове) + истински PostgreSQL 17 чрез Testcontainers. Оригинални SQL/Java примери и наша документация; не е копие на статия или платен курс.

## 1. Реалният казус

Екран „Клиенти с платени поръчки“ показва **един клиент два пъти**, а месечен отчет **пропуска клиентите без продажби**. Колега добавя индекс на `purchase_order.status`, но бавният отчет не се подобрява. Имаме три различни проблема:

1. **SQL correctness**: `JOIN` умножава редовете, докато `EXISTS` проверява съществуване.
2. **Data integrity**: невалидни записи и счупени външни ключове трябва да бъдат спрени от самата база.
3. **Performance**: индексът не е „ускорител по подразбиране“, а избор на cost-based optimizer, зависещ от селективност, статистики и shape на заявката.

Цел: да разберем **точната семантика на SQL преди да оптимизираме SQL**, като докажем поведението с тестове и реален query plan.

## 2. Четири свързани, но самостоятелни урока

| Урок | Реален въпрос | Доказателство |
| --- | --- | --- |
| [VM-01 — SQL semantics, NULL, JOIN и EXISTS](docs/VM-01-SQL-SEMANTICS.md) | Защо отчетът дублира или губи клиенти? | H2 + реален PG тест |
| [VM-02 — релационен модел и ограничения](docs/VM-02-RELATIONAL-CONSTRAINTS.md) | Защо Java validation не стига? | Negative constraint tests, PostgreSQL SQLSTATE |
| [VM-03 — CTE, recursive CTE и window functions](docs/VM-03-CTE-WINDOWS.md) | Как да намерим най-добрия клиент по регион и йерархия? | Детерминистичен ROW_NUMBER, рекурсия |
| [VM-20 — Oracle срещу PostgreSQL: SQL semantics, portability и plans](docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md) | Какво точно се променя при миграция? | 4 real PostgreSQL tests + ръчен Oracle 19c SQL |
| [VM-04 — индекси, селективност и plans](docs/VM-04-INDEXES-AND-PLANS.md) | Защо създаденият индекс понякога не се използва? | PostgreSQL 20 000 записа, JSON EXPLAIN ANALYZE |
| [Упражнения и диагностика](EXERCISES.md) | Можеш ли да обясниш и докажеш избора? | Възпроизводими задачи |
| [NotebookLM аудио урок](NOTEBOOKLM-PROMPT.md) | Дълбоко разбиране при слушане | Сценарии и проверяващи въпроси |

## 3. Кратък mental model

~~~text
HTTP/JDBC -> SQL query -> relational semantics -> result cardinality
                        -> DB constraints -> valid persisted state
                        -> optimizer + stats + indexes -> execution plan
~~~

**Correctness преди speed:** бърза грешна заявка остава грешна заявка.

## VM-23 — Native SQL и database functions

[VM-23 Native SQL/procedures](docs/VM-23-NATIVE-SQL-PROCEDURES.md) свързва [4 PostgreSQL integration tests](src/test/java/bg/hristomanov/education/sql/PostgresNativeSqlIT.java) с JDBC binding, типизирани result models, функция и constraints. PostgreSQL SQL function не е еквивалент на portable PL/SQL stored procedure.

## VM-24/25 — atomic UPSERT и версия на schema

- [VM-24 — PostgreSQL UPSERT + Oracle MERGE differences](docs/VM-24-ATOMIC-UPSERT.md) — [concurrent PostgreSQL tests](src/test/java/bg/hristomanov/education/sql/PostgresUpsertLabIT.java) и [Oracle manual SQL](sql/oracle/vm24-merge.sql).
- [VM-25 — Flyway migrations/validation](docs/VM-25-FLYWAY-MIGRATIONS.md) — [real PostgreSQL tests](src/test/java/bg/hristomanov/education/sql/PostgresFlywayMigrationIT.java), [V1](src/test/resources/vm25/sql/V1__create_vm25_account.sql) и [V2](src/test/resources/vm25/sql/V2__add_active_flag.sql).
- [NotebookLM аудио урок](VM-24-25-NOTEBOOKLM-PROMPT.md) и [практически упражнения](EXERCISES.md).

## VM-29 — Cycle-safe recursive SQL и window ranking

- [VM-29 — recursive CTE, bounded depth, path cycle detection, RANK vs ROW_NUMBER](docs/VM-29-HIERARCHICAL-ANALYTICS.md)
- [PostgreSQL JDBC reader](src/main/java/bg/hristomanov/education/sql/PostgresHierarchyReader.java), [3 real PostgreSQL tests](src/test/java/bg/hristomanov/education/sql/PostgresHierarchyAnalyticsIT.java), [Oracle 19c manual comparison](sql/oracle/vm29-hierarchy.sql)

## 4. README → код

| Какво гледаме | Production-like код / SQL | Доказателство |
| --- | --- | --- |
| `EXISTS` вместо дублиращ JOIN | [SqlReadRepository](src/main/java/bg/hristomanov/education/sql/SqlReadRepository.java) | [H2SqlSemanticsTest](src/test/java/bg/hristomanov/education/sql/H2SqlSemanticsTest.java) |
| Constraints и relationship-и | [schema.sql](src/main/resources/sql/postgresql/schema.sql) и [seed.sql](src/main/resources/sql/postgresql/seed.sql) | [H2](src/test/java/bg/hristomanov/education/sql/H2SqlSemanticsTest.java) и [PostgreSQL](src/test/java/bg/hristomanov/education/sql/PostgresSqlLabIT.java) |
| `ROW_NUMBER` / recursive CTE | [SqlReadRepository](src/main/java/bg/hristomanov/education/sql/SqlReadRepository.java) | [H2SqlSemanticsTest](src/test/java/bg/hristomanov/education/sql/H2SqlSemanticsTest.java) |
| Skew / индекс / optimizer | [performance.sql](src/main/resources/sql/postgresql/performance.sql) + [manual-explain.sql](sql/postgresql/manual-explain.sql) | [PostgresSqlLabIT](src/test/java/bg/hristomanov/education/sql/PostgresSqlLabIT.java) |
| VM-20 portable vs vendor-specific SQL | [PostgreSQL examples](sql/postgresql/vm20-dialect-lab.sql) · [Oracle manual](sql/oracle/vm20-dialect-lab.sql) | [PostgresSqlLabIT](src/test/java/bg/hristomanov/education/sql/PostgresSqlLabIT.java) (PG only) |
| Oracle диалект и manual validation | [Oracle DDL](sql/oracle/schema.sql), [Oracle report & plan](sql/oracle/reports-and-plan.sql) | Самостоятелна лаборатория; **не е автоматизирано тествана срещу Oracle** |

## 5. Стартиране

От корена на Education, в IntelliJ с настроен JDK 25:

~~~bash
# Бързи тестове без Docker; H2 проверява логика, НЕ PostgreSQL optimizer.
mvn -pl database/sql-labs test

# Пълни реални PostgreSQL тестове (изисква работещ Docker/compatible container runtime).
mvn -pl database/sql-labs -Ppostgres-integration verify
~~~

**Важна граница:** бързите тестове не се използват за доказателство на planner, locks, MVCC или Oracle особености. `PostgresSqlLabIT` се изпълнява от [таргетиран CI workflow](../../.github/workflows/vlad-sql-labs.yml), а не от общия Maven реактор. `mvn verify` без профил не стартира този IT.

За ръчна лаборатория можеш да стартираш PostgreSQL 17 (локално/контейнер), да изпълниш последователно [schema.sql](src/main/resources/sql/postgresql/schema.sql), [seed.sql](src/main/resources/sql/postgresql/seed.sql), [performance.sql](src/main/resources/sql/postgresql/performance.sql) и [manual-explain.sql](sql/postgresql/manual-explain.sql) през DataGrip/psql.

**Не изпълнявай seed/performance SQL върху production база.** Скриптовете създават специални учебни таблици и 20 000 допълнителни реда.

## 6. Къде в нашия Education стои този блок

- [VM roadmap и източници](../../docs/sources/vlad-mihalcea/README.md) → системна програма, не 30 статии едно към едно.
- [QueryDSL / Specification](../../persistence/specification-querydsl/README.md) → динамичните Java predicates трябва да се оценяват по **реалния SQL и plan**.
- [JPA performance](../../persistence/jpa-performance/README.md) → ORM добавя fetch plans, N+1 и transaction/connection lifecycle върху същата SQL основа.
- [Repository / Unit of Work](../../persistence/repository-unit-of-work/README.md) → entity lifecycle не замества DB integrity и isolation.

## VM-20 Oracle/PostgreSQL comparison

- [Съпоставени бизнес примери, version matrix, decision contract и негативни проверки](docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md).
- [Ръчен PostgreSQL SQL](sql/postgresql/vm20-dialect-lab.sql) и [ръчен Oracle 19c SQL](sql/oracle/vm20-dialect-lab.sql).
- [NotebookLM аудио материал](NOTEBOOKLM-VM20.md).

## 7. Изходен checklist

- Доказах ли exact row cardinality и поведението при `NULL`?
- Има ли DB constraints, а не само validation в service слоя?
- Избрах ли `EXISTS`, когато ми трябва само наличието на дъщерен запис?
- При ranking дефинирах ли deterministic tie-breaker?
- Кой е реалният DB engine/version? Има ли `EXPLAIN (ANALYZE, BUFFERS)`, статистики и сравнение на редове?
- Не твърдя ли недоказано „индексът винаги е по-бърз“?

## Оригинални източници

- Vlad Mihalcea: [SQL tutorials](https://vladmihalcea.com/tutorials/sql/), [SQL EXISTS](https://vladmihalcea.com/sql-exists/), [Index Selectivity](https://vladmihalcea.com/index-selectivity/).
- [Оригинален GitHub с примери на Vlad](https://github.com/vladmihalcea/high-performance-java-persistence).
- [PostgreSQL 17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html), [planner/EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html).
- [Oracle 19c DBMS_XPLAN](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_XPLAN.html).

**Състояние:** VM-01–04 са мърджнати след успешни PostgreSQL tests; VM-20 остава `implementation-in-review` до CI/ревю. Oracle examples са ръчни и не са Oracle CI evidence; никой урок не се счита за лично усвоен без диагностика.

## P1 — #116 SQL source audit, first implementation block

- [VM-03: LATERAL and required/allowed sets](docs/VM-03-ADVANCED-RELATIONAL-QUERIES.md).
- [VM-04: index methods, partial/expression/covering indexes and HOT](docs/VM-04-ADVANCED-INDEXES-HOT.md).
- [VM-07: advisory locks](docs/VM-07-POSTGRESQL-ADVISORY-LOCKS.md).
- [VM-18: generic/custom plan cache](docs/VM-18-POSTGRESQL-PLAN-CACHE.md).
- [VM-31: declarative table partitioning and pruning](docs/VM-31-TABLE-PARTITIONING.md).

[9 PostgreSQL integration tests](src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java) · [Exercises](EXERCISES-ADVANCED-SQL.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-SQL.md) · [Source audit](../../docs/sources/vlad-mihalcea/AUDIT-116.md). Existing `postgres-integration` profile; independent CI guards against skipped tests. No benchmark or Oracle runtime claims.

## P1 — #116 SQL source audit, second implementation block

- [VM-03 — join algorithms, ANY/ALL, percentiles, pivot](docs/VM-03-JOIN-ALGORITHMS-ANALYTICS.md).
- [VM-06 — write skew / SSI / triggers](docs/VM-06-WRITE-SKEW-TRIGGERS.md).
- [VM-07 — FK indexes and row lock strength](docs/VM-07-FOREIGN-KEY-LOCKING.md).
- [VM-14 — JDBC batch rewriting](docs/VM-14-JDBC-BATCH-REWRITE.md).
- [VM-27 — transactional audit triggers](docs/VM-27-POSTGRESQL-AUDIT-TRIGGERS.md).
- [VM-21/26 — diagnostics, tuning and replicas](docs/VM-21-POSTGRESQL-DIAGNOSTICS-EXTENSION.md) (manual/architecture runbook).

[10 new PG17 integration tests](src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) · [Exercises](EXERCISES-SQL-CORRECTNESS.md) · [NotebookLM](NOTEBOOKLM-SQL-CORRECTNESS.md). No new Maven dependencies or modules. Dedicated SQL CI requires all test methods. First SQL block (VM-31 and extensions) merged in PR #126.

## Oracle 19c — advanced SQL comparison (both #116 blocks)

[VM-20 advanced PostgreSQL ↔ Oracle](docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md) explains the same concepts across both dialects: SQL/analytics, execution plans, HOT vs undo/PCTFREE, indexes, cursor sharing, isolation, row/user locks, JDBC batching, partitioning and audit/diagnostics/replication. [Manual Oracle SQL examples and assertions](sql/oracle/vm116-advanced-sql.sql) are not executed in CI. The comparison links to all Phase A/B chapters; actual Oracle validation requires a real Oracle 19c test schema.

## Database isolation — multi-tenancy

Shared schema constraints, PG RLS, Oracle VPD manual; избери физически/логически модел според security и operations. [VM-32 — Multi-tenancy](../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.

## Advanced HQL/JPQL translation and native SQL

[Практическо надграждане](../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.

## Phase K — Oracle execution diagnostics (VM-04/18/21)

[Oracle/PG actual plans, child cursors, skew, waits and statistics](docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) · [Oracle19c manual lab](sql/oracle/vm116-execution-diagnostics.sql) · [PG17 manual companion](sql/postgresql/vm116-execution-diagnostics.sql) · [3 PG17 integration tests](src/test/java/bg/hristomanov/education/sql/PostgresExecutionDiagnosticsIT.java) · [Exercises](EXERCISES-ORACLE-DIAGNOSTICS.md) · [NotebookLM](NOTEBOOKLM-ORACLE-DIAGNOSTICS.md). No Oracle runtime claim; PG assertions check result/cardinality/loops, not fixed optimizer operator or performance.

## Phase M — Stored routines (VM-23)

[PG17 / Oracle19c routine and JDBC/JPA comparison](docs/VM-23-STORED-ROUTINES-JDBC.md) · [7 PG17 JDBC contracts](src/test/java/bg/hristomanov/education/sql/PostgresStoredRoutinesIT.java) · [2 PG17 ORM contracts](../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresRoutinePersistenceIT.java) · [Oracle19c package and manual assertions](sql/oracle/vm116-stored-routines.sql) · [Exercises](EXERCISES-STORED-ROUTINES.md) · [NotebookLM](NOTEBOOKLM-STORED-ROUTINES.md). No new dependencies, no Oracle runtime or jOOQ integration claim.

## Phase O — Advanced pagination and correct counts

[VM-03/04/13/17](docs/VM-13-ADVANCED-PAGINATION.md) · [8 real PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresPaginationIT.java) · [Oracle19c manual lab](sql/oracle/vm116-advanced-pagination.sql) · [Exercises](EXERCISES-ADVANCED-PAGINATION.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-PAGINATION.md). Top-N/ties, composite seek, nullable and mixed sort, backwards traversal, concurrent insert/delete/mutable keys, deep OFFSET actual row-source evidence, parent/group counts and statement vs transaction snapshots. No Oracle execution or benchmark.

## Phase P — Advanced JSON and relational integration

[VM-22/23/04](docs/VM-22-23-ADVANCED-JSON.md) · [7 PG17 JDBC contracts](src/test/java/bg/hristomanov/education/sql/PostgresJsonRelationalIT.java) · [3 PG17 Hibernate contracts](../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresJsonMappingIT.java) · [Oracle19c manual lab](sql/oracle/vm116-advanced-json.sql) · [Exercises](EXERCISES-ADVANCED-JSON.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-JSON.md). Storage/duplicate keys, scalar and table extraction, null/error contracts, expression/GIN indexes, domain validation, versioned backfill, DB-relative patch vs stale writes, typed Hibernate JSON. No Oracle execution or benchmark.

## Phase Q — Change Data Capture and synchronization

[VM-27 CDC](docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) · [Operational runbook](docs/VM-27-CDC-OPERATIONS-RUNBOOK.md) · [8 real PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresCdcIT.java) · [Oracle19c manual audit/outbox SQL](sql/oracle/vm116-cdc-audit.sql) · [Exercises](EXERCISES-CDC.md) · [NotebookLM](NOTEBOOKLM-CDC.md). Non-streaming test_decoding, temporary logical slots, commit/rollback, replica identity, peek/get, late commit, full-state versioned sink replay and audit actor. CI required; no Debezium/Kafka end-to-end or Oracle runtime claim.

## Phase R — Advanced UPSERT, MERGE and bulk import/export

[VM-14/23/24/25](docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) · [8 real PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresBulkImportIT.java) · [Oracle19c manual SQL](sql/oracle/vm116-upsert-bulk-import.sql) · [Exercises](EXERCISES-BULK-IMPORT.md) · [NotebookLM](NOTEBOOKLM-BULK-IMPORT.md). Guarded revisions, duplicate source cardinality, PG17 MERGE RETURNING and scoped delete, actual concurrent absent-key wait, client COPY CSV semantics/errors, stage/dedupe/receipt/rollback, Oracle FORALL and loader differences. No Oracle execution or benchmark.

## Phase S — Advanced relational semantics and report cardinality

[VM-01/03](docs/VM-01-03-RELATIONAL-CARDINALITY.md) · [8 real PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresRelationalCardinalityIT.java) · [Oracle19c manual SQL](sql/oracle/vm116-relational-cardinality.sql) · [Exercises](EXERCISES-RELATIONAL-CARDINALITY.md) · [NotebookLM](NOTEBOOKLM-RELATIONAL-CARDINALITY.md). Composite-key joins, CROSS grid, USING/NATURAL, FULL reconciliation, independent child fanout, scalar and chained LATERAL/APPLY, unqualified outer reference, NOT IN/EXISTS, window-derived counter rate and sampling. No Oracle execution or benchmark.

## Phase T — Advanced database modeling and integrity

[VM-02/07/10/11/25/28](docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) · [8 real PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresDataIntegrityIT.java) · [Oracle19c manual SQL](sql/oracle/vm116-modeling-integrity.sql) · [Exercises](EXERCISES-MODELING-INTEGRITY.md) · [NotebookLM](NOTEBOOKLM-MODELING-INTEGRITY.md). One-to-one constraints and optionality, composite FK null matching, ownership and cascades, SINGLE_TABLE CHECK and JOINED subtype limits, deferred unique/commit, NOT VALID vs ENABLE NOVALIDATE, FK index coverage. No new dependencies, Oracle runtime or benchmark.

## Phase U — Database integration testing and CI isolation

[VM-21/25](docs/VM-21-DATABASE-INTEGRATION-TESTING.md) · [6 PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresIntegrationIsolationIT.java) · [Oracle19c manual JDBC harness](manual/oracle/OracleIntegrationBoundaryLab.java) · [Exercises](EXERCISES-DATABASE-INTEGRATION-TESTING.md) · [NotebookLM](NOTEBOOKLM-DATABASE-INTEGRATION-TESTING.md). Target metadata, owned schemas, independent commit, temporary table lifecycle, legacy Flyway upgrade/failure, H2 Oracle-mode comparison. Same six contracts run on default storage and opt-in tmpfs with report guards; no speedup, durability or Oracle runtime claim.

## Phase V — Database monitoring and incident diagnosis (VM-21/26)
[Runbook](docs/VM-21-DATABASE-MONITORING.md) · [PG SQL](sql/postgresql/vm116-monitoring.sql) · [Oracle19c manual SQL](sql/oracle/vm116-monitoring.sql) · [4 real PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresMonitoringIT.java) · [Exercises](EXERCISES-DATABASE-MONITORING.md) · [NotebookLM](NOTEBOOKLM-DATABASE-MONITORING.md). No new VM ID, dependency, Oracle runtime or benchmark. CI pending.

## Phase W — Distributed SQL / 2PC
[System Design distributed SQL](../../system-design/08-DISTRIBUTED-SQL.md) · [3 PG17 prepared participant tests](src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java) · [manual YugabyteDB and Oracle19c lab](../../system-design/DISTRIBUTED-SQL-LAB.md). Dedicated disposable PG container; no cross-server coordinator, consensus, YB or Oracle runtime proof. CI pending.

## Phase X — deep nested SQL projections, storage layout and XID
[VM-13 extension](docs/VM-13-NESTED-SQL-AND-IDENTITY.md) · [6 PG17 contracts](src/test/java/bg/hristomanov/education/sql/PostgresNestedReadAndIdentityIT.java) · [Oracle manual SQL](sql/oracle/vm116-nested-sql-identity.sql) · [Exercises](EXERCISES-NESTED-SQL-IDENTITY.md) · [NotebookLM](NOTEBOOKLM-NESTED-SQL-IDENTITY.md). Full tenant key, child-of-child aggregation, root paging, XID allocation/rollback, CLUSTER metadata; no new dependencies or jOOQ/Oracle runtime claim. CI pending.

## Production vector retrieval extension

[VS-01–10](../../ai/retrieval/vector-search/README.md) — constrained vector/SQL/spatial search, actual PostgreSQL pgvector/PostGIS and Hibernate Vector, lifecycle CAS, authorized retrieval and Phoenix evidence; Oracle 23ai/26ai opt-in, 19c distinctions. Existing material remains canonical for its own contracts.
