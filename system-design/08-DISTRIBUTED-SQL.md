# SD-09/11/12 · VM-06/07/21/26/27 — Distributed SQL, consensus and data placement

> P1 · Надграждане на съществуващите System Design и database lessons, не нов VM ID. **Evidence:** чист Java 25 quorum model + реални single-PG17 2PC contracts (CI pending); YugabyteDB multi-node и Oracle19c са manual-only. Моделът не изпълнява Raft, distributed database или fault-tolerant service. [DB index](../database/README.md) · [SD data](04-DATA-COMMUNICATION.md) · [SD failures](05-FAILURE-AND-OPERATIONS.md).

## 1. Production case — административни документи в три региона

Услугата за протоколи има един primary, регионални read replicas, background reports и Spring Boot instances. Записът на документ и audit трябва да са atomic; търсенето може да е леко остаряло само ако business правилото го допуска. При пик primary CPU/IO се насища; при отпадане на регион е необходимо възстановяване с измерими RTO/RPO. Кандидати: по-добра SQL заявка, vertical scale, read model, partitioning, read replicas, application-level sharding, distributed SQL.

Bad: „слагаме три DB nodes, всички записват навсякъде, значи throughput ×3, RPO=0 и failover е прозрачен“. Това смесва data ownership, redundancy, isolation, client routing и latency. Преди избор измери workload per key/tenant, read/write mix, hot keys, cross-shard joins/transactions, peak p99, failure domains и бюджет. За едно силно натоварено aggregate няма автоматично write scaling. Добавянето на replicas може да увеличи write/storage cost.

## 2. Partitioning, sharding, replication, consensus

| Понятие | Какво решава | Какво НЕ доказва |
| --- | --- | --- |
| Local table partitioning | pruning, lifecycle на части от една логическа таблица | различни machines, независим write capacity |
| Sharding | разпределяне на различни key ranges/hash buckets между storage groups | redundant copies или cross-shard atomicity |
| Replication | копия на едни и същи данни | по-голяма write capacity за един hot key, backup |
| Consensus (Raft) | договорена replicated log история в една voter group | SQL isolation, cross-group atomic commit, zero downtime |
| Distributed transaction | атомарен outcome при повече participants | липса на conflicts, глобална ordering на всички events |
| Load balancing | разпределение на client connections/requests | равномерно разпределение на tablet leaders или SQL work |

~~~mermaid
flowchart TD
 App["Spring Boot instances / bounded Hikari pools"] --> Q1["YSQL gateway N1"]
 App --> Q2["YSQL gateway N2"]
 Q1 --> A["Tablet A leader: N1"]
 Q2 --> B["Tablet B leader: N2"]
 A <-->|Raft| A2["A follower: N2"]
 A <-->|Raft| A3["A follower: N3"]
 B <-->|Raft| B1["B follower: N1"]
 B <-->|Raft| B3["B follower: N3"]
 M["YB-Master Raft group: catalog and placement"] -.-> Q1
 M -.-> Q2
~~~

YugabyteDB YSQL uses PostgreSQL-derived query layer (wire protocol/API compatibility, not identical storage or behavior). DocDB uses RocksDB-derived LSM storage, immutable versions, compaction, bloom filters/caches; write amplification, read amplification and compaction resources need measurement. YCQL is another API with different semantics. YB-Master manages metadata/tablet placement and balancing; master group is not normally a hop for every user I/O. YB-TServer serves query and tablet data. Each tablet has its own leader and followers; a gateway can receive SQL on one node and forward work to another tablet leader. Not one leader per row, not every node freely overwriting the same data. Leader placement and data placement can differ. Adding nodes requires balancing/splits, not an instantaneous capacity multiplier.

Hash key distributes distinct keys, but range queries may fan out; range sharding allows locality and ordered scans but monotonic new keys may concentrate writes. Hot tenant / hot aggregate needs its own analysis. Composite hash key choice must match access patterns; collocation can reduce network hops for small tables, but too much collocation can create a bottleneck. Secondary indexes may be distributed and require extra participants and writes. Plan for skew, data movement and index backfill; do not assume partition count equals number of machines.

## 3. Raft, quorum and failure domains

A fixed group with N **voting** members needs floor(N/2)+1 for a majority. RF3 → 2; RF5 → 3; RF4 → 3 (same single failure tolerance as RF3). Non-voting replicas do not count. Majorities intersect; leader terms, voting/log freshness and commit rules prevent unsafe histories. A leader appends to a log, replicates to a majority and applies committed entries; followers may apply later. This high-level sketch is not a Raft implementation; committing old-term entries, membership changes and read lease/read-index safety require the protocol, not just counting acknowledgements. Consult the Raft paper.

~~~mermaid
sequenceDiagram
 participant C as Client
 participant L as Tablet leader
 participant F1 as Follower 1
 participant F2 as Follower 2
 C->>L: write
 L->>L: append current-term entry
 par replication
 L->>F1: append entries
 and
 L->>F2: append entries
 end
 F1-->>L: durable acknowledgement
 Note over L,F1: leader plus follower form RF3 majority
 L->>L: commit and apply
 L-->>C: success
 Note over F2: may catch up later
~~~

RF3 across three independent zones can tolerate losing one voter **for that group**, if the remaining voters can communicate and elect/retain a leader. RF3 placed two in one zone loses quorum when that zone fails. Six surviving nodes in a nine-node cluster do not help a tablet whose two voters are among the lost nodes. For a cross-tablet write, all required participant groups and transaction-status group must be able to make progress; a quorum in each is necessary under fixed membership, not sufficient for end-to-end availability (routing, health, timeouts, coordinator, elections, disk and dependencies). Control-plane metadata operations can have different requirements from existing data operations.

CAP: during network partition, a design cannot promise both linearizable operations and successful responses from every nonfailed node. Strong write/read paths in a consensus-based DB may reject or wait on a minority; a stale follower read is a different contract. PACELC intuition: even without partition, synchronous remote coordination trades latency for consistency/durability. These are models, not blanket labels for every feature. Quorum loss is not evidence that previously committed data was lost. Durability also depends on storage persistence and correlated failure; RPO/RTO need tested topology and restore/failover.

[QuorumPlacement](capacity-lab/src/main/java/bg/hristomanov/education/systemdesign/QuorumPlacement.java) and [8 deterministic tests](capacity-lab/src/test/java/bg/hristomanov/education/systemdesign/QuorumPlacementTest.java) evaluate a single mutually communicating set of live nodes against each explicitly supplied voting group. No election, log, disk, Byzantine failure, membership reconfiguration, network timing, or real availability percentage is simulated.

## 4. Distributed transactions vs replication

One tablet can replicate its atomic local write through Raft. A multi-tablet transaction needs atomic outcome across all touched keys/secondary indexes. YugabyteDB uses transaction manager, provisional intents and a Raft-replicated transaction status tablet. Commit status and hybrid timestamp coordinate visibility; readers resolve relevant intents/status and cleanup can occur later. The manager may fail; status recovery and intent cleanup matter. Do not equate transaction-status protocol to naive independent commits or claim Raft alone solves multi-key atomicity.

~~~mermaid
sequenceDiagram
 participant App
 participant TM as Transaction manager
 participant A as Tablet A group
 participant B as Tablet B group
 participant S as Status tablet group
 App->>TM: transaction (document plus audit)
 TM->>A: provisional intent / replicate
 TM->>B: provisional intent / replicate
 A-->>TM: replicated
 B-->>TM: replicated
 TM->>S: commit status / replicate
 S-->>TM: committed
 TM-->>App: outcome (reply can be lost)
 Note over A,S: visibility resolves commit status; asynchronous intent cleanup
~~~

Two-phase commit (2PC) solves atomic commit decision between participants; phase 1 prepares and votes, phase 2 resolves using a durable global decision. It is not two-phase locking (2PL), not a consensus algorithm, and not necessarily nonblocking during coordinator failure. If a participant is prepared, locks/resources can stay held until a correct decision is recovered. A durable, highly available coordinator and reliable recovery matter. Atomic outcome does not automatically provide global snapshot isolation to independent clients reading participants without a shared read protocol. A Saga is not ACID rollback: it coordinates already committed actions and compensations, with intermediate business visibility.

PG17 native PREPARE TRANSACTION / COMMIT PREPARED / ROLLBACK PREPARED are low-level external transaction manager primitives, not application prepared statements (JDBC PreparedStatement). max_prepared_transactions must be configured; do not enable it simply because a service calls two DBs. The lab uses a dedicated PG17 container with explicit durability, never production. Prepared state is detached from original connection, can be resolved from another session in the same DB by owner/authorized user; prepared work is invisible until commit and retains locks. COMMIT/ROLLBACK PREPARED must be outside an active transaction. Long-lived prepared transactions block changes/vacuum; monitor age/ownership and reconcile with coordinator log, never resolve by age alone.

[3 real PG17 contracts](../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java) prove visibility/locks after disconnect, rollback recovery and intermediate visibility when separate prepared participants are committed sequentially. Last scenario intentionally has independent local participants inside one PG instance; it is **not** a cross-server coordinator, distributed snapshot, or crash-durability test. Oracle DB links can enlist remote work in database-managed 2PC, RECO resolves in-doubt outcomes; XA is another integration with a transaction manager. Oracle DBA_2PC_PENDING/DBA_2PC_NEIGHBORS support diagnostics; PG catalog and Oracle recovery semantics differ. No FORCE COMMIT/ROLLBACK instructions for production. See [manual](DISTRIBUTED-SQL-LAB.md).

## 5. Strong consistency, isolation and concurrent writes

Distinguish linearizability (individual operations respect real-time order), serializability (transaction schedule equivalent to serial one), snapshot isolation, read-your-writes, and ACID consistency (business invariants). A strongly replicated row does not make an application check-then-write predicate safe. Example: two requests read balance=10 and both debit 7. Use conditional UPDATE with amount predicate and check affected count; balance CHECK helps guard direct writes; atomic local/business transaction includes destination update and durable receipt. For multi-row invariant, common owner lock/constraint/appropriate isolation and whole-transaction retry. [Existing anomaly experiments](../database/transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md).

| Engine | Relevant semantics |
| --- | --- |
| PG17 | READ COMMITTED statement snapshot by default; REPEATABLE READ snapshot; SERIALIZABLE SSI can abort with 40001. Concurrent UPDATE of different columns on same row can still contend on row-level locks. |
| Oracle19c | READ COMMITTED statement consistency by default; SERIALIZABLE snapshot semantics and ORA-08177 conflict; do not infer PG SSI protection against all predicate write skew. Row DML locks still serialize conflicting same-row updates. |
| YugabyteDB YSQL | Snapshot maps to REPEATABLE READ, Serializable is supported; true READ COMMITTED depends on yb_enable_read_committed_isolation and deployment/version. Official docs: new v2025.2+ universes via supported deployment tools enable it by default; older/manually deployed clusters may fall back to Snapshot. Verify actual flags/isolation and contention behavior. |

The historical column-locking source returned HTTP429 on direct retrieval; indexed text describes strong/weak DocDB locks on keys/subkeys and disjoint-column updates. Official DocDB transaction documentation independently describes provisional record locks. Do not promise simultaneous successful updates for any schema: secondary indexes, foreign keys, row locks, version column, isolation level, conflict policy and statement shape can enlarge conflict sets. In Hibernate @DynamicUpdate can reduce UPDATE columns, but more SQL shapes reduce batching/statement reuse, @Version is a deliberate shared conflict, and no annotation alone protects multi-column invariants. Test same/disjoint column updates, both commits and final values against exact YB version; record outcomes rather than asserting old article's timings or default behavior.

## 6. Spring and JDBC: routing, pooling and retry

A smart driver can discover YSQL endpoints and distribute physical connections, optionally topology-aware. It cannot move an in-flight JDBC transaction to another backend or guarantee balanced tablet work. Hikari pool is application-side; server-side YSQL Connection Manager can multiplex clients over physical backends between transactions, with version-specific sticky sessions (temp tables, LISTEN, SQL PREPARE and some session settings). Test session state, prepared statements, roles, sequences and migration behavior before choosing transaction pooling. Pool budgets include all pods, rolling surge and reserve; budget separately frontend connections vs DB backends. Failover concentrates load on survivors, so evaluate degraded topology, not normal average. No new driver dependency in Education.

Bad: retry all TransactionSystemException or 08xxx indefinitely; network timeout does not say whether COMMIT happened. Good: classify confirmed rollback/conflict, unknown outcome, terminal validation failure. For 40001 and eligible deadlocks, restart **entire** transaction outside the failed transaction with fresh state, bounded exponential backoff+jitter and end-to-end deadline. For connection loss during COMMIT, reconcile durable receipt by stable scoped idempotency key and fingerprint using authoritative read; if absence still uncertain, retry same key under immediate uniqueness in a new transaction, not a new random key. Validate caller and request identity; if no durable resolution can be made return unknown/retryable status rather than claiming success or failure. External side effects require outbox/inbox or provider idempotency. Spring retry wrapper must surround transactional unit (or explicit TransactionTemplate), not invoke retry inside rollback-only context; self-invocation bypasses proxy. Driver connection/read timeout ≠ transaction outcome or HTTP deadline.

The author's 2023 failover article retries a read. Retrying a non-idempotent write has a different failure contract. His numeric latency/throughput and historical driver API are not performance promises. [Hikari](../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md), [idempotency](../spring/reliability/idempotency/README.md), [distributed persistence](../spring/messaging/POSTGRESQL-ORACLE-DISTRIBUTED-PERSISTENCE.md), [outbox](../spring/messaging/outbox-inbox/README.md).

## 7. Distributed audit design

Audit same transaction as the business row for atomic committed-state audit, distinguish failed attempts/security logs and CDC delivery. Choose a stable event identity (e.g. tenant_id, entity_id, event_id), per-entity version if ordering required; wall clock and sequence do not prove global commit order. In YSQL hash the access key (tenant/entity) where workload warrants and use range suffix for entity history; explicit stable unique event ID prevents collisions when multiple updates share a timestamp. Hashing only table name concentrates a hot table; one hot entity remains hot even with composite hash. A global chronological query may scatter/gather; separate projection/retention with explicit freshness. PG local partitioning and Oracle19c table partitioning are different from shared-nothing distribution; partitioning unique index rules and Oracle feature entitlement require verification. Existing PG audit triggers use jsonb; Oracle 19c uses trigger context and JSON CLOB alternatives, not PG trigger syntax. Capture trusted actor without leaking PII, rollback business and audit together, test direct SQL and bulk changes; [VM-27](../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md), [PG audit](../database/sql-labs/docs/VM-27-POSTGRESQL-AUDIT-TRIGGERS.md), [CDC](../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md). No YB audit trigger execution claimed here.

## 8. PostgreSQL 17 vs YugabyteDB vs Oracle 19c

| Dimension | PostgreSQL 17 standalone/physical HA | YugabyteDB distributed SQL | Oracle RAC 19c | Oracle Data Guard 19c / Sharding |
| --- | --- | --- | --- | --- |
| Data topology | one writable primary; WAL copies | tablets across nodes, replicas per group | multiple instances accessing same shared database/storage, Cache Fusion | DG: separate primary/standby redo; Sharding: independent DB shards |
| Write scale | primary capacity; native local partitions not cluster shards | distinct tablet leaders across nodes; hot keys remain | multiple read-write instances, global cache/locking and shared IO contention | DG not independent writable scale; sharding may distribute writes by routing |
| Replication/failure | async or synchronous ack; external promotion/fencing | per-tablet Raft, leader election; xCluster is separate async replication | Clusterware/services, shared storage failure domain | DG protection mode and transport/apply lag; Sharding can use DG per shard |
| Read consistency | standby can lag; remote_apply only relevant selected sync standbys | strong/default paths vs explicitly stale follower reads; verify isolation/settings | consistent reads/SCN and inter-instance cache coherency | standby read mode, Active Data Guard entitlement; shard-local vs cross-shard query |
| Cross-participant atomicity | external coordinator with prepared TX/XA where justified | native distributed transactions/intent resolution | same DB transaction across instances is not DB-link 2PC | DB links/in-doubt recovery or explicit supported sharding semantics, version-specific |
| Client connectivity | pgJDBC multi-host with targetServerType, pooler | smart drivers/topology and optional Connection Manager | SCAN/services, UCP/FAN/AC where supported | role-based service, client failover; shard routing with sharding key |
| Diagnostics | pg_stat_replication, pg_is_in_recovery, pg_prepared_xacts | tablet leader/replica placement, transaction conflicts, RPC/compaction | GV$SESSION/SQL + global cache waits | V$DATABASE, V$DATAGUARD_STATS, DBA_2PC_PENDING, shard tools |

PG synchronous_standby_names ANY is a replication acknowledgement policy, not built-in Raft election/fencing. Oracle Data Guard Maximum Performance usually async; Maximum Availability may continue unprotected when sync standby unavailable; Maximum Protection stops primary rather than unprotected progress. SYNC/AFFIRM vs NOAFFIRM and apply visibility differ. RAC does not provide DR against loss of shared storage by itself. Oracle Sharding is distinct shared-nothing architecture, not RAC renamed. Check Oracle edition/options, license and support before deployment (RAC, Active Data Guard, Sharding/partitioning features as applicable). Do not promise transparent transaction replay; Application Continuity/Transaction Guard have prerequisites and supported call boundaries. [DB monitoring](../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md).

## 9. Decision cards and exit criteria

| Candidate | Use when / gain | Do not use when / cost | Simpler alternative and evidence |
| --- | --- | --- | --- |
| Single primary + replicas | read-heavy or HA, bounded stale reads | primary writes saturated; lag/failover fencing | tune SQL first, observe real PG plans and replication lag; test promote/restore |
| Distributed SQL | many independent write keys, regional placement, native cross-shard transactions needed | hot single aggregate or cross-region chatty workload; consensus latency/ops | partition/scale one DB; [placement tests](capacity-lab/src/test/java/bg/hristomanov/education/systemdesign/QuorumPlacementTest.java), then real workload/fault drills |
| 2PC/XA | coordinated atomic outcome across transactional resource managers is necessary | long-running user workflows/HTTP, unowned coordinator recovery | same DB transaction; [PG prepared tests](../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java) vs Saga/outbox with explicit semantics |
| Smart client / pooling | reduce acquisition cost and recover physical connection routes | no session-state compatibility or overloaded survivors | static endpoint/service + bounded pool; test in-flight commit ambiguity and pool capacity |
| Hash-distributed audit | many entity keys, history by entity | single hot key / global ordered feed; scatter and index cost | local transaction audit plus projection; compare exact final rows and rollback |

Return to original reporting app: unless measured independent write scaling or regional placement demands it, first optimize SQL, data cardinality, ownership and pool. If distribution justified, choose shard key from workload, prove single/cross-shard transaction invariants, then one-node/zone-loss and majority-loss drills with request receipts. Measure p95/p99/goodput, recovery duration, skew, remote RPC, compaction, connection saturation and correctness; don't derive SLO from RF alone. [Manual lab](DISTRIBUTED-SQL-LAB.md) · [Exercises](EXERCISES-DISTRIBUTED-SQL.md) · [NotebookLM](NOTEBOOKLM-DISTRIBUTED-SQL.md).

## Оригинални източници

Vlad Mihalcea (historical 2022–2023 examples; several pages disclose Yugabyte-funded research; independent current vendor docs cross-check; no historical benchmark reproduced):
- [Architecture](https://vladmihalcea.com/yugabytedb-architecture/), [beginner guide](https://vladmihalcea.com/yugabytedb/), [strong consistency](https://vladmihalcea.com/strong-consistency-yugabytedb/).
- [Column-level locking](https://vladmihalcea.com/yugabytedb-column-level-locking/) — direct retrieval HTTP429; search-index excerpt inspected, partial.
- [Distributed audit](https://vladmihalcea.com/audit-log-yugabytedb/), [pooling](https://vladmihalcea.com/yugabytedb-connection-pooling/), [Spring scaling](https://vladmihalcea.com/scaling-spring-yugabytedb-cluster/), [Spring fault tolerance](https://vladmihalcea.com/fault-tolerance-spring-yugabytedb/).

Primary sources:
- [Raft paper](https://raft.github.io/raft.pdf); [YB architecture](https://docs.yugabyte.com/stable/architecture/), [Raft](https://docs.yugabyte.com/stable/architecture/docdb-replication/raft/), [distributed transactions](https://docs.yugabyte.com/stable/architecture/transactions/distributed-txns/), [isolation and version flags](https://docs.yugabyte.com/stable/architecture/transactions/isolation-levels/), [smart drivers](https://docs.yugabyte.com/stable/develop/drivers-orms/smart-drivers/), [Connection Manager](https://docs.yugabyte.com/stable/additional-features/connection-manager-ysql/ycm-setup/).
- PG17 [replication](https://www.postgresql.org/docs/17/warm-standby.html), [PREPARE TRANSACTION](https://www.postgresql.org/docs/17/sql-prepare-transaction.html), [COMMIT PREPARED](https://www.postgresql.org/docs/17/sql-commit-prepared.html), [ROLLBACK PREPARED](https://www.postgresql.org/docs/17/sql-rollback-prepared.html).
- Oracle19c [RAC](https://docs.oracle.com/en/database/oracle/oracle-database/19/racad/introduction-to-oracle-rac.html), [Data Guard protection modes](https://docs.oracle.com/en/database/oracle/oracle-database/19/sbydb/oracle-data-guard-protection-modes.html), [Sharding](https://docs.oracle.com/en/database/oracle/oracle-database/19/shard/sharding-overview.html), [distributed transactions/recovery](https://docs.oracle.com/en/database/oracle/oracle-database/19/admin/managing-distributed-transactions.html).

## Phase X source recheck (2026-12-01)
The previously partially accessible [YugabyteDB column-level locking](https://vladmihalcea.com/yugabytedb-column-level-locking/) article is now directly accessible and its selected sections were inspected. The historical DynamicUpdate recommendation is not a universal concurrency/invariant guarantee. [SQL closing-pass source caveats](../database/sql-labs/docs/VM-13-NESTED-SQL-AND-IDENTITY.md); no YB runtime claim. The eight Java and three local PG tests of this chapter passed in merged PR #148.
