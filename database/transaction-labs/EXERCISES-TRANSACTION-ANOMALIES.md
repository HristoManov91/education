# Exercises — VM-06/07 transaction anomalies (PG17 / Oracle19c)

Read [the chapter](docs/VM-06-07-TRANSACTION-ANOMALIES.md). Oracle manual-only; PG17 CI evidence separate. Prepare a new disposable Oracle schema and execute [setup and one-session checks](../sql-labs/sql/oracle/vm116-transaction-anomalies.sql) once. SQL*Plus/SQLcl autocommit OFF. Use two physical sessions A/B to same schema. Start each scenario with no open transaction; never run destructive DDL against production. The following schedules are expected results, not observed Oracle results.

## 1. Two stale authorizations, one correct invariant

In both sessions A and B SELECT balance FROM vm116_tx_account WHERE id=1; each sees 100. In A execute UPDATE vm116_tx_account SET balance=balance-80 WHERE id=1; UPDATE vm116_tx_account SET balance=balance+80 WHERE id=2; COMMIT. In B execute identical statements (based on its stale decision), COMMIT. Observer expects -60 / 160. Explain why atomicity did not solve this.

Repeat with IDs 3/4. Both first read 100. A executes UPDATE vm116_tx_account SET balance=balance-80 WHERE id=3 AND balance>=80; row count 1. A credits id=4 by 80 and commits. B executes the guarded debit and expects 0 rows; do NOT credit, ROLLBACK. Observer expects 20 / 80. This schedule verifies stale decision after commit, not an in-flight write restart. Optional additional exercise: initiate B guarded UPDATE while A holds the lock; complete A from its own session; inspect whether B returns 0 and record actual Oracle version/outcome. Bound waits and clean up.

## 2. Statement snapshot vs transaction snapshot

A: SELECT amount FROM vm116_tx_snapshot WHERE id=1; SELECT COUNT(*) FROM vm116_tx_snapshot WHERE id BETWEEN 1 AND 3; expect 10 and 2. B: UPDATE vm116_tx_snapshot SET amount=20 WHERE id IN (1,2); INSERT INTO vm116_tx_snapshot VALUES(3,30); COMMIT. A: SELECT amount FROM vm116_tx_snapshot WHERE id=2; repeat count; expect 20 and 3. ROLLBACK A.

For the second run, A: SET TRANSACTION READ ONLY (first statement in a new transaction), then read id=11 and count in range 11..13. B updates 11/12 to 20, inserts 13=30, commits. A still reads id=12 amount=10 and count=2; ROLLBACK. New transaction sees sum=70. Oracle READ ONLY is appropriate for this report; PG repeatable read is not Oracle's syntax. Do not confuse these stable snapshots with proof of SSI. See the [cross-row write skew lab](../sql-labs/docs/VM-06-WRITE-SKEW-TRIGGERS.md).

## 3. Error recovery and version tokens

Run the setup script assertions: earlier Oracle DML remains pending after a caught ordinary duplicate, rollback to savepoint removes row 3 but keeps row 2; row 4 is committed. Explain how PG returns 23505 and then 25P02 until rollback to the savepoint. Why is Spring rollback-only different? Why does timestamp(0) permit a stale CAS, but incrementing version does not? What happens with external HTTP side effects and ambiguous commit?

## 4. Evidence

PG: mvn -pl database/transaction-labs -Ppostgres-integration verify (Docker); [seven contracts](src/test/java/bg/hristomanov/education/tx/PostgresTransactionAnomaliesIT.java). Record engine/version, isolation, two sessions, affected row counts, errors and final state. Do not mark Oracle passed without actual execution. Extend exercise to conflicting lock order, cross-row invariant and fresh transaction retry using [existing manual guide](POSTGRESQL-ORACLE-TRANSACTIONS.md#manual) rather than duplicating prior fixtures.
