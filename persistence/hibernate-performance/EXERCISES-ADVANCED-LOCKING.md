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

## AI2b

1. Reproduce stale detached merge after a winning commit; flush an unrelated update before the failure, then inspect both rows in a fresh transaction. Compare with a fresh reviewed merge, and explain why retrying a stale absolute edit is unsafe.
2. In two READ COMMITTED transactions compare entity predicate matching, scalar projection, refresh and clear. Explain why a Java identity map does not prove a repeatable DB snapshot. Repeat under a supported stronger DB isolation as a separate exercise, not a portable Hibernate guarantee.
3. Add/remove an owned value and insert/modify an inverse child; record each owner/child revision. Explain ownership, cascade vs locking, and why aggregate invariants need a shared protocol.
4. Choose numeric version width and stale-client lifetime; reason about wraparound and timestamp precision. Review JPA 3.1 vs 3.2 types and historical Hibernate cascade LOCK deprecation.
5. For Oracle19c repeat the selected two-session scenarios in an authorized disposable schema; capture isolation, generated SQL, version and rollback. Use explicit lock scope rather than assuming recursive locks. No Oracle runtime claim.

[Shared locking contract](src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java): three added methods, six intended H2/PG executions; 12 H2 and 13 PG total guarded. CI pending.
