# VM-21 — Production SQL/ORM observability: Hibernate, JDBC pool и DB execution plans

### Бърза справка: PostgreSQL и Oracle

Hibernate query count и Hikari metrics са общи. PG pg_stat_statements/EXPLAIN ANALYZE/pg_locks vs Oracle V$SQL/V$SESSION/V$LOCK/DBMS_XPLAN.DISPLAY_CURSOR с actual row-source statistics. Не сравнявай engine cost numbers директно; Oracle AWR/ASH/SQL Monitor зависят от права/лиценз. За correlation reset-вай session module/action при pooled connections.

[Подробно сравнение, примери и доказателства](../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#diagnostics) · [Индекс по DB теми](../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

> Надграждане, което **преизползва вече работещите tests**, вместо да копира N+1/locking лабораториите. Java 25, Spring Boot 4.x, Hibernate 7.x, PostgreSQL 17; Oracle сравнението е manual. Няма фиктивни benchmark стойности.

## 1. Реалният казус

След release даден endpoint става бавен при натоварване. В log се вижда „само една SQL заявка“, но Hikari pending connections растат. Сляпо добавяме индекс или по-голям pool и проблемът остава. Трябва да установим **къде точно е чакането**: API → Spring transaction → JDBC checkout → ORM SQL fanout → DB parse/plan/execute → locks → network → serialization.

**SQL log alone is not enough.** Той не показва дали connection-ът е бил заеман по време на remote HTTP call, нито дали DB е чакала lock или CPU.

## 2. Диагностичен flow

```text
HTTP p95/p99 elevated?
    |
    +-- Hikari pending / connection acquire time elevated?
    |       +-- active connections + lease duration + transaction span
    |       +-- SQL -> external HTTP -> SQL? OSIV / lazy checkout?
    |
    +-- JDBC statements per request elevated?
    |       +-- N+1, eager relationships, serialization outside service
    |       +-- compare fetch-join / EntityGraph / DTO projection
    |
    +-- SQL execution time elevated?
            +-- real query + bind shape + cardinality + actual DB plan
            +-- index selectivity, statistics, lock wait, CPU, I/O
```

Едновременно наблюдавай **throughput** и **error rate**, иначе оптимизацията на една метрика може да влоши останалите.

## 3. Коректни измервания и граници

| Сигнал | Какво доказва | Какво НЕ доказва |
|---|---|---|
| Hibernate `Statistics.getPrepareStatementCount()` | Брой Hibernate prepared statements в наблюдавания scope | Брой wire packets, DB round-trips или физически executions при batching |
| Hibernate `StatementInspector` | Генерирания SQL текст и query shape | Bind values, runtime plan или query latency |
| `SessionEventListener.jdbcExecuteBatchStart` | Hibernate batch execution event | Точен batch packet count, latency или inserted-row count |
| Hikari `active/idle/pending` | Pool pressure / checkout availability | DB CPU, lock contention или correctness |
| PostgreSQL `EXPLAIN (ANALYZE, BUFFERS)` | Real executor plan, actual/estimated rows и buffers за конкретната заявка | End-to-end HTTP p99 при production load |
| DB lock & wait views | Waiting sessions/locks | Автоматично кой application use case е причинил проблема без correlation |

**Обхватът е решаващ:** Hibernate statistics може да е factory-wide; ако тестове/requests работят паралелно, броят не принадлежи непременно само на един user request. Използвай изолирани fixtures, trace IDs, безопасни sampled spans и ясно означен measurement window.

## 4. Bad → Good

**Bad:** виждаме 25 SQL lines в log и заключаваме „25 DB round trips“; или увеличаваме Hikari `maximumPoolSize` от 10 на 100, без да разбираме DB concurrency и задържането на connections.

**Good:** измерваме независимо:
1. **SQL count и fetch plan** върху фиксирана fixture, с чист persistence context.
2. **Batch events** вместо да броим само SQL логовете.
3. **Connection lease / pending** при възпроизводим pool exhaustion.
4. **DB execution plan** с real bind shape, статистики и примерна cardinality.
5. **Request traces** за correlation със service и DB spans, без да записваме чувствителни стойности.

## 5. README → реален код и тестове

| Диагностичен въпрос | Доказателство |
|---|---|
| N+1: 6 statements срещу 1 с JOIN FETCH/EntityGraph | [HibernatePerformanceTest](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) — `naiveLazyToOneProducesNPlusOneWhileFetchJoinAndEntityGraphUseOneSql` |
| Реален PostgreSQL N+1: 5 срещу 1 | [PostgresHibernatePerformanceIT](src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) |
| Hibernate executeBatch events | [HibernatePerformanceTest](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) и PostgreSQL IT |
| SQL shape + bounded collection pagination | [SqlCaptureInspector](src/test/java/bg/hristomanov/education/hperf/SqlCaptureInspector.java) и `hibernate74UsesBoundedNestedFetchAndTwoPhasePageReturnsSameParents` |
| Pool occupied with zero SQL | [ConnectionLeaseTest](../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/ConnectionLeaseTest.java) |
| Skewed data, actual PostgreSQL plan (1%/99%) | [PostgresSqlLabIT](../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresSqlLabIT.java) и [manual EXPLAIN](../../database/sql-labs/sql/postgresql/manual-explain.sql) |
| Isolation/deadlock and SQLSTATE | [PostgresTransactionLabIT](../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java) |

Започни с тези тестове; ако предстои production диагностика, добави correlation/observability върху app конкретния endpoint, а не върху всяка entity getter операция.

## 6. Hypersistence: кога инструментът помага

- **Hypersistence Utils** е open-source библиотека с utility types и решения, не универсална магическа performance оптимизация. Включвай конкретна dependency **само при действителна необходимост**, с версия съвместима с текущия Hibernate.
- **Hypersistence Optimizer** е отделен продукт за откриване на persistence/mapping проблеми. Автоматичните предупреждения са **hypothesis generator**, не заместител на SQL plan/DB counters или load testing. Не изискваме платен инструмент, за да работят нашите лаборатории.

## 7. Decision contract

| Въпрос | Решение |
|---|---|
| Проблем | Не знаем дали bottleneck е ORM, connection pool, DB plan или lock |
| Кога | Slow endpoints, regression след release, DB bottleneck и code review |
| Кога НЕ | Не активирай шумен SQL/bind logging и full statistics навсякъде в production без privacy/perf контрол |
| Печалба | Evidence-driven diagnosis, по-малко random tuning |
| Загуба | Overhead, metrics cardinality, log volume, риск от PII/bind leakage |
| По-проста алтернатива | Targeted reproduction + SQL plan при единична известна бавна заявка |
| Доказателство | Съществуващи изолирани JPA, Hikari и PostgreSQL тестове (линкове горе) |

## 8. Практическа процедура

```bash
# Fast ORM statements and batching proof
mvn -pl persistence/hibernate-performance test

# Real DB plan + real Hibernate SQL/Batch evidence (Docker)
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
mvn -pl database/sql-labs -Ppostgres-integration verify

# Hikari pool, MVCC/locks
mvn -pl database/transaction-labs -Ppostgres-integration verify
```

Production troubleshooting checklist: incident timeframe, exact endpoint, DB vendor/version, query fingerprint, bind parameter **types/shape** (не secrets), request ID/trace, pool active/pending/usage, SQL count, transaction duration, DB wait event, actual plan и suspected alternative. Прави една промяна наведнъж, пази baseline и докажи regression protection в тест.

## 9. PostgreSQL / Oracle

PostgreSQL: `pg_stat_statements` (ако е активиран), `pg_stat_activity`, `pg_locks`, `EXPLAIN (ANALYZE, BUFFERS)`. Oracle: `V$SQL`, `V$SESSION`, `DBMS_XPLAN.DISPLAY_CURSOR`, AWR/ASH при подходящ license/privileges. **Не пренасяй метрики и функции 1:1** и не предполагай, че Oracle diagnostics са без лиценз/права. В този проект Oracle evidence е само ръчно описано, не автоматично потвърдено.

## 10. Какво научихме

SQL count ≠ DB round-trips ≠ pool occupancy ≠ latency. Hibernate може да е източник на много SQL, но може и една DB заявка да е бавна заради план/locks. Доказателството е **съвкупност** от независими сигнали, събрани за една и съща операция.

## Оригинални източници

- Vlad Mihalcea: [Hibernate articles](https://vladmihalcea.com/tutorials/hibernate/), [Detecting N+1 during testing](https://vladmihalcea.com/how-to-detect-the-n-plus-one-query-problem-during-testing/), [Connection pool sizing](https://vladmihalcea.com/optimal-connection-pool-size/).
- [Hibernate ORM User Guide — statistics](https://docs.hibernate.org/orm/7.4/userguide/html_single/#statistics).
- [PostgreSQL 17 monitoring](https://www.postgresql.org/docs/17/monitoring-stats.html), [EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html).
- [Hypersistence Utils GitHub](https://github.com/vladmihalcea/hypersistence-utils).
- [Oracle 19c DBMS_XPLAN](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_XPLAN.html).


Продължение: [PostgreSQL diagnostic/tuning extension](../../database/sql-labs/docs/VM-21-POSTGRESQL-DIAGNOSTICS-EXTENSION.md) — #116, explicit evidence and limitations.

## Практическо надграждане — Advanced Performance

[ORM interpretation cache counters vs database plans](docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md) — актуални Hibernate 7.4 примери, H2/PG test contracts, Oracle19c сравнение и граници на доказателството.

## Практическо надграждане — Spring Persistence

[Real transaction boundary testing and fixture cleanup](docs/VM-21-TRANSACTION-BOUNDARY-TESTING.md) — актуален Spring Data/JDBC contract, H2/PG test contracts and Oracle19c comparison where applicable.

## Практическо надграждане — Oracle execution diagnostics

[VM-04/18/21 Oracle19c actual plans and PG17 comparison](../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) — exact child cursor, stats, bind skew, wait analysis, safe Hibernate hint, manual Oracle and executable PostgreSQL evidence.

## SQL preparation vs execution and cursor pressure

[VM-18](../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) — SQL log/StatementInspector boundaries, scoped source attribution, PG protocol-created names, Oracle parse/cursor diagnostics and driver caches. No assumption that preparation logs count batch execution or wire round trips.

## Database integration test evidence and CI

[VM-21/25 integration testing](../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) distinguishes mock/H2/real DB/system evidence, schema and context lifecycle, migration failures, actual settings and tmpfs. The real PG contracts and Oracle19c manual JDBC harness extend the existing test-boundary lesson; no production benchmark.

## Database monitoring — live waits and interval diagnostics (VM-21/26)

[Practical PostgreSQL 17 / Oracle 19c runbook](../../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md) — blocker graph, SQL counter deltas, CPU/I/O/memory, timeout boundaries, Hikari metrics and Oracle licensing. Oracle manual-only; PG integration tests await CI.

## Safe diagnostics endpoint and scoped transaction logging

[VM-21 Safe diagnostics](../../spring/boot4/07-SAFE-DIAGNOSTICS-AND-LOCAL-INTEGRATION.md) adds real Actuator/Security MVC evidence and [four PG17 MDC tests](src/test/java/bg/hristomanov/education/observabilitycontracts/PostgresTransactionMdcIT.java): operation vs physical XID, explicit nonallocating sample, REQUIRES_NEW scope restoration, worker cleanup after failure. The original MDC article was directly accessible on recheck. Oracle19c PL/SQL/JDBC diagnostic is manual-only. No global session listener, optimizer runtime or log-export proof.

## AI1a — query controls: hints, inspector and cancellation

### Different layers, different promises

| Control | Meaning |
| --- | --- |
| jakarta.persistence.query.timeout | JPA timeout hint in milliseconds, not a hard end-to-end deadline |
| org.hibernate.timeout / setTimeout(int) | Hibernate timeout in seconds |
| JDBC Statement.setQueryTimeout | Driver statement execution timeout in seconds; cancellation depends on driver/server |
| PostgreSQL statement_timeout | Server-side statement duration bound; set LOCAL inside a transaction for a scoped experiment |
| PostgreSQL lock_timeout | Time spent waiting to acquire a lock, not the whole query |
| Transaction timeout | Transaction-level budget; integration may propagate remaining budget to individual statements |
| Pool connectionTimeout / JDBC socket or read timeout | Acquisition wait / network read concerns, not a SQL execution guarantee |

JPA timeout is a hint, with different units from Hibernate and JDBC; do not promise arbitrary millisecond accuracy after conversion to JDBC seconds. The 2019 source uses javax.persistence names and historical QueryHints constants; use current jakarta.persistence.query.timeout, HibernateHints and SpecHints or typed query methods where available. Query cache, read-only mode, fetch size, fetch graphs and plan cache are different controls and already have separate VM lessons. Provider hints are not Oracle optimizer hints. For actual DB hints see [VM-21 actual plans](../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md).

### Session-scoped StatementInspector

The API receives SQL before JDBC statement preparation. In the test a dedicated session inspector returns null (keep original SQL), captures two parameterized statements and verifies distinct returned IDs with equal SQL shapes; the factory inspector remains in effect for the next ordinary session. A shared factory inspector must be thread-safe; a test-local list is not a production logging strategy. It does not see JDBC bind values or prove execution count, elapsed time or wire round trips. Do not remove arbitrary SQL comments with a broad regex: Oracle optimizer hints use comment syntax and text literals may contain comment-like sequences. If adding diagnostics, use a small allowlisted operation tag, no IDs, secrets, request values or untrusted SQL rewriting. Per-request SQL comments may fragment statement/cursor reuse. No global setting changed.

### Timeout and rollback: PostgreSQL17 vs Oracle19c

The PG-only test performs a disposable transaction insert, then executes a bounded synthetic pg_sleep query through the JPA timeout hint; a second transaction uses SET LOCAL statement_timeout. Both must fail with SQLSTATE 57014, the transaction helper rolls back, and a fresh transaction verifies no inserted row and a working SELECT. No precise timing assertion. A canceled statement in a PostgreSQL explicit transaction normally leaves it failed until rollback (or a suitable savepoint recovery at JDBC level). Do not catch and continue a Hibernate unit of work as if nothing happened. SQLSTATE alone does not distinguish user cancel from server timeout; the test isolates the chosen control in each transaction. This is not proof of pool replacement, network-failure handling or hard response deadlines.

Oracle 19c Thin JDBC setQueryTimeout uses cancellation and the driver/network/server must cooperate; timeout is not precise and does not guarantee thread unblocking under a broken connection. Ordinary statement cancellation typically rolls back the failed statement, not automatically the full prior transaction; the application must still close/rollback the failed unit of work according to the framework contract. In an authorized disposable Oracle schema manually create a synthetic row, arrange a bounded lock wait using two sessions and setQueryTimeout(1) on the blocked statement; use independent cleanup and network read timeout. Inspect ORA-01013 if produced, rollback both sessions, verify row state and a fresh query. Do not claim a matching SQLSTATE or exact timing. Oracle manual-only, no Oracle execution.

Sources: [Vlad query hints (2019)](https://vladmihalcea.com/jpa-hibernate-query-hints/), [query timeout (2019)](https://vladmihalcea.com/query-timeout-jpa-hibernate/), [StatementInspector (2019)](https://vladmihalcea.com/hibernate-statementinspector/), [HibernateHints 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/jpa/HibernateHints.html), [StatementInspector 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html), [JDBC 25 Statement](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/Statement.html), [PG17 timeout settings](https://www.postgresql.org/docs/17/runtime-config-client.html), [Oracle19c JDBC cancellation](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/JDBC-troubleshooting.html). [Shared inspector test](src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java), [PG timeout test](src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java). New tests await CI.

## AI2c — JDBC logging, statistics and leak diagnostics

[Original JDBC logging article](https://vladmihalcea.com/the-best-way-to-log-jdbc-statements/) distinguishes SQL shape, binds and JDBC execution listeners. Hibernate 6+ org.hibernate.orm.jdbc.bind differs from Hibernate 5 org.hibernate.type.descriptor.sql; StatementInspector observes SQL before preparation, not bind values or JDBC execution results. datasource-proxy/P6Spy can observe JDBC calls when deliberately integrated, but add no new logging dependency or production configuration here. Restrict bind logging to controlled synthetic fixtures; raw batch error messages and bind values may contain personal or sensitive data. Use bounded operation IDs and failure metadata. Existing SQL source tracing and MDC evidence remain separate.

[Hibernate Statistics](https://vladmihalcea.com/hibernate-statistics/) is factory-scoped (not request-scoped), enabled via hibernate.generate_statistics or the supported runtime setter. A prepare count is not server executions, a connect count is requests for connections, not physical opens, and insert/update/delete counters are not durable business events. Never clear global statistics for a request-level metric on a live shared factory. Prefer interval deltas, isolated tests, bounded labels and correlate ORM counters with pool acquire/usage/pending and actual DB plans. The new batch tests observe session-local execution events as well as committed state. [Statistics 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html).

[Historical JMX article](https://vladmihalcea.com/hibernate-statistics-jmx/) describes Hibernate 5.4.2 support and hibernate.jmx.enabled. Built-in Hibernate JMX integration was removed in 6.0 ([migration guide](https://docs.hibernate.org/orm/6.0/migration-guide/)); do not copy those old properties into 7.4. Use the public Statistics API, a supported metrics adapter/Micrometer or explicit application-managed export with secure bounded exposure. Hikari's own MXBeans are a different mechanism. No new JMX/export runtime.

[Connection leak detection](https://vladmihalcea.com/the-best-way-to-detect-database-connection-leaks/) checks idle DB connection counts around historical integration tests. A pooled idle connection can be healthy; a long active lease is suspicious but is not proof of a never-returned connection. Prefer isolated pool baselines, explicit return after success/error, statement/stream closure, test timeouts and a scoped leak threshold. Use PG pg_stat_activity state/backend identifiers and Oracle V$SESSION with appropriate privileges to diagnose, not to indiscriminately kill idle sessions. Our new [resource-local release test](docs/VM-05-SPRING-LAZY-CONNECTIONS.md) verifies active leases and rollback under two modes; not a global leak detector or cluster proof. Oracle19c manual-only.

## AJ2 — Performance regression workflow, not a universal tuning recipe

### Technology decision

The [2021 Hibernate anniversary](https://vladmihalcea.com/20-years-of-hibernate/) is historical context (initial release 2001), not a current release guide. The [2022 Java data-access survey](https://vladmihalcea.com/java-data-access-technology/) reports a self-selected social-media poll, not representative market share or a current ranking. [Why/when JPA](https://vladmihalcea.com/why-and-when-use-jpa/) compares the manual JDBC work with managed state, associations, transaction/flush and projections. Choose the simplest abstraction that expresses the operation and its invariants, not one framework for every query.

| Use case | First candidate | Check |
| --- | --- | --- |
| Transactional domain change and versioned entity | JPA managed entity | Ownership, flush, version, SQL count |
| Composable optional search filters | Criteria / existing QueryDSL | Tenant scope, join cardinality, bind and count shape |
| Read report | Scalar/record DTO, HQL or native SQL | Exact row grain, stable ordering, bounded size |
| Vendor-specific analytical SQL | Native SQL / JDBC (or a deliberate SQL DSL) | Explicit result type, scope and real engine tests |
| Large import/export | Bounded JDBC batches / explicit stateless operations / vendor bulk tools | Transaction, chunk receipt, error and memory policy |

[Portability by specialization](https://vladmihalcea.com/database-specific-hibernate-features-portability/) suggests separate implementations behind one domain contract instead of restricting all SQL to a lowest common denominator. For PostgreSQL17/Oracle19c keep separate SQL for genuine vendor differences, shared contract tests for result semantics, and real per-dialect verification. Avoid conditional vendor SQL spread throughout services or treating a common HQL string as proof of equivalent plans. See [VM-30](docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) and [VM-23](../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md). The article's original examples predate Hibernate 6 window/CTE support and modern Jakarta Persistence 3.2. Direct content retry for this source remained unavailable; indexed original sections reviewed.

### Regression gates

The [performance prevention article](https://vladmihalcea.com/jpa-hibernate-performance-issues/) and [association fetching validator](https://vladmihalcea.com/jpa-association-fetching-validator/) motivate finding regressions before production. An isolated fixture can assert SQL shape/count plus actual results, not just latency. The new [VM-12 declaration policy](docs/VM-12-FETCH-NPLUS1.md) catches unexpected annotation-level EAGER associations, with explicit negative controls. It does not replace runtime query budgets. The historical [example repository guide](https://vladmihalcea.com/high-performance-java-persistence-github-repository/) is an orientation to the author's public executable examples (direct retry unavailable; indexed text inspected); use original examples and verify versions before adapting, not blindly copy old configuration.

Commercial Hypersistence Optimizer articles ([initial release](https://vladmihalcea.com/hypersistence-optimizer-initial-release/), [application tuning](https://vladmihalcea.com/hibernate-application-performance-tuning/), [runtime scanner](https://vladmihalcea.com/hypersistence-optimizer-runtime-scanner/)) describe mapping/config/runtime scanning and historical examples. The author sells this product; findings and old event severities are contextual, not independent performance evidence. Application-tuning direct retrieval remained unavailable, but indexed sections covering identity, EAGER, synchronization and configuration events were inspected. The 2020 runtime scanner illustrates unstable pagination, native flush behavior and an old passDistinctThrough hint; in Hibernate 6+ fetch-root deduplication changed and that hint was removed. Use current query guards and actual result assertions. No trial, paid license, scanner runtime, external telemetry or new dependency is introduced. Our narrow policy checks are not a replacement for all product capabilities.

### Practical optimization order

Adapt the [14 persistence tips](https://vladmihalcea.com/14-high-performance-java-persistence-tips/) and [Hibernate tuning tips](https://vladmihalcea.com/hibernate-performance-tuning-tips/) to the current project rather than introduce duplicate lessons:

| Symptom | First measurement / existing evidence |
| --- | --- |
| Many small SQL calls | [VM-12 fetch plans](docs/VM-12-FETCH-NPLUS1.md), cold-context result and statement count |
| Too many rows/columns | [VM-13 nested projections](docs/VM-13-NESTED-PROJECTIONS.md), exact row grain and bounded parent page |
| Slow bulk writes | [VM-11 identifiers](docs/VM-11-IDENTIFIERS.md), [VM-14 batching](docs/VM-14-BATCH-BULK.md), JDBC events and commit/rollback |
| Pool exhaustion | [VM-05 release](docs/VM-05-SPRING-LAZY-CONNECTIONS.md), [VM-26 admission](../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md), actual acquire and lease durations |
| Unstable plans | [VM-17 cache/binds](docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md) and actual DB plans |
| Repeated expensive reads | [VM-19](docs/VM-19-HIBERNATE-CACHE.md), distinguish result, entity and DB cache |
| Conflicting or stale writes | [VM-07](docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md), version and aggregate invariants before throughput |
| Deployment/schema change | [VM-25/30](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md), compatibility and actual vendor schema |

Do not infer universal superiority of sequence identifiers, one inheritance model, one collection type, or a cache setting from an old benchmark. Choose actual database support, row identity, constraints and access pattern. A tuning change is accepted only after equivalent business results, constraints/rollback and representative workload checks. Do not equate ORM statistics, cache hits, SQL logs, database executions and network packets.

### PostgreSQL17 vs Oracle19c vs MySQL historical tuning

[Vlad PostgreSQL tips](https://vladmihalcea.com/9-postgresql-high-performance-performance-tips/) include shared buffers/OS cache, native windows/JSON, routine execution, real integration testing. PostgreSQL functions and procedures are distinct (procedures since 11); pgJDBC prepareThreshold and cursor/fetch behavior are configurable. [Oracle tips](https://vladmihalcea.com/tips-oracle-jpa-hibernate/) include sequence allocation, cursor reuse, JDBC implicit statement cache and prefetch. Oracle 19c has a shared SQL/library cache and child cursors; PostgreSQL prepared statements can use custom/generic plans, so do not claim only Oracle caches plans. The old Criteria literal_handling_mode is replaced by current value handling; use typed parameters. Oracle19c scalar IN limit 1000 and default row prefetch 10 matter, but never recommend one fixed batch/fetch size without driver/workload evidence. See [VM-18](../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md), [fetch size](../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md), [Oracle diagnostics](../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md).

[Historical MySQL tips](https://vladmihalcea.com/9-high-performance-tips-when-using-mysql-with-jpa-and-hibernate/) discuss Hibernate 5 AUTO fallback, identity inserts, server prepared statements, streaming and older JSON support. Do not copy MySQL Connector/J flags to PG/Oracle or old @GenericGenerator into 7.4; modern Hibernate supports JSON mappings and explicit stateless groups. Historical vendor recommendations are concept-only; no new MySQL or Oracle runtime.

### Slow SQL logging and profiling

[Slow query log](https://vladmihalcea.com/hibernate-slow-query-log/) illustrates a millisecond execution threshold (Hibernate 5.4.5+), logger org.hibernate.SQL_SLOW and hibernate.log_slow_query. Current [JdbcSettings.LOG_SLOW_QUERY](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/JdbcSettings.html#LOG_SLOW_QUERY) defaults to zero/disabled. A slow SQL log is not a request latency trace and may miss N+1 consisting of many individually fast statements, pool wait, full result consumption or serialization. Use a scoped diagnostic threshold, redaction/retention, query IDs and actual execution plans. [VisualVM JDBC profiling](https://vladmihalcea.com/jdbc-profiling-visualvm/) demonstrates JDBC call attribution and stack traces; profiling is opt-in in a controlled environment and can add overhead or capture sensitive SQL. JDK/tool version and attach permissions matter. No profiler installation, slow-log threshold timing test, product runtime or performance benchmark. The existing actual PG monitoring/Oracle manual runbook remains authoritative for database-specific diagnostics.
