# VM-19 — Natural ID, resolution cache and entity cache (P1)

> [VM-19 caching](VM-19-HIBERNATE-CACHE.md) · [VM-11 IDs](VM-11-IDENTIFIERS.md) · [DB index](../../../database/README.md). This is a Hibernate-specific lookup/cache contract, not a DB cache.

## Case
Clients identify catalog items by stable SKU. PK is a surrogate Long, SKU is a distinct immutable business key. JPQL query by SKU on every request is valid, but repeated measured lookup may benefit from Hibernate natural ID resolution. Naive: assume @NaturalId alone makes reads SQL-free, or cache business identifiers that can change without coherent invalidation.

```mermaid
flowchart LR
  K["SKU"] --> N["Natural-id region: SKU → PK"]
  N --> L["L1 / L2 entity state by PK"]
  N -. "miss" .-> D["Database lookup + unique constraint"]
  L -. "miss" .-> D
```

[CachedCatalogItem](../src/main/java/bg/hristomanov/education/hperf/domain/CachedCatalogItem.java) has @NaturalId on non-null unique SKU, @NaturalIdCache for resolution region, entity @Cache READ_WRITE for entity state. The cache for key-to-ID and cache for entity data are separate. A hit in one is not proof of no SQL; a cold lookup can use SQL, and uncached entity state still needs loading. L1 scope is per session.

```java
var item = session.find(CachedCatalogItem.class, sku, KeyType.NATURAL);
```

The current Hibernate 7.3+ FindOption replaces older bySimpleNaturalId()/byNaturalId() examples (deprecated). For composite natural IDs use documented multi-attribute representation and align unique constraints. Default @NaturalId is immutable; mutable natural id requires explicit mutable=true and synchronization/old-key invalidation design. Do not use a mutable key for entity hashCode. Entity @Version and natural-id cache solve different problems. External JDBC changes can bypass invalidation of both regions; prefer one authoritative writer/invalidation strategy or avoid cache when consistency cannot be maintained. No negative-result caching guarantee.

Decision: use natural id mapping for meaningful stable lookup; use its L2 resolution cache only for frequent repeat reads with measured benefit and reliable invalidation. Do not add it to arbitrary mutable or security-sensitive identifiers, low hit ratio, unbounded high-cardinality lookups or externally updated state without coherence. Cost extra cache regions, memory, invalidation and provider coupling; alternative simple indexed JPQL/Spring Data query (or DTO), no L2. Measure actual SQL and cache stats.

## PostgreSQL vs Oracle
Same ORM cache semantics (provider/version), different physical unique key and text normalization. Use NOT NULL UNIQUE plus domain normalization, never depend on Oracle's empty-string-is-null or differing collation to define business equality. PG native plan cache and Oracle shared cursor cache do not store Hibernate entity values; no natural-id cache SQL equivalent. For Oracle DB-specific evidence use same cache test suite against real Oracle driver and database with real DDL; the current cache proof is H2 only. [Constraints](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#constraints).

## Evidence
[HibernateCacheLabTest](../src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) naturalIdCacheResolvesBusinessKeyAcrossSessions uses cold lookup after region eviction, then separate warm transaction; requires natural-id and entity cache hit counters and zero prepared statements, same ID but different Java instance, missing SKU → null. Test-only Caffeine JCache, single SessionFactory. No distributed cache/Oracle runtime or performance claims.

Sources: [Vlad natural ID](https://vladmihalcea.com/the-best-way-to-map-a-naturalid-business-key-with-jpa-and-hibernate/), [Hibernate 7.4 NaturalId API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/NaturalId.html), [KeyType.NATURAL](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/KeyType.html), [Hibernate 7.4 Session](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html), [guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/).

## AI2a — negative lookups are a separate policy

A missing entity identifier and an empty cacheable query result have different cache contracts. The new [VM-19](VM-19-HIBERNATE-CACHE.md) extension distinguishes missing PK reads from an empty SKU projection and verifies ORM insert invalidation in H2. This does not claim that every natural-ID implementation caches absence or that an external insert invalidates the query region. For mutable/externally written lookup data, define invalidation and expiry; avoid indefinitely caching absence for permissions or provisioning. No change to NaturalId mapping, Oracle runtime or PG cache test.
