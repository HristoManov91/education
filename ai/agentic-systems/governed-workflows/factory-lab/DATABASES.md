# Database-specific claim and recovery — PostgreSQL 17 vs Oracle 19c

The invariant is **one held item per project**, not "one row selected by any worker." Lock the project gate before testing dependencies/active state and claiming. Every queue mutation follows the same lock order. Keep the claim transaction short; never hold a DB row lock while calling an agent, OPA, CI or Git provider. Store epoch and deadline in the database, and compare the exact claim when processing callbacks. Read-committed snapshots, transaction errors, clocks and driver behavior require real engine tests.

## PostgreSQL 17 — executable

See [schema](src/main/resources/schema.sql) and [queue](src/main/java/edu/factory/SpecQueue.java). The claim transaction starts with:

```sql
SELECT paused, halted FROM sf_project
WHERE project_id = ? FOR UPDATE SKIP LOCKED;
```

A missing result means no claim (possibly locked, not necessarily nonexistent). While holding the project row, select the first QUEUED item with all dependencies DONE, ordered by explicit position and item ID, with LIMIT 1. The project lock serializes changes within that project; a partial unique index on project_id WHERE state IN held states independently prevents two held rows. This is a queue-specific inconsistent view when skipping locks, not a way to read a complete business report. Other projects can progress. Bound statement/lock deadlines and rollback failed transactions. timestamptz via OffsetDateTime, boolean, bigint and PostgreSQL partial index are engine-specific choices.

## Oracle 19c — manual-only adaptation

The same project-row lock query is supported (use prepared binds, SQL numeric flags or Java boolean conversion). Oracle 19c lacks SQL BOOLEAN and PostgreSQL partial indexes. Use NUMBER(1) CHECK (0,1), NUMBER(19,0) with Java-long bounds, VARCHAR2 and TIMESTAMP WITH TIME ZONE. An equivalent conditional unique index can use a function-based expression returning NULL outside held states; verify NULL/index semantics in the actual deployment.

```sql
CREATE UNIQUE INDEX sf_one_held ON sf_item (
  CASE WHEN state IN ('STARTING','RUNNING','AWAITING_REVIEW','RECONCILE')
       THEN project_id ELSE NULL END
);
```

For the first ready item after the project lock, use an ordered SELECT with FETCH FIRST 1 ROW ONLY **without** an item FOR UPDATE. Oracle19c row_limiting_clause cannot be combined with FOR UPDATE. The project row provides the synchronization boundary; all mutations must honor it. For a different multi-consumer row-level dequeue design, use a top-level FOR UPDATE SKIP LOCKED cursor with controlled fetch, or Oracle AQ, and measure actual locking behavior. Do not copy PostgreSQL LIMIT syntax or assume fetch/lock semantics are identical. Avoid Oracle DDL inside a business transaction (implicit commit). Map ORA lock/deadlock errors separately; PG transaction can be aborted until rollback. No retry on unknown external effect.

Manual test checklist using disposable Oracle19c schema and two JDBC connections: (1) A locks project P, B SKIP LOCKED returns no claim; B claims Q. (2) release A, race two P claims, verify unique held invariant. (3) persist STARTING then close/reopen; expire into RECONCILE, no duplicate execution. (4) only authoritative no-effect receipt releases old attempt; stale epoch rejected. (5) exact-head integration observed before dependants become eligible. Record version, transaction isolation, actual SQL, errors and row state. No Oracle test is claimed executed.

[PostgreSQL 17 SELECT](https://www.postgresql.org/docs/17/sql-select.html) · [Oracle19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html) · [Oracle PL/SQL transaction control](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/transaction-processing-and-control.html).
