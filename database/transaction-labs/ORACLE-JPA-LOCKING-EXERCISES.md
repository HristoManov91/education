# Oracle 19c — aggregate coordination and locking manual lab

> [JPA lock modes](../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md), [Retry policy](../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md), [Oracle transaction exercises](ORACLE-TRANSACTION-EXERCISES.md). **Manual-only, not executed.** SQL illustrates the DB contract; it does not prove Hibernate-generated SQL or actual Oracle driver exception translation.

Run [setup script](../sql-labs/sql/oracle/vm116-aggregate-locking.sql) once in a new disposable schema. DDL implicitly commits; do not run against production/shared schemas. Two physical sessions A/B, autocommit OFF, normal READ COMMITTED. No test thread can share a physical connection. Explicit rollback/commit and close sessions. Use bounded client/statement timeout, don't leave blocking transactions.

## A. Child version checks alone (root 1)

1. A: SELECT version_no, capacity FROM vm116_lock_root WHERE id=1; SELECT SUM(units) FROM vm116_lock_line WHERE root_id=1; expected 0,100,80.
2. B: same reads, then UPDATE vm116_lock_line SET units=60,version_no=version_no+1 WHERE id=12 AND version_no=0; verify 1 row, COMMIT.
3. A: use earlier decision, UPDATE vm116_lock_line SET units=60,version_no=version_no+1 WHERE id=11 AND version_no=0; verify 1 row, COMMIT.
4. Fresh SELECT SUM(units) WHERE root_id=1; expected 120. This is intentionally incorrect business behavior despite row versions.

## B. Root CAS protocol (root 2)

1. A: read root version_no=0 and total=80.
2. B: read same root version and total; update line 22 to 60/version1 WHERE expected version0; UPDATE vm116_lock_root SET version_no=version_no+1 WHERE id=2 AND version_no=0; verify both affect 1 row, COMMIT.
3. A: update line 21 to 60/version1 WHERE expected version0 (1 row); same root conditional UPDATE WHERE id=2 AND version_no=0 (expected 0 rows). ROLLBACK entire transaction, not just root statement.
4. Fresh query verifies expected total 100, root version1, line21=40/version0, line22=60/version1. No exception from zero rows is required at DB level; the application must reject. Retry must reread capacity and new total, not just reissue UPDATE.

## C. Pessimistic protocol (root 3)
1. A: SELECT id FROM vm116_lock_root WHERE id=3 FOR UPDATE; then read total (80).
2. B: ordinary SELECT of root and total can read committed state; then SELECT id FROM vm116_lock_root WHERE id=3 FOR UPDATE NOWAIT; expected ORA-00054. ROLLBACK B. Do not issue independent child write bypassing protocol.
3. A: update line 31 to 60/version1, advance root version as required, COMMIT. 
4. B: acquire FOR UPDATE in fresh TX, read total=100, reject further increment, ROLLBACK.
5. Explain why Oracle PESSIMISTIC_READ may be implemented by the same FOR UPDATE (no PG FOR SHARE syntax). Compare PG locking readers with the PostgreSQL-only integration test. WAIT n is seconds in native SQL; JPA lock timeout hint is milliseconds and not universally honored. No promise of wait-free table locks.

Record actual Oracle version, SQL, counts, errors and before/after state. To test ORM repeat shared Java scenarios with actual Oracle dialect/driver, migrations and transaction config in disposable schema; do not use H2 Oracle mode as evidence. Verify exception translation and force-increment timing separately. No Oracle CI.
