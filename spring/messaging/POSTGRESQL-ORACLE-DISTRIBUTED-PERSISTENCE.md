# Distributed persistence — PostgreSQL 17 ↔ Oracle 19c

> [Database index](../../database/README.md). Outbox, inbox, idempotency, Event Sourcing and Saga are architectural patterns. Atomic local state changes are shared concepts; database-specific claim, locking, DDL, error and CDC semantics are not interchangeable. Existing H2/Kafka/PG evidence stays limited to its actual scope. Oracle examples are manual/architecture only.

## 1. Transactional Outbox and bounded relay claiming

Local business row + outbox row commit together; publisher can crash after broker ack before marking sent; duplicates are expected. Never hold DB row locks across unbounded broker/HTTP calls. One safe design: claim bounded rows in local TX (owner/lease/version + pending state), commit; publish with stable event ID; mark sent conditionally on same claim/version; handle expiry and stale owner, consumer dedupe. Ordering/fairness are separate constraints, leases are not proof of exactly-once.

PG:
```sql
SELECT id FROM outbox WHERE status='PENDING'
ORDER BY id LIMIT 20 FOR UPDATE SKIP LOCKED;
```
Oracle 19c: no LIMIT, and FETCH FIRST ... FOR UPDATE is not supported. Use tested cursor-based bounded fetch (Oracle PL/SQL explicit cursor FOR UPDATE SKIP LOCKED; fetch bounded rows and update claim in same TX; verify actual locked rows/driver prefetch), or portable two-step conditional claim by id and version. Do not replace with ROWNUM filter without checking eligible locked row semantics.

```sql
-- Portable conditional claim after bounded candidate discovery.
UPDATE outbox SET status='CLAIMED', owner_id=?, claim_version=claim_version+1
WHERE id=? AND status='PENDING' AND claim_version=?;
-- 1 => owner of claim, 0 => another worker won. Commit before publishing.
```

Expiry/reclaim policy and conditional mark sent must use claim version/owner and correct clock semantics. Index eligibility/work order based on real workload; PG partial index vs Oracle function-based/composite index. JSONB vs Oracle JSON CLOB/BLOB and LOB retrieval differ. [Outbox lesson](outbox-inbox/README.md), [locking comparison](../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#locking), [Oracle SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html). Decision: SKIP LOCKED for efficient cooperating workers, not fairness/strict global order; conditional claim for simpler portability at cost of conflicts/retries/extra query; use durable CDC when ops justify.

## 2. Inbox, idempotency and unique conflict recovery

Always define NOT NULL scope + stable event/key and immediate unique constraint. In PG INSERT ... ON CONFLICT DO NOTHING can report zero if already claimed; Oracle MERGE can hit ORA-00001 in concurrent absent-row case. Portable approach: insert claim + business effect in one transaction; on expected duplicate roll back unit and re-read prior outcome in fresh transaction, validate fingerprint/scope. Never catch a generic integrity exception inside a failed ORM context and continue. Oracle may retain earlier successful statements after duplicate; PG explicit TX aborts, Spring rollback-only is independent. Check exact constraint and driver codes (PG 23505, Oracle 1); other integrity failures propagate.

```text
TX1: insert unique inbox key, apply business change, commit
TX2: tries same key → conflict / 0 affected
     rollback failed unit if exception
     fresh TX: fetch committed receipt, validate fingerprint
```

If first TX rolls back, second can claim; if result unknown after connection failure, reconcile committed state before retry. Dedupe doesn't cover external side effect unless provider also idempotent or compensated. [Idempotency](../reliability/idempotency/README.md), [VM-24](../../database/sql-labs/docs/VM-24-ATOMIC-UPSERT.md), [Oracle/PG error handling](../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure).

## 3. Event Sourcing and ordering

Event stream unique (aggregate_id, stream_version); append requires expected version, atomic write and constraint. PG sequences and Oracle sequences both allocate before commit and can have gaps; Oracle ORDER is request order, not commit order. A poller using global sequence high-watermark can miss a late-committed smaller ID. Timestamp (including Oracle DATE seconds precision) is not reliable total event ordering. Use per-aggregate explicit version and gap policy, durable relay claim/revisit or correctly designed commit-ordered log/CDC cursor; don't infer commit order from ID/SCN/LSN without exact log semantics.

Optimistic expected version update or insert with immediate unique constraint; retry reload aggregate in fresh TX if command idempotent and allowed, don't retry stale event blindly. Replay/projection invariants independent of engine. [Event Sourcing](../architecture/event-sourcing/README.md), [Ordering & gaps](integration-patterns/consistency/04-ORDERING-GAPS.md), [IDs](../../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#identifiers).

<a id="audit-cdc-replication-and-delivery"></a>

## 4. Audit, CDC, replication and delivery

| Concern | PostgreSQL | Oracle 19c |
| --- | --- | --- |
| Change capture | logical decoding/WAL, replication slot, LSN | redo/archived redo, SCN, LogMiner or other supported capture |
| Source connector | Debezium PG connector | Oracle connector with compatible adapter/version, prerequisites and privileges |
| Retention | WAL retention if slot stalled | redo/archive log retention and mining availability |
| Read replicas | streaming replication, replay position | Data Guard transport/apply lag |
| Audit | trigger/Envers/DB audit depending design | PL/SQL trigger, Unified Auditing, LogMiner/GoldenGate distinct use cases |

CDC processes committed transactions, may replay after crash; offset/checkpoint, transaction metadata, stable event key and schema evolution are required. Oracle LogMiner requires appropriate supplemental logging and privileges, supported source version/configuration; read official connector docs before enabling. GoldenGate/XStream may require separate licensing or entitlement; do not assume all Oracle capture modes free or installed. No CDC stack was started here. Trigger audit atomic with business TX is not CDC delivery and autonomous Oracle audit transaction changes rollback behavior. Data Guard replication not a broker/outbox replacement; read consistency/lag depends on actual destination. [VM-27](../../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md), [advanced Oracle diagnostics](../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#diagnostics), [Debezium PostgreSQL](https://debezium.io/documentation/reference/stable/connectors/postgresql.html), [Debezium Oracle](https://debezium.io/documentation/reference/stable/connectors/oracle.html), [Oracle LogMiner](https://docs.oracle.com/en/database/oracle/oracle-database/19/sutil/oracle-logminer-utility.html).

## 5. Validation checklist

Existing [Outbox/Inbox](outbox-inbox/README.md), [Event-driven consistency](integration-patterns/consistency/README.md) and [Idempotency](../reliability/idempotency/README.md) labs prove the modeled pattern, not Oracle runtime. Before deploying a concrete dialect verify on actual DB: two workers with contested and distinct keys, failed claim rollback, publish-crash window, duplicate payload mismatch, late commit ordering, lock timeout/whole-TX retry, migration DDL/cleanup, CDC checkpoint restart if used. Oracle queue cursor, concurrency MERGE and CDC require separate manual or integration tests; [two-session Oracle scenarios](../../database/transaction-labs/ORACLE-TRANSACTION-EXERCISES.md) are starting point. Don't change database-independent implementation purely for comparison; when product supports both engines, maintain separate DB integration contracts.

## Practical CDC extension

[VM-27 CDC](../../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) · [Operational runbook](../../database/sql-labs/docs/VM-27-CDC-OPERATIONS-RUNBOOK.md). PG17 real WAL decoding (test_decoding, not Debezium), actual slot peek/get, commit and late-commit, replica identity; separate durable full-state projection with tombstone/version and inbox. Oracle19c manual trigger/outbox and bounded LogMiner instructions, no Oracle runtime. Earlier architecture-only evidence remains correctly scoped.

## Restartable state synchronization via bounded imports

[VM-24 advanced bulk import](../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) adds PG17 actual ON CONFLICT vs MERGE race, deterministic source revision dedupe and same-transaction job receipt. Full-state import differs from deltas/CDC; Oracle19c MERGE and FORALL manual-only. No whole-job/external exactly-once claim.

## Distributed SQL — architecture and transaction boundaries

[SD-09/11/12 · Distributed SQL](../../system-design/08-DISTRIBUTED-SQL.md) — sharding, per-group quorum, multi-tablet transaction status, connection/failure semantics and PG17/Oracle19c/YugabyteDB comparison. Real local PG prepared transaction contracts and deterministic Java model; YB and Oracle manual-only.
