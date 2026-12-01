# Distributed SQL — manual evidence workshop (SD-09/11/12)

[Основен урок](08-DISTRIBUTED-SQL.md) · [Exercises](EXERCISES-DISTRIBUTED-SQL.md). **Manual-only** for YugabyteDB and Oracle 19c. No actual deployment or fault injection executed by repository CI. PG17 local prepared participant contracts and Java model run independently. Do not use production, shared clusters, credentials, data or cloud accounts. The experiments are synthetic and destructive only to an explicitly owned disposable environment.

## A. Start a local three-node YugabyteDB sandbox

Use the [official yugabyted Docker reference](https://docs.yugabyte.com/stable/reference/configuration/yugabyted/) and [quickstart](https://docs.yugabyte.com/stable/develop/tutorials/quick-start/docker/). Reference version observed 2026-12-01: 2026.1.3.1-b6 for multi-node example. Pin a reviewed image tag (and record resolved digest); verify availability/architecture, Docker memory/disk requirements, security settings and exact CLI for your host. Example adapted to a private Docker network with no published ports, synthetic data only. This is a local learning cluster, not a production or multi-AZ environment. Docker networking does not reproduce physical zone failure.

~~~bash
# Stop if any named object already exists; choose fresh names rather than deleting it.
docker network create edu-w-yb
IMAGE=yugabytedb/yugabyte:2026.1.3.1-b6
docker pull "$IMAGE"
docker image inspect "$IMAGE" --format '{{json .RepoDigests}}'
docker run -d --name edu-w-yb1 --hostname edu-w-yb1 --network edu-w-yb \
  "$IMAGE" bin/yugabyted start --base_dir=/home/yugabyte/edu_data --background=false
# Wait for node1 healthy using logs/status (bounded operator deadline, no arbitrary sleep).
docker exec edu-w-yb1 bin/yugabyted status --base_dir=/home/yugabyte/edu_data
docker run -d --name edu-w-yb2 --hostname edu-w-yb2 --network edu-w-yb \
  "$IMAGE" bin/yugabyted start --join=edu-w-yb1 --base_dir=/home/yugabyte/edu_data --background=false
# Verify node2 healthy before joining node3.
docker run -d --name edu-w-yb3 --hostname edu-w-yb3 --network edu-w-yb \
  "$IMAGE" bin/yugabyted start --join=edu-w-yb1 --base_dir=/home/yugabyte/edu_data --background=false
docker exec edu-w-yb1 bin/yb-admin --timeout_ms 10000 \
  --master_addresses edu-w-yb1:7100,edu-w-yb2:7100,edu-w-yb3:7100 list_all_masters
docker exec edu-w-yb1 bin/yb-admin --timeout_ms 10000 \
  --master_addresses edu-w-yb1:7100,edu-w-yb2:7100,edu-w-yb3:7100 list_all_tablet_servers
~~~

Prerequisite for RF3 exercise: verify three voting masters and three actual replicas/voters for each relevant tablet/status group, healthy leaders and completed re-replication. If setup is RF1, do **not** continue or infer RF3 from node count. Use supported version-specific placement/RF procedure on this disposable cluster or recreate with the documented configuration. No destructive force/reconfiguration commands supplied. For each stage wait on observed health with a fixed deadline (e.g. 120s lab budget; not a promised recovery time). Record outputs and version. Local no published ports; run clients via docker exec; no credentials in repository.

~~~bash
docker exec -it edu-w-yb1 bin/ysqlsh -h edu-w-yb1 -U yugabyte -d yugabyte -v ON_ERROR_STOP=1
~~~

Synthetic schema, run once in fresh isolated cluster (non-colocated database; confirm actual table distribution).
~~~sql
SELECT version();
SHOW transaction_isolation;
CREATE TABLE edu_w_doc (
    tenant_id bigint NOT NULL, doc_id bigint NOT NULL,
    title text NOT NULL, status text NOT NULL,
    PRIMARY KEY ((tenant_id, doc_id) HASH)
) SPLIT INTO 3 TABLETS;
CREATE TABLE edu_w_audit (
    tenant_id bigint NOT NULL, doc_id bigint NOT NULL,
    event_id bigint NOT NULL, action text NOT NULL,
    PRIMARY KEY ((tenant_id, doc_id) HASH, event_id ASC)
) SPLIT INTO 3 TABLETS;
INSERT INTO edu_w_doc
SELECT g%8, g, 'document-' || g, 'OPEN' FROM generate_series(1,100) g;
~~~

Use yb-admin list_tablets ysql.yugabyte edu_w_doc 0 and list_tablets ysql.yugabyte edu_w_audit 0, plus list_tablet_servers TABLET_UUID, with same addresses and timeout as above. Inspect distribution/leader/RF for both; do not assume specific keys are on distinct nodes based solely on IDs. Use version-specific metadata/plan to identify touched tablets if claiming a cross-tablet transaction. [yb-admin reference](https://docs.yugabyte.com/stable/admin/yb-admin/).

## B. Transaction visibility, audit and isolation

From gateway 1 begin, update one row and insert matching audit in the same transaction:
~~~sql
BEGIN;
UPDATE edu_w_doc SET status='SIGNED' WHERE tenant_id=1 AND doc_id=1 AND status='OPEN';
-- Application must assert exactly one affected row before writing audit.
INSERT INTO edu_w_audit VALUES (1,1,1,'SIGN');
-- pause before commit; from separate gateway/connection verify OPEN and no audit row.
COMMIT;
~~~
After known commit, from a fresh default strong-read session on another gateway verify doc status SIGNED and exactly one audit row. Repeat a different operation and roll back; verify no change to document or audit. A successful two-table write is not proof of cross-tablet execution without observed placement/metrics. Test duplicate event identity: same key rejected, rollback business unit; no retry with random new event key. For entity history query use full hash key plus ORDER BY event_id; compare EXPLAIN and row counts with global time/range style query on a representative synthetic distribution. No benchmark from this tiny fixture.

For column locks use two independent sessions on doc_id=2, tenant_id=2. Record isolation level and configured yb_enable_read_committed_isolation / conflict policy through approved version-specific server config; don't assume SHOW alone proves fallback. With bounded statement timeout, A updates only title and stays open, B updates only status. Observe block/conflict/success, finish both according to outcome, verify final values. Repeat updating same column and with a version field (in separate disposable table if needed). Test READ COMMITTED, REPEATABLE READ and SERIALIZABLE where enabled, no timing threshold or guaranteed disjoint-commit assumption. In PG17 and Oracle19c same-row update can wait even with disjoint columns; reuse [existing lock tests](../database/transaction-labs/README.md).

## C. Node-failure experiments

Use only the three lab containers and keep command output/transaction receipts. Choose a tablet leader using observed mapping; if stopping node1 adapt SQL/admin commands to a surviving node. For each action record start/end monotonic time, known-committed IDs, failed/unknown IDs, recovery health, errors and attempts. Separate crash of SQL gateway from failure of tablet leader. Do not count client retries as separate business successes.

1. With healthy RF3 and baseline data, stop **one** chosen node (e.g. docker stop edu-w-yb3). From a surviving gateway observe leader state and retry only a bounded read/unique-key synthetic command with stable identity. Verify prior committed data, new success, actual recovery duration. An existing physical connection to stopped gateway may fail; new connection is required. Restore docker start edu-w-yb3 and verify full health before proceeding.
2. With known fully healthy three-node group, stop two lab nodes (e.g. docker stop edu-w-yb2 edu-w-yb3). Run a fresh default strong-write attempt on remaining gateway with bounded client/socket/process deadline (server statement_timeout alone may not cover connection startup/network). Expect no acknowledged new quorum-dependent write while both voters are unavailable; SQL may timeout or refuse service. A timeout does NOT prove absence of commit for an earlier in-flight write. Do not enable stale reads or lower RF to make test pass.
3. Restart nodes, wait for leader/replica health and reconcile outcome via unique key. Compare committed receipts and actual business rows; classify unresolved requests explicitly. No forced recovery or RF changes. If topology differs, stop experiment and record why. Do not infer zone resilience from same-host containers.
4. Unknown commit acknowledgement: in a synthetic request deliberately lose/discard application response after known commit (label simulation of response loss). Retry same durable identity, verify one business effect. True network loss during commit needs separate fault injection and reconciliation; do not claim that simulated discarded response reproduced that window. Existing [idempotency](../spring/reliability/idempotency/README.md) and [outbox](../spring/messaging/outbox-inbox/README.md) contracts are relevant, not YB cluster evidence.

Cleanup: after confirming **you created** these names for this run, stop/remove only edu-w-yb1, edu-w-yb2, edu-w-yb3 and remove edu-w-yb network; do not run global docker prune. Container writable layers are disposable; this is not backup/restore proof.

## D. PG17 prepared transaction exercise and Oracle 19c equivalent boundaries

Run real PG17 local tests:
~~~bash
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresPreparedTransactionsIT verify
~~~
[Source](../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java). In the owned PG lab, query SELECT gid, prepared, owner, database FROM pg_prepared_xacts; observe prepared state even after original physical disconnect. Never resolve a real prepared transaction without coordinator decision. This test container alone sets max_prepared_transactions=8; no production setting change. Local two-participant visibility gap is not a proof of XA manager failure recovery.

Oracle19c manual inspection (approved DBA account, intended PDB/instance; no modification, no packs):
~~~sql
SELECT inst_id, instance_name, host_name, status FROM gv$instance;
SELECT database_role, open_mode, protection_mode, protection_level FROM v$database;
-- On a relevant standby, interpret lag only with freshness timestamps:
SELECT name, value, unit, time_computed, datum_time FROM v$dataguard_stats
WHERE name IN ('transport lag', 'apply lag');
SELECT local_tran_id, global_tran_id, state, mixed, fail_time, retry_time
FROM dba_2pc_pending;
SELECT local_tran_id, in_out, database, interface FROM dba_2pc_neighbors;
~~~
RAC: connect through an approved service on an actual RAC test environment, observe instance identity across separate sessions and inspect supported Clusterware service relocation. Two sessions on one Oracle instance do not prove RAC. DG: on dedicated DBA-managed primary/standby verify protection mode, role and lag; observe known commit/replay before approved switchover/failover and record RPO/RTO. A standby that is mounted may not accept reads; Active Data Guard read/apply rights require entitlement. For DB-link 2PC use two approved disposable 19c databases with authorized test DB link; update a local and remote owned row in one transaction, commit/rollback and verify both; inspect pending view if an authorized failure drill generates in-doubt state. RECO may resolve automatically. No disabling recovery, force commit, purge, failover command, or production link creation. These are separate manual exercises, not one equivalent architecture.

## Evidence worksheet

Record: exact engine/driver version and flags, cluster/replica placement, workload/keys, initial invariant, fault type/time, known committed IDs, observed failures/SQLSTATE, retry count, final business state, recovery time and untested claims. Only after executing can you attach real runtime results.
