# VM-23 — Stored procedures, functions, cursors and JDBC/JPA integration

> Extension of [native SQL](VM-23-NATIVE-SQL-PROCEDURES.md), no new VM ID. PostgreSQL 17 JDBC + Hibernate 7.4 integration tests; Oracle 19c PL/SQL and Java examples **manual-only** until executed with an actual supported Oracle JDBC driver. [DB index](../../README.md) · [transaction comparison](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md) · [ORM comparison](../../../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#routines).

## 1. Production case

A Spring service invokes a legacy report package, obtains totals and a cursor, then adjusts an invoice and writes an application audit record. There are four separate risks: confusing function return values with OUT parameters; forgetting to close the cursor-producing statement; accidentally committing caller work from inside a routine; and returning stale Hibernate entities after the database routine has changed them. Moving code into a routine does not make it faster, atomic across independent systems, secure, or portable by itself.

~~~mermaid
sequenceDiagram
    participant App as Service / transaction owner
    participant ORM as Hibernate context
    participant DB as Same physical JDBC connection
    App->>ORM: flush pending changes when required
    ORM->>DB: CALL / SELECT function with binds
    DB-->>ORM: OUT values / result set
    ORM->>DB: consume and close cursor + statement
    App->>ORM: refresh or clear after external mutation
    App->>DB: commit or rollback entire unit
~~~

## 2. Choose the correct call contract

| Concern | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Scalar function | SELECT fn(?) or JDBC return escape | SELECT fn(?) FROM dual (if SQL-callable), or JDBC return escape |
| Set-returning function | RETURNS TABLE / SETOF, SELECT explicit columns FROM fn(?) | SQL collection/table function with declared SQL types, often pipelined; or SYS_REFCURSOR through PL/SQL |
| Procedure | CREATE PROCEDURE / CALL (introduced PG11) | standalone or package PL/SQL procedure; CALL or anonymous BEGIN...END block |
| IN | input parameter | IN (default mode) |
| OUT / INOUT | SQL CALL returns one result row; OUT placeholder usually NULL; PL/pgSQL caller uses variables | OUT / IN OUT bound variables; register output types on CallableStatement |
| Function OUT arguments | OUT parameters describe result shape, not input signature | PL/SQL supports IN/OUT/IN OUT, but SQL-callable functions have restrictions |
| Cursor | refcursor is a portal name; ordinarily lives until end of transaction | SYS_REFCURSOR is a weak cursor type; close producing JDBC statement and ResultSet; no cursor beyond owned connection |
| Namespace | schema + routine, overloaded by input types | schema + package specification/body or standalone routine, PL/SQL overloading |
| Routine transaction control | function cannot commit caller work; procedure can control TX only in permitted top-level CALL/DO contexts | ordinary PL/SQL routine can commit caller's TX; autonomous TX is separate |
| Rights | SECURITY INVOKER default; SECURITY DEFINER opt-in | AUTHID DEFINER default; AUTHID CURRENT_USER opt-in |
| Errors and nulls | SQLSTATE; empty string differs from NULL | ORA codes; empty VARCHAR2 string treated as NULL; NUMBER precision and SQL BOOLEAN limitations in 19c |

Historical Vlad PG article (2016) predates CREATE PROCEDURE. Do not copy its statement that PG only has FUNCTION into PG17 training. Current driver and dialect must be tested separately. With pgJDBC, property escapeSyntaxCallMode=callIfNoReturn maps JDBC return escape to functions and no-return escape to procedures; default select mode exists for backward compatibility. Positional parameters are the safe baseline; do not assume JDBC named parameter support or an identical OUT mapping across drivers. A direct SQL CALL with PreparedStatement is often clearer on PG when a result row contains output values.

~~~java
// PG17: native SQL CALL returns an output row. p_total is INOUT, p_count is OUT.
try (var call = connection.prepareStatement("CALL vm116_rt_summary(?, ?, NULL)")) {
    call.setLong(1, tenantId);
    call.setBigDecimal(2, initialTotal);
    try (var row = call.executeQuery()) {
        // read p_total and p_count by name, verify row count
    }
}
~~~

Oracle counterpart (manual Java, with approved compatible Oracle JDBC dependency; not compiled in this project):
~~~java
try (var call = connection.prepareCall("{call vm116_rt_pkg.summary(?,?,?)}")) {
    call.setLong(1, tenantId);
    call.setBigDecimal(2, initialTotal);
    call.registerOutParameter(2, java.sql.Types.NUMERIC); // IN OUT
    call.registerOutParameter(3, java.sql.Types.NUMERIC); // OUT
    call.execute();
    var total = call.getBigDecimal(2);
    var count = call.getBigDecimal(3).longValueExact();
}
~~~

Use BigDecimal for decimal monetary values and NUMBER with verified range/scale. For nullable integral OUT use getObject or getLong + wasNull. Distinguish returned SQL NULL, no output row, and zero affected rows. Do not infer update count from JDBC execute() boolean. The latter identifies the type of the first result. With generic multiple results, consume result sets and update counts before retrieving OUT values, respecting driver/JPA contract. Prefer simple explicit result types rather than arbitrary Object[] casts.

## 3. Cursor lifetime and memory

PG scalar return escape example (real JDBC test):
~~~java
try (var fn = connection.prepareCall("{? = call vm116_rt_count(?)}")) {
    fn.registerOutParameter(1, java.sql.Types.BIGINT);
    fn.setLong(2, tenantId);
    fn.execute();
    long count = fn.getLong(1);
}
~~~

For PG RETURNS TABLE use PreparedStatement SELECT id, amount FROM vm116_rt_rows(?) ORDER BY id; no CallableStatement needed. Set-based SQL is composable and can avoid materializing unused rows, depending on function language/plan. Do not promise inlining or streaming for every function. PG refcursor with getObject -> ResultSet currently fetches all rows into client memory (pgJDBC documentation); fetchSize does not bound that path. For large reads, prefer normal forward-only query with autocommit=false and positive fetchSize ([VM-18](../../transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md)), or explicitly controlled server cursor and batched FETCH. PG manual FETCH cursor name is an identifier, not a bindable value; use fixed trusted name or correct identifier quoting/allowlisting, never raw request input. Named non-holdable cursor ends at COMMIT/ROLLBACK. The executable fixture deliberately uses a fixed synthetic name and proves SQLSTATE 34000 after commit.

~~~java
// PG: materialized cursor example, for small result sets only, transaction already open.
try (var fn = connection.prepareCall("{? = call vm116_rt_cursor(?)}")) {
    fn.registerOutParameter(1, java.sql.Types.OTHER);
    fn.setLong(2, tenantId);
    fn.execute();
    try (var rows = (java.sql.ResultSet) fn.getObject(1)) {
        while (rows.next()) { /* copy into a bounded DTO result */ }
    }
}
~~~

Oracle REF CURSOR (manual Java; read result while statement + physical connection are open):
~~~java
try (var call = connection.prepareCall("{call vm116_rt_pkg.open_rows(?,?)}")) {
    call.setLong(1, tenantId);
    call.registerOutParameter(2, oracle.jdbc.OracleTypes.CURSOR);
    call.execute();
    try (var rows = (java.sql.ResultSet) call.getObject(2)) {
        while (rows.next()) { /* map named columns, handle NULLs */ }
    }
}
~~~

Oracle 19c JDBC documents closing the producing statement as the action that closes the associated REF CURSOR; close ResultSet too. REF CURSOR is forward-only. Oracle row prefetch/fetch size and cursor lifecycle differ from PG materialized refcursor; test memory/round trips with the real driver and result volume. JDBC Types.REF_CURSOR is standard but not a promise of equivalent support; prefer verified OracleTypes.CURSOR for that adapter. ORA-01000 can be caused by too many open cursors; investigate resource ownership, statement cache and open cursor limits, do not merely increase OPEN_CURSORS. A DTO list can be safe to return after closing resources; a live cursor/Stream must not escape the connection/transaction scope.

## 4. Transactions: who owns COMMIT?

Safe routine: adjust amount but never commit/rollback; caller owns the business unit. A JDBC helper receiving a Spring/Hibernate-owned connection must not close it, toggle autocommit or commit. Close only owned statements and result sets. Use JdbcTemplate, transaction-aware connection acquisition or Session.doWork/doReturningWork in the existing persistence context, not a second unrelated connection.

PostgreSQL 17 rejects a COMMIT inside procedure invoked by CALL inside an explicit transaction block (SQLSTATE 2D000 in our test). Top-level autocommit CALL can commit, subject to nested-call rules and routine attributes. SECURITY DEFINER procedures and procedures with attached SET clause cannot execute transaction control. Functions invoked from SQL cannot commit. Oracle PL/SQL procedure may commit **all** earlier work in the caller's session (unless special context restricts it). SQL-invoked Oracle functions face restrictions on DML and transaction control (e.g. ORA-14551/ORA-14552); an autonomous transaction is independent and is not normal nesting/savepoint. Never use autonomous business writes merely to avoid rollback. A routine that commits can break Spring atomicity; caller rollback cannot undo a prior commit. DDL also implicitly commits in Oracle, unlike many PG DDL statements.

PG tests prove mutation is invisible to another connection before commit, is rolled back, and top-level commit procedure is rejected inside explicit TX but succeeds in allowed top-level context. Oracle script has a separate deliberate negative-control routine that commits preceding caller DML; its subsequent rollback cannot undo it. These are isolated fixtures, not production patterns. Use ordinary transaction-neutral routines by default. [VM-06/07](../../transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md).

## 5. JPA/Hibernate — synchronization is not refresh

JPA StoredProcedureQuery supports ParameterMode.IN, OUT, INOUT, REF_CURSOR. Register in declaration order, bind required inputs, execute, extract results, close via provider API where required. Hibernate 7.4 ProcedureCall is AutoCloseable, so use try-with-resources rather than old reflection-based access to private CallableStatement internals. markAsFunctionCall(returnType) selects function-style calls (positional registration; provider/dialect restrictions). JPA itself does not make all routine result mappings portable.

~~~java
// Real PG17/Hibernate test uses a transaction-neutral procedure without OUT values.
try (var call = session.createStoredProcedureQuery("vm116_orm_adjust")
        .unwrap(org.hibernate.procedure.ProcedureCall.class)) {
    call.registerStoredProcedureParameter(1, Long.class, jakarta.persistence.ParameterMode.IN);
    call.registerStoredProcedureParameter(2, Integer.class, jakarta.persistence.ParameterMode.IN);
    call.setParameter(1, id);
    call.setParameter(2, delta);
    call.execute();
}
~~~

Oracle JPA pattern for the package summary (manual-only; use actual dialect/driver test):
~~~java
try (var call = em.createStoredProcedureQuery("vm116_rt_pkg.summary")
        .unwrap(org.hibernate.procedure.ProcedureCall.class)) {
    call.registerStoredProcedureParameter(1, Long.class, jakarta.persistence.ParameterMode.IN);
    call.registerStoredProcedureParameter(2, java.math.BigDecimal.class, jakarta.persistence.ParameterMode.INOUT);
    call.registerStoredProcedureParameter(3, java.math.BigDecimal.class, jakarta.persistence.ParameterMode.OUT);
    call.setParameter(1, tenantId);
    call.setParameter(2, initialTotal);
    call.execute();
    var total = (java.math.BigDecimal) call.getOutputParameterValue(2);
}
~~~

Two directions of synchronization:
- Before routine read/write: pending entity changes may not yet be SQL. Explicit flush is a predictable boundary for opaque JDBC work. Hibernate synchronized query spaces can trigger appropriate auto-flush; don't assume arbitrary routine SQL is visible to ORM, or every provider behaves the same.
- After routine mutation: a managed entity can still contain the old value, even after flush; refresh it or clear/reload with awareness of unflushed changes. Routine must maintain @Version/business constraints if it bypasses normal ORM writes. L2/query/application cache invalidation is a separate concern; no automatic general invalidation from external SQL. Envers/callbacks also do not capture arbitrary routine writes.

[Real Hibernate PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresRoutinePersistenceIT.java) verify explicit flush before JDBC function sees updated value, real ProcedureCall executes and managed entity is stale until refresh, rollback cancels routine writes. These tests do not assert private JDBC state or Oracle/JPA OUT support. For Oracle use same application ownership pattern but test actual parameters/cursors/dialect; do not treat PG evidence as Oracle evidence.

## 6. Routine design, privileges, package state and performance

Default rights differ. Prefer least privilege, schema-qualified objects, fixed signatures and bind values. PG functions may default to PUBLIC EXECUTE; for elevated SECURITY DEFINER revoke unnecessary grants in same deployment transaction and set a safe trusted search_path (trusted schemas then pg_temp), qualify referenced objects, avoid writable schemas. Oracle AUTHID DEFINER can intentionally expose a narrow API without granting table writes to callers, but review direct privileges/name resolution/dynamic SQL, INHERIT PRIVILEGES for invoker rights where required, and explicit EXECUTE grants. A passed tenant_id is a filter, not authorization. Enforce trusted identity and ownership independently; routine fixture has one schema and does not claim tenant security. Never construct routine names, SQL fragments or cursor identifiers from untrusted input. Oracle package variables may persist for a physical session across pooled requests and ordinary rollback does not reset them. Stateless packages preferred; if legacy state is unavoidable design explicit initialization/reset or discard broken connections. PG session settings/temp objects also have lifetime; PG schema is not an Oracle package.

Function optimizer attributes are promises: PG VOLATILE is default; STABLE may read a snapshot, IMMUTABLE must not depend on changing tables/time/session state. Do not mark a table-reading routine IMMUTABLE for speed. Oracle DETERMINISTIC/RESULT_CACHE have distinct contracts, not direct mapping. Keep predicates set-based, avoid row-by-row application calls; DB-side work can save round trips, but adds database CPU/load, locks and deployment coupling. Use EXPLAIN/actual plans and realistic data; no benchmark here. For Oracle PL/SQL array/bulk or SQL table function use separate measured lab if needed. Version routine signatures via migrations, use expand/contract for dependent clients, check grants, invalid objects and rollback plan. Oracle spec/body changes can invalidate dependent units and session state. PG CREATE OR REPLACE cannot change an existing function return type in place. [Migration lesson](VM-25-FLYWAY-MIGRATIONS.md).

## 7. Cache synchronization via database function — useful idea, not guaranteed CDC

The jOOQ article uses a table-returning function and a timestamp checkpoint to fetch changed aggregate data. A DB checkpoint rollback on cache update failure can enable replay, but it does not roll back already-applied Redis changes. An older timestamped write that commits later than a newer checkpoint can be missed; equal timestamps and deletion/tombstones need policy. The executable PG test establishes two transactions, commits the newer timestamp first, advances a watermark, then commits the older timestamp and proves it is missed by WHERE changed_at > watermark. No clock sleeps. The same logical hazard exists in Oracle if timestamp/sequence is treated as guaranteed commit order; Oracle SCN/redo and PG WAL/logical decoding are different mechanisms. A compound (time,id) key helps ties, not arbitrary late commits. Use durable transactional outbox with idempotent/version-aware consumption or CDC with appropriate commit-aware offset, replay, delete handling, retention and reconciliation. Cache-aside/TTL may be simpler for tolerable staleness. No jOOQ dependency, no Redis/CDC execution claim; the test is a negative control for the checkpoint assumption, not the author's exact fixture. [VM-27](../../../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md) · [VM-19 cache](../../../persistence/hibernate-performance/docs/VM-19-HIBERNATE-CACHE.md).

## 8. Decision cards / evidence

| Technique | When it solves the problem | When not / trade-offs | Evidence |
| --- | --- | --- | --- |
| SQL scalar/table function | data-local calculation/relational result | simple JPQL or query is easier; optimizer/migration coupling | real PG scalar + table query |
| Stored procedure with OUT/INOUT | legacy contract or cohesive data mutation | no automatic performance; explicit result/transaction mapping | PG native CALL outputs, Oracle manual package |
| CallableStatement / REF CURSOR | existing cursor-based API | large PG getObject materializes rows; normal SELECT preferred | PG actual cursor + fixed FETCH and close; Oracle manual cursor |
| Explicit caller-owned TX | composed atomic business workflow | independently committed maintenance must be separate | PG rollback/2D000, Oracle manual commit negative control |
| Hibernate ProcedureCall/refresh | existing ORM tx with DB side mutation | more synchronization/invalidation work; plain SQL read DTO often simpler | PG Hibernate tests |
| Elevated routine / package state | deliberate narrow DB API / legacy | security, pooled state, deployments; prefer invoker rights/stateless | documentation and manual notes; no privilege test |
| Poll checkpoint | tolerable loss/staleness with reconciliation | not reliable CDC by timestamp alone | late-commit negative control; outbox/CDC alternative |

[7 JDBC PG17 tests](../src/test/java/bg/hristomanov/education/sql/PostgresStoredRoutinesIT.java) · [2 Hibernate PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresRoutinePersistenceIT.java) · [Oracle19c manual script](../sql/oracle/vm116-stored-routines.sql) · [Exercises](../EXERCISES-STORED-ROUTINES.md) · [NotebookLM](../NOTEBOOKLM-STORED-ROUTINES.md).
Run from root: mvn -pl database/sql-labs,persistence/hibernate-performance -Ppostgres-integration verify (Docker). CI required. Oracle examples are not executed, no Oracle Java dependency added.

## Original sources (selected sections reviewed 2026-11-30)

- [Vlad resource lifecycle, 2019](https://vladmihalcea.com/best-way-call-stored-procedure-jpa-hibernate/); [Oracle, 2016](https://vladmihalcea.com/how-to-call-oracle-stored-procedures-and-functions-from-hibernate/); [PostgreSQL, 2016](https://vladmihalcea.com/how-to-call-postgresql-functions-from-hibernate/); [cache checkpoint/jOOQ, 2023](https://vladmihalcea.com/cache-synchronization-jooq-postgresql-functions/). Historical examples adapted to current APIs; negative controls are our extensions.
- [SQL Server article](https://vladmihalcea.com/how-to-call-sql-server-stored-procedures-and-functions-from-hibernate/) and [MySQL article](https://vladmihalcea.com/how-to-call-mysql-stored-procedures-and-functions-with-jpa-and-hibernate/) selected sections reviewed for shared JPA concept; their vendor-specific implementations are not part of PG/Oracle runtime scope. [SQL Server jOOQ](https://vladmihalcea.com/jooq-sql-server-stored-procedures/) returned 429; retain as partial-source.
- [pgJDBC routine calls](https://jdbc.postgresql.org/documentation/callproc/), [PG17 CALL](https://www.postgresql.org/docs/17/sql-call.html), [transaction management](https://www.postgresql.org/docs/17/plpgsql-transactions.html), [cursors](https://www.postgresql.org/docs/17/plpgsql-cursors.html), [CREATE FUNCTION](https://www.postgresql.org/docs/17/sql-createfunction.html), [CREATE PROCEDURE](https://www.postgresql.org/docs/17/sql-createprocedure.html).
- [Oracle19c JDBC extensions / REF CURSOR](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/Oracle-extensions.html), [AUTHID](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/invokers-rights-and-definers-rights-authid-property.html), [PL/SQL packages](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/plsql-packages.html), [transactions](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/transactions.html).
- [Jakarta Persistence 3.2 StoredProcedureQuery](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/StoredProcedureQuery.html), [Hibernate 7.4 ProcedureCall](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/procedure/ProcedureCall.html).

## Log-based recovery versus timestamp/ID checkpoint

[VM-27 CDC](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) adds an actual PG17 logical decoding test showing ID 2 commits before ID 1 and both are decoded; a high-watermark id > 2 misses the late commit. Oracle redo/SCN and connector checkpoint contracts are compared in the [runbook](VM-27-CDC-OPERATIONS-RUNBOOK.md). No full connector or Oracle mining runtime claim.
