# VM-17 — Advanced HQL/JPQL: set operations, unrelated joins, windows and CTEs (P1)

> [QueryDSL & Specification](../../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) · [SQL CTE/window fundamentals](../../../database/sql-labs/docs/VM-03-CTE-WINDOWS.md) · [Hierarchy](../../../database/sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md) · [Native SQL](../../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md). Java 25, Hibernate 7.4. No duplicate SQL basics module.

## 1. Which layer supports what?

| Feature | Jakarta Persistence 3.2 JPQL | Hibernate 7.4 HQL |
| --- | --- | --- |
| Entity paths, bound predicates, constructors, aggregates | yes | yes |
| Set operations UNION/INTERSECT/EXCEPT with ALL | standard 3.2, corresponding projection types | yes, actual dialect translation required |
| Explicit range/entity JOIN ... ON | standard 3.2 | supported since older Hibernate |
| Typed multi-column packaging without explicit SELECT NEW | not general provider-independent JPQL | supported |
| Window functions OVER, CTE, recursive CTE | extensions beyond JPQL 3.2 | supported with DB capability restrictions |
| Native DB functions, JSON, advanced dialect features | native SQL / supported function mechanisms | HQL functions or native SQL as appropriate |

The 2017 unrelated-join and 2022 set-operator articles describe earlier JPA limitations. Do not repeat those claims as current 3.2 restrictions. Spec 3.2 §4.2.1.1 and §4.4.5 cover set and range joins. Criteria API in 3.2 also evolves; HQL/Criteria/QueryDSL APIs and support must be checked separately. Do not assume QueryDSL JPA can express every HQL extension or native feature simply because Hibernate accepts a string query.

HQL compiles entity paths and types into the semantic query model and SQL AST; dialect generates actual SQL. SQL performance is not established by HQL syntax alone. QueryDSL JPA is useful for composable typed predicates; use explicit HQL for a fixed complex query, or native SQL/JDBC/jOOQ when vendor-specific constructs/precision/plan control require it. No new DSL dependency. Keep separate adapters with equivalent contract if actual portability requires it.

## 2. Set operations — duplicates are a business decision

```hql
select c.text from QueryAuditComment c
union all
select l.text from QueryAuditLabel l
```
UNION ALL keeps all seven fixture entries; UNION has four distinct values; INTERSECT returns shared; EXCEPT returns only-comment. No implicit output order. ALL on intersect/except has multiset semantics (min / nonnegative difference of multiplicities), not just concatenate. Use matching projection types and explicit parentheses for precedence; set operators can cost sort/hash, so use ALL when duplicates intended, not blindly. SQL null/duplicate semantics are distinct from predicate equality. Standard operations do not solve tenant filtering: scope **each** branch.

## 3. Join unrelated roots

```hql
select p.id,p.title,count(h.id) from QueryAuditParent p
left join QueryAuditHit h on h.slug=p.slug
group by p.id,p.title order by p.id
```
No fake ORM association needed for read report. Keep unmatched parents and count(h.id)=0 (COUNT(*) would count null-extended row). Filtering right-side rows in WHERE can remove unmatched parents; use ON when the requirement is retain them. Join on stable keys with correct cardinality, normalize collation/case and tenant. A record containing entities may still yield managed entities (VM-13).

## 4. Window functions

```hql
select l.id,l.accountId,
  row_number() over(partition by l.accountId order by l.eventOrder,l.id),
  sum(l.amount) over(partition by l.accountId order by l.eventOrder,l.id
                     rows between unbounded preceding and current row)
from QueryAuditLedger l order by l.accountId,l.eventOrder,l.id
```
Window preserves input rows; GROUP BY collapses. Specify partition, deterministic tie-breaker, frame and outer order. Filtering before window changes input balance; filter ranks after computing them in subquery/CTE. ROWS vs RANGE peers matter; explicit frame avoids assumptions about SQL/HQL defaults. Fixture has equal eventOrder and IDs disambiguate, account10 balances 100,80,85; account20 starts 7. Integer example units, no monetary precision claim.

## 5. CTE and recursive traversal

```hql
with balances as (
  select l.accountId as accountId,sum(l.amount) as balance
  from QueryAuditLedger l group by l.accountId
)
select b.accountId,b.balance from balances b where b.balance>=:floor
```
HQL names CTE attributes via aliases. CTE is not automatic materialization or performance barrier; inspect actual plan. HQL supports recursive CTE without spelling RECURSIVE (detects self-reference); native PostgreSQL WITH RECURSIVE, Oracle recursive factoring without keyword and requires column aliases. Recursive execution needs native database support, not all dialects or every CTE feature. [PG-only test](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java) tests simple tree and a cyclic graph with explicit maxDepth; bounded recurrence returns repeated node, NOT cycle detection or deduplication. Use CYCLE/explicit visited path if cycles must be prevented, plus application depth/row budget, validate hierarchy/tenant. Existing VM-29 SQL cycle labs remain authoritative for native cycle handling. Don't extrapolate PG recursive HQL translation to Oracle.

## 6. PostgreSQL 17 ↔ Oracle 19c

| Operation | PostgreSQL17 native | Oracle19c native |
| --- | --- | --- |
| Set difference | EXCEPT, EXCEPT ALL | MINUS; no native EXCEPT/EXCEPT ALL or INTERSECT ALL in 19c |
| Set precedence | INTERSECT higher | 19c equal precedence, left to right; explicit parentheses for mixed operators |
| Windows | ROWS/RANGE/GROUPS; specific support | ROWS/RANGE 19c, restrictions on frames/order; check individual functions |
| Recursion | WITH RECURSIVE, CYCLE | recursive factoring, CYCLE or CONNECT BY; alias rules |
| Nested arrays | jsonb_agg | JSON_ARRAYAGG RETURNING CLOB |
| Pagination | LIMIT/OFFSET/FETCH | OFFSET/FETCH, ROWNUM; lock restrictions |

HQL dialect can translate/emulate features; do not conclude identical generated SQL or semantics without test on actual Oracle release. Oracle native set operators have type restrictions (LOBs etc.), no FOR UPDATE; don't use implicit casts across type groups. Oracle DATE includes time, character empty string becomes NULL; use explicit typed bind, null/collation policy. For PostgreSQL native cast prefer CAST(... AS type) when :param parser might interpret :: as parameter syntax. [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-advanced-queries.sql) compares MINUS, windows, recursive factoring and native JSON. Manual-only, not Oracle HQL.

## Evidence and decision
[Shared tests](../src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) verify four set operators, zero-match range join, exact running totals/row_number, and CTE aggregate. [PG-only test](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java) verifies recursive HQL for an acyclic tree and depth-bound cyclic graph; no Oracle execution. Prefer simple JPQL/QueryDSL for common filters, HQL when richer relational query is stable and dialect support tested, native SQL for database-specific contract. Trade-offs: fewer round trips and Java processing vs complex SQL/plan, portability and upgrade/regression tests. No benchmark. Explain actual SQL and plan before optimizing.

Sources (selected sections inspected):
- [Vlad window functions (2022-04-13)](https://vladmihalcea.com/hibernate-jpql-window-functions/), [recursive query (2024-06-13)](https://vladmihalcea.com/hibernate-with-recursive-query/), [set operators (2022-11-28)](https://vladmihalcea.com/hibernate-union-intersect-except/), [unrelated joins (2017-10-10)](https://vladmihalcea.com/how-to-join-unrelated-entities-with-jpa-and-hibernate/).
- [Jakarta Persistence 3.2 spec](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [Hibernate 7.4 HQL guide](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/), [Oracle19c set operators](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/The-UNION-ALL-INTERSECT-MINUS-Operators.html), [PG17 SELECT](https://www.postgresql.org/docs/17/sql-select.html), [Oracle19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html).

## HQL conflict clause is not JPA merge or identical DB concurrency

[Advanced UPSERT/MERGE](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) distinguishes modern Hibernate 7.4 HQL insert ... on conflict (provider extension; illustrative only here), JPA EntityManager.merge state copy, and actual PG17 / Oracle19c SQL contracts. Check generated SQL and dialect; PG17 native SQL tests, Oracle manual-only.

## Derived roots, lateral joins and correlated name resolution

[VM-01/03](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md) compares PG17 LATERAL vs Oracle19c APPLY and shows scalar subquery cardinality and report preaggregation. Hibernate 7.4 HQL derived roots/subquery joins are provider extensions; verify generated dialect SQL, do not assume QueryDSL JPA supports arbitrary FROM subqueries. Native PG JDBC tests, Oracle manual-only; no new HQL runtime claim. [HQL guide](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/).

## Native query type binding не е HQL attribute inference

[VM-22/17](VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) — explicit native parameter cast to jsonb, typed String binding, SQLSTATE 42883/22P02 и rollback, Oracle JSON_EXISTS/PASSING manual alternative. Без автоматично наследяване на entity mapping при native SQL и без нов custom Type runtime.

## AI1a — Semantic query model, EXISTS and DISTINCT

### Semantic validation before SQL

Hibernate 6.0 introduced SQM as the common semantic representation of HQL/JPQL and Criteria. HQL is parsed and resolved against entity metadata; Criteria builds the semantic tree directly. SQL AST translation and dialect rendering are separate steps. This is not a guarantee of identical emitted SQL, identical execution plans or faster Criteria queries. The [Hibernate 6.0 migration guide](https://docs.hibernate.org/orm/6.0/migration-guide/) documents stricter path/type checks, removal of the old Hibernate Criteria API and copy-tree behavior. Do not retain and mutate a Criteria tree after creating a query unless the provider's copy semantics are deliberately configured; create a fresh tree per independent dynamic query shape.

```hql
-- Wrong: compares an entity-valued association to a scalar identifier
select c.id from QueryAuditComment c where c.parent = c.id
-- Correct: compare scalar ID with a typed ID parameter
select c.id from QueryAuditComment c where c.parent.id = :id
```

The existing shared contract checks that the first query fails semantic validation before the inspector sees SQL and the corrected query returns the two expected child IDs. For an entity-valued predicate use an entity reference or compare compatible entity-valued paths. A valid semantic query still may fail because of database capability, permission, constraint or timeout. The SQM is an implementation model, not an application-facing dependency on internal AST classes.

### EXISTS vs join multiplication

Use a semijoin when the only requirement is existence of a matching child; do not make a join and DISTINCT the default for a parent-only filter. In the fixture parent 1 has two children with equal text, parent 2 a different text, and parent 3 no comments. A scalar join yields [1,1], join with distinct yields [1], correlated EXISTS yields [1] with no duplicate-elimination request.

```hql
select p.id from QueryAuditParent p
where exists (
    select 1 from QueryAuditComment c
    where c.parent = p and c.text = :text
)
order by p.id
```

The Criteria equivalent uses a subquery, a typed ParameterExpression<String>, parent correlation and cb.exists. Bind shared, only-comment and missing to the same query; verify matching IDs and stable SQL shape. If the required projection includes children or aggregate measures, EXISTS alone does not provide those columns. For multi-tenant data scope each relevant relation using the full business key; this isolated fixture is not a tenant authorization test. For ALL semantics use NOT EXISTS of a counterexample and define empty-child/NULL policy; see [relational cardinality](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md).

PostgreSQL 17 and Oracle 19c both support EXISTS and semijoin transformations, but the optimizer may choose different nested-loop/hash/merge or equivalent strategies. Index and measure relevant predicates (e.g. child parent_id and text) in a representative fixture; no blanket claim that EXISTS always executes faster or stops after the first child physically.

### DISTINCT: scalar rows versus managed root identity

Hibernate 6.0+ automatically filters duplicate parent references caused by a collection fetch join; explicit HQL DISTINCT is propagated to SQL. The old passDistinctThrough hint used in Hibernate 5 examples was removed in 6.0. Scalar projections still have ordinary SQL multiplicity and need explicit DISTINCT when duplicates must be removed.

The shared test contrasts collection fetch with and without explicit DISTINCT, then scalar label results with and without DISTINCT. The parent result must include the empty parent and both equal-label children. Object deduplication does not reduce joined DB rows or wire transfer. Oracle 19c additionally restricts DISTINCT over LOBs; do not add it blindly to an entity projection containing CLOB/BLOB columns. PostgreSQL type equality and collation also determine SQL duplicate semantics. Inspect the actual SELECT and projection; Oracle manual-only.

Sources: [Vlad SQM (2022)](https://vladmihalcea.com/hibernate-sqm-semantic-query-model/), [EXISTS JPQL/Criteria (2022)](https://vladmihalcea.com/exists-subqueries-jpa-hibernate/), [JPQL DISTINCT](https://vladmihalcea.com/jpql-distinct-jpa-hibernate/), [Hibernate 6.0 migration](https://docs.hibernate.org/orm/6.0/migration-guide/), [7.4 HQL guide](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/), [Oracle19c SELECT restrictions](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html). [Shared tests](../src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java); new methods await CI. See [VM-21 query controls](../VM-21-SQL-OBSERVABILITY.md) for query hints, SQL inspector and cancellation.

## AI1b — Latest state before filtering, SQL functions

A snapshot report must select the latest eligible event per account as of a cutoff, then apply a condition on that state. Filtering by state value before choosing the last event can incorrectly revive an older state. The [2017 native SQL article](https://vladmihalcea.com/the-jpa-entitymanager-createnativequery-is-a-magic-wand/) has a similar history/assignment problem and predates Hibernate 6 window functions. Our adapted fixture reuses the four existing ledger rows rather than reproducing the article's domain.

```sql
select id from (
  select id, account_id, amount,
    row_number() over(partition by account_id order by event_order desc,id desc) as rn
  from qa_ledger where event_order <= :cutoff
) ranked
where rn=1 and amount > :floor
order by account_id
```

At cutoff 1 account 10's latest row is ID 2, which is negative; only ID 4 qualifies. Moving the value filter into the inner query incorrectly returns IDs 1 and 4. At cutoff 2 the correct rows are 3 and 4. A unique tie-breaker is necessary; MAX(timestamp) alone can match multiple events. This is a latest-row example, not calculation of account balance from transaction deltas. Real status histories need explicit effective date/recorded date semantics and a full tenant/group key. PG17 and Oracle19c both support ROW_NUMBER in a derived query; verify plan and scope, and choose a suitable composite index for representative data. Oracle manual-only; no universal speedup.

[Multiple-argument SQL function article (2018, updated for Hibernate 6)](https://vladmihalcea.com/sql-functions-multiple-parameters-jpql-hibernate/) shows historical SQLFunctionTemplate and custom rendering of date_trunc with time-zone conversion. Hibernate 7.4 supports a FunctionContributor via ServiceLoader or programmatic registration; existing standard/dialect HQL functions or explicit native SQL often suffice. Do not register a global function overriding a builtin without checking its name, arity, argument and return types and dialect. For example PG date_trunc/AT TIME ZONE and Oracle TRUNC/AT TIME ZONE have different argument and type semantics. Do not assume a simple rename yields equivalent day boundaries around daylight-saving transitions. This is a review note; no new custom-function SPI or time-zone runtime proof. [FunctionContributor](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/boot/model/FunctionContributor.html).

[Shared native latest-state test](../src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java); new methods await CI.

## AI1c — Criteria: metamodel, subtype, SQL functions and query shape

### Runtime vs generated static metamodel

The [2020 metamodel article](https://vladmihalcea.com/jpa-criteria-metamodel/) uses the old Hibernate annotation processor and javax.persistence. Current [Hibernate Processor](https://hibernate.org/orm/processor/) uses org.hibernate.orm:hibernate-processor and generates Jakarta static metamodel classes. Configure an explicit annotation processor path (JDK 23+ does not automatically enable discovery from the ordinary classpath). Version-align with ORM; run a clean build and review generated sources. Static metamodel references such as Notification_.id provide compile-time field rename checks, but they do not prove authorization, SQL cardinality or business semantics.

The new test deliberately uses the standard **runtime** metamodel, already available in the factory, with a typed SingularAttribute. It validates the attribute name/type at runtime and gives a typed Path; unlike generated classes it does not catch renames at compile time. No annotation processor dependency or generated static metamodel runtime claim.

```java
var id = session.getSessionFactory().getMetamodel()
    .entity(Notification.class).getSingularAttribute("id", Long.class);
var cb = session.getCriteriaBuilder();
var q = cb.createQuery(Long.class);
var n = q.from(Notification.class);
q.select(n.get(id)).where(cb.equal(n.type(), EmailNotification.class));
```

TYPE (Path.type) filters actual entity subtype, not an arbitrary user-supplied class name. For subtype-only attributes use explicit cb.treat(root, EmailNotification.class); Hibernate 7.0 removes implicit Criteria downcasts ([migration guide](https://docs.hibernate.org/orm/7.0/migration-guide/)). The existing single-table discriminator model is reused. The new shared test selects both email IDs and then filters a treated email address via a lower function and a typed parameter: two distinct matching inputs and a missing input, stable SQL shape and no value concatenation. Inspect discriminator, function, bind and result cardinality; no guarantee that TYPE on JOINED and TABLE_PER_CLASS generates the same SQL as SINGLE_TABLE.

### Criteria literals and function registration

The [2017 literal article](https://vladmihalcea.com/how-does-hibernate-handle-jpa-criteria-api-literals/) describes Hibernate 5.2.12 and the old literal_handling_mode. The current [QuerySettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/QuerySettings.html) CRITERIA_VALUE_HANDLING_MODE uses binding by default for ordinary values; CriteriaBuilder.literal is inlined in both Hibernate bind and inline modes, while explicit ParameterExpression values remain bound in both modes. The value-handling setting is available from 6.0. Use typed ParameterExpression for stable reusable values rather than relying on an old default. A literal is an expression, not raw string concatenation; distinguish safe provider escaping from deliberately unbound user input. Do not equate fewer SQL shapes with fewer DB plans or guaranteed speedups.

[SQL functions article](https://vladmihalcea.com/hibernate-sql-function-jpql-criteria-api-query/) illustrates historical Hibernate 5 registration differences and vendor aggregate functions. Hibernate 7.4 supports typed cb.function(name, returnType, arguments) and the function registry; FunctionContributor is the current extension point. Prefer cb.lower for standard string operations; our test uses the already supported lower function to illustrate explicit return type, not custom registration. Vendor functions still require validation of dialect, return type, NULL semantics and actual SQL. Names/SQL templates must come from trusted code, not request values. For case-insensitive queries compare functional indexes and collation; PG17 expression indexes versus Oracle19c function-based indexes, with NLS/collation/empty-string differences. Oracle manual-only.

### Choosing an API

The [2013 Criteria SQL article](https://vladmihalcea.com/hibernate-facts-always-check-criteria-api-sql-queries/) illustrates historical unexpected join shapes. Always inspect generated joins, predicates, binds, row counts and actual plans; do not assert current Hibernate emits the historical CROSS JOIN. Use explicit joins for clarity and test optional predicate grouping. [2016 Class.forName article](https://vladmihalcea.com/the-performance-penalty-of-class-forname-when-parsing-jpql-and-criteria-queries/) concerns old parser class lookup costs, not a current SQM benchmark. The [2019 Codota article](https://vladmihalcea.com/codota-jpa-criteria-api/) is explicitly sponsored historical IDE tooling; no current product recommendation or installation.

[Blaze Criteria (2021)](https://vladmihalcea.com/blaze-persistence-jpa-criteria-queries/) demonstrates dynamically constructed derived-table and window queries. Standard JPA Criteria does not generally expose all advanced SQL features; current HibernateCriteriaBuilder has provider extensions such as derived roots and CTEs. Existing HQL, native SQL and ordinary Blaze Entity Views evidence is retained; no new Blaze Criteria runtime or dependency. For a fixed report HQL/native SQL may be simpler than a dynamic tree; for optional filters use standard Criteria or existing QueryDSL when expressive enough.

[Mapping test](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [VM-28](VM-28-ENTITY-INHERITANCE.md) · [Query plan cache](VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md) · [HibernateCriteriaBuilder](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/criteria/HibernateCriteriaBuilder.html). New shared test awaits CI; no Oracle runtime.
