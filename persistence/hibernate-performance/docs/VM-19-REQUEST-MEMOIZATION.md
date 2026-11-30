# VM-19 — Operation/request memoization vs transaction consistency (P2)

> [Hibernate caches](VM-19-HIBERNATE-CACHE.md), [Spring caching](../../../spring/caching/README.md), [transactions](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). Original article is historical Spring AOP/request-scope pattern; our runnable example uses an explicitly owned operation object without web/AOP dependencies.

## Case
One request repeats the same lookup of a stable configuration/DTO via several service methods. Application-wide cache is too broad; repeated backend calls unnecessary within that operation. Use bounded scope with explicit identity and lifecycle. Memoization reuses a value, but **does not implement database REPEATABLE READ** or prevent lost updates. It can hide newer committed state or retain uncommitted values across transaction boundaries.

```java
var memo = new OperationMemo<LookupKey, CatalogDto>();
var dto = memo.get(key, repositoryLookup);
// same operation, same stable key: reuse
```
[OperationMemo](../src/main/java/bg/hristomanov/education/springaudit/OperationMemo.java) is one object per operation (single-threaded), one semantic lookup type per instance, key includes tenant/authorization context/filter if applicable; separate instances for different lookup semantics. Values preferably immutable DTOs, not managed entities. Null is explicitly cached; exceptions aren't. Invalidate after meaningful mutation/transaction boundary or discard the entire memo. Do not put instance in singleton or reuse across requests, async threads, principals or transactions needing fresh reads. For actual Spring MVC request scope, @RequestScope/scoped proxy can bind lifetime; AOP marker + robust key and async propagation are separate implementation and not tested here. Avoid unbounded map cardinality and mutable key.

| Technique | When | When not / trade-off |
| --- | --- | --- |
| Explicit local memo | repeated pure/eligible lookup within bounded operation | stale values after write, memory/key design |
| Spring request-scope | cross-component sharing within one web request | no active web request, async lifecycle; proxy complexity |
| Hibernate L1 | entity identity within persistence context | not generic method cache / not cross-TX snapshot |
| Shared cache | reusable stable data across requests | invalidation, security, stale read policy |
| Actual isolation/locking/version | DB consistency requirement | resource contention/aborts, never replace with memo |

## PostgreSQL 17 ↔ Oracle 19c
Memo itself is database-independent. PG RC vs Oracle RC both allow new statement snapshots, memo may mask a new committed value; PG RR/SSI and Oracle SERIALIZABLE/READ ONLY have different real guarantees. Never equate repeated local result with serializable transaction or retry protection. Prefer actual transaction, constraints and conditional versioned DML for correctness. [Isolation comparison](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#isolation). No Oracle runtime needed for pure Java memo contract.

## Evidence
[OperationMemoTest](../src/test/java/bg/hristomanov/education/hperf/OperationMemoTest.java): same key one load inside scope, separate tenant key and next scope load again; null memoized, error retried; explicit invalidation yields new value. No claim of AOP interception, HTTP scope, concurrency, L2, or DB consistency. Exercise: define key for tenant + locale + version; show stale read after mutation; decide if memo or separate read model is appropriate.

Sources: [Vlad request-level memoization (2014-12-01)](https://vladmihalcea.com/spring-request-level-memoization/), [Spring bean scopes](https://docs.spring.io/spring-framework/reference/core/beans/factory-scopes.html), [PG/Oracle transaction guide](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md).
