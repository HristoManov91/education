# VM-21/26 · PostgreSQL slow-query diagnosis, tuning and read-replica decisions (P1)

> Runbook and architecture note — NOT a provisioned production cluster or executed benchmark. Reuse existing PG plan and transaction tests. Manual tasks require an owned disposable PostgreSQL environment with appropriate privileges.

## Case
p99 rises in Spring API but CPU appears normal. The slow query may have used a different cached plan from the manual EXPLAIN. Increasing pool size or work_mem blindly can worsen contention and memory. A replica might lower primary read load but break immediate read-after-write.

### auto_explain
Collect actual slow query plans in the relevant session rather than reconstructing with different binds and cache state. PG17 module can be loaded by DBA for a privileged sandbox session:
```sql
LOAD 'auto_explain';
SET auto_explain.log_min_duration = '250ms';
SET auto_explain.log_analyze = on;
SET auto_explain.log_timing = off;
SET auto_explain.log_buffers = on;
SET auto_explain.log_parameter_max_length = 0;
```
For a controlled smoke experiment set threshold to 0 in a disposable session, run a synthetic query, inspect server log and restore settings. This is manual-only; no log collection executed here. log_analyze instruments execution even for queries below the duration threshold; log_timing adds overhead. Use sample_rate/threshold and minimal scope. Query text can still contain sensitive literals; disabling parameter logging isn't full redaction. Avoid global capture without approval. Use EXPLAIN (ANALYZE, BUFFERS) for controlled reproductions; don't run arbitrary DML ANALYZE in production. Generic and custom plans explained in [VM-18](VM-18-POSTGRESQL-PLAN-CACHE.md).

### Tuning before changing values
```sql
SELECT name, setting, unit, context FROM pg_settings
WHERE name IN ('max_connections','shared_buffers','effective_cache_size',
 'work_mem','maintenance_work_mem','autovacuum_max_workers','wal_buffers',
 'effective_io_concurrency','random_page_cost','seq_page_cost',
 'log_min_duration_statement') ORDER BY name;
```

| Knob | Problem / use | Cost / when not |
| --- | --- | --- |
| max_connections | bound concurrent sessions | more sessions consume resources; coordinate Hikari and pod counts; consider pooler |
| shared_buffers | shared page cache | startup change; memory/WAL/checkpoint tradeoff; OS cache also matters |
| effective_cache_size | planner estimate of cache likely available | not allocated memory; wrong estimate skews plan |
| work_mem | sort/hash per operation (hash multipliers, parallel workers) | multiplied by operations/concurrency; avoid blanket large value |
| maintenance_work_mem / autovacuum | vacuum/index maintenance | multiple workers may consume memory; don't disable vacuum to hide latency |
| WAL / IO cost knobs | measured WAL/checkpoint/IO pattern and storage | no magic SSD values, cost units are planner model, not milliseconds |
| log thresholds | observe slow SQL | logging load/privacy, short capture scoped to incident |

Decision: measure p95/p99, query counts, actual rows/buffers, waits, temp spill, WAL, vacuum stats, connections, replica lag. Tune one dimension in staging with same workload and rollback config. Alternatives query rewrite, indexes, shorter TX, admission gate. No optimal universal values from author's sample deployment. Existing [VM-04](VM-04-INDEXES-AND-PLANS.md) and [VM-26](../../transaction-labs/VM-26-POOL-BACKPRESSURE.md) demonstrate separate mechanisms.

### Transaction correlation
DB transaction ID and app trace ID are different; pg_current_xact_id_if_assigned() avoids allocating a new transaction ID just for logging. pg_current_xact_id() may allocate one; read-only transactions can lack assigned XID. Track pg_backend_pid, trace/request ID, SQLSTATE, and operation identity without secrets. Set/clear MDC on scope entry/exit in finally; restore previous value for nested calls, don't assume ThreadLocal follows async work/virtual threads. Don't insert extra query into every hot path without evidence. Use existing logging/observability framework; this is a design note, not a tested MDC interceptor.

### Single-primary replication and consistency
Primary writes WAL; standbys receive/write/flush/replay. Async replica can return stale value after primary commits. Synchronous replication config determines which standby acknowledges at what stage; durability ack is not always visibility; remote_apply waits for replay on selected synchronous standby, not every possible read destination. Read routing needs explicit lag/health and primary stickiness or verified replay fence, failover fencing/split-brain prevention, retries and recovery policy. Read-only @Transactional doesn't mean replica. Replication isn't backup. Replication slots can retain WAL if consumers stall. Manual experiment on owned two-node cluster: commit on primary, capture LSN, compare standby replay position, verify stale/fresh reads under paused replay and recovery, restore replay; no live cluster executed.

Decision cards: use replicas for eligible read-heavy workloads/HA, not critical read-after-write without consistency plan; gain read capacity and redundancy, cost replication, lag and failover operations; alternative primary only, cache/materialized read model with explicit staleness. Use auto_explain for hard-to-reproduce slow statements, not blanket full log; use controlled plans when reproducible. Use transaction-ID correlation for diagnosing conflicts, not as global business ID, audit identity or authorization; cost extra query/context and logging risk.

Sources: [Vlad auto explain](https://vladmihalcea.com/postgresql-auto-explain/), [tuning](https://vladmihalcea.com/postgresql-performance-tuning-settings/), [MDC transaction id](https://vladmihalcea.com/log-database-transaction-id-mdc-logging/), [replication](https://vladmihalcea.com/single-primary-database-replication/) (index link, follow-up 429; official doc primary), [PG17 auto_explain](https://www.postgresql.org/docs/17/auto-explain.html), [resource settings](https://www.postgresql.org/docs/17/runtime-config-resource.html), [transaction information](https://www.postgresql.org/docs/17/functions-info.html), [standby replication](https://www.postgresql.org/docs/17/warm-standby.html). The source's driver prepareThreshold must not be conflated with forced generic planning; use [VM-18](VM-18-POSTGRESQL-PLAN-CACHE.md).

## Oracle 19c — сравнение на диалектите

Oracle 19c: за действително изпълнен SQL използвай DBMS_XPLAN.DISPLAY_CURSOR със SQL_ID/child_number и ALLSTATS LAST при събрани runtime statistics; EXPLAIN PLAN не е runtime proof. DBMS_MONITOR session/service/module/action tracing е различно от auto_explain; scope и privacy са важни (binds=>FALSE не скрива literals). PGA/SGA/UNDO/redo tuning ≠ work_mem/shared_buffers/VACUUM. Oracle transaction ID/SCN и DBMS_APPLICATION_INFO module/action са различни от pg_current_xact_id; reset при pooled session. Data Guard transport/apply lag в V$DATAGUARD_STATS, read-only standby / Active Data Guard според edition/license; не пренасяй PostgreSQL WAL/LSN API или remote_apply настройки.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#diagnostics). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

### Практическа Oracle диагностика (VM-04/18/21)

[Oracle 19c execution diagnostics ↔ PG17](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) — actual cursor, SQL_ID/child, E-Rows/A-Rows/Starts, bind peeking/ACS, histograms, waits, SQL predicates, safe manual SQL and real PG integration contracts. Oracle manual-only.

## Database monitoring — live waits and interval diagnostics (VM-21/26)

[Practical PostgreSQL 17 / Oracle 19c runbook](VM-21-DATABASE-MONITORING.md) — blocker graph, SQL counter deltas, CPU/I/O/memory, timeout boundaries, Hikari metrics and Oracle licensing. Oracle manual-only; PG integration tests await CI.
