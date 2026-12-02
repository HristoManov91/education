# Advanced ORM performance — exercises

Run from root with JDK 25; Docker for PostgreSQL:
```bash
mvn -pl persistence/hibernate-performance clean -Dtest=PerformanceAuditTest test
mvn -pl persistence/hibernate-performance clean -Ppostgres-integration verify
```
[Contracts](src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [EnhancedDocument](src/main/java/bg/hristomanov/education/ormaudit/EnhancedDocument.java) · [Models](src/main/java/bg/hristomanov/education/ormaudit/PerformanceExamples.java).

| Task | Evidence |
| --- | --- |
| Bytecode | Inspect javap of enhanced vs plain fixture. Compare initial SELECT and two independent lazy groups; assert actual values and dirty tracking/version. |
| Fetch strategy | Compare identical results under 6 baseline SELECTs, batch fewer, subselect 2, join 1. Add empty parent and measure actual rows/bytes, no timing claims without benchmark. |
| Read-only | Modify loaded entity and one loaded before default switch; explicit bulk works in ordinary transaction. Contrast DB-enforced read-only. |
| Plan cache | Bind two IDs; ORM hit and two SELECTs. Distinguish JDBC/server/result cache. |
| IN padding | Inspect 5/6/7 exact IDs and 8 bind markers; test different buckets/empty set separately; do not pad NOT IN with NULL. |
| Bulk version | Reproduce lost state and corrected version mismatch; explain fresh-TX retry. |
| Oracle | Use existing manual fixtures for versioned DML and transactions; test Oracle IN limits, actual Oracle cursor plans and same ORM contracts only in real disposable Oracle 19c environment. |

For every technique state production problem, when use/not, trade-off and simpler alternative. The original seven contracts run on H2 and PG17; see AH2a below for additions. Oracle examples are manual-only. No claimed benchmark or personal learning credit.

## AH2a — graphs, IDs and proxy diagnostics

1. Reproduce the matrix in [VM-12](docs/VM-12-FETCH-NPLUS1.md) in separate sessions: inspect both association initialization flags before reading their non-ID state. Repeat in a warm session; explain why fetchgraph cannot unload state. Add a nested subgraph as an exercise.
2. Compare repeated find and findMultiple with input [3, 9999, 1, 2, 3]; explain missing/null and duplicate/identity behavior and why a scoped IN query needs a different result contract. Keep authorization separate.
3. Inspect getReference, identifier access, unproxy and collection initialize at each SQL boundary. Close a session with an uninitialized proxy and explain the exception; propose a transaction-scoped projection instead of global lazy-load workarounds.
4. Oracle 19c manual: inspect generated binds for bounded multi-ID loads around 1000 expressions; compare Oracle cursor plans and PG17 EXPLAIN with synthetic data. Report no Oracle results until actually executed.

The AH2a shared suite passed ten methods on each engine in #167, with CI report guards.

## AH2b

1. Build a subgraph for secondaryFolder.files, compare a fresh and warm persistence context; explain why a fetchgraph cannot unload managed state.
2. Compare Hibernate.size/contains/isEmpty with ordinary traversal. Explain SQL probes, the difference between @OrderBy and @OrderColumn, and how a grouped DTO avoids repeated counts. Use the existing two-folder membership fixture.
3. Run native keyed pagination for the two-field priority/id key; check repeated priorities, scope filter, final short page, previous page and absence of count. Compare with explicit JPQL seek, then explain why concurrent updates need separate consistency policy.
4. Review the historical LazyToOne/EXTRA annotations, Hibernate 7.4 collection pagination guard, recursive depth/cycle and driver fetch size notes. In disposable Oracle19c repeat selected SQL/ORM cases manually, not as CI evidence.

Thirteen shared performance methods per H2/PG engine targeted, six additional executions pending CI.

## AI2a — cache boundaries

Run mvn -pl persistence/hibernate-performance -Dtest=HibernateCacheLabTest test. Use [VM-19](docs/VM-19-HIBERNATE-CACHE.md) and the existing [cache suite](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java).

1. Compare cold query, warm entity/query cache and query hit after entity region eviction under explicit SHALLOW. Explain 5.x vs 6.0 vs 6.5+ and why a cache hit can still produce SELECTs.
2. Cache a DTO and execute an external version-incrementing JDBC change. Compare entity eviction alone with query-region eviction. Explain why this sequential experiment is not a race-free invalidation design.
3. Compare two missing find operations with an empty cacheable query. Insert through ORM and verify the query result; propose a bounded negative-cache policy for external inserts.
4. Flush and roll back a versioned price update. Verify fresh entity, DTO and DB values. Compare READ_WRITE with the other strategies, without claiming their runtime was tested.
5. For PG17/Oracle19c repeat manually in a disposable schema and discuss DB cache vs ORM cache, external writers, region retention and provider/XA/multi-node boundaries. No new runtime beyond H2, no benchmark.

Ten H2 cache methods targeted; CI pending.

## AI2c — connections and batches

1. Compare delayed acquisition with HOLD and RELEASE_AFTER_TRANSACTION. Observe physical active leases before SQL, after rollback with session open and after close. Explain why a resource-local connection cannot be swapped arbitrarily within a transaction.
2. Run session-local batch size 0 and 3, compare actual JDBC batch-start events for INSERT/UPDATE/DELETE and confirm committed values and versions, not just SQL logs.
3. On PG17 exercise both reWriteBatchedInserts modes for the controlled duplicate. Inspect BatchUpdateException counts, SQLSTATE and chained errors; roll back the whole chunk and verify earlier successful work is absent.
4. Exercise explicit stateless insert/update/delete groups, including rollback; compare with managed flush and with historical Session.update (removed in 7.0). Explain why JDBC batch size, flush/clear and commit chunk can differ.
5. For Oracle19c manually repeat the selected rollback and connection tests with real driver and pre-created fixture. Discuss standard JDBC vs obsolete Oracle-specific batching and DB-specific error/lease semantics. No new Oracle execution.

[VM-05](docs/VM-05-SPRING-LAZY-CONNECTIONS.md) · [VM-14](docs/VM-14-BATCH-BULK.md) · [VM-21](VM-21-SQL-OBSERVABILITY.md). Two shared methods plus two PG-only methods, six intended new executions. CI pending.

## AJ2 — regression gates and JDBC boundary

1. Inspect the declared EAGER policy in the isolated model: explicit GraphRow.primaryFolder and implicit DefaultGraphRow.folder are deliberately allowed. Temporarily change a LAZY association to EAGER and verify the guard fails. Explain why this does not prove a SQL count and how to use the existing runtime fetch tests.
2. Run the Session.doWork/doReturningWork test. Predict the pending title before/after flush, the stale status/version after direct JDBC UPDATE, the refreshed state, and the final values after rollback. Explain why the JDBC connection belongs to Hibernate and must not be closed by the callback.
3. Given high endpoint latency, use [VM-21](VM-21-SQL-OBSERVABILITY.md) to choose between N+1, projection shape, batching, pool pressure, plan and lock diagnostics. Pick a correctness test first; design a representative benchmark separately.
4. Choose a shared contract with separate PG17/Oracle19c SQL for a vendor-specific report. Compare statement caching/prefetch and current Criteria/fetch APIs. Explain why ROWID/ctid cannot serve as logical identifiers and why a historical optimizer warning is not an upgrade decision.

[VM-12](docs/VM-12-FETCH-NPLUS1.md) · [VM-05/06/15](docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) · [VM-14](docs/VM-14-DYNAMIC-UPDATE.md). Two shared methods (four intended H2/PG executions), Oracle manual-only; no commercial scanner, profiler or benchmark runtime.
