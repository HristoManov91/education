# VM-06 — ACID, MVCC, READ COMMITTED, REPEATABLE READ

### Бърза справка: PostgreSQL и Oracle

И двете по подразбиране са READ COMMITTED със statement snapshot. PG17 REPEATABLE READ използва snapshot isolation, SERIALIZABLE добавя SSI и 40001. Oracle 19c няма отделно REPEATABLE READ, SERIALIZABLE/READ ONLY осигуряват transaction-consistent view; Oracle SERIALIZABLE не е PG SSI и ORA-08177 не гарантира същата защита от cross-row write skew. Oracle използва undo/SCN (ORA-01555 при недостиг на история), PG heap versions/vacuum. При сложен инвариант използвай explicit shared owner/atomic DML или доказана isolation policy. В сравнителния урок има и read/rollback/locking manual exercises.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-TRANSACTIONS.md#isolation) · [Индекс по DB теми](../../README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Production incident

В една business operation четем складовата наличност на два пъти; друг request я променя между тях. Първото четене връща 10, второто 12. Има ли bug? **Зависи каква isolation contract обещава операцията.**

## Обяснение

**ACID**: atomicity (всичко/нищо), consistency (инварианти в рамките на transaction/constraints), isolation (какво виждаме под concurrency), durability (committed data survives failures според DB гаранциите). Не бъркай DB \`consistency\` с автоматично коректна application business rule.

**MVCC (multi-version concurrency control):** PostgreSQL държи версии на редовете, така че readers и writers често не се блокират взаимно. Това не отменя row-level locking при UPDATE/SELECT FOR UPDATE. **2PL** (two-phase locking) е различен concurrency mechanism; различните DB системи комбинират MVCC и locks по различен начин.

| PostgreSQL 17 isolation | Какво вижда повторен SELECT |
|---|---|
| READ UNCOMMITTED | PostgreSQL реално го третира като READ COMMITTED |
| READ COMMITTED (default) | Нов snapshot **за всеки statement**; 10, после 12 е възможно |
| REPEATABLE READ | Стабилен snapshot от първия non-transaction-control statement; 10, после 10; **PostgreSQL** предотвратява и някои аномалии над SQL standard minimum |
| SERIALIZABLE | Целта е еквивалентен serial outcome; при конфликт може да има SQLSTATE **40001** и трябва retry на **цялата** транзакция |

## Bad: приемаме, че @Transactional означава repeatable reads

```java
@Transactional
public int compareTwice(long id) {
    int before = dao.read(id);
    // different request may commit right here
    return dao.read(id); // not necessarily 'before' on READ COMMITTED
}
```

Spring `@Transactional` задава boundary; isolation по подразбиране може да следва database default. Hibernate first-level cache може да върне същата вече управлявана entity в един persistence context, но това **не доказва** DB-level repeatable read за всички SQL/projections.

## Good: избираме семантика според операцията

- За независим read-only list/report: READ COMMITTED често е достатъчен.
- За consistency-heavy multi-statement invariant може да са нужни explicit locks или SERIALIZABLE с **whole-transaction retries**.
- За row-level lost update предпочети версиониране (`@Version` / conditional UPDATE) или атомарно `UPDATE quantity=quantity+1` според use case.
- Не настройвай глобално SERIALIZABLE без измерване на abort/retry rates и lock contention.

## Как го доказваме

[PostgresTransactionLabIT](../src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java) съдържа реални 2-connection сценарии:
- uncommitted UPDATE е невидим; след rollback данните остават непроменени;
- READ COMMITTED → 10, после 12;
- REPEATABLE READ → 10, после 10 в първата транзакция; нова транзакция → 12.
Няма H2-only изводи за MVCC.

## Decision contract

| Въпрос | Отговор |
|---|---|
| Какво решава | Правилен избор на видимост, атомарност и retry policy |
| Кога | При транзакции с няколко SELECT/DML, concurrency, бизнес инварианти |
| Кога НЕ | Не използвай SERIALIZABLE за всяка CRUD операция без нужда |
| Печелим | Изричен correctness contract, по-малко implicit предположения |
| Губим | По-дълъг snapshot/locks, serialization failures, retry complexity |
| Алтернатива | Една атомарна SQL операция или optimistic locking вместо широк serializable workflow |
| Доказателство | 3 [PostgreSQL IT сценария](../src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java) |

## Oracle разлика

Oracle **не** предлага напълно идентична на PostgreSQL `REPEATABLE READ` isolation настройка; налични са `READ COMMITTED` и `SERIALIZABLE` (вкл. `READ ONLY` transaction), с Oracle-specific semantics. Не копирай без промяна `Connection.TRANSACTION_REPEATABLE_READ` като production Oracle solution. За Oracle поведението използвай реален Oracle instance, а не H2/PG тест.

## Оригинални източници

- [PostgreSQL 17: Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html).
- [PostgreSQL 17: Serialization Failure Handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html).
- [Vlad: Optimistic locking](https://vladmihalcea.com/optimistic-locking-version-property-jpa-hibernate/).
- [Oracle 19c: Data Concurrency and Consistency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html).


Продължение: [Write skew and trigger consistency](../../sql-labs/docs/VM-06-WRITE-SKEW-TRIGGERS.md) — #116, explicit evidence and limitations.

## Cross-row invariant с JPA aggregate root

[Две версиирани child entities не гарантират общ бизнес лимит](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [Конфликти и whole-transaction retry](../../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.

## Transaction anomalies — practical PG17 / Oracle19c comparison

[VM-06/07 extension](VM-06-07-TRANSACTION-ANOMALIES.md): conditional debit, read skew/phantoms, error recovery and timestamp vs numeric versions. Seven PG17 integration tests; Oracle manual-only.

## Spring isolation requests versus actual database isolation

[VM-05/06/15](../../../persistence/hibernate-performance/docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) adds real PG17 checks that inner REQUIRED inherits outer READ COMMITTED despite declaring SERIALIZABLE; strict manager validation rejects the mismatch. Independent transaction isolation and pool reset are checked. Oracle19c isolation differences and JTA custom-isolation caveats are documented separately.

## AI2b — READ COMMITTED database snapshots versus the identity map

[Application-level repeatable reads (2014)](https://vladmihalcea.com/hibernate-application-level-repeatable-reads/) motivates the distinction between an entity instance and the current database result. The new shared test uses two overlapping sessions, explicit JDBC READ COMMITTED and disabled L2 cache. Session A loads Budget at label initial/v0. Session B commits winner/v1. In A:

| Operation | Observed/required value in this fixture |
| --- | --- |
| find again | Same instance, initial/v0 |
| HQL entity query filtering label = winner | Row matches the new DB snapshot; returned instance is still initial/v0 |
| HQL scalar label projection | winner |
| refresh(managed) | Same instance, now winner/v1 |
| clear, then find | New instance |

A persistence context enforces object identity, not a shared snapshot of arbitrary predicates, aggregate/scalar results or collections. A refresh reloads data according to current database isolation and may overwrite pending local changes; clear detaches all entities, so use only at a deliberate boundary. Do not try to solve transaction isolation anomalies merely by keeping a long-lived session.

PostgreSQL 17 READ COMMITTED obtains a fresh snapshot for ordinary statements; its REPEATABLE READ uses a stable transaction snapshot and can fail on concurrent writes. Oracle19c READ COMMITTED provides statement-level consistency using undo; its transaction-level SERIALIZABLE/READ ONLY behavior is not a PostgreSQL REPEATABLE READ mapping. In a disposable Oracle schema reproduce the two-session schedule under actual READ COMMITTED and compare managed/scalar/refresh results; verify other isolation modes separately. PG17/H2 ORM test only; no Oracle execution. [PG17 isolation](https://www.postgresql.org/docs/17/transaction-iso.html) · [Oracle19c concurrency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html) · [shared test](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java).

### Consistency layers and learning decisions

[Data knowledge stack (2014)](https://vladmihalcea.com/the-data-knowledge-stack/) is a learning roadmap: relational constraints and SQL, vendor concurrency and execution behavior, transaction/ORM contracts, then framework/query APIs. We retain the existing module structure rather than adding a redundant roadmap course.

[Linearizability (2018)](https://vladmihalcea.com/linearizability/) illustrates a stale replica read after a completed write. Linearizability requires operations to behave as if they occurred atomically at a point within their invocation/response interval, respecting real-time order of nonoverlapping operations. Serializability concerns equivalent serial transaction histories; it does not by itself require real-time ordering (strict serializability adds this). Read-your-writes is narrower. Synchronous replication alone is insufficient to infer linearizable reads: acknowledgement level, replay, read routing, leadership/failover and quorum/read protocol matter. Existing [distributed SQL chapter](../../../system-design/08-DISTRIBUTED-SQL.md) and [routing lesson](../../../persistence/hibernate-performance/docs/VM-26-SPRING-READ-WRITE-ROUTING.md) cover these design boundaries; no new cluster runtime. Neither a Hibernate version nor an identity map is a distributed consistency protocol.
