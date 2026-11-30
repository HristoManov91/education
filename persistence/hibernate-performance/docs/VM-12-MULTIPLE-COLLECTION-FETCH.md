# VM-12 — Multiple bags, Cartesian multiplication and bounded split fetch (P1)

> [N+1](VM-12-FETCH-NPLUS1.md) · [Batch/subselect](VM-12-BATCH-SUBSELECT-FETCHING.md) · [Nested DTOs](VM-13-NESTED-PROJECTIONS.md) · [DB index](../../../database/README.md). Java 25/Hibernate 7.4. New tests require CI. Oracle19c manual-only.

## Production case
A screen loads a parent and two independent collections: two comments and three labels. One SQL joining both collections produces 2×3=6 rows for that parent. With 100 comments and 50 labels, the join would produce 5000 rows before filtering/aggregation; this is arithmetic, not measured latency. Hibernate may reject fetching two bags with MultipleBagFetchException. A bag permits duplicates and has no persistent positional index. Not every Java List is a bag (@OrderColumn can define indexed list); changing to Set just to silence the exception changes collection semantics, and SQL product can remain.

```mermaid
flowchart TD
  P["Parent 1"] --> C["2 comments"]
  P --> L["3 labels"]
  C --> J["Join: 6 rows"]
  L --> J
  P --> S["Split fetch: one collection per query"]
  S --> A["2 comment rows"]
  S --> B["3 label rows"]
```

Bad:
```hql
select p from QueryAuditParent p
left join fetch p.comments left join fetch p.labels
```
For a bounded parent page, use [QueryReadModels](../src/main/java/bg/hristomanov/education/queryaudit/QueryReadModels.java):
1. Read ordered parent IDs with SQL-level limit.
2. Fetch comments for these IDs.
3. Fetch labels for the same IDs in the **same stateful Session/transaction**.
4. Restore the selected parent order; IN does not imply order.

Hibernate identity map reuses the same managed parent instances and initializes the second collection. Do not fetch one collection per parent (N+1) or close/clear the session between the two fetches. Hibernate 6+ removes duplicate root entities from fetch-join results in memory; no legacy passDistinctThrough hint. SQL DISTINCT does not eliminate distinct child combinations. Existing VM-13 covers 7.4 parent pagination capabilities; we intentionally use explicit ID page here. Parent bound doesn't cap child cardinality; for extremely large collections independently page children. At default READ COMMITTED, multiple SELECTs can observe different commits. If a consistent snapshot is required, use suitable DB isolation or a single query with correct shape; no assumption that same Session means same DB snapshot. No cross-transaction graph merge.

| Choice | Use | Cost / when not |
| --- | --- | --- |
| Single join | small bounded to-one or one small collection | multiple large sibling collections multiply rows |
| Split fetch | managed aggregate with several collections | extra round trips, snapshot consistency, context identity |
| Scalar DTO + explicit grouping | read-only screen | mapping and independent child limits |
| Batch/subselect | deferred and conditional collection access | may overfetch; query count depends on session |
| Nested aggregation / MULTISET | read-only hierarchical results | DB aggregation and serialization cost, dialect/dependency |

## PostgreSQL 17 ↔ Oracle 19c
Bag rejection is ORM behavior, row multiplication is relational. Both engines have the same multiplicity; inspect actual execution rows and bytes (PG EXPLAIN ANALYZE, Oracle DBMS_XPLAN). Bounded IN lists must respect Oracle19c ordinary 1000-expression cap; fixture max 100 parents. Hibernate can emit different predicates and pagination syntax. PG RC vs Oracle RC both have per-statement consistency; Oracle READ ONLY/SERIALIZABLE and PG REPEATABLE READ have different transaction-snapshot/conflict semantics. [Transaction comparison](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#isolation). Verify generated Oracle SQL; no Oracle ORM runtime test.

## Evidence
[Common test](../src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) explicitly verifies MultipleBagFetchException, measures count(*)=6 for the joined fixture, then three SELECTs for a two-parent page (IDs, comments, labels), both initialized, actual IDs and empty labels. The count is for the relational join, not a benchmark. Test planned on H2 and PG17. See also nested JSON in [VM-13](VM-13-NESTED-PROJECTIONS.md).

Sources: [Vlad MultipleBagFetchException (2019-11-12)](https://vladmihalcea.com/hibernate-multiplebagfetchexception/) (existing catalog entry, reopened), [Spring Data case (2022-06-29)](https://vladmihalcea.com/spring-data-jpa-multiplebagfetchexception/), [Blaze MULTISET (2023-09-13)](https://vladmihalcea.com/blaze-persistence-multiset/), [Hibernate HQL 7.4 — fetch joins and duplicate removal](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/). The original post/tag example informs our separate synthetic fixture; no copied code.
