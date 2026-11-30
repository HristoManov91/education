# VM-05 / VM-18 / VM-21 / VM-26 — JDBC statement caching, parse and connection budgets

> Практическо разширение без нов VM ID. PostgreSQL 17 + pgJDBC + HikariCP: [7 интеграционни теста](../src/test/java/bg/hristomanov/education/tx/PostgresStatementCachingIT.java). Oracle 19c: [manual Java](../manual/oracle/OracleStatementCacheLab.java) и [diagnostic SQL](../../sql-labs/sql/oracle/vm116-statement-cursors.sql), **manual-only**, не са изпълнени срещу Oracle. [DB index](../../README.md) · [JDBC streaming](../VM-18-JDBC-FETCH-SIZE-STREAMING.md) · [Generic/custom plans](../../sql-labs/docs/VM-18-POSTGRESQL-PLAN-CACHE.md).

## 1. Production case

Spring Boot API многократно изпълнява една параметризирана заявка. DBA вижда много parse calls в Oracle, а при PostgreSQL само някои връзки имат named prepared statements. Разработчикът предлага да пазим PreparedStatement в singleton или да увеличим Hikari pool от 10 на 100. И двата подхода смесват SQL shape, Java statement handle, physical connection, server cursor/plan и concurrent execution.

~~~mermaid
flowchart TD
    Q["HQL / JPQL / QueryDSL / native SQL"] --> H["ORM interpretation cache (if applicable)"]
    H --> S["SQL shape + typed values"]
    S --> L["Hikari logical connection lease"]
    L --> D["Driver statement cache on physical connection"]
    D --> P["DB parse / plan / cursor"]
    P --> E["Execute + fetch"]
    E --> C["Close result set and statement"]
    C --> R["Return lease; physical session may remain"]
~~~

Rule: close the Java resource you own even when the underlying driver caches database resources. A pooled connection is not a request, a statement cache is not a result cache, and a prepared statement is not a promise of one fixed execution plan.

## 2. Four caches and the execution lifecycle

| Layer | Cached item | Scope and evidence |
| --- | --- | --- |
| Hibernate query interpretation/plan cache | HQL/Criteria interpretation and internal query machinery | SessionFactory/provider; not a DB plan ([VM-17](../../../persistence/hibernate-performance/docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md)) |
| HikariCP connection pool | reusable physical JDBC connections | application pool; a logical close returns the lease |
| JDBC driver statement cache | driver-specific statement data/metadata and reusable server references | physical connection; close statement even when cached |
| DB plan/cursor management | parsed SQL, plan and session execution state | Oracle shared library cache and private session handles; PG prepared statement per session |

SQL parsing checks syntax and resolves objects/types; rewriting and optimizer choose a plan (index/table access, joins, estimates); execution and fetch deliver rows. Actual engine phases may overlap or be deferred. JDBC prepareStatement may not contact server immediately. Do not equate method invocation with network round trips. Reuse may save parse/metadata/plan work, not the execution of the query or transfer of its result set.

## 3. PostgreSQL 17: prepareThreshold and the driver cache

pgJDBC normally uses extended protocol for PreparedStatement even before it creates a **named** statement. An unnamed Parse/Bind/Execute does not mean concatenating untrusted input into SQL. At the configured threshold the driver can promote the query to a named server statement; SQL text and compatible parameter types matter. Driver query-cache entries can outlive an individual Java PreparedStatement when it is closed, provided the same physical connection remains and the entry is retained. The server object is session-local; no pool-wide prepared statement namespace.

| pgJDBC property | Documented default | Meaning |
| --- | --- | --- |
| prepareThreshold | 5 | fifth execution of a suitable reusable statement reaches named preparation; 0 disables named server prepare |
| preparedStatementCacheQueries | 256 | upper bound of cached query entries per connection; 0 disables this cache |
| preparedStatementCacheSizeMiB | 5 | client-side cache memory limit per connection; 0 disables this cache |
| preferQueryMode | extended | controls wire query mode; not a business security setting |
| autosave | never | optional driver savepoint/recovery behavior; not a replacement for business rollback |

Defaults are from pgJDBC documentation, not prescribed production settings. Inspect actual driver version and deployment configuration. Example for the PG-only Spring Boot profile:

~~~properties
spring.datasource.hikari.data-source-properties.prepareThreshold=5
spring.datasource.hikari.data-source-properties.preparedStatementCacheQueries=256
spring.datasource.hikari.data-source-properties.preparedStatementCacheSizeMiB=5
~~~

These are driver properties passed through Hikari, not native Hikari statement-cache knobs. Do not set them on an Oracle pool. Hikari has no PreparedStatement cache of its own. Its design rationale favors driver-specific capabilities; this does NOT imply PG plans are shared across physical sessions. The experiment deliberately sets threshold=3 or 2 and inspects:

~~~sql
SELECT name, statement, parameter_types, from_sql, custom_plans, generic_plans
FROM pg_prepared_statements
WHERE NOT from_sql;
~~~

Only the current PostgreSQL session is visible. from_sql=false distinguishes protocol-created statements from SQL PREPARE. Counters concern plan choices, not driver cache hits, network trips or elapsed times. With threshold=3 the same statement is unnamed for first two executions and named on third in the controlled test. PG planner may still choose a custom plan for named executions; its generic/custom cost decision is separate from the driver threshold. See [VM-18 SQL plan cache](../../sql-labs/docs/VM-18-POSTGRESQL-PLAN-CACHE.md). Disabling named preparation does not disable parameter binding.

In the pool=1 fixture, first borrower executes the same shape once then closes statement and lease. Second borrower reaches threshold=2 because the physical backend and driver cache are reused. Third borrower observes the same named statement. An independent physical session cannot see it. With driver cache disabled, short-lived Java statement objects no longer share their warm-up count; a single repeatedly executed object can still reach the threshold. Neither experiment asserts production latency, cache hit percentage, or generic plan selection.

Caution with PgBouncer or another transaction-pooling proxy: application connection identity may no longer correspond to a stable server session. Verify actual proxy version, pool mode and named prepared-statement support/config; disable named preparation (not binds) only where necessary. Reconnecting/evicting a physical connection loses its cache; excessively short connection lifetime and many SQL shapes can prevent reuse. Do not share a Connection/Statement between concurrent requests or keep raw JDBC handles in singleton caches.

## 4. Oracle 19c: hard parse, soft parse and statement caching

Oracle parent SQL identity and compatible child cursors can reuse a shared SQL area across sessions. A hard parse constructs/optimizes an executable representation when suitable shared state is not reusable; a soft parse finds reusable state but still has lookup/validation costs. Identical SQL text alone is insufficient: bind types, schema/object resolution, optimizer environment and cursor sharing can differ. The private SQL area contains execution-specific state. Bind peeking and adaptive cursor sharing may lead to multiple child plans; [VM-21 actual cursor diagnostics](../../sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) explains SQL_ID, CHILD_NUMBER, PLAN_HASH_VALUE and waits. Avoid global CURSOR_SHARING=FORCE or shared-pool flush as a first fix.

| Mechanism | Scope | Operation |
| --- | --- | --- |
| JDBC implicit statement cache | physical OracleConnection | enable cache size and implicit caching; prepareStatement/prepareCall search cache; close returns eligible handles; data/state reset as if newly created |
| JDBC explicit statement cache | same physical cache, explicit string key | closeWithKey / getStatementWithKey / getCallWithKey; retains data and state, miss returns null |
| SESSION_CACHED_CURSORS | database session | cache repeatedly parsed cursors server-side; distinct from driver cache and OPEN_CURSORS |

Implicit caching is the normal starting point for repeated prepared/callable SQL. Plain Statement is not implicitly cached. Explicit cache can retain prior bindings/settings and requires careful ownership, type checking and resetting; avoid it in ordinary pooled app code. Both modes share one cache capacity on the physical connection. Use supported driver/DataSource settings on physical connection creation; do not mutate a shared pool connection via unwrap on every checkout. Example manual setup on an owned standalone connection:

~~~java
var oracle = connection.unwrap(oracle.jdbc.OracleConnection.class);
oracle.setStatementCacheSize(8);
oracle.setImplicitCachingEnabled(true);
try (var statement = connection.prepareStatement("SELECT CAST(? AS NUMBER) FROM dual")) {
    statement.setInt(1, 42);
    try (var row = statement.executeQuery()) {
        // consume and close ResultSet; close statement to allow reuse
    }
}
~~~

[Standalone Oracle manual lab](../manual/oracle/OracleStatementCacheLab.java) uses compatible external ojdbc driver and fresh physical connections, compares off/on and rebinds values. Deprecated OracleStatement.creationState is printed only as optional 19c-driver diagnostic; not a portable API or performance assertion. No Oracle dependency added to Maven, no Oracle execution claim. Size=8 is a small illustrative setting, not a universal optimum.

OPEN_CURSORS is a per-session limit on open handles, not a count of physical connections or a driver cache setting. ORA-01000 means investigate cursor pressure/leak. Driver and DB caching legitimately retain cursor state, so a nonzero number after statement close is not proof of leak. V$OPEN_CURSOR includes open and cached entries; do not count every row as a live leaking statement. A useful diagnosis compares same-session opened cursors current over repeated bounded workloads and identifies SQL_ID/cursor types, parse calls (total and hard) and session cache hits. [Manual read-only SQL](../../sql-labs/sql/oracle/vm116-statement-cursors.sql) is scoped to the current session; DBA can use target SID/serial#/instance/PDB from an approved observer. View privileges are necessary; no broad grants to app. AWR/ASH/SQL Monitor licensing remains separate. Never log query text or binds indiscriminately.

## 5. Stable bind types and compatible DDL

Reuse a consistent setter for each SQL placeholder, including typed NULL. PG driver cache keys and server preparation depend on compatible SQL text and parameter types. Example uses pg_typeof(?) in the lab: setInt -> integer, setLong -> bigint, setNull(Types.BIGINT) -> bigint. The test verifies actual named statement parameter type and correct outputs without asserting a fixed number of invalidations. Oracle also has child cursor compatibility and implicit conversion; use correct NUMBER/VARCHAR2/DATE/TIMESTAMP mapping and inspect real predicates instead of guessing index behavior. Do not copy PG casts or SQLSTATEs to Oracle. Empty strings in Oracle VARCHAR2 are NULL, unlike PostgreSQL.

Schema migration: a cached SELECT * may have result metadata incompatible with an added column. PG17 experiment warms wildcard and explicit-projection statements, changes schema via an independent physical connection, then uses the old wildcard in an explicit transaction with autosave=never. Expected 0A000 (cached result type change) then 25P02 until rollback; stable explicit projection still works afterward. pgJDBC may retry some failures outside failed transactions or with autosave modes; do not assume recovery of arbitrary operations. Savepoints and retries add overhead; application transaction correctness comes first. Oracle JDBC docs also warn about schema change while reusing cached statements; DDL implicit commits and invalidation/ORA errors differ. Prefer explicit projections, compatible expand/contract migrations, coordinated connection recycling as needed and versioned DB integration tests. No Oracle error code or DDL behavior inferred from PG.

## 6. Safe SQL construction: correctness independent of caching

Bad: construct SQL/HQL by appending request data, then call prepareStatement. The SQL grammar was already built unsafely. Good: bind data values, map sort options to fixed application-owned fragments (or typed Criteria/QueryDSL paths), reject unknown structural input. A placeholder is not a column name, sort direction, table name or arbitrary SQL fragment. Example (both DBs):

~~~java
String order = switch (sort) {
    case "id" -> "id ASC";
    case "name" -> "label ASC, id ASC";
    default -> throw new IllegalArgumentException("Unsupported sort");
};
try (var statement = connection.prepareStatement(
        "SELECT id FROM vm116_sc_lookup WHERE label = ? ORDER BY " + order)) {
    statement.setString(1, label);
    try (var rows = statement.executeQuery()) {
        // consume bounded results
    }
}
~~~

Only fixed fragments are appended. The PG test binds a synthetic label with an apostrophe and SQL-looking text; results stay exact and invalid structural selection is rejected before SQL. It never executes deliberately unsafe SQL or destructive commands. Parameterization prevents syntax injection, not unauthorized valid data access. Tenant authorization, least privilege and separate migration credentials are still required. LIKE wildcard escaping is a search-semantics problem; escaping is not a replacement for binds. Oracle dynamic PL/SQL EXECUTE IMMEDIATE ... USING and PG PL/pgSQL EXECUTE ... USING must also bind values; allowlist identifiers rather than trust them. [VM-32 tenant isolation](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) and [VM-23 routines](../../sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md).

## 7. Physical connection and cursor budget

A connection limit is a capacity guard, not the throughput optimum. Illustrative arithmetic only: 3 pods x 15 maximumPoolSize + 5 batch connections = 50 possible leases across pools; during rolling deploy a fourth pod brings 65. Add reporting/admin/maintenance and reserve headroom for failover. Hikari maximumPoolSize is per pool, not across pods. Measure saturation, pending, acquisition/usage durations, DB CPU/IO, contention and p95/p99. Adjust one dimension and evaluate actual throughput/correctness; do not multiply connection count just because virtual threads are cheap.

| PostgreSQL 17 | Oracle 19c |
| --- | --- |
| max_connections, reserved_connections, superuser_reserved_connections; pg_stat_activity by backend_type/state | V$RESOURCE_LIMIT processes/sessions current, peak since instance start, limits; dedicated/shared server or DRCP and RAC/PDB change interpretation |
| Named prepared statements per physical session consume server memory; pgJDBC client cache per connection | Driver handles per physical connection; shared SQL areas may be reused across sessions; OPEN_CURSORS per session |
| More backends consume memory/concurrency resources | Processes/sessions and PGA/SGA resource budgets; no assumed one-to-one connection/session/process ratio in every architecture |

PostgreSQL read-only diagnostics (approved session):
~~~sql
SELECT name,setting,unit FROM pg_settings
WHERE name IN ('max_connections','reserved_connections','superuser_reserved_connections');
SELECT backend_type,state,count(*) FROM pg_stat_activity GROUP BY backend_type,state;
~~~

Oracle query V$RESOURCE_LIMIT (see manual script). Do not change global limits or use max_utilization as an application-only peak. Statement working-set budget also multiplies: 20 physical connections x 100 cached entries is up to 2,000 entries at that layer, **not** exactly 2,000 DB execution plans or 2,000 live cursors. More entries may waste memory; fewer may churn. Reuse existing [VM-26 admission/backpressure](../VM-26-POOL-BACKPRESSURE.md), do not open excessive connections in the lab.

## 8. Observability without confusing prepare with execution

- Hibernate org.hibernate.SQL at DEBUG is useful for generated SQL shape in dev/QA; org.hibernate.orm.jdbc.bind TRACE may expose private values; don't enable by default in production. Avoid show_sql console output as a logging strategy. Hibernate log statements or StatementInspector callbacks alone are not JDBC batch execution counts, database parse counts or wire round trips.
- The historical source on Hypersistence Utils QueryStackTraceLogger is a useful diagnostic idea (stack at SQL preparation/inspection). It does not prove execution time or actual originating request for async/flush; verify current compatibility before adding dependency. Use a scoped StatementInspector/logging or sampled profiling in QA; existing query-count and batch labs are the executable evidence. Do not insert unique request IDs into SQL text/comments: each SQL shape can fragment statement reuse/Oracle SQL_ID. Use bounded operation names or external trace context; clear session correlation when returning to pool.
- For PG, same-session prepared view and actual plans; pg_stat_statements is aggregated if installed. For Oracle, V$SQL child statistics, V$SESSTAT/V$OPEN_CURSOR, actual DBMS_XPLAN. Counter deltas must use same session/cursor identity and handle reload/reset. Do not compare cost units or sum cumulative counters as latency. See [VM-21](../../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md).

## 9. Decision cards and evidence

| Technique | Problem / use | When not / trade-off | Evidence |
| --- | --- | --- | --- |
| Typed PreparedStatement | separate data and SQL grammar, repeat shape | no universal performance guarantee, choose correct types; static SQL for fixed queries | binding and type tests |
| Driver caching / named prepare | repeated SQL on same physical sessions | one-shot/shape churn or incompatible proxy, cache memory and invalidation; measure | threshold, cache off and pooled reuse tests |
| Oracle implicit cache | repeated Oracle prepared/callable SQL | stale metadata/one-shot statements and cursor pressure; use supported driver config | manual Java, diagnostic SQL |
| Explicit Oracle cache | specialized legacy contract requiring keyed reuse | retained state, ownership and security risk; implicit simpler | concept only; no runtime claim |
| Connection pool limit and admission | bounded resource usage | not arbitrary max connections, measure workload; short transactions | Hikari reuse/cleanup tests and VM-26 |
| Explicit projection/compatible migration | stable result contract | not a replacement for type-compatible migration; coordination cost | actual PG DDL negative control |
| Safe diagnostic logging | attribute SQL/parse/lease issues | bind privacy, overhead, no high-cardinality SQL text | runbook + earlier VM-21 tests |

[Seven actual PG17 integration tests](../src/test/java/bg/hristomanov/education/tx/PostgresStatementCachingIT.java) inspect protocol-created names and exact results, not timings. The final pool cleanup test intentionally leaves a JDBC statement open and a write uncommitted in a synthetic transaction; Hikari closes the statement/rolls back on return, and next lease observes baseline. This is a safety-net demonstration, not permission to leak resources. Run from repo root: mvn -pl database/transaction-labs -Ppostgres-integration verify (Docker). [Oracle manual Java](../manual/oracle/OracleStatementCacheLab.java), [SQL observations](../../sql-labs/sql/oracle/vm116-statement-cursors.sql), [exercises](../EXERCISES-STATEMENT-CACHING.md), [NotebookLM](../NOTEBOOKLM-STATEMENT-CACHING.md). No performance numbers or Oracle runtime results asserted.

## Sources reviewed 2026-11-30

- Vlad: [SQL execution phases, 2019](https://vladmihalcea.com/relational-database-sql-prepared-statements/), [PG JDBC caching, 2023](https://vladmihalcea.com/postgresql-jdbc-statement-caching/), [SQL injection, 2016](https://vladmihalcea.com/a-beginners-guide-to-sql-injection-and-how-you-should-prevent-it/), [connection limits, 2022](https://vladmihalcea.com/maximum-database-connections/), [MySQL JDBC caching, 2020](https://vladmihalcea.com/mysql-jdbc-statement-caching/) (shared concept only, no Connector/J runtime), [Spring SQL logging, 2021](https://vladmihalcea.com/log-sql-spring-boot/), [Hibernate SQL source attribution, 2023](https://vladmihalcea.com/source-sql-query-hibernate/) (concept only, no Hypersistence Utils runtime). Original sections reviewed and adapted; no historical driver-specific attack/benchmark reproduced.
- [pgJDBC server prepare](https://jdbc.postgresql.org/documentation/server-prepare/), [connection properties](https://jdbc.postgresql.org/documentation/use/), [PG17 PREPARE](https://www.postgresql.org/docs/17/sql-prepare.html), [pg_prepared_statements](https://www.postgresql.org/docs/17/view-pg-prepared-statements.html), [connection limits](https://www.postgresql.org/docs/17/runtime-config-connection.html).
- [Oracle19c JDBC caching](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/statement-and-resultset-caching.html), [OracleStatement API](https://docs.oracle.com/en/database/oracle/oracle-database/19/jajdb/oracle/jdbc/OracleStatement.html), [cursor sharing](https://docs.oracle.com/en/database/oracle/oracle-database/19/tgsql/improving-rwp-cursor-sharing.html), [OPEN_CURSORS](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/OPEN_CURSORS.html), [SESSION_CACHED_CURSORS](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/SESSION_CACHED_CURSORS.html), [V$OPEN_CURSOR](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-OPEN_CURSOR.html), [V$RESOURCE_LIMIT](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-RESOURCE_LIMIT.html), [statistics definitions](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/statistics-descriptions-2.html).
- [HikariCP statement cache](https://github.com/brettwooldridge/HikariCP#statement-cache), [OWASP SQL injection prevention](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html).
- Earlier VM-SRC-027 URL could not be reopened; retained as unresolved historical source, not counted as newly reviewed. The actual pgJDBC and Oracle primary documents above are authoritative for current contracts.
