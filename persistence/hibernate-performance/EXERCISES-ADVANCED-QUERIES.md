# Advanced HQL/JPQL and projections — exercises

Run JDK25, Docker for PG17:
```bash
mvn -pl persistence/hibernate-performance -Dtest=AdvancedQueryTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```
[Model](src/main/java/bg/hristomanov/education/queryaudit/QueryExamples.java) · [Reader](src/main/java/bg/hristomanov/education/queryaudit/QueryReadModels.java) · [Shared test](src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) · [PG-specific](src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java).

| Task | Evidence / decision |
| --- | --- |
| Multiple bags | reproduce exception, count 6 product rows, split page with 3 SELECTs; explain Set does not eliminate product |
| Nested DTO | exact child IDs including repeated label, empty parent, parent-vs-row limit; bound children separately |
| Transformers | tuple vs result list, no SQL row reduction from Java distinct; scalar vs entity-containing record |
| Native mapping | alias/constructor type mismatch and COUNT of empty parent |
| Set operations | predict duplicates, add null and precedence scenario; Oracle MINUS restriction |
| Unrelated join | zero-match parent and managed record; compare ON/WHERE |
| Window / CTE | same event order, tie-breaker and explicit frame, filter after aggregate |
| Recursive traversal | depth bound vs cycle detection, compare VM-29 |
| Nested aggregates | compare 3 rows/arrays with product and split fetch; real plans, no assumed speedup |
| Oracle | [manual SQL](../../database/sql-labs/sql/oracle/vm116-advanced-queries.sql), use fresh authorized disposable schema; capture expected vs observed output, actual Oracle ORM test separate |

No Oracle runtime or Blaze MULTISET API proof. Test counts/SQL shape are correctness evidence, not performance benchmarks.

## AI1a

1. Compare scalar join, DISTINCT and correlated EXISTS for duplicate child matches; rewrite using Criteria with a typed parameter and test matching/missing values. Explain when child columns or a grouped query are actually needed.
2. Trigger the invalid association-to-scalar comparison; locate the semantic failure before SQL. Fix it with a typed ID or entity reference.
3. Compare explicit DISTINCT vs Hibernate 6+ fetch-join entity deduplication, and scalar DISTINCT. Inspect DB rows, not just Java list size.
4. Register a local StatementInspector, keep SQL unchanged, compare SQL shapes and actual returned IDs, verify session isolation. Explain why a global comment-stripping regex is unsafe.
5. On PG17 exercise both JPA timeout and server statement_timeout; check cancellation SQLSTATE, rollback of prior DML and successful fresh unit of work. For Oracle19c use the manual lock-wait exercise in [VM-21](VM-21-SQL-OBSERVABILITY.md) only; no hard millisecond guarantee or benchmark.

## AI1b

1. Build a Map of parent ID to count from a bounded JPQL and native Tuple projection. Explain COUNT(child.id) versus COUNT(*), stable aliases, duplicate keys and exact numeric conversion. Contrast with a row map and scalar DTO.
2. Run the latest-state native query for cutoff 1 and 2, then move the filter inside ranking to reproduce the incorrect older state. Explain tie-breaker and temporal scope.
3. On PG17 verify typed integer NULL using pg_typeof and DATE conversion through CAST. Diagnose invalid-date SQLSTATE and clean transaction boundary; use validated LocalDate for normal input.
4. Compare the same ID in a configured schema versus connection search_path. Explain namespace placeholders, privileges and why they are not user-provided identifiers.
5. For Oracle19c manually inspect alias/NUMBER conversion, owner-qualified tables and typed DATE/TO_DATE in authorized disposable schemas. Review legacy transformer migration and JPA 2.2 streaming versus native SQL pagination; no new historical runtime, benchmark or Oracle CI.

15 shared H2 and 20 PG advanced-query methods targeted, including four added methods (six intended executions). CI pending.

## AI1c

1. Query the existing SINGLE_TABLE hierarchy with Criteria Path.type and explicit treat. Contrast runtime metamodel with generated static metamodel, bound values with literal expressions, and verify SQL and result IDs.
2. Execute version-guarded CriteriaUpdate and CriteriaDelete, compare affected counts, stale managed state, clear/reload and unrelated row preservation. Explain why a missing scope is dangerous and how to add mandatory tenant filtering.
3. On PG17 exercise StatelessSession.upsert with assigned identity, commit/rollback, then HQL ON CONFLICT DO UPDATE and DO NOTHING. Explain the difference from EntityManager.merge and native PG concurrency guarantees; read the existing native race tests.
4. Oracle19c manual: inspect discriminator/function SQL, versioned DML and MERGE with same-ID rows and rollback. Do not assume the same count/locking or benchmark.

[VM-14](docs/VM-14-BULK-OPTIMISTIC-LOCKING.md) · [VM-17](docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-24](../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md). Two shared methods and two PG-only methods, six intended new executions. CI pending.
