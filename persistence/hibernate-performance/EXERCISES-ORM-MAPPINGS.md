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
| Candidate key | Check stable equality after description update, actual FK references business_code (not PK); reject duplicate target/missing reference; JPA optional support. |
| Derived association | Predict 812/821/null for the tie/parent/empty examples. Insert newer event, explain stale association after flush and clear/reload. Compare LIMIT and Oracle FETCH FIRST. |
| Collection decisions | Distinguish List/Set, @OrderBy/@OrderColumn, hash collisions and Cartesian fetch; explain why old timing results are not our benchmark. |
| Same-table read model | Load PriceLine and PriceSummary for same PK, prove omitted columns and stale summary until clear/reload. Prefer DTO unless entity API is required. |
| Versioned soft delete | Show stale retire and stale edit in separate transactions; verify affected-row expectation, version and native row. Distinguish custom SQLDelete from native SoftDelete. |
| Naming | Compare implicit logical name, explicit unquoted mapping and quoted identifier with the 7.0+ built-in strategy; explain Oracle vs PG folding and migration validation. |
| Oracle | Use [manual SQL](../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) in disposable Oracle 19c schema; compare PK/FK, numeric indicator, function-based uniqueness, explicit version update and view/default. No Oracle ORM evidence without executing same contracts with a real driver. |

Answer each: what problem, when use/not, trade-off, alternative and evidence. H2 is framework-oriented; PostgreSQL 17 ITs verify actual PG behavior; Oracle manual is expected behavior until run. No fake benchmarks.

## AG3a — identifiers and embedded values

- Trace pooled-lo allocations across two SessionFactory instances and a direct sequence writer; why is 7..10 unused? Explain increment mismatch, old blocks during migration and why sequences are not business numbering.
- Inspect typed @IdGeneratorType generator; prove ID before INSERT and stable ID on update. Compare ordinary UUID, separate external reference and TSID. Distinguish before/on execution and historical @GenericGenerator.
- Persist EMAIL/SMS destinations, change subtype, flush/clear and inspect discriminator/inactive NULL columns; explain why value inheritance is not entity inheritance. Compare existing SQL subtype constraints and Oracle manual checks.

## AG3b — native identity and entity inheritance

- Compare PG SERIAL, BY DEFAULT and ALWAYS (including explicit 100, generated 2 and NULL rejection), with Oracle BY DEFAULT ON NULL. Design a safe import without resetting a live sequence. Run the existing PostgresMappingAuditIT test.
- Explain numeric discriminator vs business priority, TYPE filter and deterministic CASE+id ordering. Inspect the physical inactive NULL columns; compare existing subtype CHECK/FK tests. Do not copy MySQL TINYINT(1) to Oracle/PG.
- Compare TABLE allocation transaction, batch sequence fetch, pooled-lo and TSID/JVM UUID; decide whether a new library or custom generator is justified. Notes are not additional runtime claims.
