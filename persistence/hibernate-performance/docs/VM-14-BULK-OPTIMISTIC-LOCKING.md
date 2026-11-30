# VM-14 — Bulk DML and optimistic locking: lost updates (P1)

> [VM-14 bulk DML](VM-14-BATCH-BULK.md) · [VM-07 locks](../../../database/transaction-labs/docs/VM-07-LOCKING.md) · [Dynamic update](VM-14-DYNAMIC-UPDATE.md).

## Incident
A worker reads task (PENDING, version 0). A maintenance job runs JPQL bulk UPDATE to DONE without changing version. The first worker renames its stale managed task; ordinary static SQL UPDATE can write PENDING back while version still matches. @Version alone isn't a barrier when other write paths ignore it. Bulk DML bypasses normal per-entity dirty checking, version increment, lifecycle/cascades and persistence context synchronization.

```mermaid
sequenceDiagram
  participant A as Entity session
  participant B as Bulk job
  A->>A: read PENDING, v0
  B->>B: update DONE (v0), commit
  A->>A: rename, static update WHERE version=0
  Note over A,B: DONE can be overwritten
```

Better: increment numeric version in bulk update and constrain expected state/version when operation requires compare-and-set.

```java
int changed = session.createMutationQuery("""
    update AuditTaskRow t
    set t.status = :status, t.version = t.version + 1
    where t.id = :id and t.version = :expected
    """).setParameter("status","DONE")
       .setParameter("id",id)
       .setParameter("expected",expectedVersion)
       .executeUpdate();
if (changed != 1) { /* report conflict; don't treat as success */ }
```

Hibernate HQL also supports `update versioned` for compatible version mappings (provider-specific); not used in test, standard numeric increment is sufficient. Mass update across many rows can intentionally use state predicate and increment versions without a single expected version for all rows, but must define predicate/concurrency contract; version increment protects later stale entity writes, not arbitrary business invariant. Flush pending changes before bulk if needed and clear/refresh afterwards or execute separate persistence context, coordinate L2/external caches. Check constraints, triggers, audit effects and affected row count. Never retry stale entity flush in same failed context. @DynamicUpdate may reduce accidental overwrite of untouched columns but cannot replace version checks or protect all invariants.

| Approach | When | When NOT / cost |
| --- | --- | --- |
| Entity load + @Version | business validation, lifecycle, narrow updates | huge mass change; per-entity overhead |
| Conditional versioned bulk | explicit set-based transition and affected count | callbacks/relationships needed; managed state stale |
| Atomic SQL owner/constraint | simple concurrency invariant | complex domain side effects need service design |
| Explicit lock | conflicting critical section | unbounded work/long held locks |

## PostgreSQL 17 ↔ Oracle 19c
Numeric version predicate/increment works on both (BIGINT vs NUMBER), compare same-row updates at READ COMMITTED; a version mismatch is affected rows=0, ORM translates to optimistic-lock failure, not automatically DB serialization error. PG SSI/40001 and Oracle ORA-08177 under serializable are separate; both may wait on concurrent writers. Oracle ordinary SQL statement error may roll back only statement while PG explicit TX aborts, but on business conflict rollback whole unit/fresh transaction. Bulk SQL and driver batching differ; no dialect-specific guarantee about trigger/callback or cache invalidation for external writes. Use the existing [Oracle manual version DML fixture](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql), [transaction differences](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure). Oracle ORM runtime manual-only.

## Evidence
[Shared test](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) ordinaryBulkUpdateCanBeOverwrittenByStaleEntityButVersionIncrementRejectsIt uses distinct overlapping sessions, no sleeps. First deliberately reproduces lost DONE update, second version increment with expected version rejects stale flush, final row DONE/version1. H2/PG intended; no Oracle runtime or performance claims.

Sources: [Vlad bulk update optimistic locking, 2019](https://vladmihalcea.com/bulk-update-optimistic-locking/), [Hibernate 7.4 HQL guide](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/), [Jakarta Persistence](https://jakarta.ee/specifications/persistence/3.2/).

## Aggregate coordination и retry

[Всички writers трябва да поддържат общия root protocol](VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [Whole-transaction retry](VM-07-VERSIONLESS-LOCKING-AND-RETRY.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.

## Version-guarded bulk synchronization

[VM-24 advanced bulk import](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) uses source revision as full-state policy, rejects conflicting same-current revision under cooperating owner lock, and applies receipt with target changes in one transaction. Source revision is not automatically equivalent to ORM @Version; choose and maintain both contracts where needed. PG17 tests, Oracle manual-only.
