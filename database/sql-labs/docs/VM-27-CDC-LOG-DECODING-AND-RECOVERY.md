# VM-27 — CDC, audit logging and reliable database synchronization

> [Architecture and operations runbook](VM-27-CDC-OPERATIONS-RUNBOOK.md) · [8 real PG17 contracts](../src/test/java/bg/hristomanov/education/sql/PostgresCdcIT.java) · [Oracle19c manual audit/outbox SQL](../sql/oracle/vm116-cdc-audit.sql). PostgreSQL logical decoding is **executed via the test_decoding example plugin in CI when green**; Debezium/Kafka connector stack, Oracle redo mining and failover are **manual/concept-only**, not runtime-tested here. Extend VM-27; no new module or dependency. Reuse [Envers](../../../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md), [transactional audit triggers](VM-27-POSTGRESQL-AUDIT-TRIGGERS.md), [Outbox/Inbox](../../../spring/messaging/outbox-inbox/README.md), [EC-03 Durable Inbox](../../../spring/messaging/integration-patterns/consistency/03-DURABLE-INBOX.md) and [EC-04 Ordering](../../../spring/messaging/integration-patterns/consistency/04-ORDERING-GAPS.md).

## 1. Production case — two writers and an asynchronous projection

A road inspection service stores protocol status in Oracle or PostgreSQL. An API and a batch job update the same table. A search/report/cache service needs the latest committed state; a separate workflow must notify users about a business approval. Recording only JPA listeners misses the batch writer. Calling the broker from inside @Transactional creates a dual-write boundary. Polling WHERE modified_at > last_seen can miss an older timestamp that commits late ([VM-23](VM-23-STORED-ROUTINES-JDBC.md)). These are distinct goals: local history, current state replication, durable business notification and security audit.

~~~mermaid
flowchart LR
  A["API or SQL batch"] --> B["Local DB transaction"]
  B --> C["Business row"]
  B --> D["Optional outbox: explicit domain intent"]
  B --> E["Optional transactional audit row"]
  C --> F["WAL / redo"]
  D --> F
  F --> G["CDC connector + durable source offset"]
  G --> H["Broker"]
  H --> I["Consumer: dedupe + local effect in one TX"]
  I --> J["Projection / cache / search index"]
  I --> K["Own outbox for external side effect if required"]
~~~

Database commit establishes local durability under the configured durability policy. It is not proof of broker acknowledgement, projection freshness, or email delivery. CDC captures technical row changes; use an explicit outbox contract for business intent when consumers must not infer it from table/schema details. A transaction that updates the same row three times may produce three changes, even when only the last state is visible in the source afterward.

| Goal | Prefer | What we lose / why not |
| --- | --- | --- |
| Simple who/when last updated | typed audit columns | no historical values |
| ORM entity revision history | Envers | direct SQL, bulk writes and other apps may bypass hooks |
| Committed before/after for normal SQL writers | DB trigger and protected audit table | extra writes, trigger coupling, not failed attempts or tamper-proof |
| Security/attempt audit | separate trusted security/DB audit facilities | distinct retention and correlation; not proof business commit happened |
| Current-state projection | business-table CDC with full-state/version contract | schema coupling, deletes/snapshot/restart |
| Domain integration events | transactional outbox with CDC or polling | event/schema design and retention |
| Low-rate bounded refresh | cache-aside/TTL, periodic reconciliation | freshness budget, no event-by-event history |

## 2. PostgreSQL WAL and Oracle redo — same problem, different mechanisms

| Concern | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Physical recovery log | WAL, physical records | online redo and archived redo; undo supports read consistency |
| Logical change extraction | logical decoding, output plugin (pgoutput for Debezium) | LogMiner via DBMS_LOGMNR / V$LOGMNR_CONTENTS or supported alternative adapter |
| Source position | LSN (WAL byte address), transaction ID and plugin/connector metadata | SCN, commit SCN and adapter metadata (transaction, redo thread, record/statement sequence) |
| Track consumer | logical replication slot plus durable connector offset | connector offsets and schema history; no PG-style slot pinning archive logs |
| Before images | REPLICA IDENTITY DEFAULT uses PK as identity; FULL records old row, subject to plugin/type rules | supplemental logging (minimal plus required keys/columns), redo reconstruction and adapter/type support |
| Initial snapshot | consistent snapshot tied to log position | consistent flashback snapshot at SCN and redo coverage; undo pressure |
| Retention risk | restart_lsn lag, disk, xmin/catalog_xmin; slot can become unusable | missing redo/archive range, long transaction buffering, archive/FRA pressure |
| HA | PG17 failover slots possible with correct standby/slot synchronization | RAC redo threads, database role/incarnation/RESETLOGS, Data Guard log availability and connector-specific failover procedure |
| Schema changes | logical decoding not a general DDL stream; migrations coordinated separately | Oracle connector mines DDL/schema history, supported DDL/type restrictions |
| Large values | TOAST unchanged values may be unavailable in envelope | LOB mining depends on adapter, lob.enabled and supported operations |

Do not treat LSN as an event ID or SCN as a per-row unique monotonically increasing application version. Multiple changes can share coordinates. A connector position is scoped to the source/log lineage and connector-specific representation. Track it in the connector's offset store; use explicit event_id (outbox) or a documented stable source event identity/fingerprint and source scope for replay. A sequence/identity allocation is not commit order in either database. [PG17 logical decoding](https://www.postgresql.org/docs/17/logicaldecoding.html), [Oracle19c LogMiner](https://docs.oracle.com/en/database/oracle/oracle-database/19/sutil/oracle-logminer-utility.html).

## 3. Actual logical decoding lab, not a mock change stream

PG uses an isolated Testcontainers server with wal_level=logical, max_replication_slots=8 and max_wal_senders=8. The supplied PostgreSQL example output plugin test_decoding emits textual records through the SQL API; it is **not the Debezium wire protocol or envelope**. Reader uses a temporary slot, writer a separate physical connection. No permanent production settings. No tests are skipped if the plugin/fixture fails. Checks use fixed synthetic IDs and bounded SQL timeouts. Temporary-slot cleanup is observed with bounded polling after disconnect (not a fixed-delay assertion); the backend may still be terminating.

~~~sql
-- Disposable PostgreSQL instance; same reader connection for the temporary slot.
SELECT slot_name,lsn FROM pg_create_logical_replication_slot('vm116_demo','test_decoding',true);
SELECT * FROM pg_logical_slot_peek_changes('vm116_demo',NULL,NULL,'skip-empty-xacts','1');
SELECT slot_name,restart_lsn,confirmed_flush_lsn,wal_status
FROM pg_replication_slots WHERE slot_name='vm116_demo';
-- In this isolated teaching fixture only, after observing the bounded workload:
SELECT * FROM pg_logical_slot_get_changes('vm116_demo',NULL,NULL,'skip-empty-xacts','1');
-- Close reader connection; temporary slot is removed.
~~~

This SQL interface is for demonstration, not production relay code. peek does not consume, get consumes/advances the slot; SQL rollback is not an external broker acknowledgement strategy. Never repeatedly call unbounded get on a real source before durable handling of all consumed changes. Use a supported streaming connector and its durable offset/feedback protocol. The replication slot is tied to one database, not one table; pgoutput publications filter the eligible source tables. Do not mix multiple competing readers on one slot. Persistent slots can retain WAL across disconnection; never create a persistent unmonitored slot on production just for an experiment.

Test evidence:
1. Non-streaming test_decoding: in-progress insert absent; committed insert/update/delete appear; rolled-back insert absent.
2. Business row and outbox row emitted in the same committed transaction (matching XID, BEGIN/COMMIT boundary); rolled-back business/outbox absent.
3. Default PK replica identity delete exposes key, not old non-key value; FULL captures old value for this simple text fixture. Does not prove every TOAST/LOB before image.
4. peek twice returns same change and unchanged confirmed_flush_lsn; get consumes, confirms progress; closing temporary slot removes it.
5. ID 1 allocated/written before ID 2, but transaction 2 commits first. Decoder reads 2 then 1 after the later commit; an ID > 2 poll would miss 1.

PG logical replication streaming can expose in-progress fragments in modes/plugins supporting streaming; consumers must honor commit/abort and connector buffering semantics. Our non-streaming fixture does not test asynchronous replica durability, server crash, prepared transactions, large-transaction spill or failover. Slot progress can roll back to an earlier checkpoint after crash; design replay. LogMiner COMMITTED_DATA_ONLY filters rolled-back/in-progress changes in bounded mining, but large transactions can buffer substantial redo. Not a claim that raw redo records are committed events.

## 4. Audit triggers — actor provenance, multi-row DML and rollback

Use stable surrogate audit_id; timestamps alone or (item,operation,timestamp) are not guaranteed unique for repeated/multi-row changes. Keep observed_at, business row ID, old/new, DB login, optional application actor, operation, and schema version where needed. Distinguish observation time from actual commit time. Audit sequence gaps after rollback are normal. Audit rows in the same transaction record committed state, not failed/denied attempts. Protect audit table from modification by ordinary writers; retention, PII/redaction and privileged-tampering controls are separate.

~~~sql
-- PG17, on an application-owned transaction with validated actor:
SELECT set_config('education.audit_actor', ?, true);
-- row trigger reads NULLIF(current_setting('education.audit_actor',true),'')
~~~

The true argument is transaction-local. Bind label values; do not concatenate a session SET statement. The test uses same physical connection across commit and rollback; after local context expires the next delete has no claimed actor. Store session_user separately; application-set label is **not authenticated identity**. Application role or trusted context setter must enforce provenance; a SQL client able to set the same value can spoof it. PG row trigger fires once per changed row, OLD/NEW per row; no row DELETE trigger for TRUNCATE. Oracle normal row triggers use :OLD/:NEW and INSERTING/UPDATING/DELETING, participate in parent transaction; autonomous trigger commit changes semantics and may create misleading committed-looking audit for failed operation. Oracle CLIENT_IDENTIFIER is session state, not transaction-local; explicitly clear it even on rollback/error before pooled reuse (or design a trusted application context). Unified Auditing is a separate security/audit facility.

Manual Oracle script tests two inserts, two multi-row updates, one delete, tentative rolled-back update, explicit actor reset and committed/rolled-back outbox. Expected 7 audit rows, 6 labelled alice, no rolled-back value. PG test asserts same counts. For real deployments consider no-op updates, TRUNCATE/DDL paths, recursion, audit schema privilege model, schema migrations and performance. SQL Server triggers are statement-level, inserted/deleted are rowsets: historical examples using scalar SELECT from Inserted can fail for multi-row DML; do not port them as one-row logic. MySQL/session variables also need reset. Neither vendor implementation is run in this repo.

## 5. Debezium event semantics and consumer correctness

| Field/record | Interpretation |
| --- | --- |
| op=c/u/d | row creation/update/deletion, not necessarily a domain event |
| op=r / snapshot | bootstrap state; normally update projection, not notify about a new business approval |
| before/after | nullable or incomplete based on operation and log/identity/type configuration |
| Kafka key | routing/partition identity (often row PK), **not dedupe event ID** |
| Kafka tombstone (key, null value) | log-compaction marker, not a second delete business action |
| source / transaction metadata | adapter-specific coordinates; enable/verify transaction metadata if needed |
| processing timestamp vs source timestamp | diagnostic lag, not causal version or complete order |

PK change can produce delete/tombstone/create records; handle old and new identity deliberately. Do not map the unavailable-value placeholder from unchanged PG TOAST or Oracle LOB limitations to SQL NULL or empty string. Full-state projection is safe only when the adapter supplies complete state or a verified reconstruction, with a reliable monotonically increasing version per aggregate, including deletion and re-creation policy. Raw before/after changes may be deltas; missing fields do not mean delete. For additive/delta events use the existing EC-04 next expected version and gap policy; never skip missing deltas on the assumption the newer one subsumes them.

**At-least-once delivery**: a crash can happen after the destination local commit but before external acknowledgement. Retry/replay must not repeat the effect. Keep durable unique event ID with fingerprint and apply the local effect in the same destination transaction. Scope IDs by consumer/source if necessary. A repeated ID with different content is a contract error, not success. Kafka transactions can protect a Kafka consume/produce boundary, not arbitrary JDBC transaction plus external side effect. Local inbox cannot undo an already-sent email; use an independent durable side-effect outbox plus provider idempotency/reconciliation.

~~~mermaid
sequenceDiagram
    participant K as Broker / replay source
    participant C as Consumer
    participant D as Destination DB
    K->>C: event v2
    C->>D: BEGIN; claim event_id
    C->>D: Apply full state if version is newer
    C->>D: COMMIT
    Note over C,K: Crash before external ACK
    K->>C: same event v2
    C->>D: BEGIN; unique claim = duplicate
    D-->>C: same fingerprint, no second effect
    C->>D: COMMIT
    C->>K: ACK
~~~

PG destination implementation in the test uses INSERT ... ON CONFLICT(event_id) DO NOTHING, verifies the same content on duplicate and version-guarded upsert. For a known complete state, later version can replace older even with a gap. Keep deletion version as a projection tombstone row (distinct from Kafka null-value record) to prevent resurrection on late update; define a retention/rebuild policy before removing that tombstone. Reject same-current-version conflicting values. This fixture intentionally assumes one source and one consumer; it doesn't retain revision history to detect conflict with every old revision or guarantee concurrent cross-aggregate ordering. Use unique (aggregate,revision) identity/history when that invariant is required.

Oracle destination: NUMBER/CHAR (with CHECK) rather than SQL boolean in 19c, null-safe comparison via equality or both IS NULL. MERGE/conditional UPDATE with revision predicate needs unique-key and concurrent absent-row error handling; Oracle MERGE can hit ORA-00001. Do not catch and commit a failed unit; rollback, classify exact constraint and verify fingerprint in fresh TX. See [VM-24](VM-24-ATOMIC-UPSERT.md) and [transaction errors](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure). No Oracle sink runtime test.

Two actual PG tests apply synthetic full-state event envelopes to SQL inbox/projection: v2 first, duplicate v2, stale v1, delete v3, late v2; prove deleted revision retained and conflicting event/current revision rejected. Inject failure after claim, verify no committed inbox/projection, retry, then simulate lost ACK and verify duplicate. These tests establish DB atomicity and application policy, **not an integrated source-to-Kafka-to-sink path**. The late-commit WAL test and downstream tests remain separate evidence.

## 6. Production architecture decisions

- Business table CDC for read-model/search/cache sync where technical schema contract is acceptable. For externally stable business contracts use insert-only outbox and Event Router or polling; choose one relay ownership and cleanup strategy. Never start multiple unintended relays for same intent. Dedupe/replay remains required.
- Initial snapshot must align with source log position; do not take SELECT dump then start from current WAL/SCN independently. Snapshot read records should not trigger non-idempotent notifications. For rebootstrap coordinate destination epoch and deletion reconciliation: absence from snapshot doesn't automatically remove obsolete destination records.
- Monitor source retention and lag, connector health/offset/schema history, broker backlog, sink effect lag, retry/conflict/DLQ rates and reconciliation. Heartbeat is not health repair. [Detailed operations and manual LogMiner runbook](VM-27-CDC-OPERATIONS-RUNBOOK.md).
- Consider normal polling with durable claim/revisit, or periodic bounded refresh if event-level delivery is not required. CDC is not free: log/storage, slot/archive/undo, snapshot locks and read load, connector ops, security and downstream schema changes.

## 7. Learning evidence and sources

Run from repository root with Docker: `mvn -pl database/sql-labs -Ppostgres-integration verify`. [PostgresCdcIT](../src/test/java/bg/hristomanov/education/sql/PostgresCdcIT.java) eight tests, CI guard verifies report and no skips. [Oracle manual SQL](../sql/oracle/vm116-cdc-audit.sql) is a disposable audit/outbox script; optional DBA mining is separate. [Exercises](../EXERCISES-CDC.md) · [NotebookLM](../NOTEBOOKLM-CDC.md). No new dependency, benchmark, Oracle runtime, full connector or distributed delivery claim.

Original articles inspected 2026-11-30:
- [CDC introduction, 2017-06-28](https://vladmihalcea.com/a-beginners-guide-to-cdc-change-data-capture/) — trigger/ORM/log distinction; historical introduction, adapt to current engines.
- [MySQL audit triggers, 2020-07-29](https://vladmihalcea.com/mysql-audit-logging-triggers/), [SQL Server audit triggers, 2020-11-10](https://vladmihalcea.com/sql-server-audit-logging-triggers/) — shared audit idea, original examples not copied; multi-row, surrogate ID, actor/reset and rollback contracts are our additions.
- [MySQL-to-Kafka Debezium, 2017-07-19](https://vladmihalcea.com/how-to-extract-change-data-events-from-mysql-to-kafka-using-debezium/) — historical Debezium 0.5/ZooKeeper setup is not current deployment guidance; retain envelope concept, modern PG/Oracle runbook only.
- [PG audit triggers](https://vladmihalcea.com/postgresql-audit-logging-triggers/) still HTTP429 on repeat opening; partial source VM-SRC-060, not marked reviewed.

Primary technical docs: [PG17 test_decoding](https://www.postgresql.org/docs/17/test-decoding.html), [logical decoding example](https://www.postgresql.org/docs/17/logicaldecoding-example.html), [concepts](https://www.postgresql.org/docs/17/logicaldecoding-explanation.html), [SQL admin functions](https://www.postgresql.org/docs/17/functions-admin.html), [replication slots](https://www.postgresql.org/docs/17/view-pg-replication-slots.html), [Oracle19c LogMiner](https://docs.oracle.com/en/database/oracle/oracle-database/19/sutil/oracle-logminer-utility.html), [DBMS_LOGMNR](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_LOGMNR.html), [Debezium PostgreSQL](https://debezium.io/documentation/reference/stable/connectors/postgresql.html), [Debezium Oracle](https://debezium.io/documentation/reference/stable/connectors/oracle.html), [Outbox Event Router](https://debezium.io/documentation/reference/stable/transformations/outbox-event-router.html). Connector docs change; select and pin a supported release for actual rollout.

## Test reliability: observe backend cleanup

PR #145 corrected a flaky assertion that expected temporary slot cleanup immediately after JDBC close. [VM-21 integration testing](VM-21-DATABASE-INTEGRATION-TESTING.md) explains why the new test verifies existence first and polls actual absence within a bounded deadline. No slot deletion, skipped test or false success.
