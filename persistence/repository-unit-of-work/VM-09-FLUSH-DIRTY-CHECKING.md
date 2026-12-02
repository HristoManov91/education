# VM-09 — Dirty checking, flush modes, write-behind и action queue

### Бърза справка: PostgreSQL и Oracle

Flush не е commit и на двете бази. При PostgreSQL failed statement в explicit TX води до 25P02 до rollback/savepoint; Oracle ordinary statement failure може да остави предишни DML uncommitted. Hibernate flush failure/rollback-only и deferred constraints са отделни от engine error state. След неуспешен business flush rollback и нов persistence context, не продължавай само защото Oracle позволява следващ SQL.

[Подробно сравнение, примери и доказателства](../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure) · [Индекс по DB теми](../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Входен казус

Business service изпълнява `order.markPaid()` без `save`. Същата транзакция прави JPQL scalar query за статуса; Hibernate връща `PAID`. После възниква exception — въпреки че сме видели SQL UPDATE в логовете, DB status след rollback е `NEW`.

Трябва да различаваме **in-memory managed state**, **flush на SQL statements** и **commit на транзакцията**.

## Mental model

`managed state changes → dirty checking → Hibernate ActionQueue → SQL at flush → DB transaction COMMIT or ROLLBACK`.

`flush()` НЕ е commit, не „заключва“ автоматично всички бизнес стойности и не е заместител на изолация/версиониране. Hibernate обикновено прилага write-behind и може да групира INSERT/UPDATE; изпълнението не следва непременно реда на Java `persist/remove` извикванията.

## Съществените flush режими

| Режим | Практически contract | Риск |
|---|---|---|
| JPA `AUTO` | Provider осигурява видимост за релевантни заявки в текущия persistence context; Hibernate обичайно flush-ва на commit и преди overlapping JPQL queries | Допълнителни SQL flush по средата на transaction |
| JPA `COMMIT` | Provider може да отложи flush до commit; видимостта на pending changes за междинни заявки е provider-specific | Query може да не види очакваното in-memory изменение |
| Hibernate `ALWAYS` | Flush преди query | Повече SQL/overhead |
| Hibernate `MANUAL` | Caller решава кога да flush-не | Риск от незаписани промени; не настройвай без ownership contract |

Някои native queries също могат да предизвикат flush. Точният trigger зависи от EntityManager/Session API, query spaces, provider, flush mode и version; не обобщавай от един тест за всички queries.

## Bad → root cause → good

**Bad:** да извикаш `entityManager.flush()` след всяка setters операция „за сигурност“; или да приемеш, че извършен SQL UPDATE означава persisted success след rollback.

**Good:** използвай контролирана transaction boundary, разчитай на `AUTO` по подразбиране, извиквай explicit `flush` когато е нужно ранно DB constraint validation или последващ SQL depend-ва от предишни операции, и винаги осмисляй rollback.

Съществуващият [markPaidFlushThenFail](src/main/java/bg/hristomanov/education/uow/service/PersistenceContextProbeService.java) + [тест](src/test/java/bg/hristomanov/education/uow/RepositoryUnitOfWorkTest.java) доказват rollback след flush. Новият [autoFlushBeforeOverlappingScalarQuery](src/main/java/bg/hristomanov/education/uow/service/PersistenceContextProbeService.java) прави JPQL scalar query в същата table след in-memory status change; [тестът](src/test/java/bg/hristomanov/education/uow/VladPersistenceLifecycleTest.java) доказва, че заявката вижда новия статус.

**Action queue caution:** Hibernate [official flush ordering](https://docs.hibernate.org/orm/7.1/userguide/html_single/#flushing-flush-order) описва orphan removals, inserts, updates, collections и deletes. Основните тестове проверяват business-visible semantics; AH1 по-долу добавя targeted proof за обикновените insert/delete actions, не за всяка вътрешна фаза. Ако зависим от конкретен SQL ordering в production, създаваме отделен targeted StatementInspector/DB test и фиксираме Hibernate версията.

## Decision contract

| Въпрос | Решение |
|---|---|
| Проблем | Неразбиране на persistence context flush и DB commit |
| Кога explicit flush | Ранен constraint check или необходим междинен DB-visible state в същата transaction |
| Кога НЕ | След всеки entity setter; „за всеки случай“ |
| Печалба | Управляван synchronization point |
| Загуба | Допълнителен I/O, constraint failures по-рано, по-трудно batching |
| Алтернатива | Остави default `AUTO` + commit; раздели неподходящо дълга transaction |
| Доказателство | [VladPersistenceLifecycleTest](src/test/java/bg/hristomanov/education/uow/VladPersistenceLifecycleTest.java), [RepositoryUnitOfWorkTest](src/test/java/bg/hristomanov/education/uow/RepositoryUnitOfWorkTest.java) |

## Review checklist

Кога точно започва DB transaction? Dirty checking enabled ли е? JPQL overlap trigger-ва ли flush? Кои SQL statements се изпълняват преди commit? Има ли версия/locking за конкурентни writes? При exception rollback-ва ли се целият Unit of Work?

### Оригинални източници

- Vlad — [Flush Strategies](https://vladmihalcea.com/a-beginners-guide-to-jpahibernate-flush-strategies/), [AUTO flush](https://vladmihalcea.com/how-does-the-auto-flush-work-in-jpa-and-hibernate/).
- [Hibernate ORM 7.1: Flushing](https://docs.hibernate.org/orm/7.1/userguide/html_single/#flushing).
- [Jakarta Persistence 3.2 EntityManager](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager).

## Практическо надграждане — Advanced Performance

[Bytecode enhancement and inline dirty tracking](../hibernate-performance/docs/VM-09-BYTECODE-ENHANCEMENT.md) — актуални Hibernate 7.4 примери, H2/PG test contracts, Oracle19c сравнение и граници на доказателството.


## AH1 — ActionQueue и query-local flush: конкретно доказателство

### 1. DELETE преди INSERT в Java не гарантира същия SQL ред

Казус: заменяме registry row с нов PK, но същия уникален business code. Извикваме remove(old), persist(new) и flush. Hibernate ActionQueue обичайно изпълнява обикновените entity inserts преди entity deletes, затова immediate UNIQUE може да отхвърли INSERT. Orphan removal има отделна фаза; не обобщавай за всеки DELETE, IDENTITY insert, cascade или batching.

~~~mermaid
flowchart TD
  A["remove(old), persist(new)"] --> B["One flush: queued insert first"]
  B --> C["UNIQUE violation"]
  C --> D["Rollback: old row survives"]
  A --> E["Alternative: update original row"]
  A --> F["If truly new identity: remove + flush"]
  F --> G["persist(new) + flush"]
  G --> H["Commit or rollback the whole unit"]
~~~

[MappingAuditContract](../hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) actionQueueCanInsertBeforeDeleteAndExplicitFlushChangesBoundary uses the existing RegistryItem UNIQUE mapping without dependent FK rows. It checks attempted INSERT before DELETE, failure and rollback, then ordinary update without INSERT/DELETE, then explicit intermediate flush and actual DELETE → INSERT with new PK. Same test runs H2/PG17; CI pending. StatementInspector observes submitted SQL, not commit success. Do not fix by globally sorting inserts, disabling constraints, or relying on a different implicit flush. Prefer in-place update when identity is unchanged; if replacement is required, review all FK dependencies, cascades, audit and uniqueness.

PostgreSQL17 immediate UNIQUE rejects with 23505; Oracle19c ORA-00001. PG failed statement aborts current transaction until rollback/savepoint, Oracle can reject only the statement, but ORM failure still requires rollback of the business unit and a fresh context. Deferrable uniqueness has different timing and trade-offs; existing [integrity lab](../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) covers it. [Oracle manual SQL](../hibernate-performance/VM-10-ORACLE-DELETE-EXERCISES.md) demonstrates expected DML and rollback, not Oracle Hibernate execution.

Sources: [Vlad flush operation order](https://vladmihalcea.com/hibernate-facts-knowing-flush-operations-order-matters/), [Hibernate 7.4 flush ordering](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-flush-order). Documented ActionQueue order is an internal provider contract; test only asserts the relevant ordinary insert/delete pair, not every phase.

### 2. Flush mode belongs to a scope: session vs query

The native SQL string does not carry the same mapping metadata as HQL/JPQL. In native-bootstrap Session, declare relevant entity/query spaces via addSynchronizedEntityClass or addSynchronizedQuerySpace. This lets AUTO decide whether pending DML overlaps. Include all affected spaces (e.g. views, triggers or other dependencies); do not assume arbitrary SQL is fully parsed for this purpose. JPA AUTO is a visibility guarantee for relevant managed changes, not a guarantee of an unconditional SQL flush before every query.

~~~java
Long count = session.createNativeQuery(sql, Long.class)
        .addSynchronizedEntityClass(RegistryItem.class)
        .setQueryFlushMode(QueryFlushMode.FLUSH)
        .getSingleResult();
~~~

| API/version | Meaning |
| --- | --- |
| Historical Hibernate 5/6 | query-level setHibernateFlushMode or setFlushMode override; verify native vs JPA bootstrap and query synchronization. |
| JPA 3.2 | FlushModeType.AUTO / COMMIT; COMMIT query visibility is not guaranteed. Portable explicit flush() if DB read depends on pending change. |
| Hibernate 7.0+ | org.hibernate.query.QueryFlushMode DEFAULT, FLUSH, NO_FLUSH; query override does not permanently change session mode. |
| Hibernate 7.4 documentation | Hibernate QueryFlushMode remains available; later 7.4 Javadocs mark it deprecated for eventual Jakarta Persistence 4.0 equivalent. Do not import a future JPA API into the current 3.2 stack. |

[QueryFlushMode Javadocs](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/QueryFlushMode.html), [CommonQueryContract](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/CommonQueryContract.html), [Vlad override](https://vladmihalcea.com/override-hibernate-default-session-flushmode/), [JPA vs Hibernate AUTO](https://vladmihalcea.com/how-do-jpa-and-hibernate-define-the-auto-flush-mode/), [AUTO query spaces](https://vladmihalcea.com/how-does-the-auto-flush-work-in-jpa-and-hibernate/).

[MappingAuditContract](../hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) queryFlushOverrideIsLocalAndSynchronizedNativeQuerySeesPendingInsert: synchronized native query with NO_FLUSH reads 0, subsequent default AUTO reads 1 and executes pending INSERT; COMMIT query reads 0, FLUSH override reads 1; session modes remain unchanged. JDBC count through doWork/doReturningWork is an observation without ORM auto-flush. No global setting change, JPA bootstrap matrix or unsynchronized-native guarantee. Test targets actual Hibernate 7.4/H2/PG17 fixture, CI pending. Oracle SQL/driver/error semantics require actual environment; query flush scope is provider-level, not a different SQL isolation level.

### 3. Dirty checking internals — avoid duplicate implementation

[Dirty checking mechanism](https://vladmihalcea.com/the-anatomy-of-hibernate-dirty-checking/) contrasts snapshots and instrumentation. [Custom dirtiness strategy](https://vladmihalcea.com/how-to-customize-hibernate-dirty-checking-mechanism/) demonstrates manual tracking and CustomEntityDirtinessStrategy; its historical sample deliberately misses revert-to-original semantics. Do not install a global custom tracker just to avoid comparisons. A false clean result can lose an update; mutable values, collections, merge/refresh/reset, version predicates and rollback need evidence. Prefer current [bytecode enhancement tests](../hibernate-performance/docs/VM-09-BYTECODE-ENHANCEMENT.md) and [mutable UserType](../hibernate-performance/docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md). No new custom SPI runtime or performance claim. [7.4 CustomEntityDirtinessStrategy](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/CustomEntityDirtinessStrategy.html).
