# VM-06/07 — Transaction anomalies, atomic business invariants and error recovery

> Production extension of [isolation/MVCC](VM-06-MVCC-ISOLATION.md) and [locking](VM-07-LOCKING.md), not a new module. PostgreSQL 17 executable tests; Oracle 19c manual-only. Evidence is not interchangeable. [Canonical transaction comparison](../POSTGRESQL-ORACLE-TRANSACTIONS.md) · [Database index](../../README.md).

## 1. Production case: an atomic transfer is not necessarily a correct transfer

A service has 100 units available. Two requests independently read 100 and each authorizes a transfer of 80. The naïve implementation uses a transaction for debit and credit, but still uses the stale Java decision. Atomicity ensures the two writes succeed or fail together; it does not ensure the authorization condition is still true at write time. Even an atomic increment/decrement is insufficient if the business condition is not included in the write.

This is an independently designed synthetic fixture inspired by the race-condition article, not a reconstruction of a real attack. Amounts are positive bounded integers, not a full financial ledger; authentication, currency, ledger reconciliation and durable idempotency are outside the executable fixture.

~~~mermaid
sequenceDiagram
    participant A as Request A (TX A)
    participant DB as DB row: balance=100
    participant B as Request B (TX B)
    A->>DB: SELECT balance = 100
    B->>DB: SELECT balance = 100
    A->>DB: conditional debit 80 (1 row)
    A->>DB: credit 80 + COMMIT
    B->>DB: conditional debit 80 (0 rows)
    B->>DB: ROLLBACK / business rejection
~~~

Both PostgreSQL and Oracle READ COMMITTED permit the stale read. PostgreSQL rechecks the UPDATE predicate on a concurrently changed row after waiting, if necessary. Oracle also supports conditional DML with write consistency and row locking, but its statement restart and internal locking mechanism are not PostgreSQL EvalPlanQual. The deterministic lab below has both reads before A commits, then B executes its UPDATE after A commits; it does not claim to measure Oracle restart internals or concurrent wait timing.

Bad (check-then-act):
~~~sql
SELECT balance FROM account WHERE id = :source;
-- Java checks a snapshot of balance, which can become stale.
UPDATE account SET balance = balance - :amount WHERE id = :source;
UPDATE account SET balance = balance + :amount WHERE id = :destination;
~~~

Good (conditional DML, positive amount, distinct accounts, all operations in the same transaction):
~~~sql
UPDATE account SET balance = balance - :amount
WHERE id = :source AND balance >= :amount;
-- application MUST check affected row count = 1 before credit
UPDATE account SET balance = balance + :amount WHERE id = :destination;
-- application MUST check affected row count = 1; otherwise rollback BOTH
~~~

JDBC uses positional '?' binds; above named binds are pseudocode, not JDBC syntax. [Executable implementation and assertions](../src/test/java/bg/hristomanov/education/tx/PostgresTransactionAnomaliesIT.java): negative control produces -60 and 160; guarded case produces 20 and 80; missing destination rolls the debit back. The negative-control schema intentionally omits a nonnegative CHECK. In production also add CHECK(balance >= 0) as defense in depth; a check failure requires rollback of the business operation. Validate amount and authorization before DML, not just at the database. Affected count zero means missing or insufficient source; distinguish only when business/security policy allows it. A transaction that spans calls to independently acquired connections or external systems does not provide this local atomicity.

Decision: use conditional DML when one shared row owns a simple invariant. For a more complex decision, acquire the owner row lock before re-reading or use a correctly versioned shared aggregate. In multi-account transfers, use a consistent lock order (e.g. ascending account IDs) or handle deadlocks with bounded whole-unit retry; the fixture has one debit direction, not a bidirectional lock-order implementation. Do not retry insufficient funds blindly. Use a stable idempotency key and reconciliation for ambiguous commit; external effects need outbox/idempotent consumers. Cross-row predicate invariants need a shared owner/constraint/proven isolation strategy, not independent row checks. See [write skew](../../sql-labs/docs/VM-06-WRITE-SKEW-TRIGGERS.md) and [aggregate root](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md).

## 2. Read anomalies are different questions

| Phenomenon | Example | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- | --- |
| Dirty read | Read someone else's uncommitted write | Never exposed at standard isolation levels; READ UNCOMMITTED behaves as READ COMMITTED | No READ UNCOMMITTED isolation; ordinary consistent reads do not see uncommitted changes |
| Non-repeatable read | Same row read twice, committed value changes | Possible RC; prevented RR/SSI | Possible RC; transaction-consistent SERIALIZABLE/READ ONLY prevents it |
| Phantom read | Re-run predicate; newly committed matching rows appear | Possible RC; PG RR prevents it beyond SQL standard minimum | Possible RC; SERIALIZABLE/READ ONLY prevents it |
| Read skew | Individually valid statements read different versions of related rows | Possible RC; transaction snapshot prevents mixed versions for ordinary reads | Same distinction between statement consistency and transaction consistency |
| Lost update / stale decision | Overwrite or make a write decision based on an old value | RC permits stale decisions; RR/SSI can reject concurrent same-row update with 40001, but does not detect stale state from earlier completed transactions | RC permits stale decisions; SERIALIZABLE may reject updating a row changed since the transaction began (ORA-08177); does not protect earlier web requests |
| Write skew | Two transactions change different rows after checking same predicate | RR may permit; SSI rejects a nonserializable schedule when all participants perform the invariant reads/writes appropriately | SERIALIZABLE is not PG SSI; do not assume same predicate dependency protection |

Fixture: a report reads amount=10 from row 1 and count=2. Another connection updates both rows to 20, inserts row 3 amount=30, commits. The report's RC read of row 2 now sees 20 and count=3; with PG RR it sees 10/count=2. A new transaction sees the committed state. Separate RU test demonstrates that an uncommitted change remains invisible in PG even if the requested JDBC isolation is READ_UNCOMMITTED.

One ordinary SQL statement joining/aggregating related data can often provide a single consistent snapshot without a long transaction. Choose RR (PG) or READ ONLY/SERIALIZABLE (Oracle) for a genuinely multi-statement consistent report. Do not translate JDBC TRANSACTION_REPEATABLE_READ to Oracle; set Oracle transaction mode before other statements. A Hibernate first-level cache can mask changes to a managed entity while a scalar query observes a new snapshot; use raw JDBC for the lab and do not infer database isolation from object identity. A long report consumes old versions: PG vacuum horizon/tuple retention and Oracle undo retention/ORA-01555. No fixed latency or memory claim.

2PL theory: acquire locks in a growing phase, release in a shrinking phase. Strict 2PL holds exclusive locks until the transaction ends; other variants differ. A lock compatibility matrix describes explicit locks, not ordinary MVCC SELECT. PG maintains tuple versions and visibility snapshots (transaction status and in-progress transactions matter, not simply xmin < xid); Oracle reconstructs consistent reads using undo and SCN. Both still use locks for conflicting writes. Serializability means equivalence to a serial outcome, not physically executing every transaction sequentially or guaranteeing external real-time order. Reuse existing [SSI experiment](../../sql-labs/docs/VM-06-WRITE-SKEW-TRIGGERS.md).

## 3. NOWAIT, predicate locking and failed statements

NOWAIT is a latency policy for conflicting row locks, not an isolation level. PG FOR UPDATE NOWAIT reports 55P03; Oracle FOR UPDATE NOWAIT typically reports ORA-00054 (WAIT timeout can report ORA-30006). A row NOWAIT clause does not promise all required table/metadata locks or all other resources are instant. PG exposes FOR SHARE/NO KEY UPDATE/KEY SHARE; Oracle FOR UPDATE is exclusive row locking, not the same compatibility matrix. Pessimistic locks on existing rows block conflicting UPDATE/DELETE, but do not inherently prevent an INSERT of a different matching row. FK/unique checks and explicit parent locks may introduce extra conflicts. Use owner locks, constraints or PG SSI for predicate invariants; see [FK locking](../../sql-labs/docs/VM-07-FOREIGN-KEY-LOCKING.md).

| Failure in an explicit transaction | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Duplicate key | 23505; transaction is failed unless recovered by rollback to a preceding savepoint; subsequent ordinary statement 25P02 | ORA-00001 rolls back failed statement; earlier DML remains pending |
| Deadlock victim | 40P01; failed transaction scope (savepoint may limit recovery where appropriate) | ORA-00060 rolls back involved statement; earlier work/locks may remain |
| Serialization conflict | 40001, rollback/retry whole logical unit | ORA-08177, do not commit earlier partial business work; rollback/retry whole logical unit |
| Explicit optional SQL sub-operation | SAVEPOINT, ROLLBACK TO SAVEPOINT, RELEASE SAVEPOINT | SAVEPOINT, ROLLBACK TO; no PG-style RELEASE SAVEPOINT statement |

Good policy: a failed business operation always rolls back the complete unit on both engines. Only explicitly optional local JDBC work may be isolated using a savepoint. The PG lab writes row 2, establishes savepoint, hits duplicate row 1 (23505), proves ordinary SELECT fails (25P02), rolls back to savepoint, then reads row 2 and inserts row 3, commits. Oracle manual counterpart observes earlier pending work remains usable after duplicate error and demonstrates explicit savepoint rollback. Savepoints cannot restore an ORM persistence context or make a Spring rollback-only transaction committable; use a new transaction/context after failed flush, not a blanket catch-and-continue. Connection loss and ambiguous commit require reconciliation, not naive retries.

## 4. Long conversations and version tokens

A user opens a form in request 1, edits for several minutes, saves in request 2. Never hold a physical JDBC transaction or row lock throughout user think time. Include original version in DTO and compare with current version at write time. Numeric version (per row) is preferable to using wall-clock time as the optimistic-lock token. Timestamps remain useful audit metadata; system clock adjustments, multiple writers and storage precision can yield repeated tokens. A monotonic Java process clock is not a distributed version or DB commit order.

~~~sql
UPDATE document
SET title = :title, version = version + 1
WHERE id = :id AND version = :original_version;
~~~

At application level map zero affected rows to conflict (e.g. HTTP 409, or 412 for If-Match precondition), reload/merge only with explicit user intent. JPA @Version catches stale writes for cooperating ORM writers; bulk/native SQL must maintain the same contract. Do not reload and silently apply stale form data to a newly fetched version. For earlier historical articles, Session.update is not a current Hibernate 7.4 API; prefer managed entity with original version check, or explicit CAS. @DynamicUpdate is not a substitute for version checking. Extended persistence context has stale state/memory and ownership costs; prefer stateless requests.

| Type | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Numeric version | bigint | NUMBER(19,0) with matching Java long range policy |
| Timestamp resolution | timestamp(p), p=0..6 | TIMESTAMP(p), p=0..9; default 6; actual clock accuracy not guaranteed |
| Audit time | CURRENT_TIMESTAMP is transaction start; clock_timestamp() wall clock | SYSTIMESTAMP system clock with zone; no promise of unique values per update |
| Concurrency contract | conditional UPDATE and affected-row count; transaction conflict handled separately | same business CAS; Oracle errors and type precision differ |

PG negative test intentionally stores fixed timestamps .100, .200, .300 into timestamp(0), so both stale timestamp CAS operations succeed. Positive test with numeric version increments rejects the second stale update. This is a deterministic precision counterexample, not a claim that every Hibernate timestamp version collides. Oracle manual script repeats the low-precision comparison; no Oracle runtime evidence. Keep application-supplied wall-clock timestamps separate from versioning and measure real mapping semantics if legacy schema forces timestamp versions.

## 5. Decision cards and evidence

| Technique | Problem / use | When not / trade-offs | Evidence |
| --- | --- | --- | --- |
| Conditional debit | stale decision, single-row invariant; atomic write predicate + count check | cannot enforce arbitrary cross-row invariant; requires transaction and missing-row policy | negative + guarded + rollback tests |
| Consistent report snapshot | read skew / phantoms across statements | long snapshots retain old versions; one SQL query often enough | RC vs PG RR test; Oracle manual RC vs read-only |
| Numeric version | stale detached/form state across TX boundaries | not needed for simple unconditional atomic increment; all writers must participate | timestamp negative vs numeric CAS |
| Savepoint | explicitly optional JDBC sub-operation | not ORM rewind, not independent commit, not business-wide error recovery | PG 23505/25P02 test and Oracle manual |
| Lock NOWAIT / stable ordering | contention latency and deadlocks | do not skip required work; retry cost and held locks | existing VM-07 NOWAIT/deadlock tests; Oracle two-session guide |

[7 real PG17 contracts](../src/test/java/bg/hristomanov/education/tx/PostgresTransactionAnomaliesIT.java) · [Oracle19c manual SQL](../../sql-labs/sql/oracle/vm116-transaction-anomalies.sql) · [two-session exercises](../EXERCISES-TRANSACTION-ANOMALIES.md) · [NotebookLM](../NOTEBOOKLM-TRANSACTION-ANOMALIES.md). Run from repository root: mvn -pl database/transaction-labs -Ppostgres-integration verify (Docker). CI report guard requires all seven tests. No new dependencies, no Oracle execution claim, no performance benchmark.

## 6. Sources and current-version interpretation

Vlad articles: [race condition](https://vladmihalcea.com/race-condition/), [ACID](https://vladmihalcea.com/a-beginners-guide-to-acid-and-database-transactions/), [2PL](https://vladmihalcea.com/2pl-two-phase-locking/), [MVCC](https://vladmihalcea.com/how-does-mvcc-multi-version-concurrency-control-work/), [NOWAIT](https://vladmihalcea.com/sql-no-wait/), [lost update](https://vladmihalcea.com/a-beginners-guide-to-database-locking-and-the-lost-update-phenomena/), [long conversations](https://vladmihalcea.com/preventing-lost-updates-in-long-conversations/), [non-repeatable read](https://vladmihalcea.com/non-repeatable-read/), [read/write skew](https://vladmihalcea.com/a-beginners-guide-to-read-and-write-skew-phenomena/), [serializability](https://vladmihalcea.com/serializability/), [pessimistic DML](https://vladmihalcea.com/how-does-database-pessimistic-locking-interact-with-insert-update-and-delete-sql-statements/), [logical vs physical clocks](https://vladmihalcea.com/logical-vs-physical-clock-optimistic-locking/). Selected sections inspected, historical APIs/engine claims adapted, not copied. Deadlock, dirty-read and phantom-read source retrieval was rate-limited (HTTP 429); use current primary docs, keep articles partial-source until individually inspectable.

Primary sources: [PG17 transaction isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [rollback to savepoint](https://www.postgresql.org/docs/17/sql-rollback-to.html), [PG datetime precision](https://www.postgresql.org/docs/17/datatype-datetime.html), [Oracle19c data concurrency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html), [transactions and statement atomicity](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/transactions.html), [Oracle data types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html). See canonical comparison for error classification, DB-specific locks and versioned JPA links.

## Distributed SQL — architecture and transaction boundaries

[SD-09/11/12 · Distributed SQL](../../../system-design/08-DISTRIBUTED-SQL.md) — sharding, per-group quorum, multi-tablet transaction status, connection/failure semantics and PG17/Oracle19c/YugabyteDB comparison. Real local PG prepared transaction contracts and deterministic Java model; YB and Oracle manual-only.
