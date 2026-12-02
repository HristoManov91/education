# VM-13 — DTO projections, keyset pagination и collection fetch pitfalls

### Бърза справка: PostgreSQL и Oracle

Стабилен ORDER BY с tie-breaker, DTO и keyset са общи. PG LIMIT, Oracle 19c OFFSET/FETCH FIRST и legacy ROWNUM имат различен синтаксис; ROWNUM за top-N се прилага отвън на ordered subquery. Oracle FETCH FIRST не се комбинира с FOR UPDATE. Hibernate nested collection pagination зависи от dialect, version и query shape; провери actual SQL. За keyset предпочитай explicit comparison predicates и null policy.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#queries) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Производствен проблем

Таблица с милиони поръчки изисква следващите 20 реда. Екипът изпълнява `findAll()` + Java pagination, което пренася всички записи. При стар Hibernate или неподдържан DB dialect `JOIN FETCH` върху collection с пагинация може да доведе до in-memory paging. Hibernate 7.4 умеe да генерира nested SQL при поддържан диалект; проверяваме реалния SQL, вместо да гадаем.

Тук трябва да разграничим **bounded result set**, **deterministic ordering** и **тип на изходния модел**.

## Добро решение №1 — read DTO вместо managed entity

[OrderRow.java](../src/main/java/bg/hristomanov/education/hperf/read/OrderRow.java) е Java record (id, customerName, total, createdAt), без lazy relationships.

~~~java
select new bg.hristomanov.education.hperf.read.OrderRow(
  o.id, c.name, o.total, o.createdAt)
from PerfOrder o join o.customer c
order by o.createdAt desc, o.id desc
~~~

[PerfOrderReader.offsetPage()](../src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) добавя `setFirstResult` / `setMaxResults` към SQL pagination. `ORDER BY createdAt DESC, id DESC` осигурява уникален tie-breaker.

**Компромис:** OFFSET при много дълбоки страници трябва да прескочи много редове и е нестабилен при конкурентни inserts/deletes.

## Добро решение №2 — keyset / seek pagination

[PerfOrderReader.after(cursorTimestamp,cursorId,size)](../src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) добавя:

~~~sql
WHERE created_at < :timestamp
   OR (created_at = :timestamp AND id < :id)
ORDER BY created_at DESC, id DESC
LIMIT :size
~~~

Първа страница няма cursor; следващата ползва **и двете** стойности на последния ред. Не ползвай само timestamp — при равен час ще загубиш или дублираш редове.

**Важно:** keyset намалява зависимостта от растящ OFFSET и е стабилен при нови по-ранни записи в сортирането, но **не гарантира transaction snapshot across requests**, особено при промяна на sort fields. За гарантиран моментен snapshot трябват бизнес правила и подходяща DB isolation стратегия.

## Bad — наивен SQL JOIN + LIMIT върху редове, не върху родители

~~~sql
-- Грешно: първият клиент има три поръчки, LIMIT 2 ограничава joined rows.
SELECT c.id, o.id FROM perf_customers c
LEFT JOIN perf_orders o ON o.customer_id = c.id
ORDER BY c.id, o.id
LIMIT 2; -- два реда от един customer
~~~

**Версионно важно:** CI действително използва Hibernate ORM **7.4.5.Final** със Spring Boot 4.1.1. Hibernate 7.4 може да генерира вложен SQL SELECT за ограничаване на parent IDs и после да зареди колекцията. Затова `JOIN FETCH` + pagination вече не е задължително грешка. При DB dialect без такава възможност `hibernate.query.fail_on_pagination_over_collection_fetch=true` предпазва от in-memory fallback.

[H2 тестът](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) проверява: raw JOIN+LIMIT поврежда pagination на parent-и, Hibernate 7.4 връща двама родители с пълни колекции, а [SqlCaptureInspector](../src/test/java/bg/hristomanov/education/hperf/SqlCaptureInspector.java) доказва, че има генериран SQL limit/nested ranking. Това е version-specific capability, не универсална гаранция за всеки database dialect. Много children все още означава голям joined result set — two-phase ID page остава разумна алтернатива.

## Good — page IDs, после fetch на ограничена колекция

1. `select c.id ... order by c.id` със SQL `LIMIT 2`.
2. `select distinct c ... left join fetch c.orders where c.id in :ids`.
3. След това връщаме реда на IDs (IN не гарантира order).

[PerfOrderReader.collectionPageByIds()](../src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) и [H2/PG tests](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) доказват точно 2 parent records. При parent с **хиляди** children и двуетапният fetch може да е тежък — има нужда от допълнително ограничаване на child access.

## Page срещу Slice

Spring Data `Page<T>` обичайно има total count и може да изисква **допълнителна count query**. `Slice<T>` чете `size+1`, за да установи дали има още резултати, без total count. [VM-16](VM-16-SPRING-DATA-TRAPS.md) и [VM-17 QueryDSL](../../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) имат изрични JDBC SQL-count tests.

## Decision contract

| Въпрос | Решение |
|---|---|
| Проблем | Unbounded reads, нестабилен sort, скрита in-memory pagination |
| Кога DTO/keyset | Read-only API с големи резултати и последователно „следваща страница“ UX |
| Кога НЕ | Managed entities са нужни за write use case; потребителят трябва директен достъп до страница 250 |
| Печалба | По-малко bytes/entity tracking, bounded result, без дълбок offset |
| Загуба | Cursor contract, индекси и поле за stable order, по-труден random access |
| Алтернативи | OFFSET за малки таблици/административни екрани; Page при реална нужда от total; двуетапен fetch при collections |
| Доказателство | [H2 tests](../src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) + [PostgreSQL IT](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) |

### Оригинални източници

- Vlad — [DTO projection mapping](https://vladmihalcea.com/the-best-way-to-map-a-projection-query-to-a-dto-with-jpa-and-hibernate/); [Join Fetch and Pagination](https://vladmihalcea.com/join-fetch-pagination-spring/).
- [Hibernate 7.4 — Fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching).
- [Spring Data JPA — Paging and Sorting](https://docs.spring.io/spring-data/jpa/reference/repositories/query-methods-details.html).

## Практическо надграждане — Spring Persistence

[WindowIterator keyset scrolling](VM-13-SPRING-DATA-WINDOW-ITERATOR.md) — актуален Spring Data/JDBC contract, H2/PG test contracts and Oracle19c comparison where applicable.

## Nested records, transformers and native constructor mapping

[Практическо надграждане](VM-13-NESTED-PROJECTIONS.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.

## Практическо надграждане — Advanced pagination

[VM-03/04/13/17](../../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) — real PG17 deep-page plan, mixed directions, nullable sort, Top-N/WITH TIES, previous page, concurrent insert/delete/mutable-key anomalies and exact parent/group COUNT. Oracle19c manual SQL and two-session exercises. QueryDSL internal typed cursor added in VM-17.

## Advanced Spring Data projections and fluent paging

[VM-13/16/17/18](VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md) adds real Spring Data dynamic interface/record and constructor queries, projected Specification Slice with SQL/hydration checks and separate read/write contracts. It complements the existing keyset, WindowIterator and nested DTO tests; Oracle manual-only.

## AH2b — Hibernate native keyed pagination (6.5+) и версия на fail-fast

[Keyset Pagination with JPA and Hibernate (2021)](https://vladmihalcea.com/keyset-pagination-jpa-hibernate/) използва Blaze Persistence. Историческото твърдение, че Hibernate няма native keyset API, вече не важи: от 6.5 има incubating KeyedPage/KeyedResultList и SelectionQuery.getKeyedResultList; Page и Order са от 6.3. JPA 3.2 не стандартизира този API. Existing explicit JPQL/SQL seek, QueryDSL и Spring WindowIterator остават полезни portability alternatives; не добавяме Blaze dependency за това.

```java
var key = Page.first(2).<KeyRow>keyedBy(List.of(
    Order.asc(KeyRow.class, "priority"), Order.asc(KeyRow.class, "id")));
var query = session.createSelectionQuery(
    "from AuditKeyRow k where k.scope = :scope", KeyRow.class)
    .setParameter("scope", "team-a");
var first = query.getKeyedResultList(key);
var second = query.getKeyedResultList(first.getNextPage());
```

Изолираната фикстура има IDs 1–5 за team-a с повтарящ се priority и ID 6 за team-b. Договор: [1,2], [3,4], [5], после backwards [3,4], без COUNT и без foreign scope row. Ключът трябва да е уникален за резултата, полетата тук са non-null, scope predicate се прилага при всяко изпълнение. Не сериализирай Hibernate KeyedPage като доверен външен cursor: валидирай scope/filter/sort и ограничения на размера. Не обещава snapshot across requests, null-order semantics или performance benchmark. За PG17 и Oracle19c сравнявай actual plan за (scope_name, priority_no, id) index; bind и row-limiting SQL може да се различават. Oracle manual-only.

[Hibernate 7.4 Page](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/Page.html) · [SelectionQuery](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/SelectionQuery.html) · [KeyedResultList 6.5](https://docs.hibernate.org/orm/6.5/javadocs/org/hibernate/query/KeyedResultList.html) · [shared tests](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java).

### Collection pagination guard

[Historical fail-fast article](https://vladmihalcea.com/hibernate-query-fail-on-pagination-over-collection-fetch/): property hibernate.query.fail_on_pagination_over_collection_fetch от 5.2.13 превръща in-memory fallback в грешка, не забранява всяка collection fetch pagination. В 7.4 SQL pagination при поддържан dialect е нормален път; org.hibernate.limitInMemory е hint за връщане на старото поведение, не optimization. [7.4 changes](https://docs.hibernate.org/orm/7.4/whats-new/) и [QuerySettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/QuerySettings.html). Existing collection page tests доказват H2/PG positive path, не всички fallback cases. За Oracle19c провери generated SQL, parent count, пълни children и guard при действителен unsupported path. Не правим глобална промяна на настройката.

### Record boundary

[Java records article (2020)](https://vladmihalcea.com/java-records-jpa-hibernate/) остава partial direct-source verification; индексираният текст описва DTO и ограничения на entity. Records (Java 16 final feature) не са JPA entities; Jakarta Persistence 3.2 §2.7 стандартизира record embeddables, различно от projection. Record, съдържащ entity, не е deep immutable detached DTO; използвай scalar/value records за web boundary. [JPA 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2), [nested projections](VM-13-NESTED-PROJECTIONS.md), [Spring record projections](VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md). Existing DTO contracts reused; no new record-mapping runtime claim.
