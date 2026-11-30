# VM-03/04/13/17 — Advanced pagination, stable ordering and correct counts

> PostgreSQL 17: [8 real integration tests](../src/test/java/bg/hristomanov/education/sql/PostgresPaginationIT.java), CI evidence separately. Oracle 19c: [manual lab](../sql/oracle/vm116-advanced-pagination.sql) and [two-session exercises](../EXERCISES-ADVANCED-PAGINATION.md), **manual-only**. Reuses [DTO/keyset basics](../../../persistence/hibernate-performance/docs/VM-13-DTO-PAGINATION.md), [Spring WindowIterator](../../../persistence/hibernate-performance/docs/VM-13-SPRING-DATA-WINDOW-ITERATOR.md), [QueryDSL Page/Slice](../../../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) and [execution diagnostics](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md).

## 1. Production problem: a reporting API that pages millions of protocols

The frontend asks for page 901, 10 rows per page, plus a total. A new protocol can arrive while a user navigates. Some protocols have several matching inspections. The UI displays duplicates, skips records and shows a total inconsistent with the visible page. The backend still uses a correctly parameterized query; the error is in the result contract. Separate four questions: which business rows match; their **unique** order; how to find the next chunk; whether the result must be a fixed snapshot.

| Requirement | Start with | Trade-off |
| --- | --- | --- |
| Small result and arbitrary page number | OFFSET + bounded page size | deeper offsets and mutable positions |
| Infinite scroll / chronological feed | keyset + size+1 | no cheap arbitrary page jump; cursor contract |
| Top N ranked results | deterministic ORDER BY + FETCH FIRST/LIMIT | tie policy must be explicit |
| Exact total required | separate semantic COUNT or window count | cost and snapshot policy |
| Consistent long export | transaction snapshot or materialized/export job | retention/leases/operational cost |

Provide useful filters and cap page sizes/deep random access instead of assuming users want to browse thousands of pages. Do not fetch a whole table into Java to paginate.

## 2. Top-N and ties

For a fixed size, order by business rank and a unique stable tie-breaker. For business ties (e.g. everyone sharing the last qualifying score), use FETCH FIRST ... WITH TIES on the score only, then an outer deterministic sort:

~~~sql
-- PostgreSQL 17 and Oracle 19c, exact at most N rows
SELECT id, score FROM vm116_page_rank
WHERE tenant_id=10 ORDER BY score DESC NULLS LAST,id ASC
FETCH FIRST 2 ROWS ONLY;

-- Deliberately allow more than N rows when the boundary score ties.
SELECT id,score FROM (
  SELECT id,score FROM vm116_page_rank
  WHERE tenant_id=10 ORDER BY score DESC NULLS LAST
  FETCH FIRST 2 ROWS WITH TIES
) ranked
ORDER BY score DESC NULLS LAST,id ASC;
~~~

Test fixture: scores 90, 80, 80, 60, NULL, NULL with IDs 1..6. Fixed Top 2 returns [1,2], WITH TIES returns [1,2,3]. If the inner order includes the unique ID, WITH TIES cannot add tied rows. A result can be larger than the requested limit, so do not use WITH TIES to enforce an API hard maximum. For top-N **per group**, partitioned ROW_NUMBER selects a fixed number per group; RANK includes boundary peers and may leave gaps; DENSE_RANK selects N distinct rank values. See [window functions](VM-03-CTE-WINDOWS.md).

Oracle legacy top-N: the ROWNUM predicate must be outside an ordered inline view; sorting a limited subset in the same query block is not equivalent to selecting top-N from the full result. ROWNUM > 1 in an ordinary query block does not implement offset. Use nested ROW_NUMBER or modern OFFSET/FETCH on Oracle 19c.

~~~sql
-- Oracle legacy; repeat ORDER BY outside to guarantee delivery order.
SELECT id, score FROM (
  SELECT id,score FROM vm116_page_rank
  WHERE tenant_id=10 ORDER BY score DESC NULLS LAST,id ASC
) WHERE ROWNUM <= 2
ORDER BY score DESC NULLS LAST,id ASC;
~~~

## 3. Deep OFFSET vs seek (actual plan, not a benchmark)

Both engines must account for skipped rows. PostgreSQL supports LIMIT/OFFSET and standard OFFSET/FETCH; Oracle 19c supports OFFSET/FETCH. Use bound nonnegative offsets, a positive capped size and explicit projection. PostgreSQL LIMIT NULL is unbounded, whereas Oracle FETCH with NULL row count returns no rows; validate input rather than rely on dialect behavior.

~~~sql
-- PG17
SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10
ORDER BY sort_key DESC,id DESC LIMIT 10 OFFSET 9000;
-- PG17 seek, non-null homogeneous DESC keys
SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10
AND (sort_key,id) < (200,1001)
ORDER BY sort_key DESC,id DESC LIMIT 10;
-- Oracle19c equivalent, and portable predicate for JPA / QueryDSL:
SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10
AND (sort_key < 200 OR (sort_key = 200 AND id < 1001))
ORDER BY sort_key DESC,id DESC FETCH FIRST 10 ROWS ONLY;
~~~

The lab has 10,000 rows for tenant 10 and 1,000 for another tenant. Both paths return IDs 1000..991. Composite index candidate: (tenant_id, sort_key DESC, id DESC). Equality on tenant, then ordered key columns; other filter/selectivity/write cost can alter the best index. PG B-tree can scan backward and supports mixed directions and explicit NULLS order in an index definition. Oracle B-tree and descending/function-based index rules differ; do not assume the same optimizer plan. PostgreSQL lexicographic row comparison is convenient for homogeneous direction and non-null keys. Use explicit OR/equality expansion for Oracle 19c rather than rely on ordered tuple inequality support; the equivalent logic need not produce the same access path. For Oracle collect actual plan with DBMS_XPLAN; for PG use EXPLAIN (ANALYZE, BUFFERS).

[PG test](../src/test/java/bg/hristomanov/education/sql/PostgresPaginationIT.java) records real JSON plans and checks rows delivered by the immediate child of the Limit node (9010 vs 10 in this controlled fixture). This is **not** a count of physical blocks, scanned index entries, filtered rows or latency. A sort can still consume many underlying rows; inspect complete plan and buffer statistics. No asserted optimizer operator, absolute time or production speedup. Oracle manual counterpart prints plans when privileges/statistics are available; no Oracle runtime claim. See [indexes](VM-04-INDEXES-AND-PLANS.md).

## 4. Correct cursor contract: mixed direction, nulls and reverse traversal

A cursor stores all ORDER BY values from the **last returned** row, not the extra lookahead row. If order is (created_at DESC, id ASC), the condition after a non-null cursor is:

~~~sql
WHERE tenant_id=:tenant
  AND (created_at < :time OR (created_at = :time AND id > :id))
ORDER BY created_at DESC,id ASC
~~~

For mixed directions, a single tuple '<' is wrong; the ID inequality must follow its own sort direction. Nullable sort key adds a separate branch. Example ORDER BY score DESC NULLS LAST,id ASC:
- after non-null score: (score < :score OR (score = :score AND id > :id) OR score IS NULL);
- after null score: (score IS NULL AND id > :id).
- Initial page: no seek predicate. NULL sort value is not the same as absent cursor. Do not use '= NULL' or invent a sentinel that collides with real values.

Both databases support explicit NULLS FIRST/LAST; use them rather than defaults. For nullable values and expression-based ordering, validate index design and collation. Oracle VARCHAR2 empty string becomes NULL, whereas PG preserves it; Oracle DATE stores date+time to seconds, PG DATE only date. For timestamps use correct precision, stable timezone/type and round-trip cursor values without lossy JSON/string truncation. Spring Data keyset scrolling requires non-null sort properties; the custom SQL nullable example is **not** a claim that WindowIterator supports them. Prefer immutable, non-null sort keys.

Backward traversal: from first item of current page, reverse all sort directions (and null placement), query strictly before that boundary in the original order, limit, then reverse result list for display. In the non-null example ORDER BY score DESC,id ASC, predecessor predicate is (score > :score OR (score = :score AND id < :id)); reverse ORDER BY score ASC,id DESC. Nullable variants need explicit inverse branches; test each separately before exposing backward navigation.

~~~mermaid
flowchart LR
  A["Read N+1 rows in stable order"] --> B["Display first N"]
  A --> C{"Extra row exists?"}
  C -->|yes| D["hasNext=true"]
  D --> E["Cursor = sort keys of row N"]
  C -->|no| F["No next cursor"]
  E --> G["Next query: strict lexicographic predicate"]
~~~

For public APIs encode versioned typed cursor values and filter/sort/tenant identity; validate scope and integrity (e.g. authenticated opaque token), expiry and limit. Reapply authorization and all original filters on every request. Signed cursor is not authorization or a snapshot. Our QueryDSL extension uses an internal typed cursor, not a public signed-token codec. Avoid exposing arbitrary SQL fragments.

## 5. Concurrency: OFFSET drift vs keyset, not a snapshot

First page [1,2] from descending scores 50,40,30,20,10. If another transaction inserts a higher-ranked row before page 2, OFFSET 2 now returns [2,3] (duplicate). If it deletes row 1, OFFSET 2 returns [4,5] (missed row 3). Seek strictly after (40,2) returns [3,4] in both schedules.

But keyset can also duplicate or omit records when a **sort key changes**. After page [1,2], move row 1 from 50 to 25 and row 3 from 30 to 45. The next seek returns [1,4,5]: already seen row 1 repeats, unseen row 3 moves ahead and is missed. This is intentionally demonstrated, not hidden. Inserts behind the boundary and deletes can also change the traversal. Keyset is not a cross-request snapshot or a reliable CDC mechanism.

For a fixed report, a single bounded SQL query or a dedicated export job can be preferable. PostgreSQL REPEATABLE READ supplies a stable snapshot across statements in one transaction. Oracle 19c READ ONLY / SERIALIZABLE can supply transaction-consistent reads; no separate REPEATABLE READ setting, no inference of PG SSI behavior. Oracle Flashback Query AS OF SCN is another explicitly versioned read option if privileges, undo retention and table/schema constraints permit it; not portable to PG or tested here. Long snapshots consume old-version retention (PG vacuum horizon / Oracle undo and ORA-01555); never keep a transaction/connection open across user think time. Materialize report results or an ID set when appropriate (ID materialization freezes membership/order, not necessarily subsequent row values). [Transaction comparison](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md).

## 6. COUNT correctness: count business rows, not joined rows

A parent with three matching children plus another parent with one matching child gives four JOIN rows, but only two matching parents. Keep the same filter semantics on content and count. For existence criteria prefer a semijoin (EXISTS) rather than producing duplicates; COUNT(DISTINCT parent.id) can be correct when the joins are genuinely needed. For grouped/HAVING results count qualifying groups via a derived table, not base rows or a casually rewritten query. Do not include an unnecessary fetch join, ORDER BY or unrelated projection in a count. LEFT JOIN and predicates in ON vs WHERE may change which parents survive.

~~~sql
SELECT p.id FROM vm116_page_parent p
WHERE p.tenant_id=10 AND EXISTS (
  SELECT 1 FROM vm116_page_child c WHERE c.parent_id=p.id AND c.status='OK'
) ORDER BY p.id FETCH FIRST 1 ROW ONLY;

SELECT COUNT(*) FROM vm116_page_parent p
WHERE p.tenant_id=10 AND EXISTS (
  SELECT 1 FROM vm116_page_child c WHERE c.parent_id=p.id AND c.status='OK'
);
~~~

Test asserts JOIN count=4, DISTINCT and EXISTS count=2, grouped count with at least two matching children=1. Index the correlation/filter as candidate; inspect actual execution, not assumed universal speed. A window COUNT(*) OVER() on the filtered parent result before row limiting gives a consistent count and rows in one statement, but may force processing the entire result and cannot return a count if a requested deep page is empty. PG/Oracle both support analytic COUNT. Exact total is optional: Slice/Window or explicit keyset with size+1 avoids count; capped/estimated totals must be labelled, not presented as exact. PostgreSQL pg_class.reltuples and Oracle USER_TABLES.NUM_ROWS are approximate/stats-based table estimates, not exact filtered totals.

At READ COMMITTED, two statements (content then count) can see different committed states even inside one Spring transaction on both databases. The PG fixture reads five rows as content with size 10, then another session inserts, then count=6; at PG RR the same sequence produces count=5. This is why 'use @Transactional' or readOnly=true alone does not guarantee snapshot-consistent Page. Oracle manual RC/READ ONLY schedule in [exercises](../EXERCISES-ADVANCED-PAGINATION.md). For exact consistency, use a single statement or explicitly chosen isolation/owned transaction, not arbitrary isolation escalation for every screen.

## 7. Spring/Hibernate/QueryDSL evidence and alternatives

- Existing [VM-13](../../../persistence/hibernate-performance/docs/VM-13-DTO-PAGINATION.md) covers Hibernate 7.4 collection-fetch pagination and two-phase parent ID page. Verify actual dialect SQL; parent IDs must be selected before expanding to-many children; reapply order, and consider concurrent changes between queries. Large collections can still be unbounded.
- Existing [WindowIterator](../../../persistence/hibernate-performance/docs/VM-13-SPRING-DATA-WINDOW-ITERATOR.md) tests non-null tied keys, bounded SELECT and no COUNT on H2/PG. Vlad's 2021 Spring article uses Blaze-Persistence PagedList and keyset extraction. We retain the concept, use existing Spring Data and QueryDSL without adding a dependency, and do not claim a Blaze keyset integration test.
- [VM-17 QueryDSL](../../../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) now includes the internal typed PaymentCursor/PaymentSeekPage path. It reuses existing filter builder, adds explicit mixed-direction seek predicate and limit(size+1), creates next cursor from last displayed row. Spring/H2 tests verify order across tied timestamps, filter isolation, no count per request and invalid page size. H2 evidence is not Oracle/PG QueryDSL dialect proof; SQL tests separately prove real PG behavior. JPA setMaxResults and QueryDSL limit rely on dialect. Check generated SQL and parameters on the actual DB.
- Oracle19c OFFSET/FETCH is not allowed with FOR UPDATE, has restrictions on sequence pseudocolumns and duplicate column names; use unique aliases and a separate correctly designed lock/claim workflow. PG supports LIMIT with locking subject to its own restrictions; read pagination is not queue claiming. See [VM-07](../../transaction-labs/docs/VM-07-LOCKING.md).

## 8. Decision / review checklist

| Technique | Choose when | Avoid / cost | Evidence |
| --- | --- | --- | --- |
| OFFSET | bounded random page navigation | deep pages, drift under writes | PG exact results/plan and two-session drift |
| Keyset | sequential navigation, stable keys, appropriate index | arbitrary jump, mutable key, snapshot expectation | PG seek, null/mixed order, backwards and mutation tests |
| WITH TIES | ranking business rule includes peers | strict maximum size | actual PG and manual Oracle expected rows |
| EXISTS/count distinct | correct parent membership and count | count query that accidentally changes joins/HAVING | real PG count contracts |
| Slice/Window | no exact total needed | consumers requiring page count | existing Spring/QueryDSL + new seek tests |
| Snapshot / export | repeatable report | long requests/transactions retaining resources | PG RC/RR; Oracle manual only |

Use bounded filters, a documented ordering and null policy, correct cursor types and page-size validation, check content/count semantics, measure plans and test ties, boundaries, concurrent changes and authorization. [Exercises](../EXERCISES-ADVANCED-PAGINATION.md) · [NotebookLM](../NOTEBOOKLM-ADVANCED-PAGINATION.md). Run from root: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker); mvn -pl persistence/specification-querydsl test. No new dependencies, no performance benchmark or Oracle runtime result.

## Sources reviewed 2026-11-30

- Vlad: [Pagination best practices, 2019-08-01](https://vladmihalcea.com/pagination-best-practices/), [Top-N, 2019-08-13](https://vladmihalcea.com/sql-query-limit-top-n-rows/), [SQL seek, 2021-07-21](https://vladmihalcea.com/sql-seek-keyset-pagination/), [Spring keyset, 2021-12-30](https://vladmihalcea.com/keyset-pagination-spring/). Selected sections reviewed; fixtures and concurrency/count extensions are ours, historical benchmarks not copied.
- PostgreSQL17 [LIMIT/OFFSET](https://www.postgresql.org/docs/17/queries-limit.html), [SELECT](https://www.postgresql.org/docs/17/sql-select.html), [row comparisons](https://www.postgresql.org/docs/17/functions-comparisons.html), [index ordering](https://www.postgresql.org/docs/17/indexes-ordering.html), [isolation](https://www.postgresql.org/docs/17/transaction-iso.html).
- Oracle19c [SELECT row limiting](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html), [ROWNUM](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/ROWNUM-Pseudocolumn.html), [comparison conditions](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Comparison-Conditions.html), [concurrency/consistency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html).
- Spring Data 4.1 [scrolling](https://docs.spring.io/spring-data/commons/reference/4.1/repositories/scrolling.html), [query methods and Page/Slice](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html).

## Report grain before ranking or paging

[VM-01/03 relational cardinality](VM-01-03-RELATIONAL-CARDINALITY.md) explains why independent to-many joins inflate aggregates even with DISTINCT, how derived tables establish one row per business key and how random top-N differs from approximate sampling and stable pagination.
