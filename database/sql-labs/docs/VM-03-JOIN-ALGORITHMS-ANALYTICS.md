# VM-03 · Join algorithms, ANY/ALL, percentiles и pivot (P1)

## Production case
Справка за преминавания на превозни средства по локации има много matching records. След добавяне на JOIN latency расте; друг отчет връща неправилен p50 и смесва метрики на отделни услуги. Преди да променим SQL трябва да различим логическа семантика, физически план и статистическа дефиниция.

## 1. Logical JOIN ≠ physical join algorithm

```mermaid
flowchart TD
  Q["SQL: A JOIN B ON A.k=B.k"] --> O["Cost-based optimizer"]
  O --> N["Nested Loop: probe inner"]
  O --> H["Hash Join: build + probe"]
  O --> M["Merge Join: sorted inputs"]
  N --> R["Same relational result / multiplicity"]
  H --> R
  M --> R
```

Nested loop: за всеки outer row търсим matching inner rows. Naive full scan O(N*M); index lookup може значително да намали inner work. Hash join: build hash table с ключ и matching rows, probe с друг input; expected linear input work при подходящ hash/distribution и памет плюс output cardinality, не гарантирана O(N+M) при spill/skew/large output. Merge join: ordered inputs, merge matching key groups, при липса на ordering има sort cost; при duplicate keys трябва да произведем всички matching combinations. Никога не deduplicate произволно.

| Подход | Кога | Кога НЕ / цена | Алтернатива |
| --- | --- | --- | --- |
| Nested Loop | малък/selective outer input, selective indexed lookup | големи outer/inner scans; repeated random IO | Hash/Merge |
| Hash Join | equijoin, large unsorted inputs | non-hashable predicate, memory/spill/skew | Merge, selective nested loop |
| Merge Join | compatible sorted streams, large equijoin | expensive sorts, high duplicate output | Hash |
| EXISTS / semi join | търсим наличие, не children | трябват самите matching rows | ordinary JOIN |

Cost estimates, statistics, row width, available indexes, memory, parallelism and cardinality matter. Don't set enable_hashjoin=off globally to fix one query. Lab uses a controlled eligible equijoin and planner enable flags only to illustrate three possible plans. [PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) joinAlgorithmsPreserveDuplicatesAndIgnoreNullJoinKeys proves exact multiplicity for duplicates and SQL NULL nonmatches in each; emits actual JSON plans, not latency benchmarks. Read actual rows × loops and BUFFERS in context. [VM-04](VM-04-INDEXES-AND-PLANS.md).

## 2. ANY / ALL и NULL

```sql
SELECT 5 > ANY (VALUES (3),(7)), 5 > ALL (VALUES (3),(7));
-- true, false
```

ANY/SOME: at least one true; ALL: no false and all true (empty set true). A NULL comparison is UNKNOWN. If no TRUE in ANY but at least one UNKNOWN, result UNKNOWN; if no FALSE in ALL but UNKNOWN, result UNKNOWN. WHERE keeps only TRUE. IN is equivalent to = ANY for subquery; NOT IN behaves like <> ALL and nullable inputs can surprise. NOT EXISTS is often better for an anti-join but must preserve intended NULL matching.

Decision: use ANY/ALL for a precise quantified comparison; if we only ask existence of rows, use EXISTS, not count. Cost: correlated queries and 3-valued logic require explicit negative tests. Alternative MIN/MAX can have different NULL/empty semantics, don't rewrite blindly. [PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) anyAndAllRetainThreeValuedLogicIncludingEmptySets asserts six truth values with JDBC Boolean (including null).

## 3. Percentiles — average cannot describe tail

```sql
SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY ms),
       percentile_disc(0.5) WITHIN GROUP (ORDER BY ms)
FROM samples;
```

For 10,20,30,40: continuous median=25 (interpolation), discrete median=20 (observed value), continuous p75=32.5. Ordered-set aggregates ignore NULL input values, empty group yields NULL. Group by endpoint/time slice if that matches the question; p95 of combined traffic isn't average of per-pod p95. SQL Server syntax includes OVER; compare Oracle manually.

Decision: continuous percentile for interpolated distribution; discrete when observed sample required. Not a substitute for latency histogram on huge continuous telemetry: sorting/raw-data retention costs. Alternative histogram buckets/approximate quantiles with documented error. Don't mix percentiles from different windows/populations or present fake runtime measurements. [PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) continuousAndDiscretePercentilesDifferAndNullsAreIgnored checks numbers, count semantics and empty dataset.

## 4. Pivot — rows to columns without mixing entities

```sql
SELECT service,
       MAX(CASE WHEN metric='ok' THEN amount END) AS ok,
       MAX(CASE WHEN metric='failed' THEN amount END) AS failed
FROM metric GROUP BY service;
```

Naive: multiple joins on only metric name (cross-service pollution), or silently coalesce every missing field to zero. Good: GROUP BY full business key; PK(service,metric) ensures one observation per slot; otherwise choose aggregate explicitly (MAX is not a deduplicator with business meaning). PostgreSQL FILTER is concise; CASE more portable; Oracle/SQL Server PIVOT have dialect-specific syntax. A missing measurement is NULL, not zero unless domain says so.

Decision: static columns for report/DTO; avoid dynamic SQL pivot over arbitrary untrusted labels or highly dynamic schema. Gain bounded explicit shape, cost rigid column list and aggregation; alternatives normalized result, Java projection for small bounded rows, JSON aggregation. [PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) conditionalAggregationPivotsByFullBusinessKeyWithoutInventingMissingValues checks CASE/FILTER parity, missing value, duplicate constraint.

## Exit
Explain why physical plans may differ without changing SQL semantics; why null/empty differ; why median can be unobserved; why pivot needs a key. Our synthetic data is not Vlad's original fixture.

Sources: [Nested Loop](https://vladmihalcea.com/nested-loop-join-algorithm/), [Hash](https://vladmihalcea.com/hash-join-algorithm/), [Merge](https://vladmihalcea.com/merge-join-algorithm/), [ANY](https://vladmihalcea.com/sql-any-operator/) (follow-up 429, official semantics below), [percentile](https://vladmihalcea.com/sql-percentile-cont/), [pivot](https://vladmihalcea.com/how-to-map-table-rows-to-columns-using-sql-pivot-or-case-expressions/), [PG17 subqueries](https://www.postgresql.org/docs/17/functions-subquery.html), [aggregates](https://www.postgresql.org/docs/17/functions-aggregate.html), [EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html).

## Oracle 19c — сравнение на диалектите

Oracle 19c също има nested loops/hash/sort merge, но различни CBO оценки и hints (USE_NL, USE_HASH, USE_MERGE са заявки към optimizer, не гаранция); използвай actual DBMS_XPLAN plan, не PG enable_* settings. ANY/ALL и NULL/empty set имат същата основна логика; използвай CASE за показване на truth values и SELECT FROM dual, защото Oracle 19c SQL не проектира Boolean predicates като PostgreSQL. PERCENTILE_CONT/DISC работят и като aggregate, и като analytic в Oracle; conditional CASE aggregation или PIVOT замества PG FILTER. Не превръщай missing в 0 и не допускай implicit grouping по случайна колона в PIVOT.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#analytics). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Cardinality before choosing physical join algorithm

[VM-01/03](VM-01-03-RELATIONAL-CARDINALITY.md) demonstrates missing composite-key predicate, cross-product fanout, FULL JOIN presence markers, preaggregation and scalar/LATERAL cardinality. Existing ANY/ALL and join-plan tests retained; no inferred performance from result counts.
