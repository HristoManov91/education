# VM-08 — Managed, detached, merge и first-level cache

### Бърза справка: PostgreSQL и Oracle

Transient/managed/detached/removed и Identity Map са JPA/provider semantics, не database isolation. Oracle и PG могат да имат различен generated ID/type mapping и SQL timing; EntityManager може да скрие statement snapshot. При DB-specific error не приемай, че managed state е безопасно за reuse.

[Подробно сравнение, примери и доказателства](../hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#orm) · [Индекс по DB теми](../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Входен казус

Имаме `PurchaseOrder`, редактиран в request след като първата транзакция е приключила. Developer-ът сменя статуса на Java обекта и очаква Hibernate автоматично да го запише. Но обектът вече е **detached**, а dirty checking следи само **managed** entities в текущия persistence context.

## Mental model

`new/transient → persist() → managed → detach()/clear()/close() → detached`. Отделен `merge(detached)` **копира данните в managed entity** и връща **managed copy**; оригиналният argument остава detached. При `remove(managed)` entity влиза в removed state; SQL DELETE идва при flush.

Когато един `EntityManager` зареди един и същ ред два пъти, връща същата managed Java instance (Identity Map). Това **не е** гаранция за database-level `REPEATABLE READ` за всички нови scalar/native SQL queries.

## Bad → root cause

`detached.markPaid()` след `entityManager.clear()` променя само Java state; липсва контекст, който да следи dirty fields. Това е абсолютно валидно поведение и вече се доказва от [detachThenChange()](src/main/java/bg/hristomanov/education/uow/service/PersistenceContextProbeService.java) + [RepositoryUnitOfWorkTest](src/test/java/bg/hristomanov/education/uow/RepositoryUnitOfWorkTest.java).

## Good

[mergeDetachedChangeAndCheckIdentity()](src/main/java/bg/hristomanov/education/uow/service/PersistenceContextProbeService.java):

`EntityManager.detach(old) → old.markPaid() → managed = EntityManager.merge(old) → managed != old → EntityManager.contains(managed) → flush/commit`.

Ново [VladPersistenceLifecycleTest](src/test/java/bg/hristomanov/education/uow/VladPersistenceLifecycleTest.java) доказва copy identity и persisted `PAID`, с версия 1. Важно: `merge` не е удобен „update всичко“ инструмент без последствия — stale detached graph може да презапише актуално състояние. При конфликт `@Version` трябва да защити транзакцията. Предпочитай load + modify в една кратка transaction, ако е възможно.

## Decision contract

| Въпрос | Решение |
|---|---|
| Проблем | Промени върху detached entity не се записват; погрешни очаквания за `merge` |
| Кога да ползвам merge | Когато действително имам detached entity graph и съм проверил конкурентните версии |
| Кога НЕ | За managed entity, която Hibernate вече проследява; за patch/update с непълен и stale detached object |
| Печалба | Ясен entity lifecycle, възстановяване на detached state в managed копие |
| Загуба | Допълнителни SQL checks, cascade complexity, stale overwrites при неподходящ модел |
| Алтернатива | `EntityManager.find` + application patch на нужните полета в transaction |
| Доказателство | [Code](src/main/java/bg/hristomanov/education/uow/service/PersistenceContextProbeService.java) · [Tests](src/test/java/bg/hristomanov/education/uow/VladPersistenceLifecycleTest.java) |

## README → код

- [PurchaseOrder with @Version](src/main/java/bg/hristomanov/education/uow/domain/PurchaseOrder.java).
- [PersistenceContextProbeService](src/main/java/bg/hristomanov/education/uow/service/PersistenceContextProbeService.java).
- [Existing proof: identity and detached](src/test/java/bg/hristomanov/education/uow/RepositoryUnitOfWorkTest.java).
- [New merge proof](src/test/java/bg/hristomanov/education/uow/VladPersistenceLifecycleTest.java).

## Приключване на инцидента

Преди да питаш „трябва ли `save()`?“, отговори: кой е transaction boundary; обектът managed ли е; има ли optimistic conflict policy; нужно ли е merge, или просто load + modify? Няма универсален `repository.save(entity)` contract, който прави всеки detached object безопасен.

### Оригинални източници

- Vlad — [Entity State Transitions](https://vladmihalcea.com/a-beginners-guide-to-jpa-hibernate-entity-state-transitions/).
- Vlad — [First-level Cache](https://vladmihalcea.com/jpa-hibernate-first-level-cache/).
- [Jakarta Persistence 3.2 — EntityManager](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager).
- [Hibernate 7.1 User Guide](https://docs.hibernate.org/orm/7.1/userguide/html_single/).


## AH1 — version boundaries and safe lifecycle decisions

Първоначалните статии за first-level cache и lifecycle остават полезни за mental model, но не копирай историческите internal map полета. Persistence Context гарантира уникална managed entity identity за даден entity type/identifier; Hibernate вътрешно различава primary-key lookup и unique-key lookup. Това не е глобален cache по SQL table и PK (виж [same-table identity](../hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md)). Snapshot и entry metadata са част от lifecycle/dirty checking, не договор за thread safety. Не споделяй Session/EntityManager между concurrent workers.

| Версия / API | Практически избор |
| --- | --- |
| Hibernate 5 historical articles | save/update/saveOrUpdate могат да прикачат instance и да срещнат NonUniqueObjectException. Не са синоними на merge. |
| Hibernate 6.x | Legacy methods са deprecated. Използвай persist за нова entity и merge за detached state. |
| Hibernate 7.0+ | save, update и saveOrUpdate са премахнати. Session.load е премахнат в полза на getReference, Session.get е deprecated в полза на find. Използвай remove на managed entity, не исторически detached delete. |
| JPA 3.2 / текущ Hibernate 7.4 | merge връща managed instance; оригиналът не става managed. Не merge-вай механично непълен request DTO. |

[Hibernate 7.0 migration guide](https://docs.hibernate.org/orm/7.0/migration-guide/) описва removals. [Persist and merge](https://vladmihalcea.com/jpa-persist-and-merge/) и [historical native APIs](https://vladmihalcea.com/jpa-persist-merge-hibernate-save-update-saveorupdate/) се свързват със съществуващите lifecycle и repository design tests. При вече managed entity setter + dirty checking са достатъчни; Spring Data save може да извика merge без нужда. Assigned ID и nullable @Version влияят на isNew; виж [repository design](../hibernate-performance/docs/VM-16-REPOSITORY-DESIGN.md). Не приемай, че merge винаги издава SELECT или винаги обновява целия graph — зависи от състояние, fetch/cascade, mapping и version.

[Clone/duplicate article](https://vladmihalcea.com/clone-duplicate-entity-jpa-hibernate/) — ако бизнес операцията създава нов aggregate от стар, използвай explicit factory/copy constructor. Не копирай generated ID, version и audit metadata; реши кои owned children са нови, кои reference entities се споделят и кои history records се пропускат. Синхронизирай двете страни и приложи uniqueness/authorization policy. Не използвай detach + reset id или generic deep clone като универсален алгоритъм. Архитектурна бележка, не нов clone runtime proof.

За collections с explicit replacement command виж [VM-10 reconciliation](VM-10-MAPPINGS-CASCADE-ORPHAN.md#ah1--reconcile-на-managed-колекция-без-сляп-merge).

## AI2b — Entity identity is not database isolation

[VM-06 identity-map boundary](../../database/transaction-labs/docs/VM-06-MVCC-ISOLATION.md) adds an actual READ COMMITTED H2/PG contract: the same managed entity can retain a previous value even when an HQL predicate and scalar selection observe the new committed row. refresh explicitly reloads state; clear detaches everything and the next find returns a different instance. This is not a guarantee of transaction-wide repeatable reads, and refresh can discard local unflushed edits.

[VM-07 versioned detached merge](../hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) distinguishes rejection of a stale detached revision from historical versionless merge anomalies. The new shared test verifies whole-unit rollback of previously flushed unrelated DML and successful merge of a freshly reviewed revision. No automatic replay of stale user edits. Oracle manual-only.
