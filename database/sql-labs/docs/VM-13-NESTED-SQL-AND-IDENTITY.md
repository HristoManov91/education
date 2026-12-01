# VM-04/12/13/20/21 — Nested SQL read models, physical layout and transaction identity

> P1 · Existing VM lessons, no new ID. [Nested ORM projections](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md) · [Relational cardinality](VM-01-03-RELATIONAL-CARDINALITY.md) · [Database index](../../README.md). Six new real PG17 JDBC contracts passed in merged PR #149. Oracle19c manual-only. jOOQ and SQL Server are reviewed source notes, not additional executed stacks.

## 1. Production case — one protocol with multiple independent children

A page of inspection protocols must return comments, votes per comment and labels. A parent has two comments: the first has two votes, the second has none. It has three labels. LEFT JOIN comments → votes, then independent LEFT JOIN labels returns (2+1)×3=9 flat rows for the first parent. De-duplicating a parent in Hibernate or mapping the flat list to DTOs does not remove work already performed by the database/driver. SUM over multiplied rows can be wrong. DISTINCT on labels loses two real labels with different identities; a nullable child value does not mean the child is absent. A second tenant may reuse the same parent and comment IDs.

~~~mermaid
flowchart TD
 P["Root page by tenant + document id"] --> C["Comments independently aggregated"]
 P --> T["Tags independently aggregated"]
 C --> V["Votes aggregated per complete comment key"]
 C --> R["One row per parent: nested DTO"]
 T --> R
~~~

## 2. Bad → good: preserve collection grain and page parents first

Bad: join all child tables and LIMIT joined rows, then assemble. This may split one parent's children across pages. Good: identify a deterministic root page (keyset within authorized tenant); correlate independently for each collection using the **complete** key. Every comment has its own independent votes subquery; tags never multiply comments. Use ORDER BY inside each array, unique tie-breaker, explicit empty-array fallback and explicit JSON null/missing-member policy.

~~~sql
-- PostgreSQL17; excerpt from runnable fixture.
WITH page AS (
  SELECT tenant,id FROM edu_x_doc WHERE tenant=? AND id>? ORDER BY id LIMIT ?
)
SELECT p.id,
 COALESCE((
   SELECT jsonb_agg(jsonb_build_object('id',c.id,'label',c.label,'votes',
     COALESCE((SELECT jsonb_agg(v.id ORDER BY v.id) FROM edu_x_vote v
               WHERE v.tenant=c.tenant AND v.doc=c.doc AND v.comment_id=c.id),'[]'::jsonb))
     ORDER BY c.id)
   FROM edu_x_comment c WHERE c.tenant=p.tenant AND c.doc=p.id
 ),'[]'::jsonb) AS comments,
 COALESCE((SELECT jsonb_agg(jsonb_build_object('id',t.id,'label',t.label) ORDER BY t.id)
           FROM edu_x_tag t WHERE t.tenant=p.tenant AND t.doc=p.id),'[]'::jsonb) AS tags
FROM page p ORDER BY p.id;
~~~

Expected first parent: comments [{"id":1,"label":"same","votes":[3,9]},{"id":2,"label":null,"votes":[]}]; tags three objects, two labels equal but IDs distinct. Parent 2 has two empty arrays, not a null phantom child. Parent (20,1) belongs to a different tenant and cannot leak into (10,1). [PG17 tests](../src/test/java/bg/hristomanov/education/sql/PostgresNestedReadAndIdentityIT.java) compare JSON structurally (array order is significant; JSON object key order is not). They assert flat row cardinality, parent paging and complete identity, not SQL plan choice or speed.

jOOQ DSL MULTISET with nested subqueries and Records.mapping maps nested collections into typed records; dialect/version determines native collection or JSON/XML emulation. A SQL multiset is not intrinsically ordered, so explicitly request order and validate mapping where an API promises order. The author's 2023 example compares a flat multi-join with nested jOOQ projection using Oracle JSON/CLOB; its timings and cardinality are fixture-specific. We reuse the concept, not its Java/code or its performance result. Existing Hibernate record/transformer examples are complementary, not jOOQ runtime evidence.

Oracle19c: JSON_ARRAYAGG with ORDER BY columns (not positional numbers), JSON_OBJECT with NULL ON NULL, FORMAT JSON when embedding prebuilt JSON instead of quoting it, RETURNING CLOB at each potentially large layer and TO_CLOB('[]') for empty aggregate. [Oracle manual SQL](../sql/oracle/vm116-nested-sql-identity.sql) uses parent page and independent grouped votes/comments/tags with full keys. Oracle empty VARCHAR2 becomes NULL; JSON null and omitted key differ. JDBC driver CLOB lifetime and streaming require explicit mapping; do not keep locator after closing transaction/connection. Oracle default VARCHAR2 output can overflow even if outer query returns CLOB.

Decision: use independent aggregates for small bounded root pages and bounded child payloads; a root LIMIT alone doesn't bound a single huge child's JSON. Introduce child pagination/truncation metadata or separate child endpoints for large collections. Alternatives: bounded separate queries (one root page + per-relation batch, not N+1), explicit grouping/assembly, or existing projection tools. A single statement uses one statement snapshot; multiple SELECTs in READ COMMITTED can see different committed states. Use a suitable read contract rather than assuming two queries see one snapshot; verify SQL/Oracle isolation. Compare actual plans, work/call, network bytes, allocation/GC and serialization, not query count alone. Use read DTOs, not managed entity updates. Preserve authorization and complete tenant identity separately from performance.

## 3. Physical organization — clustered index is not universally a primary key

| Engine | Table storage | Index lookup and trade-off |
| --- | --- | --- |
| PostgreSQL17 | Heap separate from B-tree indexes; CLUSTER rewrites physical layout once | Index entry references heap tuple; INCLUDE can cover payload, index-only still depends on visibility map; new writes do not maintain CLUSTER order |
| Oracle19c heap | Heap + B-tree / physical ROWID | Table access by ROWID; composite covering indexes require explicit key columns rather than PG INCLUDE syntax |
| Oracle19c IOT | ORGANIZATION INDEX, PK required; non-key row data in PK structure, optional overflow | PK lookup can avoid separate heap; secondary uses logical rowid, key size/overflow/updates matter |
| SQL Server rowstore | Heap or clustered index; one clustered index per table | Clustered leaf contains row data; nonclustered row locator uses clustering key or heap RID; PK can be NONCLUSTERED |
| MySQL InnoDB | Clustered primary/selected unique/hidden row key | Secondary includes clustered key; width and key locality affect storage and writes |

Vlad's clustered-index article is useful for B-tree organization but default is not an invariant: SQL Server PK can explicitly be nonclustered or use default nonclustered when another clustered index exists. Compact key types must preserve actual value range (signed int max 2^31−1 in PG/SQL Server), uniqueness, allocation and interoperability. Sequential keys improve locality for many workloads but can cause hot rightmost pages; random keys may fragment and enlarge indexes. No universal ID/throughput promise. Oracle IOT is not an Oracle table cluster; PG CLUSTER is not a permanently clustered index. Neither physical order nor an index guarantees SQL output order without ORDER BY.

PG lab checks heap AM, pg_index.indisclustered and separate PK after CLUSTER, explicit sorted query after insert. No physical ordering or index-only scan assertion. CLUSTER takes ACCESS EXCLUSIVE and rewrites table; disk headroom, blocking and maintenance window matter. Use ordinary index or schema redesign unless measured correlation/range reads justify rewrite. Oracle IOT manual example checks USER_TABLES.IOT_TYPE and index metadata, does not claim measured improvement. [Existing index and HOT lesson](VM-04-ADVANCED-INDEXES-HOT.md).

## 4. Transaction ID != request identity

PG17 pg_current_xact_id_if_assigned() returns xid8 or NULL; pg_current_xact_id() allocates an XID if needed. Read work may remain unassigned, SELECT FOR UPDATE and explicit allocation can assign one even without ordinary DML. Top-level XID remains the same inside subtransaction/savepoint. Same physical connection can execute many transactions; the ID is not a committed event ID, business key or globally unique distributed trace. A rollback can have an assigned ID, and allocation order is not commit order. No extra XID allocation in hot logging path. [PG tests](../src/test/java/bg/hristomanov/education/sql/PostgresNestedReadAndIdentityIT.java) prove no allocation from plain read, explicit allocation, distinct concurrent IDs, savepoint continuity and new TX after rollback. Never equate xid8 with deprecated bigint txid_* API.

Oracle19c DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE) (PL/SQL Boolean argument) returns local transaction identifier or null, TRUE starts one if none. Do not pass PL/SQL Boolean to a SQL SELECT as if 19c had SQL BOOLEAN. With approved view access V$TRANSACTION.XID RAWTOHEX joined to V$SESSION.TADDR is another diagnostic representation; the local ID string and RAW hex representation are not interchangeable. In RAC retain instance and container scope. SQL Server CURRENT_TRANSACTION_ID() is a different API. For app correlation: trace/request ID, operation, DB session/instance and optional TX ID, bounded low-cardinality metrics, reset session metadata in pool. A transaction ID isn't a business idempotency key and does not record outcome. [Monitoring](VM-21-DATABASE-MONITORING.md).

## 5. Remaining SQL Server-specific sources — portable lessons, not a new stack

| Source | Extracted decision | PG17 / Oracle19c counterpart |
| --- | --- | --- |
| Estimated vs actual execution plan | distinguish estimates from observed rows/work; scope/reset diagnostic flags | EXPLAIN vs EXPLAIN ANALYZE; Oracle EXPLAIN PLAN vs DBMS_XPLAN.DISPLAY_CURSOR with collected stats |
| JDBC Unicode binding | mismatched parameter/column types may cause conversion; never disable Unicode globally as a blanket optimization | match actual JDBC type, column type, encoding/collation; PG EXPLAIN and Oracle predicates; validate Cyrillic, accents, supplementary characters and roundtrip |
| Deadlock trace flags 1204/1222 | diagnose graph, lock owner and victim; modern Microsoft recommends Extended Events over global trace flags on busy systems | PG 40P01, server logs and blocker graph; Oracle ORA-00060 diagnostic trace; whole business TX rollback/retry where safe |
| SQL Server FK locking under RCSI | updating unchanged FK columns can create extra checks/contention; @DynamicUpdate may reduce columns but not guarantee no lock | PG KEY SHARE vs NO KEY UPDATE, Oracle FK index/locks differ; inspect generated SQL, version and exact constraints |
| jOOQ SQL Server routine codegen | typed generated routine parameters vs handwritten positional calls; dynamic identifiers still need allowlist | PG functions vs procedures, Oracle PL/SQL package/OUT/refcursor; recheck driver/codegen dialect and transaction boundaries |

SQL Server sendStringParametersAsUnicode=false only after representative VARCHAR workload proof; setNString still uses Unicode. Microsoft documents possible lossy conversion for unsupported code page and sorting changes. Never copy this property to PG/Oracle or sacrifice correct Bulgarian data for plan. SQL Server READ_COMMITTED_SNAPSHOT and locking depend on version/config and optimized locking features; the historical source scenario is not a universal rule. [PG/Oracle actual plans](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md), [FK locking](VM-07-FOREIGN-KEY-LOCKING.md), [stored routines](VM-23-STORED-ROUTINES-JDBC.md). No SQL Server container/driver, trace configuration or jOOQ dependency added.

## 6. Rechecked source caveats (existing evidence, not duplicated labs)

- SQL ANY: UNKNOWN with nullable candidates and no true comparison, empty input false; ALL empty true. The source's simple example assumes non-null values; [existing ANY/ALL contracts](VM-03-JOIN-ALGORITHMS-ANALYTICS.md) cover full truth table.
- Default key indexing: PK/UNIQUE usually backed by index (Oracle deferrable cases may use nonunique index). Referencing FK index isn't automatically created in PG/Oracle; actual leading columns, partial indexes, and workload matter. MySQL may create needed FK index. [Existing modeling](VM-02-ADVANCED-MODELING-INTEGRITY.md).
- Dirty reads/phantoms: PG READ UNCOMMITTED behaves like READ COMMITTED; PG REPEATABLE READ avoids phantoms but permits serialization anomalies. Oracle19c statement snapshots vs serializable transaction snapshot; don't infer SQL standard minimum guarantees are exact engine behavior. Do not use dirty reads for progress tracking; publish committed checkpoints. [Existing transaction anomaly tests](../../transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md).
- Deadlocks: Oracle can roll back offending statement, PG aborts transaction (unless savepoint recovery); Spring/JPA failure policy remains independent. Lock in deterministic order; bounded entire-unit retry only if safe.
- Aggregate trigger: author's budget check sees the tested ordering of transactions, not all concurrent schedules. A snapshot-based SUM trigger alone can allow write skew. Existing [negative trigger and SSI contracts](VM-06-WRITE-SKEW-TRIGGERS.md) prove counterexample and explicit concurrency policy; all writers must coordinate. Oracle mutating-table/statement-level constraints differ.
- Audit triggers: stable event ID instead of (entity, operation, CURRENT_TIMESTAMP), which can collide for multiple writes in one TX; transaction-local actor context must be set/reset and trusted, no unauthenticated actor assertion. [Existing audit and CDC](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md).
- Single-primary sync replication: durable flush acknowledgement != apply visibility on every possible read destination. Read-your-writes requires correct routing/verified fence, plus promotion/fencing and actual failure test. [Existing replication runbook](VM-21-POSTGRESQL-DIAGNOSTICS-EXTENSION.md).
- YB disjoint column updates: historical example retrieved and reviewed; @DynamicUpdate changes SQL shape, does not prove isolation/invariant/lock independence; test target version, flags, indexes and @Version. [Distributed SQL](../../../system-design/08-DISTRIBUTED-SQL.md).

## 7. Evidence and exit

Run `mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresNestedReadAndIdentityIT verify`. Six real PG tests, mandatory report guard. [Oracle manual](../sql/oracle/vm116-nested-sql-identity.sql) with synthetic fixture, no Oracle runtime claim. [Exercises](../EXERCISES-NESTED-SQL-IDENTITY.md) · [NotebookLM](../NOTEBOOKLM-NESTED-SQL-IDENTITY.md). No jOOQ, SQL Server, MySQL or YB runtime or benchmark. Choose nested projections only for a bounded read contract, match physical storage design to measured workload, keep diagnostics non-allocating and separate from business identity.

## Оригинални източници

Seven previously indexed-only entries inspected 2026-12-01:
- [SQL Server execution plans (2019-09-23)](https://vladmihalcea.com/execution-plan-sql-server/), [Clustered index (2021-04-20)](https://vladmihalcea.com/clustered-index/), [JDBC Unicode (2021-04-13)](https://vladmihalcea.com/sql-server-jdbc-sendstringparametersasunicode/).
- [jOOQ MULTISET (2023-06-21)](https://vladmihalcea.com/fetch-multiple-to-many-jooq-multiset/), [Transaction ID (2019-01-16)](https://vladmihalcea.com/current-database-transaction-id/).
- [Deadlock trace flags (2021-03-31)](https://vladmihalcea.com/sql-server-deadlock-trace-flags/) (substantive indexed article read; direct follow-up 429), [SQL Server FK locking (2021-05-11)](https://vladmihalcea.com/sql-server-foreign-key-locking/).

Ten former partial entries rechecked: [ANY](https://vladmihalcea.com/sql-any-operator/), [key indexes](https://vladmihalcea.com/default-database-key-indexing/), [deadlock](https://vladmihalcea.com/database-deadlock/), [jOOQ stored procedure](https://vladmihalcea.com/jooq-sql-server-stored-procedures/), [audit trigger](https://vladmihalcea.com/postgresql-audit-logging-triggers/), [YB column locks](https://vladmihalcea.com/yugabytedb-column-level-locking/) direct article sections inspected. [Replication](https://vladmihalcea.com/single-primary-database-replication/), [dirty reads](https://vladmihalcea.com/dirty-read/), [phantoms](https://vladmihalcea.com/phantom-read/), [trigger consistency](https://vladmihalcea.com/postgresql-trigger-consistency-check/) substantive indexed copies inspected but direct HTTP429 remains; retain PARTIAL_SOURCE for these four and SQL Server trace flags. Do not conflate content-level review with direct canonical page retrieval.

Primary docs: [PG17 aggregate functions](https://www.postgresql.org/docs/17/functions-aggregate.html), [CLUSTER](https://www.postgresql.org/docs/17/sql-cluster.html), [system info/XID](https://www.postgresql.org/docs/17/functions-info.html), [Oracle JSON_OBJECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/JSON_OBJECT.html), [JSON_ARRAYAGG](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/JSON_ARRAYAGG.html), [Oracle IOT](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/indexes-and-index-organized-tables.html), [DBMS_TRANSACTION](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_TRANSACTION.html), [jOOQ MULTISET](https://www.jooq.org/doc/latest/manual/sql-building/column-expressions/multiset-value-constructor/), [Microsoft index guide](https://learn.microsoft.com/en-us/sql/relational-databases/sql-server-index-design-guide), [JDBC connection properties](https://learn.microsoft.com/en-us/sql/connect/jdbc/setting-the-connection-properties), [deadlocks guide](https://learn.microsoft.com/en-us/sql/relational-databases/sql-server-deadlocks-guide).
