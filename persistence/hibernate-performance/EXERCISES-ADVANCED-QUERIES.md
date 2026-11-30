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
