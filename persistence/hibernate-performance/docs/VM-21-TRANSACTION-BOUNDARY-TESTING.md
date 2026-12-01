# VM-21 — Test actual transaction boundaries and cleanup (P1)

> [VM-21 observability](../VM-21-SQL-OBSERVABILITY.md), [Spring transaction lab](../../repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md), [Testcontainers](../../../spring/testing/testcontainers/README.md).

## Case
A repository slice test wraps the entire test in a rollback transaction. A service method missing @Transactional may look correct, a lazy-loading bug may be hidden, and commit-time constraint/optimistic-lock errors may not be observed. That is a scope mismatch, not a reason to ban @DataJpaTest. Slice tests are good for mapping, repository derivation, query shape and quick rollback; when testing production service boundaries use real service proxy/transaction manager without an outer test transaction. Flush is not commit. Test commit/rollback from another connection/fresh context, failure paths and concurrency. The existing [VladSpringTransactionsTest](../../repository-unit-of-work/src/test/java/bg/hristomanov/education/uow/VladSpringTransactionsTest.java) covers real Spring AOP/propagation; our new lab supplements programmatic boundaries, not a duplicate.

```mermaid
flowchart LR
  A["test outside transaction"] --> B["real service / TransactionTemplate"]
  B --> C["commit or rollback"]
  C --> D["independent connection: observe persisted result"]
  D --> E["explicit fixture cleanup"]
```

Good cleanup: disposable schema/container, isolated test IDs, dependency-aware cleanup in finally or explicit after-test boundary, no shared production DB. Do not delete all rows in a shared schema. TRUNCATE/sequence resets are DDL/engine-specific and can commit or affect other sessions; use scoped DML unless intentionally rebuilding dedicated fixtures. Concurrency tests use separate actual sessions, latches/bounded timeouts, never rely on test thread rollback to clean worker commits. Test SQL count/shape with instrumentation; avoid brittle timings or logs of secret binds. Report version and scope.

| Goal | Technique | Cost |
| --- | --- | --- |
| Mapping/query correctness | @DataJpaTest, rollback test, flush/clear when relevant | may mask true service boundary |
| Service commit and rollback | @SpringBootTest without outer test TX or isolated actual TransactionTemplate | fixture cleanup, slower integration |
| Vendor-specific semantics | real PostgreSQL/Oracle target, not H2 compatibility mode | environment and driver/edition cost |
| Concurrency | independent transactions and deterministic synchronization | more complex setup; bounded waits |

## PostgreSQL 17 ↔ Oracle 19c
Oracle ordinary failed DML usually rolls back statement, PG explicit TX may abort; commit/rollback and error classification tests must reflect both. Oracle DDL implicit commits; PG many DDL transactional with exceptions. Oracle real driver/container or approved sandbox required; do not infer from PG/H2. DataGuard/replication and XA are not proven by a one-node test. [SQL changes](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#changes) · [transaction errors](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure). Oracle manual scripts and [two-session exercises](../../../database/transaction-labs/ORACLE-TRANSACTION-EXERCISES.md) are starting points, no actual Oracle run.

## Evidence
[Shared contract](../src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) commitAndRollbackAreObservedFromIndependentConnectionWithoutOuterTestTransaction executes real Spring DataSourceTransactionManager / TransactionTemplate, verifies committed row and absent rolled-back row through independent datasource, cleanup in finally. RepositoryFactory tests elsewhere deliberately use manual native Session transactions; do not describe them as Spring service AOP tests. [PG-only read-only enforcement](../src/test/java/bg/hristomanov/education/hperf/PostgresSpringPersistenceAuditIT.java) asserts actual SQLSTATE. No new test dependency.

Sources: [Vlad cleanup (2025-11-11)](https://vladmihalcea.com/clean-up-test-data-spring/), [Spring test-managed transactions](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html), [Spring Boot test slices](https://docs.spring.io/spring-boot/appendix/test-auto-configuration/slices.html).

## Practical test isolation and storage comparison

[VM-21/25](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) adds six PG17 JDBC contracts with shared container/owned schemas, independent committed writes, temporary table lifecycle, migration upgrade/failure, engine metadata and H2-mode comparison; optional tmpfs verified separately. Spring context lifecycle, transaction-managed test pitfalls and Oracle19c manual JDBC boundary harness are included. No new Spring or Oracle runtime claim.
