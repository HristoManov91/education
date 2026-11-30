# VM-12 — Advanced association fetching: SELECT, BATCH, SUBSELECT, JOIN (P1)

> [VM-12 N+1](VM-12-FETCH-NPLUS1.md) · [VM-13 DTO/pagination](VM-13-DTO-PAGINATION.md) · [DB index](../../../database/README.md).

## Case
UI needs five folders, each with two files. Lazy collections alone yield a parent SELECT plus one child SELECT per folder. One join can be good, but with several to-many associations row multiplication can explode. FetchType (when loaded) and SQL strategy (how loaded) are different.

| Strategy | Actual work for our bounded fixture (test expectations) | When / cost |
| --- | --- | --- |
| SELECT | 1 + 5 = 6 SELECT statements | few accessed collections, avoid for every parent |
| BATCH | fewer than 6, groups eligible uninitialized owners by ID | uncertain access paths; extra unused child rows; list-size/plan considerations |
| SUBSELECT | 1 + 1 = 2 SELECTs | same collection role for bounded set loaded by parent query; can load many collections unexpectedly |
| JOIN FETCH | 1 SELECT | known to-one or one bounded to-many graph; row duplication/large joined result |
| DTO / two-phase queries | explicit columns and bounded children | read-only view, separate parent/child limits; assembly cost |

Batch fetching is not JDBC DML batching or result set fetch size. Configure hibernate.default_batch_fetch_size or @BatchSize; per-session `setFetchBatchSize(3)` in our Hibernate 7.4 test overrides default. With uninitialized collections in the same persistence context, Hibernate groups owner keys; exact grouping depends on provider and dialect. For SUBSELECT use @Fetch(FetchMode.SUBSELECT) on a collection or hibernate.use_subselect_fetch / `setSubselectFetchingEnabled(true)`. Hibernate can reuse the parent query restriction as a subquery to retrieve matching collections. Not a guarantee of two SQL for arbitrary paginated/filtered queries or multiple collection roles.

```java
session.setFetchBatchSize(3);
var folders = session.createQuery("from AuditFolder f order by f.id", Folder.class)
    .getResultList();
folders.forEach(f -> f.getFiles().size());
```

Use query-specific fetch plans over global EAGER. Current Jakarta/Hibernate fetchgraph may override eager defaults in supported cases (old 2014 article is historical); LAZY hint alone is not SQL contract. JOIN FETCH multiple collections can multiply row count even if Hibernate de-duplicates parent objects. Hibernate 7.4 can paginate a collection fetch at database level on supported dialects; verify emitted SQL and parent/child counts rather than universal pre-7.4 warning. Multiple bags, child cardinality and stable ordering still matter. Existing [Blaze/StatelessSession webinar lab](WEBINAR-READ-WRITE-PERFORMANCE.md) is not duplicated.

## PostgreSQL 17 ↔ Oracle 19c
ORM strategy is shared, emitted SQL differs. PostgreSQL may use an array predicate for batch keys where supported; Oracle 19c ordinary single-column IN list is limited to 1000 expressions. Hibernate dialect can split/choose different shapes; capture actual SQL and binds, do not assume same size or syntax. SUBSELECT plan and JOIN cardinality depend on data, FK indexes, optimizer and statistics. Oracle DBMS_XPLAN actual cursor vs PG EXPLAIN (ANALYZE, BUFFERS) for controlled SELECT. Both share PK/FK constraints and child-side index decision. See [Oracle SQL IN condition](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/IN-Condition.html), [index/plan comparison](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#analytics). Oracle ORM examples manual-only, same model/test on real Oracle necessary.

## Evidence and decision
[Shared contract](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) batchAndSubselectFetchingReduceSecondaryQueriesForSameCollectionData uses five folders, ten files; explicit fresh sessions with configurations, captures SELECTs, asserts identical sorted IDs for each, 6 baseline / between 2 and 5 batch / 2 subselect / 1 join. Counts are correctness/work-shape evidence, not latency or returned SQL row-count benchmark. When only one collection is accessed batch/subselect might overfetch; when joining two large to-many roles compare separate queries/DTO. Add tests for empty parents, multiple roles and realistic cardinality before using globally.

Sources: [Vlad fetch strategies](https://vladmihalcea.com/eager-fetching-is-a-code-smell/), [OSIV](https://vladmihalcea.com/the-open-session-in-view-anti-pattern/), [Hibernate 7.4 introduction](https://docs.hibernate.org/orm/7.4/introduction/html_single/), [Session fetch options](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html), [Hibernate 7.4 changes](https://docs.hibernate.org/orm/7.4/whats-new/).

## Two sibling collections — avoid Cartesian multiplication

[Практическо надграждане](VM-12-MULTIPLE-COLLECTION-FETCH.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.
