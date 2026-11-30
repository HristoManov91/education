# VM-27 — CDC operations runbook: PostgreSQL 17 / Oracle 19c

> Companion to [CDC lab](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) and [Decathlon case study](../../../docs/case-studies/001-decathlon-kafka-business-table-cdc.md). Configuration examples are illustrative, **manual-only**, not a deployed stack. Never execute database-wide logging changes, grants, archive purge or offset reset without authorized DBA/ops plan. No production credential or sensitive redo content in examples.

## 1. Establish source and destination contracts before installation

Inventory tables, ownership, PK/replica identity, types (JSON/LOB/TOAST, decimal/timezone), DDL migration policy, delete/recreate/version policy, snapshot rows vs business events, event key and schema. Size traffic including noncaptured changes, long transactions, recovery time and retention headroom. Restrict capture to required columns/tables and access to topics, schema history, offsets and logs. Connector filtering is not a security boundary: source privileges and database-wide physical logs require review. Use TLS, approved secret provider, least privilege and restricted Connect admin API. Pin compatible DB/RU, Debezium, JDBC and Kafka Connect versions; verify the exact support matrix and license/entitlement for the chosen adapter.

## 2. PostgreSQL 17 — pgoutput, publication and slot

DBA prerequisites: wal_level=logical, max_replication_slots/max_wal_senders sized with HA and other consumers; dedicated REPLICATION login and required CONNECT/USAGE/SELECT, ownership privileges for publication management. Set up a scoped publication under approved owner, not blanket all tables. A primary key is desirable for updates/deletes and event keys. REPLICA IDENTITY FULL increases WAL and may expose more old data; choose only when required. For application-managed publication:

~~~sql
-- Example, existing disposable table and approved owner:
CREATE PUBLICATION vm116_pub FOR TABLE public.vm116_cdc_order, public.vm116_cdc_outbox;
-- Do not create a persistent production slot as a casual lab.
~~~

Conceptual properties for a PG connector (select only one event-routing policy; this example demonstrates table capture, not configured SMT):
~~~properties
connector.class=io.debezium.connector.postgresql.PostgresConnector
plugin.name=pgoutput
topic.prefix=vm116_pg
slot.name=vm116_pg_slot
publication.name=vm116_pub
publication.autocreate.mode=disabled
table.include.list=public.vm116_cdc_order,public.vm116_cdc_outbox
snapshot.mode=initial
slot.drop.on.stop=false
heartbeat.interval.ms=60000
~~~

Supply database hostname/port/dbname/user/password through approved configuration/secret management, and test grants. For outbox-only routing, restrict capture/publication to outbox (plus required heartbeat/signal table) and configure Event Router with matching column names/types, not generic business-table events as domain events. The teaching WAL decoder uses test_decoding, not pgoutput; don't set plugin.name=test_decoding in Debezium. Snapshot=initial is a strategy, not an instruction to reset a running connector.

Read-only diagnostics on authorized source:

~~~sql
SELECT slot_name,plugin,active,restart_lsn,confirmed_flush_lsn,wal_status,
       safe_wal_size, xmin,catalog_xmin,
       pg_wal_lsn_diff(pg_current_wal_lsn(),restart_lsn) AS retained_distance_bytes,
       pg_wal_lsn_diff(pg_current_wal_lsn(),confirmed_flush_lsn) AS confirmed_distance_bytes
FROM pg_replication_slots
WHERE slot_type='logical' AND slot_name='vm116_pg_slot';
~~~

Distances are approximate WAL address differences, not exact disk usage, event count or time lag; measure pg_wal filesystem and archive status separately. restart_lsn is oldest still-needed WAL; confirmed_flush_lsn is confirmed received position, **not destination DB commit**. Slots may hold old tuples/catalog rows. max_slot_wal_keep_size can bound retention at checkpoints at risk of losing a slot's needed WAL, not a guarantee of capped instantaneous disk usage. safe_wal_size may be NULL when limit not applied or slot lost. Monitor wal_status, invalidation_reason, disk budget, active state and connection health; no fixed universal alert threshold. PG17 supports failover logical slots only with correct primary/standby configuration (failover slot, standby synchronization, physical replication slot and required settings). Validate synchronized slot before promotion; offsets and database lineage still matter. Do not assume ordinary physical replica automatically has logical slot.

## 3. Oracle 19c — redo, archived logs, LogMiner and supplemental logging

Oracle writes physical redo for recovery; redo contains changes before commit. LogMiner reconstructs operations using correct dictionary and covered log files. Minimal supplemental logging helps identify changes; add required key/column logging selectively for captured tables and before-images. Full supplemental logging costs redo and may include sensitive values. ARCHIVELOG and archive retention must cover restart, longest in-flight transaction, snapshot and recovery margins. Undo retention affects flashback snapshot/ORA-01555; archive retention serves different purpose. Check actual deployment (non-CDB/CDB/PDB, RAC, Data Guard, cloud service restrictions, RU, privileges and supported adapter/LOB types). Oracle19c CONTINUOUS_MINE was removed; no older continuous-mine recipe. XStream/GoldenGate may have licensing/entitlement requirements; never assume installed/free. LogMiner adapter is distinct from Data Guard.

DBA read-only preflight (access only via approved diagnostic role, in correct instance/container):

~~~sql
SELECT dbid,name,log_mode,database_role,current_scn,
       supplemental_log_data_min,supplemental_log_data_pk,
       supplemental_log_data_all
FROM v$database;
SELECT thread#,sequence#,first_change#,next_change#,archived,status
FROM v$log ORDER BY thread#,sequence#;
SELECT thread#,sequence#,first_change#,next_change#,completion_time
FROM v$archived_log
WHERE name IS NOT NULL AND deleted='NO'
ORDER BY completion_time DESC FETCH FIRST 20 ROWS ONLY;
SELECT name,space_limit,space_used,space_reclaimable,number_of_files
FROM v$recovery_file_dest;
~~~

These queries do not prove archive files are readable or a complete continuous range. RAC needs all relevant redo threads; duplicates/alternate archive destinations and resetlogs incarnation require care. FRA may not be the only destination. Use actual backup/retention policy and file-system/cloud metrics. Never purge logs just to reduce lag.

Conceptual Debezium Oracle properties, only for approved LogMiner adapter and chosen supported version:

~~~properties
connector.class=io.debezium.connector.oracle.OracleConnector
database.connection.adapter=logminer
topic.prefix=vm116_ora
database.dbname=REPLACE_WITH_APPROVED_DATABASE_NAME
# database.pdb.name=REPLACE_IF_CDB
table.include.list=LAB_OWNER.VM116_CDC_ORDER,LAB_OWNER.VM116_CDC_OUTBOX
snapshot.mode=initial
schema.history.internal.kafka.bootstrap.servers=REPLACE_WITH_APPROVED_BROKERS
schema.history.internal.kafka.topic=vm116_ora_schema_history
heartbeat.interval.ms=60000
~~~

Other required settings (hostname/port or JDBC URL, credentials, actual CDB/PDB users/grants, log mining options) are deployment-specific; review official adapter prerequisites, not a ready-to-run config. Use actual privileges for LogMiner, snapshots and captured tables; never give application SYSDBA. Store schema history separately and durably with supported retention/order configuration; protect offset and history topics. Test NUMBER/DECIMAL and timezone mapping, Oracle empty string/NULL, CLOB/BLOB and unchanged value representation. LOB capture may need lob.enabled plus supported adapter/type/operations; do not assume all LOB data automatically captured.

### Manual bounded LogMiner inspection (no database reconfiguration)

1. Execute [audit/outbox lab](../sql/oracle/vm116-cdc-audit.sql) in disposable application schema. It validates normal trigger and outbox transaction semantics, not log extraction.
2. Separately coordinate authorized DBA mining session (for CDB, appropriate root context and PDB filtering per 19c docs). Record start SCN before new synthetic DML in existing fixture tables. Commit one update, rollback another; obtain end SCN after commit and sufficient log availability. Select actual authorized redo/archive file list that covers full transaction start through end, correct DBID/incarnation/thread and dictionary. Do not use any production-sensitive SQL_REDO text in teaching output.
3. In an isolated mining session use DBMS_LOGMNR.ADD_LOGFILE with actual approved path, NEW for first file and ADDFILE for each additional one. For no DDL in the bounded fixture, use online catalog dictionary on same database and COMMITTED_DATA_ONLY. Template below requires substitutions by DBA, not executable defaults:

~~~sql
BEGIN
 DBMS_LOGMNR.ADD_LOGFILE(LOGFILENAME => '<approved first log file>',
                        OPTIONS => DBMS_LOGMNR.NEW);
 -- Add all required actual logs with DBMS_LOGMNR.ADDFILE.
 DBMS_LOGMNR.START_LOGMNR(STARTSCN => <recorded start SCN>,
   ENDSCN => <recorded end SCN>,
   OPTIONS => DBMS_LOGMNR.DICT_FROM_ONLINE_CATALOG + DBMS_LOGMNR.COMMITTED_DATA_ONLY);
END;
/
SELECT scn,commit_scn,xid,operation,seg_owner,table_name,rs_id,ssn,csf
FROM v$logmnr_contents
WHERE seg_owner='<approved lab owner>' AND table_name IN
 ('VM116_CDC_ITEM','VM116_CDC_ORDER','VM116_CDC_OUTBOX')
 AND operation IN ('INSERT','UPDATE','DELETE');
EXEC DBMS_LOGMNR.END_LOGMNR
~~~

Add source-container predicate when mining a CDB, using actual source container metadata and approved ownership; same schema name across PDBs is not unique. Read no unbounded redo history. Ensure END_LOGMNR in cleanup even on error (if started); inspect missing log/gap, dictionary and unsupported operations rather than skip them. CSF indicates continued SQL text; we do not reconstruct SQL or execute it. Expected committed-only changes, outbox same transaction XID, no rolled-back operations. The exact observed rows/SCN are **not verified here**. COMMITTED_DATA_ONLY can buffer very large transactions; choose bounded scope. Oracle connector may implement mining/buffering differently; this manual inspection does not prove Debezium behavior.

## 4. Snapshot, lag and restart

~~~mermaid
flowchart TD
  A["Establish consistent source snapshot and log boundary"] --> B["Snapshot read records"]
  A --> C["Retain log from boundary"]
  B --> D["Finish snapshot / durable checkpoint"]
  C --> D
  D --> E["Stream committed changes"]
  E --> F{"Failure / restart"}
  F -->|logs and offsets available| E
  F -->|gap / unusable slot| G["Stop and reconcile; approved rebootstrap"]
~~~

Do not start a log reader at NOW after an independently exported snapshot: changes in the gap may disappear. Snapshot can replay on failure; initial or incremental modes have connector-specific watermarks/locking/schema handling. For Oracle the consistent SCN snapshot needs undo and redo availability; PG exported snapshot/slot boundary differs. No long-running user HTTP transaction to hold snapshot. For large tables plan bounded incremental snapshot supported by chosen connector version and DDL compatibility.

Monitor source position/retention, connector task status, snapshot duration, transaction buffer, offset commit progress, emitted/received events, broker lag and destination effect lag, DLQ/gaps/conflicts, destination reconciliation. Heartbeat helps progress in quiet captured tables while other changes advance logs; PG may need heartbeat.action.query on a captured/published table; Oracle CDB mode may need heartbeat.action.query in the PDB and proper DML grant. Use a dedicated tiny idempotently updated table, approved inclusion and exclude from business processing. Heartbeat cannot fix stopped tasks, unavailable Kafka or missing logs. Destination freshness needs its own SLO and metrics.

| Incident | Diagnose / safe next action | Never assume |
| --- | --- | --- |
| Slot retained WAL grows | identify lagging slot/connector, disk, long TX, sink/broker health; restore progress, increase capacity if approved | dropping slot harmless, heartbeat fixes outage |
| Oracle archive gap / offset behind oldest available logs | compare required SCN/threads/incarnation and available logs/schema history; recover covered logs via DBA or rebootstrap | connector can invent missing history |
| Source failover | validate new primary/log lineage, PG synchronized slot or Oracle redo coverage and adapter failover behavior, connector offsets | LSN/SCN alone uniquely identifies events across reset/restore |
| Crash after publish or sink commit | resume from durable connector/consumer checkpoints; expect replay; validate dedupe and tombstone retention | exactly-once arbitrary external effects |
| Incompatible DDL / history loss | stop unsafe apply, restore verified compatible schema history/offset pair, coordinate migration and recovery | skip unparseable DDL or delete offset topics |
| Projection drift | compare source/destination by stable keys/versions, bounded repair or controlled snapshot/rebuild with delete reconciliation | snapshot replay automatically removes stale destination rows |

Recovery steps: stop only affected flow if necessary; preserve evidence/checkpoints, establish retention and write pressure, restore correct connector/broker/sink; resume with replay-safe consumer, verify counts/versions/keys and lag; if irrecoverable gap, declare stale projection, plan approved rebuild/cutover and reconciliation including missing/deleted data. Never manually advance/drop slot or reset offsets just to show a green dashboard. A rebuild may restore **current state**, not historical events or missed side effects; use business reconciliation and operator approval for those. Rehearse on disposable instance.

## 5. Validation matrix and decision contract

| Technique | When | Cost and alternative | Evidence needed |
| --- | --- | --- | --- |
| PG logical decoder | log-based change stream with appropriate WAL budget | retention/slots/HA; durable polling for simple outbox | actual PG17 test_decoding contract here; pgoutput connector deployment test separate |
| Oracle LogMiner | supported Oracle source with archive/supplemental log/DBA readiness | archive/undo/mining privileges/load; polling or approved alternative | manual bounded inspection here, actual connector and Oracle runtime separate |
| Connector snapshot + resume | initial projection and recovery | snapshot load/locks/history; explicit coordinated rebuild if log missing | manual acceptance checklist below |
| Heartbeat | quiet source with log progress from other writes | periodic writes/ops; direct lag monitoring required | verify captured heartbeat/offset on chosen deployment |
| Full-state projection with version | idempotent latest-state sync | cannot skip deltas, keep tombstones and version semantics | real PG local sink tests, independent connector contract |
| Outbox Event Router | explicit domain events decoupled from source table shape | outbox schema/cleanup/operations; existing polling lab | production connector routing/replay test needed |

Before claiming an end-to-end connector integration: pin actual versions and broker/Connect setup; verify initial snapshot with concurrent change, op=r/c/u/d and tombstone, key update and unavailable value, full before/after as required, transactional outbox rollback, connector stop/restart with persistent offset, broker outage/replay, consumer commit-before-ACK, delete and stale resurrection, controlled DDL, retention/slot or archive gap, failover and cleanup. Record logs/test report and environment. These are **acceptance steps, not completed tests**. No Oracle or Debezium/Kafka runtime claimed in VM-27 extension.

Sources: [PG17 logical decoding](https://www.postgresql.org/docs/17/logicaldecoding.html), [replication config](https://www.postgresql.org/docs/17/runtime-config-replication.html), [slot view](https://www.postgresql.org/docs/17/view-pg-replication-slots.html), [Oracle19c LogMiner utility](https://docs.oracle.com/en/database/oracle/oracle-database/19/sutil/oracle-logminer-utility.html), [DBMS_LOGMNR](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_LOGMNR.html), [Debezium PostgreSQL](https://debezium.io/documentation/reference/stable/connectors/postgresql.html), [Debezium Oracle](https://debezium.io/documentation/reference/stable/connectors/oracle.html), [Event Router](https://debezium.io/documentation/reference/stable/transformations/outbox-event-router.html). Official connector documentation inspected 2026-11-30; use selected release's versioned docs for deployment.
