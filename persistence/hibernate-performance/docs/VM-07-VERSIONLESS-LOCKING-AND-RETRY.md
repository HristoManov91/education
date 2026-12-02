# VM-07 — Versionless optimistic locking, conflict policy and fresh-transaction retry (P1)

> [JPA lock modes and aggregate versions](VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [Dynamic update](VM-14-DYNAMIC-UPDATE.md) · [Bulk versioned DML](VM-14-BULK-OPTIMISTIC-LOCKING.md) · [Database index](../../../database/README.md).

## Бърза справка

При legacy таблица без версия Hibernate ALL сравнява старите стойности на включените полета, DIRTY — само на променените полета. Това не замества @Version за detached обекти или aggregate invariant. След OptimisticLockException повторният опит трябва да започне в нова транзакция с нов persistence context и повторна бизнес проверка, само ако операцията допуска retry. [Oracle/PG кодове и policy](#3-postgresql-17--oracle-19c-error-policy).

## 1. Legacy table without @Version

A legacy profile has title and note columns, no version. Two commands change different fields. Hibernate-specific @OptimisticLocking can compare the original loaded column values in the UPDATE predicate. @DynamicUpdate limits SET to dirty fields. It is not a standard JPA portable replacement for @Version.

```java
@DynamicUpdate
@OptimisticLocking(type = OptimisticLockType.DIRTY)
@Entity
class LegacyProfile {
    // mapping; no @Version
}
```

| Mode | UPDATE check | Result if another writer changes note while we change title |
| --- | --- | --- |
| VERSION (normal) | expected version | conflict when that entity revision changed |
| ALL | all included old fields | rejects even disjoint change |
| DIRTY | included old values of dirty fields | disjoint change can succeed, same-field change conflicts |
| NONE | no optimistic predicate | lost update possible |

Illustrative DML from an already-loaded row (bindings omitted):
```sql
-- ALL
UPDATE legacy_profile SET title=? WHERE id=? AND title=? AND note=?;
-- DIRTY
UPDATE legacy_profile SET title=? WHERE id=? AND title=?;
```

Nullable columns need null-aware old-value predicates; test on actual dialect (Oracle '' is NULL). ALL/DIRTY require original state in managed session; not arbitrary API PATCH/merge safety. Excluding a property with @OptimisticLock(excluded=true) changes version/check policy, so only consider it for fields explicitly allowed to have independent last-write-wins semantics. Never exclude financial/invariant fields merely to suppress conflicts. Bulk/native DML bypasses normal per-entity checks unless explicitly implemented.

**Detached anomaly:** load title0/note0; close session. Another transaction writes note1. User changes detached title only. merge copies stale note0 onto a freshly loaded row; the original snapshot is gone, so dirty comparison can validate against note1 and then overwrite it. Historical article uses Session.update as another case; removed in Hibernate 7, not used here. Prefer @Version + client expected version, or explicit managed command with business conflict policy. DIRTY allows disjoint edits but cannot preserve a cross-column or aggregate invariant by itself.

[Shared test](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java) proves ALL rejects disjoint edit, DIRTY accepts disjoint edit with only title in SET/WHERE, DIRTY rejects same-field stale edit, detached merge can overwrite fresh note. Deliberate negative examples, not recommendations.

## 2. Retrying whole commands, not failed SQL

OptimisticLockException means the application operation cannot be considered successful. Jakarta Persistence marks the transaction for rollback. Failure may be detected at flush **or commit**; do not report success before commit. Retry only when a repeatable, business-approved operation can reload current state and recalculate the decision. For user-edited stale representations (e.g. form, If-Match/ETag), returning a conflict and requiring review may be correct rather than overwriting silently.

```mermaid
flowchart TD
    A["Outside transaction: idempotent command"] --> B["New transaction and persistence context"]
    B --> C["Reload state; revalidate; write"]
    C --> D["Commit"]
    D -->|"success"| E["Return committed result"]
    D -->|"known retryable conflict"| F["Rollback; close context"]
    C -->|"known retryable conflict"| F
    F --> G{"Attempts remaining and policy allows?"}
    G -->|"yes"| H["Bounded backoff/jitter outside transaction"]
    H --> B
    G -->|"no"| I["Propagate conflict"]
    C -->|"business/unknown error"| J["Rollback; fail without retry"]
```

[JpaOptimisticRetry](../src/main/java/bg/hristomanov/education/lockaudit/JpaOptimisticRetry.java) is a resource-local JPA teaching implementation. Call outside an ambient transaction with a fresh EntityManager per attempt, no external side effects. It catches OptimisticLockException or RollbackException wrapping that type, rolls back if still active, closes before calling the injected retry delay, bounds attempts, and returns only after commit. Unknown failures and rollback/close failures are not retried. It is not a Spring-managed/JTA adapter or generic SQL-error retry framework. The test intentionally uses no sleeps and records callbacks. Production backoff must be bounded and interrupt-aware (preserve cancellation), with deadline/metrics; no default infinite retry.

In Spring prefer outer nontransactional orchestration invoking a separate proxied transactional service, or TransactionTemplate in the retry loop when no ambient transaction exists. REQUIRED can join an existing failed transaction; self-invocation bypasses proxy; REQUIRES_NEW commits independently, so don't use it to silently change the surrounding business atomicity. A failed EntityManager must be discarded; not retrying inside the same persistence context. See [VM-15](../../repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md), [transaction boundaries](VM-21-TRANSACTION-BOUNDARY-TESTING.md). Use idempotency key/outbox for effects after commit; cannot safely replay an unknown commit outcome or arbitrary payment/HTTP operation.

## 3. PostgreSQL 17 ↔ Oracle 19c: error policy

| Conflict | PostgreSQL | Oracle | Policy |
| --- | --- | --- | --- |
| ORM expected version/old-value mismatch | UPDATE count 0 | UPDATE count 0 | optimistic failure; fresh attempt only if business command is repeatable |
| Serialization | 40001 | ORA-08177 | entire failed unit rollback, bounded retry if appropriate |
| Deadlock | 40P01 | ORA-00060 | stable lock order, whole-transaction rollback and qualified retry |
| NOWAIT / lock timeout | 55P03 (context dependent) | ORA-00054 / ORA-30006 (context dependent) | fail fast or bounded retry as contract specifies |
| Unique/other integrity | 23505 etc. | ORA-00001 etc. | business/constraint-specific decision; no generic retry |
| Network loss during commit | ambiguous outcome possible | ambiguous outcome possible | reconcile via stable operation ID; no blind retry |

These are separate categories. Inspect actual JDBC vendor error code, SQLState, chained cause and violated constraint; do not assume same exception subclass in every JPA/Spring driver stack. JPA PessimisticLockException indicates transaction-level failure, LockTimeoutException statement-level failure, but the appropriate business policy can still require whole-unit rollback. PG typically aborts explicit TX after SQL error; Oracle can keep earlier DML uncommitted on ordinary failed statement. In both, do not continue a broken Hibernate unit. Our helper intentionally retries **only JPA optimistic conflict**, not JDBC lock/serialization/deadlock errors or ambiguous commit. Existing [PG transaction tests](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java) and [DB error matrix](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure) cover lower-level categories. Oracle manual: [exercise](../../../database/transaction-labs/ORACLE-JPA-LOCKING-EXERCISES.md), no runtime proof.

## 4. When to choose
- Prefer a numeric @Version in controlled schema and stable expected-version contract. For legacy schema without version column, ALL/DIRTY can detect conflicts within a managed session; cost: more predicate binds, SQL shapes, disjoint false conflicts with ALL, detached-state hazards.
- Prefer conditional update/root ownership when invariants cross rows or simple atomic delta suffices. Pessimistic protection is useful for short high-contention operation, not a long user conversation.
- Retry deterministic/recomputable commands with known rolled-back conflict only, not stale user intent or external effects. More attempts increase contention and latency; sometimes return conflict or redesign ownership instead.

## Evidence
[AdvancedLockingContract](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java) deterministic winner commits after first read; first attempt fails actual flush, second starts a distinct EntityManager, rereads winner and commits expected revision. Additional test induces conflict on both allowed attempts and proves no extra attempt; business IllegalArgumentException executes once. Fixture is READ COMMITTED, no Oracle or latency assertion. Exercises: predict returned values, compare retryable delta with stale absolute overwrite, add commit-time conflict path, design deadline/cancellation and metrics.

Sources: [Vlad versionless locking, 2014-12-08](https://vladmihalcea.com/how-to-prevent-optimisticlockexception-using-hibernate-versionless-optimistic-locking/), [JPA retry, 2013-11-15](https://vladmihalcea.com/optimistic-locking-retry-with-jpa/), [Hibernate 7.4 OptimisticLocking](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/OptimisticLocking.html), [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [PG17 serialization failure handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html), [Oracle19c concurrency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html).

## AI2b — Versioned detached state, numeric version and conflict policy

The [2019 entity version article](https://vladmihalcea.com/jpa-entity-version-property-hibernate/) shows that a detached instance carries its expected revision. Hibernate must check this revision when merging; the portable detection point may be merge, flush or commit (JPA 3.2 §3.5.2). merge copies into a different managed instance and returns it; the original stays detached. Do not ignore the returned instance.

New shared test: read Budget 40 at v0, close its context, let another transaction commit a rename at v1, then attempt merge of the stale edited object in a fresh transaction. Before merge an unrelated versioned UPDATE is deliberately flushed on Budget 41. The stale merge must produce an optimistic failure and rollback the entire unit: Budget 40 remains the winner/v1 and Budget 41 remains its original v0 state. A fresh detached object at the current revision can then be explicitly edited and merged; its managed copy commits v2. This is a safe conflict-detection example, not automatic retry of stale user intent. A rejected command should typically return an explicit conflict (e.g. HTTP 409/412, according to API precondition semantics) and require re-evaluation.

Never manually overwrite a provider-managed version to suppress a conflict. For a DTO write command, carry an expected revision, load the authorized target, compare it and perform the intended update inside one transaction. @Version catches intervening writes at flush/commit; a no-op command requiring commit-time read validation may need an explicit optimistic lock. All other write paths must maintain the revision contract.

### Choosing version type

[The 2019 version mapping article](https://vladmihalcea.com/best-way-map-entity-version-jpa-hibernate/) considers smaller numeric versions and counter wraparound. That is a workload-specific trade-off, not a blanket recommendation to use short. A finite counter can repeat; if a stale revision is retained over a full cycle, equality alone cannot distinguish it. Bound stale-client lifetime, update frequency, migrations, arithmetic/overflow and driver mappings. Prefer a wide signed numeric version in a new general-purpose schema unless a measured storage constraint justifies a narrower one. JPA 3.2 §2.5 permits short/int/long and their boxed forms, LocalDateTime, Instant and Timestamp; 3.1 supported the numeric types and Timestamp. Timestamp versions depend on generation source and precision; do not assume globally monotonic wall-clock time. Our actual tests use long; no short rollover, timestamp-generator or Oracle runtime experiment is claimed.

[Modeling independent write concerns (2014)](https://vladmihalcea.com/an-entity-modeling-strategy-for-scaling-optimistic-locking/) suggests separating independently updated state to reduce unrelated version conflicts. Only split true independent invariants and lifecycles; if constraints span rows, separate entity versions cannot enforce the cross-row decision. The existing Budget write-skew and root force-increment tests already show that cost. Keep conflicts visible rather than disabling version checks to improve apparent throughput.

PG17 BIGINT vs Oracle19c NUMBER precision and clock/timestamp precision are separate physical contracts. The manual Oracle repeat uses numeric expected-version predicates and verifies affected row count/rollback of earlier work; PG/H2 shared merge contract uses current Hibernate 7.4. No new Oracle execution. [JPA 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) · [JPA 3.1](https://jakarta.ee/specifications/persistence/3.1/jakarta-persistence-spec-3.1.html) · [shared locking tests](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java).
