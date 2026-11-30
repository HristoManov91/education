# Oracle 19c — two-session transaction exercises (manual-only)

Run only in authorized disposable schema, not production. Open two *physical* sessions A and B in same schema with auto-commit off. Set query timeout in client, know how to cancel, rollback both sessions after each scenario. SQL*Plus SET AUTOCOMMIT OFF; do not use automatic transaction commit. Setup DDL outside test transactions.

```sql
CREATE TABLE vm116_tx_pair(id NUMBER PRIMARY KEY, quantity NUMBER NOT NULL);
INSERT INTO vm116_tx_pair VALUES(1,10);
INSERT INTO vm116_tx_pair VALUES(2,20);
CREATE TABLE vm116_merge_demo(k VARCHAR2(50) PRIMARY KEY, n NUMBER NOT NULL);
COMMIT;
```

## Read consistency

| Step | A | B |
| --- | --- | --- |
| 1 | ROLLBACK; SET TRANSACTION ISOLATION LEVEL READ COMMITTED; | ROLLBACK; |
| 2 | SELECT quantity FROM vm116_tx_pair WHERE id=1; → 10 | |
| 3 | | UPDATE vm116_tx_pair SET quantity=12 WHERE id=1; COMMIT; |
| 4 | SELECT same → 12 expected; ROLLBACK; | |

Reset row to 10 and COMMIT. Repeat with A SET TRANSACTION READ ONLY (first statement); expect 10 twice, B still commits 12. A ROLLBACK; reset. Repeat with A SERIALIZABLE, after B commits new value try A UPDATE of same row; record ORA-08177 expectation, rollback A. This is same-row conflict, not proof of PG SSI. See [cross-row write skew](../sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#isolation).

## Lock conflict

A: SELECT id FROM vm116_tx_pair WHERE id=1 FOR UPDATE; B: SELECT id FROM vm116_tx_pair WHERE id=1 FOR UPDATE NOWAIT; expected ORA-00054. B ROLLBACK; A ROLLBACK. B retries and acquires. Try WAIT 1 and capture actual error, release both. In queue tests avoid FETCH FIRST combined with FOR UPDATE (19c limitation).

## Deadlock

A updates row 1; B updates row 2 (both no commit). Execute A UPDATE row 2 (wait). B UPDATE row 1 from independent session. Expected one ORA-00060; failed statement undone, earlier statements of victim not necessarily undone. Explicitly rollback victim immediately so other statement can complete; rollback other as well. If timeout/cancel occurs, mark inconclusive rather than claiming deadlock. Compare [PostgreSQL deadlock lab](src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java). In application use fixed lock acquisition order and rollback entire business operation.

## Concurrent MERGE on absent key

In both sessions use:
```sql
MERGE INTO vm116_merge_demo t
USING (SELECT 'K' k, 1 n FROM dual) s
ON (t.k=s.k)
WHEN MATCHED THEN UPDATE SET t.n=t.n+s.n
WHEN NOT MATCHED THEN INSERT(k,n) VALUES(s.k,s.n);
```
A executes on empty table, holds TX. Start B same MERGE while A uncommitted; observe wait (bounded client timeout). A COMMIT, B may fail with ORA-00001 (do not assume PostgreSQL ON CONFLICT behavior); record actual release/error. B rollback on failure; inspect committed state fresh. If retry is semantically required, fresh TX may now match existing row. For idempotent creation rather than increments, compare stored fingerprint and return prior outcome, don't increment on duplicate. Repeat with different keys and with A rollback. No actual Oracle execution claimed.

## Capture evidence

Version/RU, driver and tool, auto-commit settings, exact SQL, isolation, results/errors, session ordering, observed final state; if blocked or missing privileges, document. For failed statements/savepoints/DDL see [single-session script](../sql-labs/sql/oracle/vm116-transactions.sql). No test scripts should hold locks after completion.

## Допълнение: JPA aggregate locking

[Двусесийни root CAS и pessimistic lock упражнения](ORACLE-JPA-LOCKING-EXERCISES.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.
