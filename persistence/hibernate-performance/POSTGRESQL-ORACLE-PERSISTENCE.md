# JPA, Hibernate, Spring Data and JDBC — PostgreSQL 17 ↔ Oracle 19c

> [Database topic index](../../database/README.md). Java 25 / Spring Boot 4.x / Hibernate 7.4. JPA lifecycle, repository, Unit of Work and N+1 principles are shared. Differences are at database SQL/driver/transaction boundary. Existing H2/PG tests are runnable, Oracle examples and validation plans are manual-only. No new Oracle dependency/profile is introduced.

<a id="identifiers"></a>

## 1. Identity, sequences and Hibernate allocation

```sql
-- Oracle 19c
CREATE SEQUENCE app_order_seq START WITH 1 INCREMENT BY 50 CACHE 20 NOORDER;
SELECT app_order_seq.NEXTVAL FROM dual;
-- PostgreSQL
CREATE SEQUENCE app_order_seq START WITH 1 INCREMENT BY 50 CACHE 20;
SELECT nextval('app_order_seq');
```

For a deliberately selected pooled sequence generator, align Hibernate @SequenceGenerator(allocationSize=50) and database INCREMENT BY 50, verify actual Hibernate optimizer, first IDs and schema validation for the exact provider version. DB CACHE 20 means database-side preallocation of sequence values; it is not Hibernate allocationSize. Existing sequence migration requires controlled writer stop/coordination and non-overlapping allocation ranges; don't change increment casually. Oracle ORDER concerns request order, not commit order; NOORDER/CACHE often better for RAC, do not infer global business ordering. Both engines may have gaps from rollback, caching, crashes and concurrent allocations; never use sequence as legal gapless counter or proof of commit ordering.

Oracle 19c and PG17 support identity (generated always/by default). Oracle also supports BY DEFAULT ON NULL. Hibernate IDENTITY normally needs database-generated ID at insert and restricts regular JDBC insert batching; do not claim identical generated-key retrieval, sequence SQL or optimizations. Use SEQUENCE when large entity insert batches matter and provider/dialect supports planned allocation, or IDENTITY for simple inserts without measured batching requirement. Cost: explicit sequence management, gaps and allocation/migration risks. Alternative assigned UUID/IDs with type/index trade-offs.

Evidence: [VM-11](docs/VM-11-IDENTIFIERS.md), [Hibernate tests](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java). Oracle manual verify actual nextval, rollback gap, ORM insert SQL/driver generated keys and allocation across multiple instances. [Oracle CREATE SEQUENCE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-SEQUENCE.html), [CREATE TABLE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-TABLE.html), [Hibernate identifiers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers).

<a id="queries"></a>

## 2. Pagination, fetch plans, dynamic filters and query shape

Use stable total ordering and bounded DB projection on both engines. ORM fetch join with collection multiplies rows; do not page joined child rows when user asks for N parents. Hibernate 7.4 has dialect-dependent nested query optimization; verify generated SQL on Oracle rather than infer from PG/H2. Fail on in-memory collection pagination where applicable, use two-phase parent ID page then fetch children if needed, restore parent order and bound collection size separately.

```sql
-- PostgreSQL 17
SELECT id, created_at FROM orders
WHERE created_at < ? OR (created_at = ? AND id < ?)
ORDER BY created_at DESC, id DESC LIMIT ?;
-- Oracle 19c (JDBC binds for cursor and page size; test actual driver/dialect)
SELECT id, created_at FROM orders
WHERE created_at < ? OR (created_at = ? AND id < ?)
ORDER BY created_at DESC, id DESC FETCH FIRST ? ROWS ONLY;
```

Both support OFFSET/FETCH shape. Legacy Oracle ROWNUM must be applied outside ordered subquery for top-N; ROWNUM > 1 in same query block is not ordinary OFFSET. Oracle row-limiting clause cannot combine with FOR UPDATE or NEXTVAL/CURRVAL in select list in 19c; alias duplicate output names explicitly. Keyset not random page access; mutable sort key can still cause omissions/duplicates. Use consistent snapshot only if needed and account for long transaction costs.

Oracle 19c ordinary single-column IN list max 1000 expressions (bind parameters count); generated SQL from JPA/QueryDSL, @BatchSize or ID page may exceed it. Check actual Hibernate dialect splitting/parameter padding; do not assume framework fixes every native query. If necessary split into bounded OR IN groups in one logical predicate; dedupe input, handle empty set explicitly, NOT IN with null and AND/OR semantics require separate review. For huge IDs prefer join to existing table or staging table/Oracle named collection with tested lifecycle, privileges and transaction policy. Global temporary table definition is shared, rows session/transaction-scoped per ON COMMIT option; create outside business TX, ensure cleanup with pooled connection. Do not use hacks with tuple IN lists as unlimited production solution. PG also has driver/parameter/resource limits and plan cost; `= ANY(array)` is PG-specific.

```java
// QueryDSL sketch for bounded Oracle-compatible positive ID membership.
// Build only when ids are nonempty; use FALSE or skip query for empty input.
// Split into <= 1000 expressions, OR together; still bind every value.
// Prefer a staging-table join for very large sets.
BooleanBuilder whereIds = new BooleanBuilder();
for (int from = 0; from < ids.size(); from += 900) {
    whereIds.or(order.id.in(ids.subList(from, Math.min(from + 900, ids.size()))));
}
```

Spring Data Page may require count query, Slice avoids total count; always use actual predicate/cardinality and generated SQL. Native result projection: NUMBER may map as BigDecimal rather than Long; date/timestamp/JSON differ. Use explicit typed mapping/aliases, avoid select *, validate null and precision. N+1/fetch strategies shared; SQL plans, join order, batch IN and query cache/DB cursor reuse differ. [VM-12](docs/VM-12-FETCH-NPLUS1.md), [VM-13](docs/VM-13-DTO-PAGINATION.md), [VM-16](docs/VM-16-SPRING-DATA-TRAPS.md), [VM-17](../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md). [Oracle SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html), [Oracle IN](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/IN-Condition.html).

Decision: DTO/seek for bounded large reads; avoid entity graph for unbounded list; split small IN only when justified, avoid huge disjunctions; use SQL joins for sets represented in DB. Costs extra round trips/state, vendor syntax, count and cardinality; measure actual plans and statements per engine.

<a id="jdbc"></a>

## 3. JDBC batching, cursor fetch and statement cache

| Mechanism | pgJDBC | Oracle JDBC |
| --- | --- | --- |
| Fetch many | positive fetchSize with forward-only result and autocommit=false for cursor mode | standard fetchSize overrides Oracle row prefetch; Oracle cursor retrieval does not require same PG autoCommit condition |
| Driver prefetch | pgJDBC fetchSize / cursor rules | row prefetch (19c documented default 10), LOB prefetch separate; streaming types can change fetch behavior |
| Statement cache | prepareThreshold and per-connection driver cache | implicit/explicit Oracle statement cache per physical connection |
| Batching | standard JDBC, reWriteBatchedInserts for compatible insert shapes | standard JDBC batching; no pgJDBC rewrite flag |
| Large payload | text/bytea vs large-object API | CLOB/BLOB locator/stream and LOB prefetch bytes/chars |

```java
// Common JDBC pattern; keep connection/result resources within their owning scope.
try (PreparedStatement ps = connection.prepareStatement(
        "select id, payload from orders where id >= ? order by id")) {
    ps.setLong(1, start);
    ps.setFetchSize(100); // tune with realistic row width, driver and workload
    try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
            consume(rs.getLong(1), rs.getString(2)); // bounded consumer
        }
    }
}
```

PG cursor mode needs explicit transaction under stated conditions; Oracle uses cursor prefetch; app transaction consistency is separate from network fetch. Oracle use getCharacterStream/getBinaryStream for large LOB when appropriate, consume and close in scope, not whole CLOB/BLOB in memory. Default prefetch values are version/driver-specific and may depend on configuration. Don't mix proprietary row-prefetch and standard fetch-size APIs casually. Larger row/LOB prefetch reduces trips but increases client memory; long streaming holds connection, cursor and old snapshot. Prefer keyset chunks for slow external work. Oracle ORA-01555 risk on long consistent reads; PG vacuum retention trade-off.

Oracle statement cache configured via supported OracleConnection API (unwrap on actual physical datasource configuration; `setStatementCacheSize(n)`, `setImplicitCachingEnabled(true)`), not pgJDBC prepareThreshold. Implicit cache returns prepared/callable statement on close; still always close statement. Distinguish shared server cursor cache from per-connection JDBC cache. Caches consume open cursors/resources, tune against OPEN_CURSORS and observed hard/soft parse. Avoid arbitrarily changing pooled connection state.

Batching: standard addBatch/executeBatch with autoCommit=false and explicit commit/rollback on whole-unit failure. Check BatchUpdateException counts (including SUCCESS_NO_INFO/EXECUTE_FAILED), generated key behavior and trigger semantics. PG reWriteBatchedInserts lowers compatible server INSERT count, Oracle standard batching reduces round trips without that PG-specific multi-values rewrite. Oracle INSERT ALL is a separate SQL alternative (constraints/statement-level side effects and key generation differ). PG COPY vs Oracle SQL*Loader/external tables/direct-path operations require separate staging/transaction/logging design, not automatic Hibernate equivalent. Existing [VM-14](docs/VM-14-BATCH-BULK.md), [PG batch rewrite](../../database/sql-labs/docs/VM-14-JDBC-BATCH-REWRITE.md), [VM-18](../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md). [Oracle performance extensions](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/performance-extensions.html), [result set](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/resultset.html), [statement caching](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/statement-and-resultset-caching.html), [pgJDBC docs](https://jdbc.postgresql.org/documentation/use/).

<a id="orm"></a>

## 4. Entity state, flush, cache, mappings and upgrade

Managed/detached, identity map, persist/merge, dirty checking, cascade, orphanRemoval, @Version and L2 strategies are provider/JPA concepts. Flush sends SQL; commit makes durable state. Oracle ordinary SQL statement failure may leave earlier work pending whereas PG explicit transaction becomes aborted. After failed ORM flush both require application rollback and proper persistence-context disposal; no assumption that Oracle allows continuing a broken Hibernate unit. Deferred constraints may fail at commit. Bulk JPQL/native DML bypass managed entity tracking, listeners/cascades depending on path; clear/refresh and define cache invalidation. Direct DB changes/CDC are not automatically coherent with Hibernate caches on either DB.

Mappings: Oracle 19c SQL boolean representation, NUMBER precision, DATE time, timezone and LOB/JSON/ARRAY differ from PG; see [type comparison](../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types). Use stable enum representation and migration policy; don't infer Oracle JSON BLOB/CLOB or generated DDL from PG SqlTypes.JSON. Verify FK action/constraints rather than equate JPA cascade with DB ON DELETE. DB-side triggers/default/generated values can leave managed state stale; refresh or supported generated mapping, actual SQL returning support differs. For JOINED inheritance compare real plans across DB; JPA mapping shared, indexes/stats and constraints differ.

Upgrade: detect actual DB/version and Hibernate dialect, dependency tree and Oracle driver/JDK compatibility; OracleDialect vs PostgreSQLDialect selected from actual metadata unless justified override. Run engine-specific schema validate, SQL capture, sequence allocation, fetch pagination, batch failure, type round-trip, constraint/error mapping, transaction and cache integration. Do not use H2 Oracle mode as Oracle evidence. Review Java/JDBC driver and Hibernate support matrix, not a fictional driver pin. [VM-08–10](../repository-unit-of-work/README.md), [VM-19](docs/VM-19-HIBERNATE-CACHE.md), [VM-28](docs/VM-28-ENTITY-INHERITANCE.md), [VM-30](docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md), [transactions](../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#spring).

<a id="routines"></a>

## 5. Native SQL, functions, procedures, packages and REF CURSOR

PG SQL/PLpgSQL function returning scalar/table vs procedure CALL; transaction control rules depend on invocation/context. Oracle PL/SQL functions/procedures, packages (spec/body), IN/OUT/IN OUT, SYS_REFCURSOR. Oracle package state lives in physical session and can leak across pooled requests if not scoped/reset. Don't commit inside routine called as part of service TX unless explicitly designed independent transaction; ordinary DB routine and caller share TX, autonomous procedure is exception.

```sql
-- Oracle 19c, standalone routine (manual fixture)
CREATE OR REPLACE PROCEDURE vm116_find_orders(
    p_min_id IN NUMBER, p_rows OUT SYS_REFCURSOR) AS
BEGIN
  OPEN p_rows FOR SELECT id FROM vm116_order WHERE id >= p_min_id ORDER BY id;
END;
/
```

```java
// With Oracle JDBC dependency in an application targeting Oracle.
// OracleTypes.CURSOR is vendor type; standard REF_CURSOR support depends on driver.
try (CallableStatement call = connection.prepareCall("{call vm116_find_orders(?, ?)}")) {
    call.setLong(1, minimum);
    call.registerOutParameter(2, oracle.jdbc.OracleTypes.CURSOR);
    call.execute();
    try (ResultSet rows = (ResultSet) call.getObject(2)) {
        while (rows.next()) consume(rows.getLong(1));
    }
}
```

Close both ResultSet and producing statement; don't return cursor beyond connection lifetime. Use binds and least privileges, fixed routine names, explicit definer/invoker rights policy; native query not automatic portability. Prefer JPQL/standard SQL/typed DTO for ordinary CRUD/report, procedures when data-local work/security/legacy API justify coupling. [VM-23](../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md), [Oracle JDBC extensions](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/Oracle-extensions.html), [Oracle PL/SQL](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/plsql-subprograms.html).

## Practice / evidence

Use existing Hibernate/JPA and PostgreSQL tests for their actual scope. [Oracle manual routine and IDs](../../database/sql-labs/sql/oracle/vm116-persistence.sql), [types/constraints script](../../database/sql-labs/sql/oracle/vm116-sql-fundamentals.sql), [advanced Oracle SQL](../../database/sql-labs/sql/oracle/vm116-advanced-sql.sql). For Java examples use a real Oracle 19c sandbox and compatible driver; examples are not compiled against Oracle in this change. Capture generated SQL, bind types, rows, driver counts, query plan, and transaction outcome. No new claimed performance numbers or Oracle CI.

## Advanced mappings — direct topic comparisons

[Identity/association keys](docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md), [dynamic update and version](docs/VM-14-DYNAMIC-UPDATE.md), [natural ID cache](docs/VM-19-NATURAL-ID-CACHE.md), [soft delete and partial/function-based uniqueness](docs/VM-27-SOFT-DELETE.md), [generated properties and read models](docs/VM-22-CALCULATED-AND-READ-MODELS.md). Shared ORM semantics do not remove DB-specific schema/driver/transaction requirements. [Oracle 19c manual SQL](../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) demonstrates schema/DML only; H2/PG tests do not establish Oracle ORM behavior.

## Advanced performance — direct DB comparisons

[Bytecode/LOB](docs/VM-09-BYTECODE-ENHANCEMENT.md), [batch/subselect](docs/VM-12-BATCH-SUBSELECT-FETCHING.md), [read-only](docs/VM-15-READ-ONLY-ENTITIES.md), [query plan and IN padding](docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md), [bulk versioning](docs/VM-14-BULK-OPTIMISTIC-LOCKING.md). Each topic explains shared ORM behavior, Oracle19c/PG17 distinctions, actual test boundary and manual Oracle validation. Do not equate ORM plan cache with server cursor cache or read-only entity with DB-enforced transaction.

## Spring persistence — topic-specific comparisons

[VM-05](docs/VM-05-SPRING-LAZY-CONNECTIONS.md) · [VM-26](docs/VM-26-SPRING-READ-WRITE-ROUTING.md) · [VM-16](docs/VM-16-EXPLICIT-REPOSITORY-EXISTS.md) · [VM-13](docs/VM-13-SPRING-DATA-WINDOW-ITERATOR.md) · [VM-19](docs/VM-19-REQUEST-MEMOIZATION.md) · [VM-21](docs/VM-21-TRANSACTION-BOUNDARY-TESTING.md). Read/write routing is not replication, ORM read-only is not DB enforcement, lazy provider promise is not a switch disabling autocommit. Oracle/PG difference and manual verification in each chapter.

## Advanced JPA locking and aggregate versions

[PostgreSQL/Oracle row locks, forced versions, root coordination](docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [Versionless and retry policy](docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) · [Oracle manual lab](../../database/transaction-labs/ORACLE-JPA-LOCKING-EXERCISES.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.

## Tenant isolation and connection routing

Hibernate @TenantId, tenant-aware provider, PG schemas/database/RLS, Oracle schema/PDB/VPD (manual-only). [VM-32 — Multi-tenancy](docs/VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.

## Advanced read models and query-language comparisons

[Практическо надграждане](docs/VM-17-ADVANCED-HQL-JPQL.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.

## Audit lifecycle extension

[Entity listeners, audit metadata and revision history](docs/VM-27-ENTITY-LISTENERS-AUDITING.md) — current ORM/Spring APIs, rollback and bypass boundaries, PostgreSQL/Oracle comparison.

## Detailed stored routine contracts (VM-23)

[PG17 ↔ Oracle19c](../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md) expands IN/OUT/INOUT, scalar/table and cursor calls, Oracle package state, explicit caller transaction, JDBC close, ProcedureCall and refresh/clear. Oracle manual-only; PG executable tests.

## JDBC caching: actual driver contracts

[VM-05/18/21/26](../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) compares pgJDBC named preparation, Oracle implicit/explicit statement cache, OPEN_CURSORS, typed binds, DDL invalidation and Hikari physical sessions. PG17 tests and Oracle manual Java/SQL only.

## Advanced pagination and correct counts

[VM-13](../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) — PG17 LIMIT and lexicographic row comparison vs Oracle19c FETCH FIRST/legacy ROWNUM and explicit predicates, mixed/null ordering, correct parent/group count, actual PG execution plans and snapshot contracts. Oracle manual-only.

## Advanced JSON mapping and relational queries

[VM-22/23/04](../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) — PG17 JSONB and Oracle19c VARCHAR2/CLOB/BLOB + IS JSON, SQL/JSON typed extraction/JSON_TABLE, index eligibility, schemaVersion and concurrent patch/CAS, Hibernate record/list and dynamic update. Real PG tests, Oracle manual-only.

## Relational report grain and correlation

[VM-01/03](../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md) — complete composite join keys, independent collection preaggregation, FULL reconciliation, PG null-safe equality vs Oracle19c explicit predicates, scalar errors and LATERAL/APPLY. PG17 JDBC runtime, Oracle manual examples; ORM translation must be tested separately.

## Advanced relationship integrity

[VM-02/07/10/11/25/28](../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) — one-to-one constraints, composite FK null semantics, ownership, subtype integrity, deferred unique and staged validation, FK index coverage. Real PG17 JDBC tests and manual-only Oracle19c SQL; existing ORM mapping tests linked separately.
