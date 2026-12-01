# VM-20 extension · PostgreSQL 17 ↔ Oracle Database 19c — advanced SQL audit (P1)

> Oracle 19c is the comparison baseline, not a claim about 23ai/26ai. Official versioned references checked 2026-11-30. PG17 automated evidence: [Phase A](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java), [Phase B](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java). Oracle examples below are **manual-only; not executed in CI or on Oracle**. Use only a disposable Oracle 19c schema, with matching edition/privileges, auto-commit disabled for DML tests, and record actual version, results, errors and plan. DDL implicitly commits in Oracle: do setup/cleanup outside experiments.

## Decision contract

Shared business invariant ≠ identical SQL, execution plan, isolation or driver behavior. Prefer portable constructs if both supported engines must be maintained; otherwise explicitly choose and test the dialect-specific capability. Never emulate Oracle with H2 or infer it from PostgreSQL Testcontainers. Compare returned rows, effects and actual plans/locks, not cross-engine optimizer cost numbers. Database-specific feature without equivalent: say so, explain alternative and trade-offs, avoid fictional API. See [VM-20 baseline](VM-20-POSTGRESQL-ORACLE-COMPARISON.md).

| Concept | PostgreSQL 17 | Oracle 19c | Risk if copied |
| --- | --- | --- | --- |
| Join plans | Nested Loop / Hash / Merge, EXPLAIN ANALYZE | Nested Loops / Hash / Sort Merge; DBMS_XPLAN actual cursor | tuning controls differ |
| Row limiting | LIMIT or FETCH FIRST | FETCH FIRST / OFFSET; not with FOR UPDATE | syntax and queue locking |
| Set/analytics | VALUES in FROM, Boolean, FILTER | DUAL/UNION ALL, CASE, PIVOT | NULL/empty string and grouping |
| Isolation | RR snapshot; SERIALIZABLE SSI | READ COMMITTED; transaction snapshot SERIALIZABLE, ORA-08177 | assuming identical cross-row guarantees |
| Row locks | FOR UPDATE / NO KEY UPDATE / SHARE / KEY SHARE | SELECT FOR UPDATE, Oracle TX/TM semantics | incorrect conflict expectations |
| User locks | pg_advisory_* | DBMS_LOCK | lifetime / return code / allocation commits |
| Index/storage | HOT, fillfactor, GIN/GiST/BRIN, partial/INCLUDE | PCTFREE, undo, B-tree/bitmap/domain/function-based | no one-to-one feature mapping |
| Plan reuse | session PREPARE, custom/generic | shared cursor, bind peeking, adaptive cursor sharing | wrong diagnosis |
| JDBC | pgJDBC reWriteBatchedInserts | standard Oracle JDBC batching | property ignored / false counts |
| Partitions | native RANGE/LIST/HASH, partition-key uniqueness | RANGE/LIST/HASH/interval, local/global indexes | uniqueness and maintenance |
| Auditing | PL/pgSQL, TG_OP | PL/SQL :OLD/:NEW, autonomous TX option | incorrect rollback evidence |
| Replication | WAL/LSN, sync modes | redo/SCN, Data Guard transport/apply | stale reads and licensing |

<a id="relational"></a>

## Relational queries (VM-03)

For two latest events per parent use an identical stable ordering. PG LEFT JOIN LATERAL ... ON true with LIMIT 2; Oracle OUTER APPLY:

```sql
SELECT p.id AS parent_id, e.id AS event_id
FROM vm116_parent p
OUTER APPLY (
  SELECT id, occurred FROM vm116_event
  WHERE parent_id=p.id
  ORDER BY occurred DESC, id DESC
  FETCH FIRST 2 ROWS ONLY
) e
ORDER BY p.id, e.occurred DESC NULLS LAST, e.id DESC NULLS LAST;
```

CROSS APPLY instead of OUTER APPLY drops parents with no matches. Oracle SQL19c row limiting cannot be combined with FOR UPDATE; use an explicitly tested cursor/queue solution for work claiming. For relational division replace PG VALUES required(tag) with (SELECT 'A' tag FROM dual UNION ALL SELECT 'B' FROM dual) required; double NOT EXISTS and vacuous truth are unchanged; Oracle empty strings are NULL, so define non-null tag constraints accordingly. [Original lab](VM-03-ADVANCED-RELATIONAL-QUERIES.md), [Oracle SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html).

<a id="analytics"></a>

## Analytics, quantifiers and join algorithms (VM-03)

Use CASE WHEN predicate THEN 1 WHEN NOT(predicate) THEN 0 ELSE NULL END for true/false/unknown in Oracle SQL19c. Oracle also supports PERCENTILE_CONT/DISC WITHIN GROUP and analytic OVER (PARTITION BY ...); compare 10,20,30,40 plus NULL: p50 continuous=25, discrete=20, p75=32.5 (exact mode). CASE aggregation is portable; Oracle PIVOT implicitly groups by columns not consumed by pivot, so project only business key, pivot category and value.

```sql
SELECT service, ok, failed
FROM (SELECT service, metric, amount FROM vm116_metric)
PIVOT (MAX(amount) FOR metric IN ('ok' AS ok, 'failed' AS failed))
ORDER BY service;
```

Nested loops for selective probes, hash for equijoin, merge for ordered inputs are shared principles, not identical implementations. Oracle hints depend on query block, join order and eligibility; inspect actual plan rather than assert forced operator in production. For a sandbox query execute `SELECT /*+ GATHER_PLAN_STATISTICS */ ...` and fully fetch, then `SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST'))` immediately in same session (or pass the exact SQL_ID and child_number; requires privileges). Compare A-Rows, E-Rows, Starts, Buffers, not PG cost units. [Oracle joins](https://docs.oracle.com/en/database/oracle/oracle-database/19/tgsql/joins.html), [comparison conditions](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Comparison-Conditions.html), [continuous](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/PERCENTILE_CONT.html), [discrete](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/PERCENTILE_DISC.html), [DBMS_XPLAN](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_XPLAN.html).

<a id="indexes"></a>

## Index methods and UPDATE storage (VM-04)

Oracle B-tree is the usual OLTP default; bitmap indexes are useful for analytics with low DML concurrency, not a universal low-cardinality OLTP recommendation. Function-based indexes require matching expression/determinism; domain indexes (e.g. Oracle Text or spatial with appropriate setup) are workload-specific, not equivalent to PG GIN/GiST. No direct BRIN/GIN/INCLUDE syntax. For covering reads consider composite index (extra columns are index keys, not PG INCLUDE payload); index-only access depends on query, NULL keys and optimizer. Conditional unique index alternative exploits omission of all-NULL keys in a conventional Oracle B-tree:

```sql
CREATE UNIQUE INDEX vm116_active_email ON vm116_account
  (CASE WHEN active=1 THEN LOWER(email) ELSE NULL END);
-- Only active accounts contribute non-null keys. NOT NULL email and CHECK active IN (0,1).
-- Matching query expression may be required for access path; enforcement itself is independent.
```

This is not a general partial index with arbitrary WHERE predicate. Oracle local partial indexing on partitioned tables is a different feature. Oracle PCTFREE reserves block free space for updates; PG fillfactor/HOT optimizes tuple/index maintenance in a different MVCC storage architecture. Oracle reconstructs prior versions with undo; row growth may cause row migration if space is insufficient. No direct HOT ratio or pg_stat_xact_user_tables on Oracle; inspect segment/block behavior, undo/redo and actual workload. Do not copy percentage settings. [Oracle CREATE INDEX](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-INDEX.html), [logical storage](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/logical-storage-structures.html), [PG chapter](VM-04-ADVANCED-INDEXES-HOT.md).

<a id="plans"></a>

## Prepared/cursor plan sharing (VM-18)

Oracle: shared SQL area and child cursors; bind peeking at hard parse and adaptive cursor sharing may lead to bind-sensitive/bind-aware child cursors. PG: prepared statements and custom/generic choice per backend. Not the same lifecycle or counters. In an owned schema inspect actual SQL_ID, CHILD_NUMBER, PLAN_HASH_VALUE, EXECUTIONS, IS_BIND_SENSITIVE and IS_BIND_AWARE from V$SQL where SQL_ID = :id; inspect actual child cursor with DBMS_XPLAN. Do not assert creation of multiple child cursors from a tiny fixture; no exact mapping to force_custom_plan/force_generic_plan or pgJDBC prepareThreshold. Binds remain preferred for security and parse reuse. Cost: shared pool/child cursor growth vs per-execution planning; diagnose bind skew first. [Oracle cursor sharing](https://docs.oracle.com/en/database/oracle/oracle-database/19/tgsql/improving-rwp-cursor-sharing.html), [PG chapter](VM-18-POSTGRESQL-PLAN-CACHE.md).

<a id="isolation"></a>

## Isolation and cross-row invariants (VM-06)

| Isolation | PG17 | Oracle 19c |
| --- | --- | --- |
| READ COMMITTED | statement snapshot | statement-level read consistency via undo |
| REPEATABLE READ | transaction snapshot; write skew possible | no separately named RR level |
| SERIALIZABLE | SSI detects dangerous dependencies; 40001 | transaction-consistent view; ORA-08177 for conflicting updates to data changed after transaction began |
| READ ONLY | explicit read-only mode | SET TRANSACTION READ ONLY: stable snapshot and no ordinary DML |

Do **not** rely on Oracle SERIALIZABLE to reject the PG different-row write-skew schedule. Shared invariant owner row and atomic conditional updates (all participating writers use same protocol) are a portable design, or declarative constraints where possible. If Oracle reports 8177 or PG reports 40001, roll back and retry the whole business transaction with bounded retry/backoff and side-effect idempotency; Oracle and PG differ in post-error transaction state. Oracle undo retention matters for long reports (ORA-01555); not an exact equivalent to PG vacuum.

Manual two-session exercise: create vm116_duty(id NUMBER PRIMARY KEY, on_call NUMBER NOT NULL CHECK(on_call IN (0,1))) in disposable schema, insert (1,1),(2,1) as separate INSERTs and COMMIT. In A and B, disable auto-commit, finish any previous TX, SET TRANSACTION ISOLATION LEVEL SERIALIZABLE, SELECT COUNT(*) WHERE on_call=1 (both should see 2). A updates id=1 to 0; B updates id=2 to 0. Commit each if no error; capture actual outcome, any ORA error, final count from fresh transaction. This is a deliberately broken protocol (do not expect PG SSI result); same-row conflict can separately demonstrate ORA-08177. For safe variant introduce one shared quota row with remaining=2, all writers UPDATE quota SET remaining=remaining-1 WHERE remaining>1; only proceed to own duty update when row count=1 in same TX; rollback on failure. Prefer READ COMMITTED plus that explicit invariant, and test conflicts. No Oracle outcome measured yet.

Oracle row trigger that queries the currently modified table can hit ORA-04091; use statement-level/compound trigger for appropriate timing, not as sole concurrency protection. Example PL/SQL AFTER STATEMENT check count and RAISE_APPLICATION_ERROR(-20001,...) catches single-statement violation but can still miss concurrent separate-row updates under snapshots. [Oracle concurrency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html), [DML triggers](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/dml-triggers.html), [PG lab](VM-06-WRITE-SKEW-TRIGGERS.md).

<a id="fk"></a>

## Foreign-key indexing and locks (VM-07)

Both engines enforce FK without automatically indexing child key. In Oracle, missing child-side index can also cause stronger child-table lock during parent key update/delete or MERGE; ordinary insert of parent is different. Index appropriate leading child columns when needed, avoid duplicate index. Oracle does not expose PG FOR NO KEY UPDATE/KEY SHARE; do not infer child insert conflict matrix from PG. For Oracle use SELECT ... FOR UPDATE NOWAIT/WAIT n/SKIP LOCKED and validate the actual use case. Typical lock errors: ORA-00054 (NOWAIT resource busy, context matters), ORA-30006 (WAIT timeout), ORA-00060 (deadlock); use vendor error code and SQLSTATE mapping of actual JDBC driver rather than reusing 55P03/40P01.

Manual experiment: committed parent id 1 and child FK. A holds SELECT id FROM parent WHERE id=1 FOR UPDATE. B tries same parent lock NOWAIT; expect contention, rollback B. Compare a child insert separately with indexed/unindexed FK and a parent key modification scenario; document observed locks (V$LOCK/V$SESSION with DBA permissions), not PG-specific result. Queue: Oracle FOR UPDATE SKIP LOCKED with tested cursor/claim transaction, not FETCH FIRST ... FOR UPDATE; enforce idempotency. [Oracle SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html), [Oracle locks/FKs](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html), [PG chapter](VM-07-FOREIGN-KEY-LOCKING.md).

<a id="advisory"></a>

## Cooperative application locks (VM-07)

Oracle DBMS_LOCK needs grant, bounded namespace allocation and collision handling. Example with DBA-reserved numeric test key (not arbitrary shared production ID), PL/SQL in two physical sessions:

```sql
DECLARE
  rc PLS_INTEGER;
BEGIN
  rc := DBMS_LOCK.REQUEST(id=>1160042, lockmode=>DBMS_LOCK.X_MODE,
                          timeout=>0, release_on_commit=>TRUE);
  DBMS_OUTPUT.PUT_LINE('request=' || rc);
END;
/
```

Expect 0 for A; 1 for B while held; after A commit/rollback B can request again. Check code 4 (already owned) explicitly; no grant on error. Use same transaction for protected work. release_on_commit=>FALSE retains session lock; explicit release or session end required, pool checkout does not end session. ALLOCATE_UNIQUE commits, so allocate outside business transaction; ALLOCATE_UNIQUE_AUTONOMOUS is different. A normal writer ignoring DBMS_LOCK can still change data, so keep constraints. [DBMS_LOCK](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_LOCK.html), [PG chapter](VM-07-POSTGRESQL-ADVISORY-LOCKS.md).

<a id="batch"></a>

## JDBC batching (VM-14)

Oracle standard JDBC PreparedStatement.addBatch/executeBatch with autoCommit=false. Separate statements, round trips, row counts and generated keys. PG's reWriteBatchedInserts does not exist in Oracle JDBC; INSERT ALL or explicit bulk loading are separate mechanisms with different statement trigger and SQL contracts. On duplicate error capture BatchUpdateException.getUpdateCounts(), vendor error and rollback; prior successful statements may exist inside transaction. Do not assume PG exact statement trigger counts. For Oracle use a dedicated statement trigger counter or SQL trace in a separate manual experiment, compare real committed rows, driver version and round trips. [Oracle JDBC update batching](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/performance-extensions.html), [PG lab](VM-14-JDBC-BATCH-REWRITE.md).

<a id="partition"></a>

## Partitioning (VM-31)

Oracle RANGE values less than are upper-exclusive and lower bound derives from previous partition; earliest partition has no lower bound, unlike PG explicit FROM/TO. To match Jan/Feb create initial p_before (or define appropriate validation policy):

```sql
CREATE TABLE vm116_measurement(id NUMBER, day_value DATE NOT NULL)
PARTITION BY RANGE(day_value) (
  PARTITION p_before VALUES LESS THAN (DATE '2026-01-01'),
  PARTITION p_jan VALUES LESS THAN (DATE '2026-02-01'),
  PARTITION p_feb VALUES LESS THAN (DATE '2026-03-01')
);
CREATE UNIQUE INDEX vm116_m_local ON vm116_measurement(id, day_value) LOCAL;
-- Alternative if business identity requires globally unique id:
-- CREATE UNIQUE INDEX vm116_m_global ON vm116_measurement(id);
```

Local unique index must include partition key; global unique can enforce identity across partitions. Validate actual constraint backing and index maintenance on detach/drop/truncate/move; Oracle DDL commits implicitly. Interval partitioning may automate future partitions but isn't PG RANGE behavior. Inspect actual PSTART/PSTOP (KEY can indicate dynamic pruning); no claim exact plan. Test duplicate id across dates according to selected uniqueness strategy and boundary >= March 1 (no partition unless configured); test data type/timestamp carefully (Oracle DATE includes time). Partitioning/features may require edition/option licensing; verify entitlements first. [Partition concepts](https://docs.oracle.com/en/database/oracle/oracle-database/19/vldbg/partition-concepts.html), [Pruning](https://docs.oracle.com/en/database/oracle/oracle-database/19/vldbg/partition-pruning.html), [PG chapter](VM-31-TABLE-PARTITIONING.md).

<a id="audit"></a>

## Transactional audit (VM-27)

PL/SQL row triggers use INSERTING/UPDATING/DELETING and :OLD/:NEW. A normal audit trigger inserts into audit table in same transaction; parent rollback also rolls back audit. Autonomous trigger can commit independently, so it is inappropriate for committed-change-only history; can be relevant for separately designed attempted-action audit, with deadlock/privilege and correlation considerations. Statement triggers differ from row triggers, TRUNCATE/DDL require separate handling. See [Oracle manual script](../sql/oracle/vm116-advanced-sql.sql) and [DML triggers](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/dml-triggers.html), [PG chapter](VM-27-POSTGRESQL-AUDIT-TRIGGERS.md).

<a id="diagnostics"></a>

## Production diagnostics and replicas (VM-21/26)

Oracle actual plan: DBMS_XPLAN.DISPLAY_CURSOR; A-Rows/E-Rows and Starts, buffers if collected. SQL trace via DBMS_MONITOR (scoped session/module/action; binds off unless approved; restore after diagnostic); DBMS_APPLICATION_INFO module/action or client identifier can correlate app requests, clear/reset when returning pooled connections. Oracle SGA/shared pool/PGA/undo/redo and waits (TX/TM, IO, etc.) require Oracle-specific diagnosis, not PG work_mem/shared_buffers/VACUUM. Do not recommend AWR/ASH/SQL Monitor unconditionally: verify licensing and privileges. Read-only transaction isn't replica routing on either engine. Data Guard distinguishes redo transport and apply; query V$DATAGUARD_STATS on standby, check apply lag, transport lag and DATUM_TIME freshness; lag estimates do not guarantee read-your-writes. Oracle Active Data Guard read-with-apply requires appropriate licensing; use primary for consistency-critical reads unless explicitly fenced. No standby provisioned/tested here. [DBMS_MONITOR](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_MONITOR.html), [DBMS_XPLAN](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_XPLAN.html), [Data Guard stats](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-DATAGUARD_STATS.html), [PG chapter](VM-21-POSTGRESQL-DIAGNOSTICS-EXTENSION.md).

## Evidence and exit

Run [single-session Oracle script](../sql/oracle/vm116-advanced-sql.sql) only in a clean disposable schema; run concurrency/DBMS_LOCK/partition examples separately with permissions/licensing. Record Oracle version, driver, SQL_ID and actual results before changing status to verified. Preserve PG tests. Explain when portable SQL suffices, when vendor-specific feature matters, what is lost, and which claims require actual Oracle execution. No measured Oracle timings, cross-engine benchmark or completed Oracle CI are claimed.

### Практическа Oracle диагностика (VM-04/18/21)

[Oracle 19c execution diagnostics ↔ PG17](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) — actual cursor, SQL_ID/child, E-Rows/A-Rows/Starts, bind peeking/ACS, histograms, waits, SQL predicates, safe manual SQL and real PG integration contracts. Oracle manual-only.

## Practical relational cardinality comparison

[VM-01/03](VM-01-03-RELATIONAL-CARDINALITY.md) compares PG17/Oracle19c JOIN USING qualifier rules, null-safe reconciliation, scalar cardinality errors, LATERAL/APPLY, rate precision and random/sampling syntax with eight real PG tests and Oracle manual SQL. No Oracle runtime.

## Database monitoring — live waits and interval diagnostics (VM-21/26)

[Practical PostgreSQL 17 / Oracle 19c runbook](VM-21-DATABASE-MONITORING.md) — blocker graph, SQL counter deltas, CPU/I/O/memory, timeout boundaries, Hikari metrics and Oracle licensing. Oracle manual-only; PG integration tests await CI.
