# VM-07 — JPA lock modes, aggregate versioning and consistency (P1)

> [Основи на locking](../../../database/transaction-labs/docs/VM-07-LOCKING.md) · [Isolation и MVCC](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#isolation) · [DB index](../../../database/README.md). Java 25 / Hibernate 7.4 / Jakarta Persistence 3.2. [Model](../src/main/java/bg/hristomanov/education/lockaudit/LockingExamples.java), [H2/PG contract](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java). Oracle 19c manual-only. This extension adapts public Vlad locking articles to current API; examples and test schedules are our own.

## Бърза справка

**Версията е защита на конкретен entity, не автоматично на целия агрегат.** За общ бизнес инвариант всички writers трябва да координират промените през един и същ root. OPTIMISTIC проверява прочетената версия; FORCE_INCREMENT добавя принудителна промяна на версията; PESSIMISTIC заключва редове за конкуриращи се промени. Обикновеният MVCC SELECT не е блокиран непременно. При Oracle PESSIMISTIC_READ може да стане FOR UPDATE, за разлика от PostgreSQL FOR SHARE. [Сравнение на базите](#5-postgresql-17--oracle-19c).

## 1. Production case — @Version is not an aggregate lock

Budget capacity = 100. Two independent lines have 40 units each, total 80. Two writers both see room for 20 more units, each changes a different line to 60. Each line has its own @Version. Neither row has a competing writer, so both versions can pass and total becomes 120. The root has a version, but is not changed automatically when a child scalar changes. Entity-level consistency is not aggregate-level consistency.

```mermaid
sequenceDiagram
    participant A as Transaction A
    participant DB as Root v0; lines 40,40
    participant B as Transaction B
    A->>DB: read root v0 and total 80
    B->>DB: read root v0 and total 80
    B->>DB: update line B to 60; commit
    A->>DB: update line A to 60; commit
    Note over DB: total 120 > capacity 100; root still v0
```

JPA versioned state includes persistent nonrelationship state and owned relationships; unowned relationships are not included. Do not equate an inverse collection mapping with automatic propagation of every scalar/association change in child entities. Our child holds the owning ManyToOne and root has no collection field, deliberately isolating the invariant. The broken scenario is a cross-row write skew at READ COMMITTED, not two stale writes to the same row. The same issue is relevant even if every entity is versioned.

## 2. JPA lock-mode mental model

| JPA LockModeType | Requested behavior | Version behavior and timing |
| --- | --- | --- |
| NONE | no explicit lock; normal ORM behavior | dirty versioned UPDATE/DELETE still checks expected version |
| OPTIMISTIC (READ alias) | validate even when entity is unchanged | version check before successful completion; no requested forced bump |
| OPTIMISTIC_FORCE_INCREMENT (WRITE alias) | validate and force a root/entity revision | version increment even without scalar changes; Hibernate 7.4 defers to transaction completion |
| PESSIMISTIC_READ | database lock protecting selected rows against writers | version checks on versioned entities; may use stronger write lock if shared lock unavailable |
| PESSIMISTIC_WRITE | database lock serializing competing writers/locking reads | versioned updates still checked; no forced bump simply for an unchanged read in our Hibernate fixture |
| PESSIMISTIC_FORCE_INCREMENT | exclusive protection plus forced revision | Hibernate 7.4 immediately issues version UPDATE; requires supported versioned mapping |

Use descriptive JPA names rather than READ/WRITE aliases. Native Hibernate LockMode.READ and LockMode.WRITE mean different things. Do not copy historical LockMode.UPGRADE/FORCE or javax.persistence imports. Use actual lock mode at load or lock a managed entity in an active transaction. Requested lock on an already-managed instance need not reload all attributes. If fresh state is required, use a fresh context/explicit refresh and appropriate lock order. Ordinary consistent SELECT can proceed while rows are locked in PostgreSQL/Oracle; the lock modes are not mutexes around every database read or Java object.

```java
var root = entityManager.find(Budget.class, id, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
// Or entityManager.lock(managedRoot, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
```

An explicit OPTIMISTIC read checks a version even when no dirty UPDATE of that entity occurs. It is not a physical read lock or a proof of global serializability. A historical article illustrates the interval between a version SELECT and commit; we do not reproduce its old interceptor/sleep schedule. If a business decision requires exclusion of concurrent writers through the boundary, use agreed locking or atomic conditional DML rather than rely on a separate check. An exclusive force increment checks and modifies the same versioned row, linking the revision to conflicting DML.

### Timing matters (Hibernate 7.4, not a portable flush-timing promise)

```mermaid
flowchart LR
  A["OPTIMISTIC_FORCE_INCREMENT"] --> B["work; root bump deferred"] --> C["version-checked UPDATE near commit"]
  D["PESSIMISTIC_FORCE_INCREMENT"] --> E["version-checked UPDATE now"] --> F["work; lock held until commit or rollback"]
```

Pessimistic force increment can still wait for a competing writer; "early" does not guarantee NOWAIT. A failed or rolled-back transaction does not persist the version bump. Repeated lock requests are not an application counter; a weaker request can be ignored if a stronger mode is already held (in particular OPTIMISTIC_FORCE_INCREMENT after a pessimistic lock in Hibernate 7.4). If a physical root lock and forced revision are required, choose the correct initial protocol, not arbitrary mixing of lock modes. Generated/trigger version mappings require separate force-increment support tests.

## 3. Protect the aggregate explicitly

Acquire/capture root coordination **before reading protected state**, using a fresh persistence context and suitable fetch plan. All participating commands (create/update/delete/move child, bulk operations and external writers) must follow the same root protocol. For example:
```java
@Transactional
public void allocateMore(long rootId, long lineId, int increment) {
    var root = em.find(Budget.class, rootId, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    // read total; verify membership, capacity and positive increment
    // change the managed line; commit must succeed before returning success
}
```
This is an illustrative service boundary; the exact runnable contract is [here](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java). With two root writers starting at v0, one commits child and root v1. The other may flush its own independent child, but root CAS fails at commit and the entire losing transaction rolls back. The root version and all child writes must be in the same DB transaction. A retry rereads the new total and re-evaluates capacity; it must not blindly add 20 again.

```mermaid
sequenceDiagram
    participant A as A: root v0, total 80
    participant DB
    participant B as B: root v0, total 80
    B->>DB: line B=60; root v0 → v1; commit
    A->>DB: line A=60; flush
    A->>DB: root UPDATE WHERE version=0
    DB-->>A: 0 rows; optimistic conflict
    A->>DB: ROLLBACK child write
    Note over DB: total 100; root v1
```

**Alternative pessimistic protocol:** acquire root PESSIMISTIC_WRITE (or PESSIMISTIC_FORCE_INCREMENT when advancing root version is required) before reading protected child rows, validate and write, release at transaction end. A participating reader that needs exclusion acquires root shared/write protection before reading. Two-root operations must acquire roots in stable ID order to reduce deadlocks. No root lock automatically blocks independent child updates by a writer that ignores protocol. JPA lock scope NORMAL covers the entity row(s); EXTENDED can include owned join/collection-table rows, not automatically referenced entity state or every future matching row. Phantoms remain possible; Hibernate cascade LOCK is provider-specific, not a portable aggregate-lock shortcut. An EAGER or follow-on locking query may read protected state before obtaining intended root lock; verify emitted SQL/ordering.

Historical Vlad parent-version article uses Hibernate event listener SPI to bump root on child change. We deliberately use an explicit command protocol instead of copying old listener internals. Listener-based automation is possible but requires lifecycle, delete/insert, bulk/native DML bypass, flush reentrancy, duplicate scheduling and upgrade review. See [Entity identity/associations](VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md).

## 4. Spring Data repository

[LockedBudgetRepository](../src/main/java/bg/hristomanov/education/lockaudit/LockedBudgetRepository.java):
```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select b from LockAuditRoot b where b.id=:id")
Budget findForWrite(@Param("id") long id);
```
Lock annotation configures query, not transaction lifetime. Put acquire → validate → mutation → commit inside one service transaction; no independent repository transaction that releases lock before validation. Avoid applying locks indiscriminately to all findById/findAll. No readOnly hint when expecting forced UPDATE; verify actual transaction enforcement. The test uses actual JpaRepositoryFactory with explicit Session transaction; it is not a Spring AOP integration claim. See existing [Spring propagation lab](../../repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md).

## 5. PostgreSQL 17 ↔ Oracle 19c

| Request / behavior | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Shared row lock (Hibernate) | FOR SHARE; multiple compatible locking readers | no FOR SHARE row syntax; dialect may use stronger FOR UPDATE for PESSIMISTIC_READ |
| Exclusive lock | FOR UPDATE or dialect-selected row lock strength | FOR UPDATE [OF column] |
| Ordinary SELECT | MVCC consistent read; not blocked simply by row UPDATE lock | undo-based consistent read; not blocked simply by row UPDATE lock |
| Fail fast/wait | NOWAIT (55P03), lock_timeout setting, SKIP LOCKED | NOWAIT (ORA-00054), WAIT n seconds (timeout can be ORA-30006), SKIP LOCKED |
| Forced revision | version-checked UPDATE and row count | same logical conditional UPDATE; BIGINT vs NUMBER and JDBC mapping |
| Lock/query restrictions | specific JOIN, aggregation, distinct and locking restrictions | row_limiting_clause cannot combine with FOR UPDATE in 19c; additional view/aggregation restrictions; follow-on locking may be needed |
| Failure recovery | ordinary failed SQL aborts explicit TX; deadlock 40P01, serialization 40001 | statement-level rollback common; deadlock ORA-00060, serialization ORA-08177; rollback whole failed business unit |

JPA timeout hint jakarta.persistence.lock.timeout is in milliseconds; not a hard portable guarantee. Hibernate 7.4 native API also offers timeout options; verify exact dialect, SQL and actual wait behavior (row NOWAIT not universal guarantee against table-level waits). SKIP LOCKED for queues, not correctness of a complete report. No claim that all lock modes have identical Oracle throughput. For manual Oracle, run [setup + two-session exercises](../../../database/transaction-labs/ORACLE-JPA-LOCKING-EXERCISES.md), verify actual generated SQL and session/driver in disposable schema. [PG/Oracle transaction comparison](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#locking).

## 6. Decision contract and evidence

| Technique | When | When NOT / trade-off |
| --- | --- | --- |
| Normal @Version | single-entity edits or stale client version | cross-row aggregate without explicit owner; conflict handling |
| OPTIMISTIC | read dependency must validate version | not physical exclusion or replacement for isolation |
| OPTIMISTIC_FORCE_INCREMENT | lower contention, shared aggregate root version | hot root causes false conflicts/retries across independent children |
| PESSIMISTIC_WRITE / FORCE_INCREMENT | high conflict cost, short critical section | long HTTP/I/O or user interaction; blocking, deadlock, pool pressure |
| Atomic conditional root UPDATE | invariant expressible on one owner row | extra state/migration; all writers must coordinate |
| DB constraints / isolation | invariant expressible declaratively or appropriate serializable strategy | constraints cannot encode arbitrary aggregate sum; PG SSI ≠ Oracle SERIALIZABLE |

[Shared contract](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java) asserts normal vs OPTIMISTIC read, deferred vs immediate increment and rollback, broken 120 total vs protected 100 total, loser child rolled back and Spring Data lock metadata. [PG-only test](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedLockingIT.java) holds actual JPA PESSIMISTIC_READ/WRITE in A, independent JDBC B ordinary SELECT succeeds for both; shared locking read is compatible only with shared A, exclusive NOWAIT fails 55P03. Statement timeouts and explicit rollback, no sleeps. H2 + PG intended CI; no Oracle runtime or timings.

Sources (inspected selected sections; older API examples adapted):
- [Vlad optimistic vs pessimistic, 2021-03-24](https://vladmihalcea.com/optimistic-vs-pessimistic-locking/) (decision trade-offs; the current MVCC/isolation contract comes from engine docs).
- [Vlad beginner guide, 2015-01-12](https://vladmihalcea.com/a-beginners-guide-to-java-persistence-locking/), [OPTIMISTIC, 2015-01-26](https://vladmihalcea.com/hibernate-locking-patterns-how-does-optimistic-lock-mode-work/), [optimistic race and pessimistic protection, 2015-02-03](https://vladmihalcea.com/how-to-fix-optimistic-locking-race-conditions-with-pessimistic-locking/).
- [OPTIMISTIC_FORCE_INCREMENT, 2015-02-09](https://vladmihalcea.com/hibernate-locking-patterns-how-does-optimistic_force_increment-lock-mode-work/), [PESSIMISTIC_FORCE_INCREMENT, 2015-02-16](https://vladmihalcea.com/hibernate-locking-patterns-how-does-pessimistic_force_increment-lock-mode-work/), [pessimistic read/write, 2015-02-24](https://vladmihalcea.com/hibernate-locking-patterns-how-do-pessimistic_read-and-pessimistic_write-work/), [parent version, 2016-08-30](https://vladmihalcea.com/how-to-increment-the-parent-entity-version-whenever-a-child-entity-gets-modified-with-jpa-and-hibernate/), [Spring Data locking, 2022-11-08](https://vladmihalcea.com/spring-data-jpa-locking/).
- [Jakarta Persistence 3.2, sections 3.5.1–3.5.4](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [Hibernate 7.4 LockMode](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/LockMode.html), [Session](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html), [Spring Data locking](https://docs.spring.io/spring-data/jpa/reference/jpa/locking.html), [PG17 explicit locks](https://www.postgresql.org/docs/17/explicit-locking.html), [Oracle19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html), [concurrency and consistency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html).

## AI2b — Collection ownership and lock scope

The historical [collection versioning article (2014)](https://vladmihalcea.com/hibernate-collections-optimistic-locking/) compares owning and inverse collections. Our new fixture isolates an owned value collection and a mappedBy entity collection on the same versioned owner without altering the earlier Budget model. JPA 3.2 includes persistent nonrelationship state and relationships owned by the entity in optimistic checks; unowned relationships are outside that automatic version contract.

| Committed action in the isolated fixture | Owner revision | Child revision |
| --- | --- | --- |
| Insert owner | 0 | absent |
| Add one owned ElementCollection value | 1 | absent |
| Add child through both sides of inverse OneToMany / owning ManyToOne | 1 | 0 |
| Change child label | 1 | 1 |
| Remove owned value | 2 | 1 |

The shared test flushes each modification and reloads in independent transactions. The distinction is ownership, not whether Java exposes a List or Set. Adding a child with its own FK does not in itself version the inverse parent in this mapping; cascade PERSIST and orphanRemoval concern lifecycle, not aggregate consistency. Even an owning relationship version increment is not a guarantee that every later scalar modification to a referenced entity increments the owner. For a cross-row invariant all writers still need a shared root protocol or an atomic database invariant. Avoid changing a mapping solely to cause a version bump without considering its SQL and lifecycle costs.

### Pessimistic scope versus historical cascade LOCK

The [2015 CascadeType.LOCK article](https://vladmihalcea.com/hibernate-cascadetype-lock-gotchas/) illustrates older native Hibernate behavior, including reattachment. Standard JPA CascadeType has no LOCK operation, so do not equate JPA cascade ALL with recursive database locks. Hibernate's native org.hibernate.annotations.CascadeType.LOCK still appears in the 7.4 API but the enum is deprecated for removal since 7. Use explicit supported locking APIs on managed entities; no reproduction of historical detached lock/reattach calls. JPA PessimisticLockScope.NORMAL locks entity-state rows; EXTENDED additionally requests owned join/collection-table rows, not state rows of referenced entities, and does not prevent all phantoms. See [JPA 3.2 §3.5.2–3.5.4](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) and [Hibernate 7.4 CascadeType](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/CascadeType.html). These are API/spec boundaries, not a new cascade/EXTENDED runtime test.

### PostgreSQL 17 ↔ Oracle 19c (manual)

Versioned owner update is a compare-and-set on the row in either database. PG17 maps a signed long naturally to BIGINT; Oracle19c can use a reviewed NUMBER precision with a range constraint if needed. Physical locks, FK index and join/collection DML differ; measure emitted statements and actual lock compatibility. Oracle has no PostgreSQL FOR SHARE row syntax; do not infer which rows are locked from an annotation alone. In a disposable Oracle schema repeat owned-value addition/removal and inverse child insert/update with the same model, inspect owner/child versions after each commit and capture SQL. Test explicit lock scope separately on the actual Oracle dialect; no Oracle runtime claim. [H2/PG contract](../src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java); new methods await CI.
