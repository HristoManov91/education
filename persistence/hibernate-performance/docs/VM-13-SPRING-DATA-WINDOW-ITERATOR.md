# VM-13 — Spring Data WindowIterator and keyset scrolling (P1)

> [VM-13 DTO/keyset](VM-13-DTO-PAGINATION.md) · [VM-17 Page/Slice](../../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md). This extends existing keyset concept with actual Spring Data Window API, not another Maven module.

## Case
Export/report reads many ordered records. Offset pagination can scan/discard preceding rows and shift under concurrent changes. Page includes total/count when needed; Slice typically asks one extra row; Window uses ScrollPosition to move across bounded results without total count. Keyset uses last sort key and unique tie-breaker, not offset.

```java
Window<AuditCatalogItem> findFirst3ByCategoryOrderByCreatedAtDescIdDesc(
    String category, ScrollPosition position);

WindowIterator<AuditCatalogItem> iterator = WindowIterator
    .of(position -> repository
        .findFirst3ByCategoryOrderByCreatedAtDescIdDesc("catalog", position))
    .startingAt(ScrollPosition.keyset());
iterator.forEachRemaining(item -> consume(item));
```

Illustrative SQL predicate after a window ending at (created_at,id):
```sql
WHERE category=?
 AND (created_at < ? OR (created_at = ? AND id < ?))
ORDER BY created_at DESC, id DESC
-- row limiting per dialect
```
Spring Data keyset scroll requires stable non-null sort properties and returns position exclusive; include sort keys in projections. Use immutable sort fields if possible and unique ID tie-breaker. Matching composite index candidate (category, created_at DESC, id DESC); compare actual plans. For public cursor serialize allowed typed values/filter identity and protect integrity (signed opaque cursor if needed), validate bounds and authorization; never treat arbitrary cursor as SQL. No guarantee of snapshot consistency between windows under concurrent insert/delete/change; decide business requirements. Avoid long-lived managed graph during export: bounded read transactions, DTO/clear carefully, explicit lifecycle. WindowIterator is not a JDBC server cursor and not automatically memory bounded for managed entities retained by a single Session; choose transaction/context boundary deliberately.

| Method | When | Cost / limitations |
| --- | --- | --- |
| Page | total pages/count required | count can be costly |
| Slice | has-next without count | often offset-based; deep offsets |
| Offset Window | simple position navigation | shifted/deep offset |
| Keyset WindowIterator | ordered sequential traversal | not random page jump; stable sort/index/cursor contract |
| Stream | driver cursor, bounded consumption | resource lifetime, open connection; PG/Oracle driver differences |

## PostgreSQL 17 ↔ Oracle 19c
Same logical lexicographic seek and unique tie-breaker. PG LIMIT/FETCH FIRST vs Oracle FETCH FIRST; generated SQL and plan depend on Hibernate dialect, row-value comparison support, null/date mapping, index. Oracle DATE includes time to seconds while PG date is date-only; use appropriate timestamp precision and round-trip cursor values without lossy conversion. Oracle row-limiting clause cannot combine with FOR UPDATE in 19c; this is read traversal, not queue claim. Use actual EXPLAIN / DBMS_XPLAN and realistic skew. [Persistence queries](../POSTGRESQL-ORACLE-PERSISTENCE.md#queries), [types](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types). Oracle ORM execution manual-only.

## Evidence
[Shared test](../src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) 7 rows across duplicate createdAt groups (IDs 7,6,5,4,3,2,1) with limit 3; WindowIterator visits exact order, no duplicates, three bounded SELECT statements, no count and no offset in second SQL. This proves fixture behavior on H2/PG17, not concurrent snapshot or deep-page speed. Exercise: same sort timestamp for all rows, add different category, compare generated SQL, design change/insert policy and index. No new dependency.

Sources: [Vlad WindowIterator (2024-09-26)](https://vladmihalcea.com/spring-data-windowiterator/), [Spring Data scrolling](https://docs.spring.io/spring-data/commons/reference/repositories/scrolling.html), [JPA query methods](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html), [Oracle19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html).

## Beyond non-null forward scrolling

[Advanced pagination](../../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) adds custom SQL nullable/mixed sort and backwards navigation (not a WindowIterator nullable-key guarantee), demonstrates concurrent changes and count snapshot behavior, and links a typed QueryDSL alternative. PG17 runtime, Oracle19c manual-only.
