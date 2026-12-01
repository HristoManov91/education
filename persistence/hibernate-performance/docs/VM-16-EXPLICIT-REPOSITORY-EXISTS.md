# VM-16 — Intent-specific Spring Data repositories and existence queries (P1)

> [VM-16 Spring Data traps](VM-16-SPRING-DATA-TRAPS.md) · [Repository & Unit of Work](../../repository-unit-of-work/README.md). Java 25 / Spring Data JPA in Boot 4.1.1 / Hibernate 7.4. No Hypersistence Utils dependency added.

## Production case
Every repository inherits unbounded findAll(), deleteAll() and save(). Callers may load the entire table for existence, call save for an already managed entity or merge a detached graph unintentionally. Design a repository surface for the business use case rather than prohibit all JpaRepository use.

```java
@NoRepositoryBean
interface ExplicitRepository<T, ID> extends Repository<T, ID> {
    Optional<T> findById(ID id);
    <S extends T> S persistNew(S entity);
    <S extends T> S mergeDetached(S entity);
}
```
Our [base interface](../src/main/java/bg/hristomanov/education/springaudit/ExplicitRepository.java) extends marker Repository instead of JpaRepository. [Base class](../src/main/java/bg/hristomanov/education/springaudit/ExplicitJpaRepository.java) extends SimpleJpaRepository for infrastructure and implements explicit write methods through EntityManager. Custom base constructor accepts JpaEntityInformation and EntityManager. For a container-managed configuration scope @EnableJpaRepositories(basePackages="...", repositoryBaseClass=ExplicitJpaRepository.class) to intended repositories. Do not unexpectedly change all existing contexts. @NoRepositoryBean prevents direct base interface instantiation. Existing JpaRepository callers are unaffected because fixture lives outside main application scan.

- Persist new entity: same instance becomes managed; database duplicate constraint still protects integrity.
- Merge: returns managed copy; original detached object stays detached. Do not assume merge is PATCH or that missing fields are safe. Prefer load managed aggregate + explicit domain command when updating existing state; version matters.
- No save/findAll/deleteAll on our interface: compile-time API guard, not security boundary. Custom fragments preferable for one specific concern, base class only for shared contract. Standard JpaRepository fine when its API matches use and safeguards exist.
- Historical source has Session.update examples. That API is removed in Hibernate 7; our adaptation uses persist/merge and managed dirty checking, not a mechanical port.

## Existence without entity hydration
```java
boolean existsByCategory(String category);
```
If only yes/no required, derived existsBy can project identifier and limit to one. Avoid findBy...isPresent() when it loads large payload or exact count for a nonunique predicate. existsById implementation may use COUNT; don't generalize SQL of derived existsByCategory to all exists APIs. Native SELECT 1 WHERE EXISTS or CASE WHEN EXISTS is another approach for complex query; use binds and explicit dialect behavior. If exact cardinality required, use COUNT. An existence check cannot prevent concurrent insert/delete: enforce UNIQUE/FK and use atomic conditional operation/error recovery for invariant.

| Choice | Use | Cost / when not |
| --- | --- | --- |
| Narrow repository | shared bounded-context intent | custom config/API and compatibility maintenance |
| Standard repository | simple CRUD or existing conventions | enforce bounded reads and business transaction boundaries |
| Derived existsBy | boolean membership | not count or authorization proof; still one SQL |
| Constraint/conditional DML | concurrency correctness | error classification and business conflict policy |

## PostgreSQL 17 ↔ Oracle 19c
Actual generated existence query may use LIMIT or FETCH FIRST row limiting, Oracle19c no SQL BOOLEAN projection; Spring Data returns Java boolean via provider query strategy. CASE WHEN EXISTS can return numeric 1/0 in Oracle. Oracle empty string NULL, VARCHAR2 collation/length and NUMBER mapping affect business keys; use NOT NULL/UNIQUE and typed binds. PG duplicate 23505 vs Oracle ORA-00001, statement failure vs aborted transaction differ; rollback whole service unit and use fresh transaction, do not catch broad constraint errors as success. [SQL constraints](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#constraints) · [transaction errors](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure). Oracle ORM test manual-only.

## Evidence
[Shared contract](../src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) constructs actual JpaRepositoryFactory(session), sets custom base, uses explicit Hibernate transaction; not a Spring proxy @Transactional test. Verifies interface has no save/findAll/deleteAll, same vs copied managed instance, persisted detached changes, rejected duplicate unique code; derived existsByCategory with seven matches and no match captures bounded select of id without payload/COUNT. H2 + PG17, actual SQL shape checked. Use container-managed Spring transaction integration tests when adapting config; no automatic AOP claim.

Sources: [Vlad custom base (2022-10-19)](https://vladmihalcea.com/spring-data-base-repository/), [Vlad exists query (2022-02-23)](https://vladmihalcea.com/spring-data-exists-query/), [Spring Data custom implementations](https://docs.spring.io/spring-data/jpa/reference/repositories/custom-implementations.html), [query methods](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html), [Hibernate 7.0 migration](https://docs.hibernate.org/orm/7.0/migration-guide/).

## Actual container-managed repository composition

[Repository Design](VM-16-REPOSITORY-DESIGN.md) extends the factory-level evidence with scoped @EnableJpaRepositories, fragment discovery, bounded DTOs, literal matching, tenant-safe grouping and a proxied service transaction. Seven shared H2/PG tests; Oracle19c manual-only. Earlier factory tests remain distinct evidence.
