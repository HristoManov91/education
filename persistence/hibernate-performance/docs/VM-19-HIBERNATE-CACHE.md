# VM-19 — Hibernate L1 / L2 / Query Cache, invalidation и consistency

### Бърза справка: PostgreSQL и Oracle

Hibernate L1/L2/query cache и cache consistency strategies са provider/cache-level механизми. Oracle shared cursor cache не е Hibernate query cache; PG server plan cache също не е L2. External native DML, triggers и CDC могат да оставят ORM cache stale и на двете бази. Не представяме H2 cache tests като Oracle performance или multi-node доказателство.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#orm) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

> Java 25, Hibernate 7.4, Spring Boot 4.1.1, test-only JCache/Caffeine provider и H2. **Еднопроцесен correctness lab, не доказателство за multi-node consistency или speedup.**

## 1. Реален production incident

Service чете цени от database и разработчикът добавя second-level entity cache. SQL count пада, но maintenance job изпълнява direct JDBC `UPDATE price=99` и следващите HTTP requests продължават да връщат `20`. Външният writer не е уведомен за кешираните Hibernate regions.

Проблемът не е „дефектен Hibernate“. **Кешът трябва да знае кой пише и кой отговаря за invalidation.**

## 2. Mental model

```text
EntityManager / Session
   | L1 = Identity Map + managed state, живее с persistence context
   v cache miss
SessionFactory
   | L2 = disassembled entity state по ID, между различни sessions
   v cache miss
Database

Отделно: HQL + parameters + pagination
   -> opt-in Query Results Cache + update timestamps на засегнатите таблици
   -> при stale/absent result: SQL срещу Database
```

**L1** не е shared cross-request cache. **L2** не споделя една Java object reference между отделни `EntityManager`-и. **Query cache** не е автоматичен за всички JPQL queries и не гарантира, че entity graph е кеширан. Entity/collection result layout depends on the Hibernate version and configuration (see AI2a below).

## 3. Bad → root cause → good

**Bad:** включваме `hibernate.cache.use_query_cache=true` и смятаме, че всеки SQL става по-бърз и direct SQL writers автоматично invalidatе-ват region-и.

**Root cause:** Hibernate знае собствените dirty updates и query-space timestamps. Външен SQL/друга app може да промени DB state без текущият `SessionFactory` да научи. TTL/eviction не гарантират strong consistency.

**Good:** кеширай selective read-heavy entities с измерен reuse. За mutable versioned state избери подходяща strategy (например `READ_WRITE`) и provider. Кеширай само конкретни стабилни queries. Поддържай update-timestamps region със съобразена retention политика. За external writes: изрична eviction/invalidation, coordination с writer или **без L2 за тази entity**.

## 4. Сравнение на стратегиите

| Стратегия | Кога | Кога НЕ / цена |
|---|---|---|
| `READ_ONLY` | Истински immutable reference data | Mutable entities |
| `READ_WRITE` | Versioned mutable entities при известна coordination policy | Invalidation overhead; external JDBC пише без сигнал |
| `NONSTRICT_READ_WRITE` | Допускаме stale window и eventual consistency | Финансови/силно консистентни reads |
| `TRANSACTIONAL` | Поддържан provider с истинска transaction integration | Няма подходящ JTA/transactional cache provider |
| Cache OFF | Чести външни промени, нисък hit rate или висока цена на invalidation | Повече DB queries |

**Update timestamps cache:** query results се валидират чрез timestamps на засегнатите таблици. Изтичането/изхвърлянето на timestamp entries преди cached results може да доведе до stale results. Не конфигурирай TTL на сляпо.

## 5. README → код и изпълними тестове

[CachedCatalogItem.java](../src/main/java/bg/hristomanov/education/hperf/domain/CachedCatalogItem.java) използва `@Cacheable`, `@Cache(READ_WRITE)` и `@Version`. `hibernate-jcache` и Caffeine JCache са **само test dependencies**.

[HibernateCacheLabTest.java](../src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) проверява:

1. Нови persistence contexts: различни Java instances, едно DB SELECT и действителен L2 cache hit.
2. ORM update с `@Version`: последващ session вижда committed price и нова версия.
3. Query cache: повторен JPQL query hit; след ORM update върху същата таблица старият result се invalidatе-ва.
4. **Negative proof:** direct JDBC UPDATE не invalidatе-ва Hibernate L2; следва stale цена, а explicit `EntityManagerFactory.getCache().evict` поправя следващия read.
5. Различни bind parameter values за една и съща cacheable JPQL query имат **различни query-cache keys**: `price >= 10` връща запис, `price >= 50` не го връща; повторението на първата стойност получава cache hit.

Последният тест умишлено доказва риск, не production recommendation. [Spring Cache labs](../../../spring/caching/README.md) са различна caching система. [VM-21](../VM-21-SQL-OBSERVABILITY.md) събира SQL-count, DB и pool metrics.

```bash
mvn -pl persistence/hibernate-performance test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```

Тестовете доказват **H2 + един SessionFactory**, не multi-replica consistency, network packet count, production latency или Oracle behavior.

## 6. Decision contract

| Въпрос | Решение |
| --- | --- |
| Проблем | Излишни entity/query reads; stale след external mutation |
| Кога | Read-heavy, stable, repeatable и измерен access pattern |
| Кога НЕ | Чести external SQL writes, критична strong consistency, low hit ratio |
| Печалба | Възможни по-малко SQL и DB pressure |
| Загуба | RAM, provider setup, invalidation, multi-node coordination, debugging |
| По-проста алтернатива | DTO/projection и добър fetch plan/index, без ORM L2 |
| Доказателство | [H2/JCache tests](../src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) |

## 7. Code review checklist

- Кой пише таблицата: Hibernate, JDBC, друг service, migration?
- Изисква ли бизнесът read-your-writes или bounded stale window?
- Query cache region и timestamps retention настроени ли са коректно?
- Има ли tenant-sensitive data в cache key?
- Коректно ли е кеширането на mutable entity и нейния version?
- Имаме ли реални hit/miss metrics, а не assumptions?
- Може ли caching да скрие N+1 или да удвои invalidation overhead?

## Оригинални източници

- [Vlad Mihalcea — Second-level cache](https://vladmihalcea.com/jpa-hibernate-second-level-cache/).
- [Vlad — Query cache](https://vladmihalcea.com/how-does-hibernate-query-cache-work/).
- [Vlad — Hibernate cache entries](https://vladmihalcea.com/how-does-hibernate-store-second-level-cache-entries/).
- [Hibernate ORM 7.4 User Guide: caching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching).
- [Hibernate introduction: JCache providers](https://docs.hibernate.org/stable/orm/introduction/html_single/).
- [Caffeine JCache](https://github.com/ben-manes/caffeine).

## Практическо надграждане

[Natural ID resolution and entity cache](VM-19-NATURAL-ID-CACHE.md) — actual ORM test contracts, decision trade-offs and PostgreSQL/Oracle comparison.

## Практическо надграждане — Spring Persistence

[Operation/request memoization](VM-19-REQUEST-MEMOIZATION.md) — актуален Spring Data/JDBC contract, H2/PG test contracts and Oracle19c comparison where applicable.

## Tenant boundary and caching

Cache keys трябва да включват tenant и приложимия authorization scope. Новият fixture изключва L2; не правим недоказано твърдение за всички cache configurations. [VM-32 — Multi-tenancy](VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.

## Stored routine and external cache synchronization

[VM-23](../../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md#7-cache-synchronization-via-database-function--useful-idea-not-guaranteed-cdc) distinguishes managed state, external cache writes and timestamp checkpoint late-commit gaps. PG17 negative control; Oracle19c logical comparison, not CDC runtime evidence.

## AI2a — Cache boundaries: what a hit actually means (Hibernate 7.4)

### Version-specific query cache layout

| Hibernate version | Entity/collection state in query-result cache |
| --- | --- |
| 5.x and earlier | Shallow identifiers/owner keys; domain data may need another lookup |
| 6.0–6.4 | Full fetched state, which can increase cache memory consumption |
| 6.5+ | Configurable layout; AUTO chooses SHALLOW for cacheable entity/collection data, FULL otherwise |
| 7.4 | CacheLayout and QueryCacheLayout remain provider-specific incubating APIs |

FULL means state required to reconstruct the fetched result, not the entire entity graph. SHALLOW_WITH_DISCRIMINATOR retains the discriminator as well. In the existing H2/Caffeine JCache test configuration we explicitly set SHALLOW to make the experiment independent of defaults. No production property is changed. Historical Hibernate 5 query-cache N+1 examples are therefore not a universal behavior of current Hibernate. See [6.0 migration](https://docs.hibernate.org/orm/6.0/migration-guide/), [6.5 migration](https://docs.hibernate.org/orm/6.5/migration-guide/), [7.4 CacheLayout](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/CacheLayout.html) and [QueryCacheLayout](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/QueryCacheLayout.html).

A cacheable entity query returns three items. The cold query populates query results and entity data; a warm query in another session can use both with zero prepared statements. Evict only the entity-data region, leaving cached query results intact. The query hit still occurs, but Hibernate must reconstruct entities using database reads. The test requires the same IDs and prices, positive query-cache hits and positive prepared-statement count; it deliberately does not require three individual SELECTs because batch fetching can group loads. These are isolated correctness/ORM statement statistics, not network or latency measurements.

### DTO query cache versus entity cache

A bounded scalar DTO projection may be cached independently from entities. The test uses a typed price record and named query region vm19-prices. It warms a projection, evicts entity data, then verifies a query-cache hit without SQL. A direct JDBC price update with numeric version increment bypasses Hibernate's query-space timestamps. Evicting only the entity entry and reading it again returns the new price while the cached DTO still shows the old price. Evict vm19-prices and the next DTO query reads the actual new price.

```java
sessionFactory.getCache().evictEntityData(CachedCatalogItem.class, id);
sessionFactory.getCache().evictQueryRegion("vm19-prices");
```

This controlled test explains the boundaries, not a race-free production invalidation recipe. Other affected query regions, collections, natural IDs, application caches and replicas may also need coordinated invalidation; publication must be aligned with commit. Hibernate invalidates query results using affected query spaces rather than re-evaluating the cached predicate row by row. Do not expire or size-evict the update-timestamps region while dependent query results remain cached. See [Cache 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Cache.html).

### Missing rows and transaction rollback

A find of a missing primary key in two fresh sessions normally has no entity data to cache. A cacheable query can store an empty result list. The test confirms two reads for repeated missing find, one read and a query-cache hit for repeated empty SKU projection, and a query-cache miss returning the newly inserted SKU after a committed ORM insert. An external insertion can leave a cached empty result stale; negative caching requires bounded lifetime/invalidation, especially for permissions, provisioning and high-cardinality arbitrary keys.

For READ_WRITE, the additional rollback test warms the entity and DTO query cache, changes price and flushes so the managed numeric version increments, then rolls back. Fresh entity and DTO reads plus direct JDBC must all show the original committed value and version (entity). Do not rely on the same cache entry remaining present after failure; the provider may invalidate or miss. No concurrent race or distributed consistency proof follows from this sequential rollback test.

### Synchronization strategies, collections and provider boundaries

| Pattern | Meaning and trade-off |
| --- | --- |
| Cache-aside | Application decides load/invalidate; design ordering and races around commit |
| Read-through | A configured loader obtains a missing value; still needs coherent writes |
| Write-invalidate | Drop cached copies on changes; misses/reload and publication timing matter |
| Write-through | Update underlying store with cache operation; atomicity needs explicit transaction coordination |
| Write-behind | Buffered later writes; durability, failure and visibility are separate obligations |

The first-level persistence context provides transactional write-behind within a unit of work, not an independent enterprise write-behind service. Historical Ehcache examples illustrate READ_ONLY (immutable data, not a DB privilege), NONSTRICT_READ_WRITE (stale window), READ_WRITE (soft locks and completion coordination) and TRANSACTIONAL (requires compatible transactional provider/integration). Do not copy Ehcache-specific internal APIs, exact lock timeout values, Bitronix or XA configuration into the current Caffeine test. Only READ_WRITE has runtime evidence here; other strategies are decision notes, not runtime equivalence.

Collection cache is distinct from the owner/entity region: an entity-valued collection generally stores membership identifiers, a value collection stores its values. Both membership and element state can need cache hits. On collection mutation Hibernate invalidates affected collection data according to its mapping and provider; maintain both sides of associations. External writers and owner-side changes require a coherent invalidation policy. No collection cache runtime fixture is added in this phase.

Before adding a cache: fix query shape/indexes and bound results, identify the authoritative writer, define acceptable stale window and key scope, memory/expiry/eviction and timestamp retention, measure hit/miss and SQL under realistic load, test failures and restart/invalidation. A plain unbounded Map is not a cache policy. Do not treat cached authorization as proof of current permission. See existing [Spring caching](../../../spring/caching/README.md) and [CDC](VM-27-AUDITING-CDC.md) for other layers; the latter is not proof of coherent distributed cache.

### PostgreSQL 17 ↔ Oracle 19c (manual)

Hibernate cache layout and regions are ORM/provider behavior rather than a database feature. PG shared buffers / prepared plans and Oracle buffer cache / shared cursor cache are distinct layers. Direct SQL writers, triggers and bulk jobs can bypass ORM invalidation on either database. In an authorized disposable PG17 or Oracle19c schema, reproduce the same-version ORM/cache experiment with a real driver and migrations: cache entity and DTO, commit a parameterized external UPDATE incrementing the numeric version, evict entity then query region separately, compare committed state and SQL statistics; finally flush a change and roll back. Oracle NUMBER scale/BigDecimal and empty string semantics require real-driver verification. Do not use database buffer/plan hit ratios as ORM cache-hit evidence. Current new executable evidence remains H2 only, no PG/Oracle runtime or XA/distributed/collection-cache proof.

### Additional original sources and evidence

- [Cache synchronization](https://vladmihalcea.com/a-beginners-guide-to-cache-synchronization-strategies/), [application-level caching trade-offs](https://vladmihalcea.com/things-to-consider-before-jumping-to-enterprise-caching/), [caching best practices](https://vladmihalcea.com/caching-best-practices/).
- [READ_ONLY](https://vladmihalcea.com/how-does-hibernate-read_only-cacheconcurrencystrategy-work/), [NONSTRICT_READ_WRITE](https://vladmihalcea.com/how-does-hibernate-nonstrict_read_write-cacheconcurrencystrategy-work/), [READ_WRITE](https://vladmihalcea.com/how-does-hibernate-read_write-cacheconcurrencystrategy-work/), [TRANSACTIONAL](https://vladmihalcea.com/how-does-hibernate-transactional-cacheconcurrencystrategy-work/), [collection cache](https://vladmihalcea.com/how-does-hibernate-collection-cache-work/).
- [DTO query cache](https://vladmihalcea.com/hibernate-query-cache-dto-projection/), [query cache N+1](https://vladmihalcea.com/hibernate-query-cache-n-plus-1-issue/), [negative lookup](https://vladmihalcea.com/jpa-hibernate-cache-non-existing-entity-fetch-results/).
- [Existing cache suite](../src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java): four additional H2 methods; ten total expected, CI pending. No new dependencies.
