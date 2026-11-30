# VM-17 — Hibernate query interpretation cache, SQL shapes and IN padding (P1)

> [QueryDSL/Slice](../../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) · [VM-18 DB plan cache](../../../database/sql-labs/docs/VM-18-POSTGRESQL-PLAN-CACHE.md) · [VM-19 query result cache](VM-19-HIBERNATE-CACHE.md).

## Production case
Dynamic search concatenates literal values and different-length IN lists; query compilation and statement shapes proliferate. "Cache hit" is ambiguous: an ORM interpretation hit doesn't skip SQL and doesn't prove a DB server plan hit.

```mermaid
flowchart TD
  Q["HQL / Criteria query + bind values"] --> H["Hibernate interpretation / plan cache"]
  H --> S["Generated SQL + bind shape"]
  S --> J["JDBC statement handling/cache"]
  J --> D["DB parse/optimize/execute"]
  D --> R["Rows"]
  R --> C["Optional ORM query results cache (separate)"]
```

Hibernate 7.4 uses query interpretation caching (SQM etc.) rather than identical Hibernate 5 internals. Prefer stable HQL with bound values, not interpolated literal values. Criteria can be safe and dynamic, but plan reuse depends on tree mutability, copy and query settings; inspect version, actual hit/miss and SQL shapes. Query plan caching is enabled by default; max size defaults to 2048 in 7.4 docs. Do not blindly copy old plan_parameter_metadata_max_size tuning. The lab sets max 128 for tiny fixture, not a production recommendation. Statistics are SessionFactory-wide; clear counters does not evict cache; isolate tests and use distinct cold query. No actual DB plan counter follows from ORM hit/miss.

```java
session.createQuery("select t.title from AuditTaskRow t where t.id=:taskId", String.class)
    .setParameter("taskId", id).getSingleResult();
```

## IN clause parameter padding

Set `hibernate.query.in_clause_parameter_padding=true` (Spring Boot: spring.jpa.properties.hibernate.query.in_clause_parameter_padding=true). For nonempty positive membership lists of 5,6,7 values expect a common 8-placeholder SQL shape in our H2/PG fixtures. Fewer SQL shapes may improve driver/server statement reuse. Bind implementation and dialect splitting may vary; assert results and shape rather than hardcoding leftover bound value or copying a 2018 exact miss count. Do not hand-pad NOT IN with NULL: three-valued logic can change result. Empty lists, nullable values, tuple and negation need separate correctness tests. For very large ID sets prefer join/subquery to real table, staging or supported array binding with lifecycle contract.

| Choice | Use | Avoid / price |
| --- | --- | --- |
| Stable HQL + binds | default for known query shape | don't force one giant OR query for unrelated filters |
| IN padding | measured SQL shape explosion from small/medium varying list lengths | extra binds, dialect limits, no benefit for fixed lengths |
| Increase ORM cache max | measured high miss/eviction and useful recurring query shapes | memory overhead, unbounded literal-generated query shapes |
| Query-specific no plan cache | rare dynamically shaped query with measured cache pollution | repeated hot queries; repeated compilation |

## PostgreSQL 17 ↔ Oracle 19c
PostgreSQL pgJDBC prepareThreshold and per-session prepared statements, generic/custom plans (VM-18), versus Oracle shared cursor/library cache, bind peeking and adaptive cursor sharing. Neither equals ORM plan or result cache. Oracle 19c scalar IN expression list max 1000, including bind expressions; padding and dialect splitting must respect it (do not hand-pad to 1024). PostgreSQL doesn't have the same limit; still consider driver/statement resource limits. Inspect actual Oracle emitted SQL and V$SQL child cursor, DBMS_XPLAN actual execution; PG prepared counters and EXPLAIN. For manual Oracle validation run positive IN with bounded lists, test exactly 1000 and 1001 in an isolated generated bind-list query, record expected ORA-01795 and result of supported split; compare with same ORM version real driver. No Oracle execution or DB cache performance measured. [Oracle IN](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/IN-Condition.html), [persistence query guide](../POSTGRESQL-ORACLE-PERSISTENCE.md#queries).

## Evidence
[Shared tests](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) stableHqlWithBindsReusesOrmInterpretationButExecutesSqlForEachRead verifies a cold miss, increased hits on repeat with different ID, two SELECTs, same shape and different actual returned title. inPaddingGroupsPositiveMembershipSqlShapesWithoutChangingResults verifies 5/6/7 memberships with 8 placeholders and exact result IDs. Query result cache disabled. No elapsed time or server parse/plan hit claim. Older articles use different internal APIs; use current [QuerySettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/QuerySettings.html), [Statistics](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html), [HibernateHints](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/jpa/HibernateHints.html).

Sources: [Vlad query plan cache](https://vladmihalcea.com/hibernate-query-plan-cache/), [parameter padding, 2018](https://vladmihalcea.com/improve-statement-caching-efficiency-in-clause-parameter-padding/), [JPQL/Criteria plan statistics, 2018](https://vladmihalcea.com/optimize-jpql-criteria-api-query-plans-hibernate-statistics/).

## Driver cache is not Hibernate interpretation cache

[VM-18](../../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) — protocol-prepared PG statements, Oracle shared/private cursors, typed binds, Hikari leases, compatible DDL. SQL shape/ORM cache is distinct from actual database plan choice.
