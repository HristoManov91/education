# VM-12 — Hibernate fetch plans: N+1, JOIN FETCH и @EntityGraph

### Бърза справка: PostgreSQL и Oracle

N+1 и fetch graph са ORM проблеми и при двете бази. Разликата е actual SQL plan, bind/IN limits и dialect-specific fetching; Oracle 19c има лимит 1000 израза в обикновен IN списък, което има значение за batch fetch и two-phase loading. Не приемай H2/PG collection-fetch pagination като Oracle runtime доказателство.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#queries) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Реален казус

Endpoint връща 7 поръчки. Controller сериализира `order.customer.name`. HTTP response изглежда малък, но базата получава **6 SQL statements**: един SELECT за поръчките и още пет SELECT за различните customers.

Няма грешка в JDBC или connection pool — грешката е, че **fetch plan** не е съгласуван с read use case-а.

## Mental model: различни стратегии

| Стратегия | Семантика и цена |
|---|---|
| `LAZY` | отлага асоциацията, докато не потрябва; N+1 се проявява при обхождане на много entities |
| `EAGER` | JPA изисква relation да бъде заредена, но не гарантира един JOIN; може да създаде secondary SELECT-и |
| `JOIN FETCH` | в един query request-ва нужната асоциация; особено добър за `to-one` |
| `@EntityGraph` | декларативен per-query fetch plan, удобен за Spring Data |
| `@BatchSize` / batch-fetch | групира secondary SELECT-и; понякога подходящ за LAZY голям граф, но не е универсален заместител на explicit fetch |
| DTO projection | избира само нужните колони; няма managed entity graph и lazy relationships |

## Bad — неявен N+1

~~~java
List<PerfOrder> orders = reader.naiveOrders(); // 1 SELECT
orders.forEach(o -> o.getCustomer().getName()); // +5 SELECT за различни customers
~~~

[Перфектно валиден code example](../src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java), който става проблем при растящи входни данни.

## Good — explicit to-one JOIN FETCH

~~~java
select o from PerfOrder o join fetch o.customer order by o.id
~~~

или [Spring Data `@EntityGraph(attributePaths="customer")`](../src/main/java/bg/hristomanov/education/hperf/repository/PerfOrderRepository.java).

[H2 тестът](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) измерва Hibernate `getPrepareStatementCount()` и твърди точно **6 vs 1 vs 1** за фикстурата с пет различни customers, изчистен persistence context и изключено global batch fetching. [PG IT](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) повтаря 4 customers → **5 vs 1** в истински PostgreSQL. Това е correctness/SQL count evidence, **не** benchmark за latency.

## Защо не JOIN FETCH всичко?

`JOIN FETCH` върху паралелни големи колекции може да създаде картезианско умножение, много дублирани DB редове или `MultipleBagFetchException`. По-старите версии могат да направят in-memory pagination, но Hibernate 7.4 може да генерира nested SQL при подходящ dialect. [VM-13](VM-13-DTO-PAGINATION.md) доказва raw JOIN+LIMIT риска и безопасното поведение на реалния Hibernate 7.4 runtime.

## Decision contract

| Въпрос | Отговор |
|---|---|
| Какъв проблем | Скрит N+1 и неограничен брой DB round-trips |
| Кога | Четем известен to-one graph в bounded list/detail |
| Кога НЕ | Две големи collections наведнъж или paginated collection fetch |
| Печалба | Намален брой SQL queries при използваните отношения |
| Загуба | Възможен overfetch, повече JOIN work и прехвърлени колони |
| Алтернативи | DTO, batch/subselect fetching, отделни заявки или two-step page |
| Доказателство | [Repository + tests](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) с Hibernate counters |

## Review checklist

Проверихме ли `@ManyToOne` default EAGER? Колко **различни** relations има? Колко SQL statements на cold persistence context? Има ли row multiplication? Нужни ли са managed entities, или record projections са по-точни?

### Оригинални източници

- Vlad — [N+1 Query Problem](https://vladmihalcea.com/n-plus-1-query-problem/); [Detect N+1 in testing](https://vladmihalcea.com/how-to-detect-the-n-plus-one-query-problem-during-testing/).
- [Hibernate ORM 7.4 — Fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching).
- [Spring Data JPA @EntityGraph](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-graph.html).

## Практическо надграждане — Advanced Performance

[Batch, subselect and join fetch](VM-12-BATCH-SUBSELECT-FETCHING.md) — актуални Hibernate 7.4 примери, H2/PG test contracts, Oracle19c сравнение и граници на доказателството.

## Multiple collections and split fetch

[Практическо надграждане](VM-12-MULTIPLE-COLLECTION-FETCH.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.

## AH2a — Entity Graphs, multi-ID loading и lazy proxies

### 1. Fetch plan срещу SQL стратегия (Hibernate 7.4 / Jakarta Persistence 3.2)

Mapping EAGER задава изискване за налично състояние, а не задължителен SQL JOIN. Обикновеното find използва default fetch plan; JPQL може да изисква secondary SELECT за същата EAGER асоциация. Графовете управляват нужния за операцията object graph, но не обещават определен брой SQL заявки.

В изолираната фикстура GraphRow има primaryFolder (EAGER) и secondaryFolder (LAZY), сочещи към различни редове.

| Операция върху fresh session | primaryFolder | secondaryFolder |
| --- | --- | --- |
| find или JPQL без граф | loaded | lazy |
| find + празен fetchgraph | lazy | lazy |
| find + loadgraph с secondaryFolder | loaded | loaded |
| JPQL + fetchgraph с secondaryFolder | lazy | loaded |

Това са очаквания на конкретния Hibernate 7.4 тест, не универсална JPA гаранция: доставчикът има право да зареди допълнително състояние. Вече зареден обект в persistence context не става обратно lazy. За nested associations използвай subgraphs; DTO остава по-подходящ, ако са нужни само няколко колони.

```java
var graph = em.createEntityGraph(GraphRow.class);
graph.addAttributeNodes("secondaryFolder");
var result = em.find(GraphRow.class, id,
    Map.of("jakarta.persistence.fetchgraph", graph));
```

JPA 2.1 въвежда entity graphs; историческите javax.persistence.* hints са jakarta.persistence.* от 3.0. Според актуализирания оригинален материал Hibernate поддържа потискането на mapping EAGER чрез fetchgraph от 5.5. По-старите примери, че EAGER никога не може да се override-не, са исторически. Изрично LAZY mapping и per-use-case fetch остават предпочитаният дизайн, когато контролираме mapping-а.

### 2. Зареждане на известни IDs, а не търсене

```java
var rows = session.findMultiple(Folder.class, List.of(3L, 9999L, 1L, 2L, 3L));
```

Hibernate 7.0+ findMultiple връща позиционно съответствие (очакване: [3, null, 1, 2, 3]), включително липсващ ID. Същата managed identity трябва да се запази при повторение; не обещава автоматично eager зареждане на всички асоциации. Hibernate 5/6 използва byMultipleIds(...).multiLoad(...), чиито ordered return, session checking и batch options се настройват отделно. Сравняваме с цикъл find в отделна fresh session с изключен L2 cache; не твърдим, че всяко извикване е един SQL или че е измерена latency. JPQL IN е по-подходящ при допълнителни business/tenant predicates; няма автоматично запазване на входния ред, дубликатите и null slots. Валидирай/ограничавай IDs и scope предварително; primary key loader сам по себе си не е authorization.

### 3. Proxy lifecycle и граница на транзакцията

getReference не е проверка за съществуване; Hibernate може да върне незареден proxy. Идентификаторът се взема чрез PersistenceUnitUtil.getIdentifier или подходящ getter, не чрез директен достъп до backing field (реалният проблем в #166). find може също да върне вече инициализиран proxy, а не непременно plain instance.

```java
var ref = session.getReference(Folder.class, id);
var key = session.getSessionFactory().getPersistenceUnitUtil().getIdentifier(ref);
var folder = Hibernate.unproxy(ref, Folder.class);
Hibernate.initialize(folder.getFiles());
```

Hibernate.unproxy (от 5.2.10 според оригиналната статия) материализира незареден proxy при достъпна сесия; не зарежда рекурсивно целия граф. initialize на колекция гарантира инициализация на колекцията, не на всички nested associations. getClass може да инициализира proxy, getClassLazy (6.3+) избягва това, когато е възможно. След close незареденият proxy не може да се материализира чрез unproxy при нормална конфигурация. Не решавай проблема с глобален EAGER, OSIV или enable_lazy_load_no_trans: съгласувай fetch plan и DTO mapping с transaction boundary. При enhanced entity поведението не е идентично с subclass proxy; този тест е за non-enhanced Folder.

### PostgreSQL 17 ↔ Oracle 19c (manual)

Graph и persistence context са ORM семантика. SQL, bind handling и оптимизаторът се различават: PG17 поддържа array ANY; Oracle19c обикновен IN има максимум 1000 expressions. Hibernate може да избере array binding или групиране на IDs според dialect. Не налагай еднакъв statement count за всички dialects. За Oracle в disposable schema сравни find loop и bounded multi-ID load с 3, 1000 и 1001 IDs, включително missing и duplicate ID; заснеми SQL, bind count, actual cursor plan и проверка на позиционния резултат. Не изпълнявай огромен ръчно сглобен IN със стойности; параметризирай, раздели на batches или използвай подходяща DB-specific техника. Oracle runtime не е изпълнен.

### Източници и доказателства

- [Default fetch plan, 2021](https://vladmihalcea.com/jpa-default-fetch-plan/) и [JPA Entity Graph, 2021](https://vladmihalcea.com/jpa-entity-graph/) — историческото ограничение за EAGER е уточнено с [fetchgraph override, 2024](https://vladmihalcea.com/fetchtype-eager-fetchgraph/).
- [Multi-ID loading, 2019, актуализиран за Hibernate 7](https://vladmihalcea.com/multiple-entities-id-jpa/) и [proxy/unproxy, 2017](https://vladmihalcea.com/how-does-a-jpa-proxy-work-and-how-to-unproxy-it-with-hibernate/).
- [Jakarta Persistence 3.2 §3.8](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2), [Session 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html), [Hibernate utilities 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Hibernate.html), [PG17 row/array comparisons](https://www.postgresql.org/docs/17/functions-comparisons.html), [Oracle19c IN condition](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/IN-Condition.html).
- [Existing shared H2/PG contract](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java), [exercises](../EXERCISES-ORM-PERFORMANCE.md), [NotebookLM](../NOTEBOOKLM-ORM-PERFORMANCE.md). Three additional methods, six H2/PG executions passed in #167; no benchmark or Oracle runtime.

## AH2b — вложени графи, ограничени lazy operations и transaction boundary

### Nested subgraph

За GraphRow → secondaryFolder → files избираме точно нужния клон, вместо да заредим всички отношения:

```java
var graph = session.createEntityGraph(GraphRow.class);
graph.addSubgraph("secondaryFolder", Folder.class).addAttributeNodes("files");
var row = session.find(GraphRow.class, id,
    Map.of("jakarta.persistence.fetchgraph", graph));
```

В fresh Session очакваме primaryFolder (mapping EAGER) да остане lazy, а secondaryFolder и files да бъдат инициализирани. След close вече заредените files са достъпни, но това не превръща цялата entity в безопасен DTO. При повторно find на същия managed обект с празен граф не очакваме unload. JPA 3.2 позволява provider да зареди допълнително състояние; проверяваме конкретната Hibernate 7.4 фикстура, не налагаме SQL count за произволни графи. [Дълбоко зареждане](https://vladmihalcea.com/hibernate-facts-multi-level-fetching/) разглежда историческо bottom-up сглобяване от leaf резултати; то не е същият алгоритъм като nested subgraph. Не заменяй persistent collections с ръчно сглобен partial graph и после merge: рискуваш DML/orphan removal. За read models използвай DTO grouping и запази empty parents с LEFT JOIN; виж [VM-13](VM-13-NESTED-PROJECTIONS.md). За динамична дълбочина и цикли виж [VM-29](../../../database/sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md).

### Extra-lazy: исторически mapping срещу explicit probes

Старото @LazyCollection(EXTRA) (виж [оригинала](https://vladmihalcea.com/hibernate-extra-lazy-collections/)) може да прикрие N+1, например get(i) в цикъл върху indexed list. @OrderColumn е физически индекс на позицията, @OrderBy е ред на сортиране, не са взаимозаменяеми. Hibernate 7.0 премахва @LazyCollection и @LazyToOne; не копирай стари annotations в 7.4.

```java
int size = Hibernate.size(folder.getFiles());     // since 6.1.1
boolean member = Hibernate.contains(folder.getFiles(), fileRef); // since 6.1.1
boolean empty = Hibernate.isEmpty(folder.getFiles()); // since 7.0
```

Това са Hibernate-specific операции върху persistent collection, свързана с отворена сесия; не обещават zero SQL. В чиста фикстура с два child rows size изпълнява count, без да материализира колекцията; contains проверява членство на child ID, не зарежда всички children. isEmpty може да използва вече кеширания размер. Traversal инициализира колекцията. Не извиквай тези методи за всеки parent от голям списък: grouped COUNT/EXISTS DTO или bounded child query често е по-добро решение. Hibernate.get(list,index) (6.1.1+) има смисъл само когато mapping-ът поддържа индексна позиция; нашият @OrderBy list не доказва indexed get.

### LazyInitializationException и cache boundaries

[find/getReference](https://vladmihalcea.com/entitymanager-find-getreference-jpa/) и [LazyInitializationException](https://vladmihalcea.com/the-best-way-to-handle-the-lazyinitializationexception/) вече имат работещи AH1/AH2a тестове. find може да използва L1/L2 вместо SELECT; getReference за FK не е проверка на права или съществуване. [Hibernate.initialize и L2](https://vladmihalcea.com/initialize-lazy-proxies-collections-jpa-hibernate/) описва различни cold/warm cache пътища; нашата performance фикстура е с L2 disabled. Дори при warm cache множество cache lookups не са доказателство за по-добра latency. [OSIV](https://vladmihalcea.com/the-open-session-in-view-anti-pattern/) и [enable_lazy_load_no_trans](https://vladmihalcea.com/the-hibernate-enable_lazy_load_no_trans-anti-pattern/) могат да изместят SQL извън бизнес транзакцията; временни сесии/транзакции могат да добавят checkout-и и да четат различни snapshots. Не ги включваме; transaction-scoped fetch plan или DTO mapping. Не твърдим, че OSIV винаги държи физическа връзка за целия request.

### PostgreSQL 17 ↔ Oracle 19c (manual)

Nested graph и explicit lazy probes са ORM семантика. COUNT/EXISTS predicates, FK indexing, bind handling и оптимизаторът определят реалния SQL cost. За двата двигателя провери child FK index, сравни per-parent count с една grouped projection, сравни generated joins при nested subgraph. PG EXPLAIN (ANALYZE, BUFFERS) и Oracle DBMS_XPLAN.DISPLAY_CURSOR с actual stats в disposable schema; не използвай PostgreSQL array/path syntax за Oracle. Oracle не е изпълнен. [Hibernate utilities](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Hibernate.html) · [7.0 migration](https://docs.hibernate.org/orm/7.0/migration-guide/) · [shared H2/PG tests](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java).

## AJ2 — Declared fetch policy versus executed queries

Inspired by the original [association fetching validator](https://vladmihalcea.com/jpa-association-fetching-validator/) and [performance prevention](https://vladmihalcea.com/jpa-hibernate-performance-issues/) articles, the added shared test inspects JPA metamodel association Java members in the isolated annotation-mapped fixture. It reads the effective annotation member value (including the JPA annotation default) for ManyToOne, OneToOne, OneToMany and ManyToMany. The two deliberately eager associations are the exact allowlist: AuditDefaultGraphRow.folder (implicit EAGER) and AuditGraphRow.primaryFolder (explicit EAGER). The LAZY to-one and ordinary collection are not flagged. Unexpected association declarations fail visibly rather than being silently accepted.

This is a narrow declaration policy, not the original article's runtime fetch instrumentation or a complete metadata scanner. XML overrides, embedded paths, provider mappings, fetch profiles, enhancement and runtime graphs require separate analysis; an association declared LAZY may still be eagerly fetched, and EAGER need not produce a secondary SELECT. JPA 3.2 defaults to EAGER to-one and LAZY to-many; current Hibernate can override some eager mappings with fetch graphs (see AH2a) and has 7.4 dialect-specific pagination improvements. Do not apply a blanket assertion to a production persistence unit without recording justified exceptions. Existing cold/warm SQL tests, initialized-state and result contracts are still needed.

[Shared test](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [VM-21 regression workflow](../VM-21-SQL-OBSERVABILITY.md). New shared H2/PG17 method awaits CI. Oracle manual-only; declaration policy is ORM-side, actual Oracle SQL needs its own driver/dialect test.
