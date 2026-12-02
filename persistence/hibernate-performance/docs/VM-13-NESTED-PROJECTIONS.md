# VM-13 — Nested read models, records and Hibernate transformers (P1)

> [DTO/keyset basics](VM-13-DTO-PAGINATION.md) · [Multiple collections](VM-12-MULTIPLE-COLLECTION-FETCH.md) · [Blaze read/write webinar lab](WEBINAR-READ-WRITE-PERFORMANCE.md).

## Production case
A read API needs parent id/title and child id/label, not large_payload or managed objects. Flat rows repeat parent columns and a LEFT JOIN includes a row with null child ID for empty collections. The desired result is three parents, including the parent with no children. Distinguish SQL rows, distinct root identity and nested DTOs.

```java
record FlatRow(Long parentId, String title, Long childId, String label) {}
record ChildRow(Long id, String label) {}
record ParentRow(Long id, String title, List<ChildRow> children) {}
```
The real [records](../src/main/java/bg/hristomanov/education/queryaudit/QueryExamples.java) copy child lists; [assembly](../src/main/java/bg/hristomanov/education/queryaudit/QueryReadModels.java) uses a LinkedHashMap keyed by parent ID in deterministic row order. Skip null child ID, **do not deduplicate by label** (two distinct children may share text), don't convert duplicate arbitrary joined rows into a false one-to-many relationship. If query shape multiplies child rows, design independent projections or key-aware assembly according to actual domain multiplicity. For root page select IDs first and then project ordered rows. Limit joined rows is not limit parents. No entities loaded by scalar selection; records containing managed entities are a different case.

## Current query API (Hibernate 7.4)
Standard JPQL select new fully.qualified.Dto(...) uses a matching constructor. Hibernate typed result class may directly package multiple selected expressions in a record constructor:
```java
s.createSelectionQuery("""
    select p.id,p.title,c.id,c.text from QueryAuditParent p
    left join p.comments c order by p.id,c.id
    """, FlatRow.class)
```
This avoids an explicit fully qualified constructor expression for HQL; not a universal JPA provider promise. The 2019 compact DTO article used ClassImportIntegrator. We use built-in typed HQL, no extra dependency. Use standard constructor expressions when cross-provider JPQL is required.

For custom conversions:
```java
query.setTupleTransformer((tuple, aliases) ->
    new FlatRow((Long)tuple[0], (String)tuple[1],
                (Long)tuple[2], (String)tuple[3]));
```
TupleTransformer maps individual result rows; ResultListTransformer maps the final list with the same generic element type. Don't mutate a shared transformer instance across requests. For nested result types prefer explicit assembly after fetching FlatRow list, not unchecked casts between different list types. Our second transformer test deliberately de-duplicates simple parent summaries in Java; it doesn't reduce SQL row transfer. Older ResultTransformer/setResultTransformer and passDistinctThrough examples are historical.

For native SQL, [@SqlResultSetMapping](../src/main/java/bg/hristomanov/education/queryaudit/QueryExamples.java) with ConstructorResult defines ordered ColumnResult names and types. Use stable aliases, exact Java types and bound parameters; don't assume COUNT/NUMBER/UUID vendor return classes identical. Hibernate typed native query with named mapping passes the target DTO type; test actual driver. Avoid select * and implicit field/alias collisions. An entity result or a record containing an entity can still return managed instances. Test confirms the entity inside EntityPair is managed and optional hit is null. This does not reproduce the original optional PostDetails/User fixture; it demonstrates its managed-vs-scalar principle.

## Nested aggregation / MULTISET

A single query can return a parent plus **independent** aggregated arrays for comments and labels rather than joining both collections in one flat result. [Vlad's article](https://vladmihalcea.com/blaze-persistence-multiset/) demonstrates Blaze Entity Views @Mapping(fetch=MULTISET) on associations. Existing Blaze test demonstrates ordinary nested views and pagination; it does not prove MULTISET. Here we implement a native PostgreSQL equivalent and discuss Blaze/jOOQ as alternatives, no new dependency or Blaze MULTISET runtime claim.

```sql
-- PostgreSQL17
SELECT p.id,
  COALESCE((SELECT jsonb_agg(c.id ORDER BY c.id)
            FROM qa_comment c WHERE c.parent_id=p.id),'[]'::jsonb) AS comments,
  COALESCE((SELECT jsonb_agg(l.id ORDER BY l.id)
            FROM qa_label l WHERE l.parent_id=p.id),'[]'::jsonb) AS labels
FROM qa_parent p ORDER BY p.id;
```
Order inside each array explicitly. Aggregate returns SQL NULL when no input rows; choose [] for absent collection. Correlated subquery versus pre-aggregated grouped child tables: measure actual plans; index parent_id; don't assume one query means better latency. Huge JSON may consume DB/application memory, serialization and LOB transfer, so bound root and children. Native JSON shape is a read contract, not managed graph.

## PostgreSQL 17 ↔ Oracle 19c
JPQL/HQL projection and row assembly shared; actual generated SQL and result types vary. PostgreSQL jsonb_agg/jsonb, Oracle JSON_ARRAYAGG(... ORDER BY id RETURNING CLOB), explicit empty-array fallback (TO_CLOB('[]')); Oracle default VARCHAR2(4000) can be too small. Oracle empty string is NULL; JSON null/SQL NULL/missing member are distinct; choose null handling, verify real payload and driver. Oracle19c JSON aggregation output is not PG jsonb binary type. NUMBER versus Long/BigDecimal and LOB lifetime require explicit mapping. Native pagination uses FETCH FIRST instead of PG LIMIT, and not with FOR UPDATE in Oracle19c. [Manual Oracle SQL](../../../database/sql-labs/sql/oracle/vm116-advanced-queries.sql) tests native aggregate semantics, not Oracle Hibernate.

## Evidence and decision
[Common tests](../src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) verify empty parent, duplicate labels with different IDs, two bounded selects without large_payload, broken row limit vs correct parent page, typed tuple/list mapping and native constructor mapping. [PG-only test](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java) returns exactly 3 parent rows with both arrays, stable order and empty arrays. Written tests require CI; no Oracle execution, Blaze MULTISET verification or speed claim.

Use scalar records for read-only DTOs; standard constructor for portable simple mappings; custom transformer for nontrivial conversions; independent aggregate queries for nested read models where worthwhile. Avoid enormous graphs and map structures without bounded sizes. For writes load necessary managed entity and use domain rules/version, not a partial read DTO as merge input.

Sources:
- [Vlad one-to-many DTO (2020-05-12)](https://vladmihalcea.com/one-to-many-dto-projection-hibernate/), [compact DTO (2019-09-10)](https://vladmihalcea.com/dto-projection-jpa-query/), [record-based left join (2026-02-27)](https://vladmihalcea.com/emulate-left-join-fetch-using-projections/).
- [TupleTransformer (2022-05-09)](https://vladmihalcea.com/hibernate-tupletransformer/), [SqlResultSetMapping (2020-03-24)](https://vladmihalcea.com/jpa-sqlresultsetmapping/), [Blaze MULTISET (2023-09-13)](https://vladmihalcea.com/blaze-persistence-multiset/).
- [HQL 7.4](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/), [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [PG17 aggregates](https://www.postgresql.org/docs/17/functions-aggregate.html), [Oracle JSON_ARRAYAGG](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/JSON_ARRAYAGG.html).

## SQL fanout and aggregate grain are separate from object mapping

[VM-01/03](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md) proves inflated SUM and incorrect SUM DISTINCT from independent child joins. Preaggregate each child relation on full parent key before joining, or use separate nested projections when child rows are required. PG17 SQL tests, Oracle19c manual-only.

## Deep nested SQL / jOOQ MULTISET concept
[VM-13 deep collection lab](../../../database/sql-labs/docs/VM-13-NESTED-SQL-AND-IDENTITY.md) — comments with nested votes and independent labels, complete tenant key, stable arrays and root paging. PG17 runtime contracts pending CI; Oracle manual, no jOOQ runtime or benchmark.

## Spring Data read DTO and explicit write command

[Advanced Spring Data queries](VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md) reviews the original DTO/record articles and tests scalar projections through actual repository proxies. Do not merge a partial read record as a full entity graph: use explicit authorized versioned commands. Existing nested-collection and assembly evidence remains separate.

## AI1b — Map as a result contract, not just a container

A reporting endpoint needs a map from parent ID to number of children, including parents with no children. There are two different meanings of a map-shaped result: one map of column aliases per row, or one map of business keys to values for the whole result. Do not mix them.

```hql
select p.id as parent_id, count(c.id) as child_count
from QueryAuditParent p left join p.comments c
group by p.id order by p.id
```

The existing fixture has counts 2, 1, 0. COUNT(c.id) ignores the null-extended child row; COUNT(*) would give 1 for the empty parent. The new shared test executes equivalent HQL and native SQL with Tuple aliases, assembles a LinkedHashMap and rejects a duplicate key instead of silently overwriting. The native SQL uses explicitly quoted lowercase aliases to avoid reliance on a driver's identifier case folding. A two-column result does not guarantee unique keys; decide whether duplicates are invalid, need grouping or need a defined aggregate. A map with one key per parent is not an implicit nested managed graph. Do not use a huge map for an unbounded export.

COUNT in JPQL is Long; native SQL type depends on mapping and JDBC metadata (e.g. Oracle NUMBER). The small test counts are safely converted using Number.longValue(); for arbitrary numeric data require exact range/scale and explicit conversion, not silent truncation. For fixed API contracts prefer records and named constructor mappings. Native Tuple result support is Hibernate-specific, not a portability guarantee for every JPA provider.

The original [Map article (2020)](https://vladmihalcea.com/jpa-query-map-result/) uses stream collection or a legacy transformer. Our bounded list approach is deliberate; closing a stream and transaction lifetime are explained in [VM-18](../../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md).

### Migration from historical transformers

[2017 mixed entity/DTO mapping](https://vladmihalcea.com/why-you-should-use-the-hibernate-resulttransformer-to-customize-result-set-mappings/) describes a Hibernate 5.2 secondary-select limitation. Do not assert the same behavior on 7.4. A DTO containing an entity can still contain managed state; the existing EntityPair test proves that boundary. [2020 ResultTransformer](https://vladmihalcea.com/hibernate-resulttransformer/) proposes a historical functional adapter. Since Hibernate 6.0 use TupleTransformer for per-row conversion and ResultListTransformer for same-element list processing; legacy setResultTransformer was deprecated in 5.2. No Hypersistence Utils dependency or old runtime reproduction. Existing [SqlResultSetMapping](https://vladmihalcea.com/jpa-sqlresultsetmapping/) and [TupleTransformer](https://vladmihalcea.com/hibernate-tupletransformer/) sources and executable contracts are reused. [Current NativeQuery API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/NativeQuery.html).

Oracle19c manual: run equivalent LEFT JOIN / GROUP BY with quoted aliases in a disposable schema and inspect JDBC metadata, zero-child row and exact numeric conversion. No Oracle ORM runtime or performance claim. [Shared tests](../src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java), CI pending for the additional methods.
