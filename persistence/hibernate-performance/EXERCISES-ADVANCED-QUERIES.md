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
