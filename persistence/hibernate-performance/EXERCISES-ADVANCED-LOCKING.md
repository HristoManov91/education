# JPA advanced locking — exercises

Run JDK25, Docker for PG:
```bash
mvn -pl persistence/hibernate-performance -Dtest=AdvancedLockingTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```

[Model](src/main/java/bg/hristomanov/education/lockaudit/LockingExamples.java) · [shared contract](src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java) · [PG compatibility](src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedLockingIT.java) · [retry helper](src/main/java/bg/hristomanov/education/lockaudit/JpaOptimisticRetry.java).

| Exercise | Evidence / reasoning |
| --- | --- |
| NONE vs OPTIMISTIC | unchanged entity; why a dirty UPDATE version check is not enough for read dependency |
| Force increments | actual UPDATE at lock vs near commit; rollback version bump; no hidden retry |
| Aggregate | reproduce 120 > 100 with distinct children; root coordination reduces final total to 100 and rolls back loser child |
| Physical lock | PG shared reader vs exclusive locking reader, ordinary MVCC SELECT; explain Oracle fallback |
| Legacy | ALL vs DIRTY disjoint/same-field; detached merge counterexample |
| Spring Data | actual @Lock query metadata, service transaction boundary; no AOP claim from factory test |
| Retry | different context, reload, max attempts, no business-error retry; when to return conflict rather than repeat |
| Oracle | [two-session manual](../../database/transaction-labs/ORACLE-JPA-LOCKING-EXERCISES.md), capture exact counts/error/rollback; not tested on Oracle |

Add a scenario where one writer bypasses root protocol; explain what fails. Design an atomic conditional remaining-capacity update as alternative and explicit root ordering for moves across aggregates. All recommendations must explain production problem, when use/not, cost/alternative and evidence. No performance benchmark.
