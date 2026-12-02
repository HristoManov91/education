# VM-10 — Association mappings, cascade, LAZY, orphanRemoval и equals/hashCode

### Бърза справка: PostgreSQL и Oracle

Owning side, cascade, orphanRemoval и equals/hashCode са JPA/Java principles. Oracle и PG schema/FK actions, NULL/unique semantics и generated SQL могат да се различават; Oracle 19c няма ON UPDATE CASCADE като PG. Не бъркай ORM cascade и DB referential action. Проверявай DDL, child indexes и actual delete/update на конкретна база.

[Подробно сравнение, примери и доказателства](../hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#orm) · [Индекс по DB теми](../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Реален казус

Order aggregate има списък с order lines. Developer добавя `@OneToMany` без `mappedBy` и Hibernate създава допълнителна join table. След това изтрива елемент от колекцията, но child record остава в DB. И накрая опитва да сериализира detached entity и получава `LazyInitializationException`.

Това са три различни механизма: ownership на foreign key, entity lifecycle cascade и lazy loading boundary.

## Mental model и owning side

[TrainingOrder.java](src/main/java/bg/hristomanov/education/uow/domain/TrainingOrder.java):

`@OneToMany(mappedBy="order", cascade=ALL, orphanRemoval=true)` — inverse side на асоциацията, но aggregate parent управлява lifecycle.

[TrainingOrderLine.java](src/main/java/bg/hristomanov/education/uow/domain/TrainingOrderLine.java):

`@ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="order_id",nullable=false)` — owning side е child, чиято таблица физически съдържа FK.

**Поддържай и двете страни синхронизирани** чрез `TrainingOrder.addLine/removeLine`. Не използвай произволно `List.remove` без да разбираш parent/child lifecycle.

## Bad → root cause → good

### 1. Cascade и orphanRemoval НЕ са едно и също

- `cascade=PERSIST/ALL`: при persist parent Hibernate може да persist-не children, които принадлежат на aggregate.
- `orphanRemoval=true`: когато managed parent премахне child от асоциацията, ORM планира DELETE на orphan child при flush.
- `CascadeType.REMOVE`: propagation при премахване на **самия parent**, не автоматично при всяко `collection.remove`.
- DB `ON DELETE CASCADE` е отделен механизъм; не го бъркай с Hibernate `CascadeType.REMOVE`.

Тестът [VladMappingTest.cascadePersistAndOrphanRemovalChangeActualChildRows](src/test/java/bg/hristomanov/education/uow/VladMappingTest.java) прави parent + 2 lines → persist/commit → 2 DB rows → remove one line inside transaction → flush/commit → 1 DB row.

### 2. Lazy loading трябва да има fetch boundary

`@OneToMany` default е LAZY, а `@ManyToOne` JPA default е EAGER, затова задаваме explicit `fetch=LAZY` на child side. Ако detached entity се сериализира/обхожда извън transaction и колекцията не е заредена, има риск от `LazyInitializationException`. Тестът го доказва без OSIV.

**Good:** зареди необходимото чрез explicit projection или `JOIN FETCH` / `EntityGraph` в правилната граница, а не чрез глобално EAGER или включване на OSIV. При paginated results с collection fetch има опасност от row multiplication и in-memory pagination — разглеждаме детайлно в VM-12/13.

### 3. equals/hashCode и Java collections

- Нестабилен generated ID в `hashCode` може да счупи `HashSet` след `persist`.
- Lombok `@Data` върху entities може да включи LAZY relations в `equals/hashCode/toString` и да доведе до допълнителни SQL, циклична рекурсия или грешки извън transaction.
- В този малък aggregate умишлено оставяме object identity equality; за бизнес identity при по-голям модел може да дефинираме стабилен immutable natural key, ако той действително съществува.
- Изборът е business-specific; не копирай „винаги сравнявай по id“ без null/transient/proxy анализ.

## Decision contract

| Въпрос | Отговор |
|---|---|
| Проблем | Неочаквани SQL, duplicate relationships, orphan rows и lazy exceptions |
| Кога cascade + orphanRemoval | Child lifecycle реално се притежава от aggregate root |
| Кога НЕ | Споделени reference entities (например `Product` или `User`), които не принадлежат на parent |
| Печалба | По-малко manual child persist/delete calls, правилен FK ownership |
| Загуба | Скрит persistence graph, SQL overhead, риск от cascade delete на ценни данни |
| Алтернатива | Explicit child repository + FK updates/deletes, отделни DTO projections |
| Доказателство | [TrainingOrder](src/main/java/bg/hristomanov/education/uow/domain/TrainingOrder.java) + [TrainingOrderLine](src/main/java/bg/hristomanov/education/uow/domain/TrainingOrderLine.java) + [VladMappingTest](src/test/java/bg/hristomanov/education/uow/VladMappingTest.java) |

## README → код / изходно решение

Това не е „всяко поле LAZY, навсякъде orphanRemoval“. Правилото е **relationship ownership + конкретен query plan + проверка на SQL/DB state**. Използвай cascading само за истински lifecycle aggregate ownership; read-only endpoints да имат explicit fetch/projection. Прегледай реалното DB schema, когато се генерира join table или orphan rows.

## Оригинални източници

- Vlad — [ManyToOne best practices](https://vladmihalcea.com/manytoone-jpa-hibernate/), [Hibernate collections optimistic locking](https://vladmihalcea.com/hibernate-collections-optimistic-locking/).
- [Hibernate ORM 7.1 Associations and orphan removal](https://docs.hibernate.org/orm/7.1/userguide/html_single/#associations).
- [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/).

## Практическо надграждане

[Identity, @MapsId and association entities](../hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) — actual ORM test contracts, decision trade-offs and PostgreSQL/Oracle comparison.

## Версия на entity срещу версия на aggregate root

[Root coordination при child changes](../hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.

## ORM lifecycle vs database referential actions

[Advanced integrity](../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) compares CascadeType.REMOVE/orphanRemoval with DB CASCADE, SET NULL and default restriction, including actual PG17 rollback/ownership and Oracle19c selective nullable reference modeling. No Oracle ORM runtime claim.

## Advanced association lifecycle and deletion

[VM-10/14/27 — Association lifecycle](../hibernate-performance/docs/VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) builds on the helper/orphan tests: insert a child by reference without loading its parent, demonstrate stale inverse state, compare bulk/ORM/DB cascades and versioned rollback. H2/PG tests await CI; Oracle19c manual exercises are separate.


## AH1 — Reconcile на managed колекция без сляп merge

При редакция на aggregate UI може да върне complete list, а не managed entities. Изрично разграничи complete replacement (липсващ child означава премахване) от PATCH (липсващ child означава no change). Не замествай Hibernate persistent collection wrapper с произволен list и не смесвай managed parent с detached children. За истински detached graph merge с CascadeType.MERGE може да е коректен, но копира state, не е security validation. Предпочитай load aggregate + apply explicit command на managed objects.

[Existing AssociationLifecycleContract](../hibernate-performance/src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java) добавя reconcileManagedCollectionPreservesUnchangedChildAndRejectsForeignId: зарежда parent с три children и друг parent; валидира всички existing IDs и duplicates преди да променя managed state; после премахва липсващия child чрез helper, обновява съществуващ child, запазва непроменения instance и добавя нов child със синхронизиран FK. SQL assertions: точно един INSERT, UPDATE и DELETE за child table, след reload очакваме три правилни rows и непроменен foreign child. IDs за нови entries са зададени от trusted service в този fixture; DB PK остава защита от collision. При real API не приемай client-chosen new IDs, не доверявай ownership/tenant на DTO, провери permissions и aggregate version/concurrency contract отделно. Не обещаваме root optimistic version от unversioned fixture. Детерминистичен тест за H2/PG17 (CI pending), no latency benchmark.

[Collection merge article](https://vladmihalcea.com/merge-entity-collections-jpa-hibernate/) supplies the add/update/remove reconciliation concept. Our adaptation updates managed children from explicit commands rather than merging arbitrary incoming entities. [Cascade types](https://vladmihalcea.com/a-beginners-guide-to-jpa-and-hibernate-cascade-types/) и [orphanRemoval](https://vladmihalcea.com/orphanremoval-jpa-hibernate/) reuse existing cascade/orphan proof. Hibernate 7.0 removed native SAVE_UPDATE and DELETE cascade constants; use JPA PERSIST/MERGE/REMOVE according to ownership; see [migration guide](https://docs.hibernate.org/orm/7.0/migration-guide/). For child/root version coordination see [VM-07](../hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md). For provider event interception, [historical listener article](https://vladmihalcea.com/hibernate-event-listeners/) is a review note: ORM events miss direct/bulk SQL and flush is not commit. Reuse scoped listener and Envers/outbox/trigger evidence in [VM-27](../hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md) and [association lifecycle](../hibernate-performance/docs/VM-10-ASSOCIATION-DELETE-LIFECYCLE.md); no new listener replication code or external delivery promise.

PG/Oracle: owning FK, uniqueness and rollback are DB invariants; direct SQL does not know orphanRemoval. Oracle19c manual exercise demonstrates ordered explicit DML and rollback, not a provider cascade or ordering guarantee.

## AI2b — Ownership and optimistic version

[VM-07 collection ownership contract](../hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) compares a versioned owner's ElementCollection mutation with an inverse OneToMany child insert/change. Cascade PERSIST/ALL does not establish an aggregate lock protocol; JPA lock scope is separate. The new shared H2/PG test awaits CI; Oracle manual-only.
