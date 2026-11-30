# Advanced ORM mappings — exercises and evidence

Java 25 / Hibernate 7.4, existing module. Run from repository root:
```bash
mvn -pl persistence/hibernate-performance -Dtest=MappingAuditTest,HibernateCacheLabTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```
[Domain fixtures](src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [shared test contract](src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java), [Natural ID cache lab](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java).

| Exercise | Verify |
| --- | --- |
| Equality | Temporarily hash generated ID in disposable copy; predict HashSet behavior before/after persist. Restore stable policy. Test detached/proxy equality. |
| Shared PK | Explain optional parent-side child and mandatory child-side parent; inspect PK/FK; try second settings row. |
| Association entity | Update role, reject duplicate pair, delete link without deleting parents. Choose index for reverse traversal. |
| Dynamic update | Compare actual SET lists, version predicate, persisted payload and stale writer. Count SQL shapes under different change patterns before recommending optimization. |
| Natural ID cache | Evict regions, cold/warm lookup in different sessions, distinguish resolution cache vs entity cache; test missing key. |
| Soft delete | Compare ORM query with native row; explain why ordinary UNIQUE survives; design active-only uniqueness/restore policy if requirements allow. |
| Formula/generated/read entity | Observe default hydration and formula refresh; prove auto-flush via @Synchronize; show @Immutable ignores Java mutation, does not enforce DB read-only. |
| Oracle | Use [manual SQL](../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) in disposable Oracle 19c schema; compare PK/FK, numeric indicator, function-based uniqueness, explicit version update and view/default. No Oracle ORM evidence without executing same contracts with a real driver. |

Answer each: what problem, when use/not, trade-off, alternative and evidence. H2 is framework-oriented; PostgreSQL 17 ITs verify actual PG behavior; Oracle manual is expected behavior until run. No fake benchmarks.
