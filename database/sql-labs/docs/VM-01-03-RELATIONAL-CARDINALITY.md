# VM-01/03 — Advanced relational queries: report grain, join cardinality and subquery scope

> [SQL semantics](VM-01-SQL-SEMANTICS.md) · [LATERAL and relational division](VM-03-ADVANCED-RELATIONAL-QUERIES.md) · [Join algorithms](VM-03-JOIN-ALGORITHMS-ANALYTICS.md) · [Pagination and counts](VM-13-ADVANCED-PAGINATION.md). No new VM ID. [8 PostgreSQL17 integration contracts](../src/test/java/bg/hristomanov/education/sql/PostgresRelationalCardinalityIT.java); [Oracle19c manual SQL assertions](../sql/oracle/vm116-relational-cardinality.sql), not executed against Oracle. [DB index](../../README.md).

## 1. Production case — report of vehicle inspections

An application imports inspections from two sources, groups them by tenant, protocol and reporting day, and combines financial items and tags. A report unexpectedly leaks records from another tenant, overstates totals, drops protocols without activity, and cannot reconcile rows whose nullable values are equal. SQL syntax is valid; the **grain** (what one result row represents), identity and cardinality are wrong.

Before writing a join, state the key of each input and expected output grain (one row per protocol, protocol/day, child row or reconciliation key). PK/FK constraints and complete business keys are correctness tools. A tenant predicate on one side of a join is not authorization for the other side. Reapply trusted tenant scope to all source queries; schema constraints do not replace authorization or RLS.

## 2. Cross join, inner join and complete composite keys

CROSS JOIN forms all combinations. For small finite dimensions (selected cameras × selected days) that is intentional: it supplies absent buckets before LEFT JOIN and aggregation. If inputs have M and N rows, output is M*N before other operations; if either is empty the product is empty. Limit the time range and dimension set before joining; do not generate millions of combinations to discard them in Java. INNER JOIN retains matching combinations, not one row per key unless cardinality guarantees it. Explicit JOIN ON separates join identity from search filters; the optimizer may implement a different physical algorithm.

~~~sql
SELECT p.tenant_id,p.id,d.day_no,COUNT(e.event_id) AS event_count
FROM vm116_rel_parent p CROSS JOIN vm116_rel_day d
LEFT JOIN vm116_rel_event e
  ON e.tenant_id=p.tenant_id AND e.id=p.id
 AND e.day_no=d.day_no AND e.status='PAID'
GROUP BY p.tenant_id,p.id,d.day_no
ORDER BY p.tenant_id,p.id,d.day_no;
~~~

Test: 3 parents × 2 days = 6 groups, counts [2,0,0,0,0,1]. COUNT(*) would count the null-extended row of an empty group. Omitting tenant_id from ON yields three matches for tenant 10 instead of two, including a tenant 20 event. The fixture has matching composite FK, yet an incomplete query still leaks data. Real application SQL must scope the selected parent set to authorized tenants; the unfiltered grid is an isolated multi-tenant report fixture.

JOIN USING(tenant_id,id) is concise when column names and equality semantics match. It produces one merged output column per USING key; ON exposes both sides, so explicitly alias projections. NATURAL JOIN uses **every shared column name** and changes meaning when a migration introduces another same-named column. Here both tables have status with different domain meanings, so NATURAL JOIN yields zero, while USING yields three. Avoid NATURAL JOIN in evolving application schemas. Oracle19c requires unqualified references to USING join columns (ORA-25154 if qualified); PG permits qualified references to original table columns in addition to the merged output. Use ON when original left/right values are needed, especially to identify presence in FULL JOIN. Prefer explicit projections; don't rely on SELECT * column order or duplicate aliases in DTO mappings.

## 3. FULL OUTER JOIN for reconciliation

~~~sql
-- PostgreSQL17
SELECT COALESCE(a.id,b.id) id,
 CASE WHEN a.id IS NULL THEN 'ONLY_B'
      WHEN b.id IS NULL THEN 'ONLY_A'
      WHEN a.value IS NOT DISTINCT FROM b.value THEN 'SAME'
      ELSE 'DIFFERENT' END AS classification
FROM vm116_rel_a a FULL OUTER JOIN vm116_rel_b b ON a.id=b.id;
-- Oracle19c equality branch:
-- WHEN a.value=b.value OR (a.value IS NULL AND b.value IS NULL) THEN 'SAME'
~~~

The inputs have one row per non-null key. A key, not a nullable measure, is the presence marker. Key 2 has NULL on both sides and is equal by chosen null-safe policy; key 5 is absent on A. Testing a.value IS NULL alone conflates these cases. Oracle 19c has no general SQL IS NOT DISTINCT FROM predicate; write explicit equality/null branches. In a CASE WHEN, UNKNOWN falls through; for a predicate that must itself return a total true/false value, use explicit CASE or non-null guards. Oracle empty VARCHAR2 is NULL, unlike PostgreSQL; normalize deliberately, not by using a magic sentinel. If key nullable, ordinary equality does not match NULLs; choose identity and null policy before reconciliation. If multiple matches per key, aggregate or reject duplicates first: FULL JOIN multiplies them too. For a common snapshot across two systems, use a defined extraction boundary/watermark and reconciliation process; a JOIN alone does not establish synchronized snapshots or atomicity.

Expected classifications: 1 SAME, 2 SAME, 3 DIFFERENT, 4 ONLY_A, 5 ONLY_B. Useful for comparing two independently imported datasets and detecting missing/different rows. If only existence is needed, NOT EXISTS is simpler.

## 4. Independent one-to-many relations multiply rows

A protocol has two financial items of amount 10 each and three tags. Joining both child tables directly produces six rows (2 × 3). SUM(amount)=60, wrong; SUM(DISTINCT amount)=10, also wrong because two legitimate items have equal values. Expected sum is 20.

~~~mermaid
flowchart TD
 P["Protocol (tenant,id)"] --> E["2 financial rows"]
 P --> T["3 tag rows"]
 E --> X["Direct joint grain: 6 rows"]
 T --> X
 E --> A["Aggregate financials by (tenant,id)"]
 T --> B["Aggregate tags by (tenant,id)"]
 A --> R["Join to parent: 1 report row"]
 B --> R
~~~

~~~sql
SELECT p.id,COALESCE(e.total,0) total,COALESCE(t.tags,0) tags
FROM vm116_rel_parent p
LEFT JOIN (SELECT tenant_id,id,SUM(amount) total
           FROM vm116_rel_event GROUP BY tenant_id,id) e
 ON e.tenant_id=p.tenant_id AND e.id=p.id
LEFT JOIN (SELECT tenant_id,id,COUNT(*) tags
           FROM vm116_rel_tag GROUP BY tenant_id,id) t
 ON t.tenant_id=p.tenant_id AND t.id=p.id
WHERE p.tenant_id=10
ORDER BY p.id;
~~~

Expected (id,total,tags)=(1,20,3),(2,0,0). The derived tables have one row per complete parent key. Use COALESCE(...,0) only where missing means zero in the business model; a missing measurement can instead mean unknown. If a tag only filters membership use EXISTS rather than projecting it. If actual child combinations are requested, the multiplication is correct and preaggregation changes semantics. For ORM collection fetching, compare [VM-12](../../../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md) and [nested projections](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md). A DTO, DISTINCT root or Hibernate collection de-duplication does not repair inflated SQL aggregates. jOOQ MULTISET and JSON array aggregation are different ways to model nested result shape, not automatic fixes for incorrect joins; see existing VM-13 examples. No jOOQ runtime added.

## 5. Derived table, correlated scalar subquery and chained LATERAL/APPLY

A derived table (inline view) defines a new query block and grain, e.g. aggregate children before joining, rank parents before expanding children, or compute window values before filtering. Ordinary derived table cannot see preceding FROM aliases without a supported correlation mechanism. CTE improves naming/reuse but is not automatically materialized or faster. PG17 allows MATERIALIZED/NOT MATERIALIZED for applicable CTEs; Oracle view merging/transformations differ. Inspect real plans rather than force materialization.

Scalar subquery must return one column, at most one row: zero rows -> SQL NULL, one row -> value, multiple rows -> PG 21000 / Oracle ORA-01427. Do not mask unexpected duplicate matches with MAX or arbitrary FETCH FIRST 1; enforce unique key or document real business aggregation and stable order. Correlated aggregate without GROUP BY always yields one row (COUNT=0; SUM normally NULL on empty input). GROUP BY returns zero groups for no matches. Thus even a CROSS JOIN LATERAL can retain parent when the correlated aggregate has a row. Chained lateral query blocks can reuse earlier derived values:

~~~sql
-- PG17
SELECT p.id,a.cnt,b.doubled
FROM vm116_rel_parent p
CROSS JOIN LATERAL (
 SELECT COUNT(*) cnt,COALESCE(SUM(e.amount),0) total
 FROM vm116_rel_event e WHERE e.tenant_id=p.tenant_id AND e.id=p.id
) a
CROSS JOIN LATERAL (SELECT a.total*2 doubled) b
WHERE p.tenant_id=10 ORDER BY p.id;
~~~

Oracle19c equivalent:
~~~sql
SELECT p.id,a.cnt,b.doubled
FROM vm116_rel_parent p
CROSS APPLY (
 SELECT COUNT(*) cnt,COALESCE(SUM(e.amount),0) total
 FROM vm116_rel_event e WHERE e.tenant_id=p.tenant_id AND e.id=p.id
) a
CROSS APPLY (SELECT a.total*2 doubled FROM dual) b
WHERE p.tenant_id=10 ORDER BY p.id;
~~~

Use PG LEFT JOIN LATERAL (...) ON true or Oracle OUTER APPLY to retain parent when the right query genuinely has zero rows. Oracle APPLY right table reference cannot itself be a lateral inline view; don't combine syntax blindly. Both can optimize correlated expressions using joins/subquery transformations; LATERAL does not prove physical execution once per parent or caching of expressions. For top-N per parent existing VM-03 tests compare window alternative. For read-only correlated projections measure actual execution plan, cardinality, buffer usage and loop counts; for many parent rows preaggregation/window may be better. No fixed speedup.

JPQL subqueries have query-language scope restrictions (WHERE/HAVING), whereas Hibernate HQL supports derived roots, joins with subqueries and lateral joins as extensions; exact dialect support/emulation varies. Native SQL for a fixed complex report is reasonable. QueryDSL JPA cannot assume every SQL/HQL FROM extension; verify actual generated SQL and supported APIs. [HQL/JPQL](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md). PG fixture uses JDBC SQL, not an HQL/Oracle proof.

## 6. Dangerous unqualified column in correlated subquery

Inner table has parent_id, not id. Both PG and Oracle can resolve an unqualified id to the outer query instead of rejecting it:

~~~sql
-- BAD: id inside subquery actually means p.id
SELECT p.id FROM vm116_rel_parent p
WHERE p.tenant_id=10
  AND p.id IN (SELECT id FROM vm116_rel_ref r WHERE r.flag='Y');
-- GOOD: explicitly qualify inner reference
SELECT p.id FROM vm116_rel_parent p
WHERE p.tenant_id=10
  AND p.id IN (SELECT r.parent_id FROM vm116_rel_ref r WHERE r.flag='Y');
~~~

Test returns [1,2] vs [1]. Explicit r.id is invalid (PG42703; Oracle invalid identifier ORA-00904). The synthetic reference table is deliberately not tenant-specific to isolate name-resolution semantics; in real reports include the complete tenant/reference predicate. Qualify every correlated column, including the outer alias, and use actual DB integration tests with at least one nonmatching parent. This bug is dangerous in UPDATE/DELETE as well; review predicate with a SELECT and transaction/affected-row limits before mutating data.

NOT IN with a nullable subquery yields UNKNOWN for unmatched values when at least one comparison is unknown. Use NOT EXISTS with explicit equality/null policy for anti-join; if the left expression may be NULL, decide whether it should be included. PG and Oracle share three-valued comparison logic; Oracle19c SQL does not expose a general BOOLEAN select-list type, so use CASE for truth-table diagnostics. ANY/SOME is existential, ALL universal, with empty-set semantics (ANY false, ALL true); replacing > ALL with > MAX or > ANY with > MIN can change results for empty/NULL input. See existing tested [ANY/ALL](VM-03-JOIN-ALGORITHMS-ANALYTICS.md) and [relational division](VM-03-ADVANCED-RELATIONAL-QUERIES.md). The Vlad ANY article returned HTTP429 again; we use official SQL documentation, not a claim of re-reading the article.

## 7. Modern SQL: derive rates with LAG and explicit denominator policy

Historical SQL-92 mindset article uses window functions for request rate. Our independent fixture is a cumulative counter with duplicate observation time and reset. First compute LAG in one query block; then compute a rate only for positive elapsed time and nondecreasing counter. Filter report rows after computing the window to preserve predecessor. Sort by (observed_sec,id), partition by monitored counter identity in production. A reset is not necessarily a negative arrival rate.

~~~sql
SELECT id,CASE WHEN total>=prev_total AND observed_sec>prev_sec
 THEN CAST(total-prev_total AS DECIMAL(20,6))/NULLIF(observed_sec-prev_sec,0) END rate
FROM (
 SELECT id,total,observed_sec,
   LAG(total) OVER(ORDER BY observed_sec,id) prev_total,
   LAG(observed_sec) OVER(ORDER BY observed_sec,id) prev_sec
 FROM vm116_rel_metric
) w;
~~~

PG integer division truncates, Oracle NUMBER division does not; explicit DECIMAL/NUMBER precision and rounding for actual fractional metrics. The fixture uses exact integer rates 2 and 3; invalid intervals/reset/first record produce NULL (not zero). Use CASE to guard denominator and NULLIF, define reset/wrap/duplicate-timestamp policy. Test checks filtering id=5 after window yields rate 3. Physical sort, memory and plan depend on input ordering/partition size. SQL windows, PIVOT/conditional aggregation, MERGE and INSTEAD OF triggers show why we should learn actual current SQL; existing lessons cover windows/pivot/merge, view-trigger semantics remain separate.

## 8. Random sort versus sampling

For a small eligible set, ORDER BY random(),id FETCH FIRST 7 ROWS ONLY (PG17) or ORDER BY DBMS_RANDOM.VALUE,id FETCH FIRST 7 ROWS ONLY (Oracle19c) returns a fixed-size subset if enough rows, no duplicates if input IDs unique. It requires evaluating random order across candidate rows and may be costly on large input even with a top-N sort. Not a stable pagination order and not cryptographic random selection. PG setseed is session state, so avoid relying on pooled connection default state.

PG TABLESAMPLE BERNOULLI(p) selects rows probabilistically while SYSTEM(p) samples blocks and can be affected by clustering; neither promises exact count. Sampling applies before WHERE, so sparse tenant filters can yield too few records. REPEATABLE(seed) gives repeatability for unchanged data and same method/parameters; not permanent stable IDs across rewrite/mutation. Oracle SAMPLE(p) and SAMPLE BLOCK(p) with optional SEED are different supported forms, also not exact count; Oracle attempts repeatability, block sampling depends on access path, restrictions include supported tables/views. Oracle p is >0 and <100, unlike PG [0,100]. For exact N after filter, use bounded random sort when affordable, or design a documented sampling algorithm (persisted shuffle/random key, stratified/reservoir sampling) with measured bias/cost. Don't substitute approximate sampling for a fairness requirement. Test verifies exact seven unique IDs, repeatable PG sample on static table, 0/100 bounds; no distribution or speed claim. Oracle manual uses random top-N and a sample observation only.

## 9. PostgreSQL17 ↔ Oracle19c quick reference

| Feature | PostgreSQL17 | Oracle19c |
| --- | --- | --- |
| CROSS / INNER / FULL / USING | supported | supported; USING shared columns unqualified |
| Null-safe equality | IS NOT DISTINCT FROM | explicit equality/null CASE or equivalent |
| Correlated FROM | LATERAL / LEFT JOIN LATERAL ON true | LATERAL, CROSS APPLY / OUTER APPLY (restrictions) |
| Table aliases | AS permitted | omit AS on table/inline-view aliases |
| Scalar subquery multiple rows | SQLSTATE 21000 | ORA-01427 |
| Random sort | random() | DBMS_RANDOM.VALUE |
| Sampling | TABLESAMPLE SYSTEM/BERNOULLI, REPEATABLE | SAMPLE / SAMPLE BLOCK, SEED |
| Rate arithmetic | cast integer operands to numeric | NUMBER division, explicit scale/rounding |

## 10. Decision contract and evidence

| Technique | Problem / use | When not / trade-off / alternative |
| --- | --- | --- |
| CROSS JOIN bounded dimensions | explicit complete report grid | combinatorial rows; restrict dimensions first |
| Complete key ON/USING | correct parent/child identity | NATURAL implicit key changes; explicit ON for different names/outer projections |
| FULL JOIN | compare matched and unmatched from both inputs | duplicate keys inflate; dedupe/aggregate, anti-join for existence only |
| Preaggregate independent children | one report row per parent without double count | actual child combos required; use nested projections separately |
| Scalar/LATERAL/APPLY | correlated values or bounded related rows | multiple matches, empty aggregate policy, many parent lookups; window/preaggregate |
| EXISTS/NOT EXISTS | existence without child multiplication | child columns required; JOIN; null policy |
| Derived blocks/window | ordered calculation then filter | unnecessary complexity; inspect plans and explicit precision |
| Sampling | exploratory approximate subset | exact/fair sample size; explicit algorithm or bounded random sort |

Run `mvn -pl database/sql-labs -Ppostgres-integration verify` (Docker). [Eight PG17 tests](../src/test/java/bg/hristomanov/education/sql/PostgresRelationalCardinalityIT.java) assert results and error codes; [Oracle19c manual assertions](../sql/oracle/vm116-relational-cardinality.sql) use matching fixtures, no Oracle runtime claim. [Exercises](../EXERCISES-RELATIONAL-CARDINALITY.md) · [NotebookLM](../NOTEBOOKLM-RELATIONAL-CARDINALITY.md). No new dependencies, no performance benchmark. Verify real plans with existing VM-04/21 and business fixture sizes.

## Original sources reviewed 2026-11-30

- [Modern SQL, 2014-05-12](https://vladmihalcea.com/time-to-break-free-from-the-sql-92-mindset/); [CROSS JOIN, 2019-12-12](https://vladmihalcea.com/sql-cross-join/); [INNER JOIN, 2020-04-07](https://vladmihalcea.com/sql-inner-join/); [JOIN USING, 2020-07-21](https://vladmihalcea.com/sql-join-using/); [CROSS APPLY, 2021-09-07](https://vladmihalcea.com/sql-cross-apply/); [Derived table, 2021-08-23](https://vladmihalcea.com/sql-derived-table-inline-view/); [Random sort, 2019-07-23](https://vladmihalcea.com/sql-order-by-random/). Selected public sections reviewed, fixtures are our independent extensions.
- [EXISTS](https://vladmihalcea.com/sql-exists/), [LATERAL](https://vladmihalcea.com/sql-lateral-join/) reopened, existing tests retained. [ANY](https://vladmihalcea.com/sql-any-operator/) and [All children match](https://vladmihalcea.com/sql-query-parent-rows-all-children-match-filtering-criteria/) follow-up HTTP429; no fresh individual review claimed.
- [PG17 table expressions](https://www.postgresql.org/docs/17/queries-table-expressions.html), [subqueries](https://www.postgresql.org/docs/17/functions-subquery.html), [SELECT/sampling](https://www.postgresql.org/docs/17/sql-select.html); [Oracle19c SELECT/APPLY/USING/SAMPLE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html), [scalar subqueries](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Scalar-Subquery-Expressions.html), [using subqueries](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Using-Subqueries.html).

- [Hibernate 7.4 HQL guide: derived roots and subqueries in joins](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/), provider-specific mapping guidance, not a new HQL test.

## Deep nested read models and parent pagination
[VM-13/04/21](VM-13-NESTED-SQL-AND-IDENTITY.md) extends the fanout example to independently aggregated child-of-child collections, ordered JSON, root paging, nullable child fields and complete tenant keys. Six new PG contracts await CI. SQL ANY source directly re-opened on 2026-12-01; existing three-valued logic evidence retained.
