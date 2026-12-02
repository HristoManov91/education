# VM-14 — Hibernate JDBC batching, flush/clear и JPQL bulk DML

### Бърза справка: PostgreSQL и Oracle

Standard JDBC batch и flush/clear са общи. PostgreSQL reWriteBatchedInserts е pgJDBC настройка; Oracle JDBC използва стандартното batching, не този property. Oracle INSERT ALL е различна SQL операция, не автоматичен JDBC rewrite. Bulk DML/statement triggers, generated keys и BatchUpdateException counts трябва да се тестват на конкретния driver. След batch failure explicit rollback на цялата business unit.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#jdbc) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Production incident

Import job обработва 50 000 реда. Всяко `persist()` генерира собствен INSERT, persistence context расте и GC натоварването се увеличава. Developer задава `hibernate.jdbc.batch_size=10` и вижда по-малко `PreparedStatement` обекти, след което обявява „десет пъти по-бързо“.

**Не можем да заключим това без доказателство за действителното executeBatch и измерване на end-to-end latency.**

## Реалният механизъм

- Hibernate `persist` обикновено отлага entity INSERT до flush (ако ID generator го позволява).
- `hibernate.jdbc.batch_size=10` допуска групиране на съвместими JDBC operations.
- `hibernate.order_inserts=true` подрежда INSERT-и по entity/SQL shape и може да подобри групирането, но има CPU/ordering trade-off.
- Hibernate `SequenceEntry` има `@SequenceGenerator(allocationSize=20)`; `IdentityEntry` използва `IDENTITY` и не може да групира Hibernate entity INSERT със същия batching mechanism.

## Доказателство — не само статистики

[HibernatePerformanceTest](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) регистрира `SessionEventListener.jdbcExecuteBatchStart()` върху текущата Hibernate Session:

~~~java
session.addEventListeners(new SessionEventListener() {
    @Override public void jdbcExecuteBatchStart() {
        batchExecutions.incrementAndGet();
    }
});
~~~

При 23 `SequenceEntry` inserts очакваме повече от една реално изпълнена batch група. При 4 `IdentityEntry` inserts — **0 JDBC batch events**. [PG IT](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) доказва реални batch events и persisted 23 records върху PostgreSQL 17.

**Това измерва batch executions на Hibernate/session ниво, не задължително network round-trips на PostgreSQL драйвера.** `Statistics.getPrepareStatementCount()` сам по себе си не е batch counter. Не твърдим фиксирано ускорение.

## Flush/clear в дълъг import

~~~java
for (int i = 0; i < rows.size(); i++) {
    entityManager.persist(toEntity(rows.get(i)));
    if ((i + 1) % 10 == 0) {
        entityManager.flush();
        entityManager.clear();
    }
}
entityManager.flush();
~~~

Това намалява броя **managed** entities в паметта. Но `clear()` detach-ва всички — включително parent entities и pending relationships! Използвай целенасочено само при подходящ import workflow. [H2 test](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) доказва 53 записани реда и че първата entity вече не е managed след clear.

## Bulk UPDATE bypasses persistence context

~~~java
PerfOrder managed = em.find(PerfOrder.class, id); // total = 10
em.createQuery("update PerfOrder o set o.total = 990 where o.total = 10")
  .executeUpdate();
// managed.getTotal() все още връща 10!
em.clear();
PerfOrder fresh = em.find(PerfOrder.class, id); // total = 990
~~~

[PerfOrderReader.bulkSetTotal()](../src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) използва bind parameters; [negative/positive test](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) показва stale managed state преди `clear` и DB state след него.

**Внимание:** JPQL bulk updates не извършват стандартното per-entity dirty checking/cascades/entity callbacks/`@Version` update поведение. Ако трябва optimistic locking/version increment — implement-вай го изрично, иначе рискуваш lost updates. Това е особено важно при масови промени в production.

## Decision contract

| Въпрос | Кога/компромис |
|---|---|
| Проблем | INSERT overhead, голям persistence context, stale managed state от bulk DML |
| Кога batch | Много еднотипни INSERT/UPDATE при измерен bottleneck и съвместим ID generator |
| Кога НЕ | Единичен INSERT, разнородни SQL statements или business flow с identity-generation |
| Печалба | По-малко JDBC batch calls; по-нисък resource overhead в подходящи workloads |
| Загуба | Flush/clear complexity, DB-specific batch limits, ordering side effects, failure recovery |
| Алтернатива | JDBC batch API/driver-native bulk COPY, SQL upsert за специализирани задачи |
| Доказателство | Hibernate session batch listener + persisted rows + negative IDENTITY control |

## Изходен checklist

Измери броя `jdbcExecuteBatchStart`, batch utilization, rows, server CPU/IO, locked rows и wall-clock time; сравни със и без batching върху същата fixture, не в различни среди. При bulk DML реши изрично кога `flush/clear/refresh` и дали трябва versioning.

### Оригинални източници

- Vlad — [pooled-lo optimizer](https://vladmihalcea.com/hibernate-hidden-gem-the-pooled-lo-optimizer/); [Batch inserts with JPA/Hibernate](https://vladmihalcea.com/the-best-way-to-do-batch-processing-with-jpa-and-hibernate/).
- [Hibernate ORM 7.4 — Batch processing](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch).
- [Hibernate 7.4 SessionEventListener API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/SessionEventListener.html).


Продължение: [pgJDBC batch rewriting and server evidence](../../../database/sql-labs/docs/VM-14-JDBC-BATCH-REWRITE.md) — #116, explicit evidence and limitations.

## Практическо надграждане

[Static/dynamic UPDATE and version-based correctness](VM-14-DYNAMIC-UPDATE.md) — actual ORM test contracts, decision trade-offs and PostgreSQL/Oracle comparison.

## Практическо надграждане — Advanced Performance

[Bulk UPDATE optimistic locking](VM-14-BULK-OPTIMISTIC-LOCKING.md) — актуални Hibernate 7.4 примери, H2/PG test contracts, Oracle19c сравнение и граници на доказателството.

## Advanced bulk imports beyond ORM

[VM-14/23/24/25](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) compares actual PG COPY/ON CONFLICT/MERGE and Oracle standard JDBC batch/FORALL/SQL*Loader, explicit error policy, staging, versioned upsert and receipt. No new dependency or Oracle runtime claim. Native writes bypass ORM lifecycle/managed state; keep version and audit/invalidation policy.

## Modern stateless operations and the historical MySQL IDENTITY workaround

[Association lifecycle](VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) reviews the original MySQL batching approach, replaces internal generator/session techniques with current Hibernate 7.4 public API examples and tests stateless insertMultiple transaction semantics with assigned IDs. This is not new MySQL runtime or batch-count evidence; existing stateful batch instrumentation remains distinct. Includes ordered bulk delete and stale persistence-context example.

## AI2c — JDBC batch size, explicit stateless groups and failure diagnostics

### Three independent sizes

Choose separately: input/transaction chunk size (commit/rollback and restart), flush/clear interval (managed memory), and JDBC batch size (compatible parameter sets per batch). A flush is not a commit; clear discards managed state and must follow intentional flush when retaining changes. Poll bounded work, persist restart checkpoints atomically with chunk changes, bound parallel workers and external I/O. Use the existing [restartable import lab](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) rather than blindly copying the same numerical size into all three controls.

[Original batch design](https://vladmihalcea.com/scheduled-jobs-best-practices/) · [JPA batch processing](https://vladmihalcea.com/the-best-way-to-do-batch-processing-with-jpa-and-hibernate/) · [INSERT/UPDATE](https://vladmihalcea.com/how-to-batch-insert-and-update-statements-with-hibernate/) · [DELETE](https://vladmihalcea.com/how-to-batch-delete-statements-with-hibernate/). SQL shape, action order, FK constraints, ID generation and version predicates affect eligibility. order_inserts/order_updates can help compatible actions group, but do not change business dependency requirements. Do not equate executeBatch events with network round trips or full server-side multi-row statements. The existing association delete lab covers FK ordering; do not copy old manual collection-disassociation tricks indiscriminately.

### Per-session size (Hibernate 5.2+)

[Original article](https://vladmihalcea.com/how-to-customize-the-jdbc-batch-size-for-each-persistence-context-with-hibernate/). Hibernate supports session-local overrides without changing SessionFactory defaults:

```java
session.setJdbcBatchSize(3); // bounded fixture, not a production recommendation
// execute compatible writes and explicitly flush
```

The new [PerformanceAuditContract](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) compares size 0 and 3 on six assigned-ID versioned TaskRow entities for INSERT, UPDATE and DELETE, using local SessionEventListener.jdbcExecuteBatchStart instrumentation. Verify actual rows, version 1 after update and committed removal, zero events with disabled batching and positive events with enabled batching, plus unchanged defaults in another Session. Not a batch-size performance benchmark; entity actions and other SQL may split a batch.

### Stateless groups in Hibernate 7+

The [2024 stateless batching article](https://vladmihalcea.com/hibernate-statelesssession-jdbc-batching/) illustrates Hibernate 6 behavior. In 7.0 the factory hibernate.jdbc.batch_size no longer enables automatic stateless batching; explicitly call insertMultiple/updateMultiple/deleteMultiple (since 7.0, incubating in current API), or consciously set a session-local batch size, which delays synchronous operation semantics. Since 7.0 L2 cache participation also changed; no persistence context does not imply no L2. Use a transaction even with explicit groups. There is no automatic dirty checking or cascade: supply complete intended state, especially for update, and explicit dependent-row operations in valid order. Avoid mixing detached representations of the same identity.

The new [PG17 contract](../src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java) reuses the unversioned assigned-ID Hit model: insert three, update three, verify committed values, roll back explicit deleteMultiple then commit deletion and check counts in fresh transactions. No claims about versioned/stateless stale conflict, precise JDBC batch count or speed. The earlier [merge/update article](https://vladmihalcea.com/how-to-optimize-the-merge-operation-using-update-while-batching-with-jpa-and-hibernate/) recommends native Session.update reattachment to avoid a SELECT; that method was removed in Hibernate 7.0. Today use managed changes, explicit stateless writes with known state, or guarded bulk DML as appropriate; never blindly overwrite detached state to eliminate SELECTs. See [7.0 migration](https://docs.hibernate.org/orm/7.0/migration-guide/), [7.0 changes](https://docs.hibernate.org/orm/7.0/whats-new/) and [7.4 StatelessSession](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/StatelessSession.html).

### Diagnosing BatchUpdateException without claiming partial commit

The [original failed-batch article](https://vladmihalcea.com/how-to-find-which-statement-failed-in-a-jdbc-batch-update/) uses the length of getUpdateCounts for a driver that stops on failure. JDBC also permits continuing and returning a count for each submitted element. A nonnegative count is an affected-row count; SUCCESS_NO_INFO (-2) reports success without a count; EXECUTE_FAILED (-3) reports failure. Driver rewrite may group multiple inputs; a count vector is not a portable unique failed-row locator and does not establish durable commit.

The new [PG17 JDBC test](../src/test/java/bg/hristomanov/education/hperf/PostgresPerformanceAuditIT.java) uses a controlled duplicate assigned ID in a three-element batch with reWriteBatchedInserts false and true. Each transaction also executes a successful INSERT before the batch. Assert duplicate-key SQLSTATE 23505, valid JDBC count diagnostics, SQLSTATE 25P02 for subsequent SQL in the failed transaction, explicit rollback, and zero affected fixture rows from a new connection. No dependence on an exact driver count vector. In production record bounded input indices/stable operation IDs and statement/constraint/SQLSTATE/chained exception, not unredacted bind payloads. Retry only after rollback with a business-approved chunk/idempotency policy; isolate invalid inputs separately, never blindly retry a partially failed unit. [JDBC BatchUpdateException](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/BatchUpdateException.html) · [PG17 error codes](https://www.postgresql.org/docs/17/errcodes-appendix.html).

### PostgreSQL 17 ↔ Oracle 19c (manual)

PG reWriteBatchedInserts is a pgJDBC property and can change server statement shape/count diagnostics, not a portable Oracle setting. Oracle-specific proprietary update batching became a no-op in the 12.2 JDBC driver; use standard PreparedStatement.addBatch/executeBatch in 19c. Ordinary Oracle statement errors need not abort the entire transaction as PG does; earlier successful batch/DML may still be pending, so explicitly roll back the failed application unit and inspect committed state. Manual Oracle exercise: create a disposable test table in a separate setup transaction, insert one row, submit a duplicate-key batch using a real Oracle driver and autocommit disabled, capture counts/error chain (ORA-00001), rollback and verify zero rows independently; no assumed exact count vector. Compare physical lock/undo/redo and driver overhead under representative workload only. [Oracle19c JDBC batching](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/performance-extensions.html) · [Existing PG rewrite lab](../../../database/sql-labs/docs/VM-14-JDBC-BATCH-REWRITE.md). No Oracle/MySQL/SQL Server runtime or new dependency. New methods await CI.
