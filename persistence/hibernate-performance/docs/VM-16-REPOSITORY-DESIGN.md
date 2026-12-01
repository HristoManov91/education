# VM-16 — Spring Data JPA Repository Design: intent, fragments and transaction boundaries

> Java 25 · Spring Boot 4.1.1 / Hibernate 7.4 (existing module). Real Spring Data repository proxies, H2 and PostgreSQL 17 shared contract; CI pending. Oracle 19c manual-only. No Hypersistence Utils or Jakarta Data dependency added. Extend VM-16 rather than invent a new VM ID.

[Existing explicit repository and exists queries](VM-16-EXPLICIT-REPOSITORY-EXISTS.md) · [Spring Data traps](VM-16-SPRING-DATA-TRAPS.md) · [Repository and Unit of Work](../../repository-unit-of-work/README.md) · [Tenant isolation](VM-32-MULTI-TENANCY.md).

## 1. Production case — repository design is a correctness boundary, not just syntax

A document service lists the next page of open protocols, supports a title search and publishes a document with a durable receipt. Documents belong to separate tenants. A generated repository exposes more methods than the business needs; a caller loads an unbounded table, another calls save() on a managed entity unnecessarily, another combines tenant and status/title filters with an unsafe derived OR. Two write methods called in separate transactions can commit a published document without its receipt.

A narrower API helps callers choose the intended operation. It does not replace authorization, constraints, a correct transaction, or database row security. The negative derived-query fixture intentionally returns a foreign tenant row in the test. It is not a pattern to deploy.

~~~mermaid
flowchart TD
 S["Service: authorized tenant + use case"] --> T["One service transaction"]
 T --> P["Spring Data repository proxy"]
 P --> B["Explicit base: persist / merge / selected reads"]
 P --> F["Fragment: bounded DTO query"]
 P --> Q["Derived or explicit JPQL"]
 B --> E["Transaction-bound EntityManager"]
 F --> E
 Q --> E
 T --> R["Receipt repository (same persistence unit)"]
 R --> E
 E --> D["Database commit / rollback"]
~~~

## 2. Choose the surface before the implementation

| Choice | When | Risk / alternative |
| --- | --- | --- |
| Standard JpaRepository | Small well-understood CRUD or existing conventions | Broad findAll/deleteAll/save surface; bound every large read and review mutation semantics. |
| Selective Repository / @NoRepositoryBean | Aggregate needs a smaller API | Extra design/testing; omit operations rather than merely deprecating them. |
| Custom base class | Multiple repositories need the same deliberate persistence contract | Changes the target for every scanned repository; keep scan scoped. |
| Repository fragment | One feature needs custom JPQL/Criteria/QueryDSL, projection or provider API | Test discovery, transaction metadata and result contract; do not make a generic base for one special query. |
| Plain DAO/EntityManager | Query or persistence boundary genuinely simpler without repository abstraction | Must explicitly manage transaction and resource lifetime. |

The existing [ExplicitRepository](../src/main/java/bg/hristomanov/education/springaudit/ExplicitRepository.java) extends marker Repository and declares findById, persistNew and mergeDetached. [ExplicitJpaRepository](../src/main/java/bg/hristomanov/education/springaudit/ExplicitJpaRepository.java) extends SimpleJpaRepository; constructor takes JpaEntityInformation and EntityManager. Existing factory-level tests stay in place. The new [container configuration](../src/test/java/bg/hristomanov/education/hperf/RepositoryDesignContract.java) uses @EnableJpaRepositories(basePackageClasses=DesignDocumentRepository.class, repositoryBaseClass=ExplicitJpaRepository.class) and JpaTransactionManager. Only the dedicated teaching package is scanned, not every existing repository.

Hypersistence Utils offers BaseJpaRepository and a compatible base implementation, plus HibernateRepository alternatives for legacy broad interfaces. Its 2023 article used older Hibernate artifacts, and the 2022 restricted-repository article discusses APIs including Hibernate Session.update that no longer belong in a Hibernate 7 adaptation. Check the upstream compatibility matrix before adopting it; do not copy hibernate-60 or hibernate-63 from a historical article into this module. The local narrow interface is a small independently tested alternative, not a byte-for-byte clone of Hypersistence. No new dependency or blanket rule that JpaRepository is always bad.

### Entity state and save

Spring Data save chooses persist for an entity considered new and merge otherwise, based on its entity information (typically nonprimitive version or identifier, or Persistable.isNew). Assigned IDs alone can make detection non-obvious. A new entity may be correctly saved using standard JpaRepository; an explicitly new aggregate can use persistNew. Merge returns the managed instance, not a promise that an arbitrary detached graph is a safe PATCH. For an existing managed aggregate use a domain method in a service transaction, letting dirty checking work. Do not equate merge with SQL UPSERT, update with refresh, saveAll with a single SQL or flush with commit. Check optimistic version, unique constraints and rollback. See [entity lifecycle](../../repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md) and [dirty checking](../../repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md).

## 3. Custom fragment — actual composition

[DocumentQueries](../src/main/java/bg/hristomanov/education/repositorydesign/DocumentQueries.java) declares a small query contract; [DocumentQueriesImpl](../src/main/java/bg/hristomanov/education/repositorydesign/DocumentQueriesImpl.java) implements it with the managed EntityManager. [DesignDocumentRepository](../src/main/java/bg/hristomanov/education/repositorydesign/DesignDocumentRepository.java) extends both the explicit base interface and the fragment. Spring discovers the fragment implementation using the interface name plus Impl. The old repository-interface-name + Impl convention is deprecated. Avoid two implementations with accidental same name or duplicate signature. Custom fragments can override base behavior; ordering matters if signatures overlap, so prefer distinct intention-revealing methods.

~~~java
interface DocumentQueries {
    List<DocumentRow> nextOpenPage(long tenantId, long afterId, int limit);
}
interface DesignDocumentRepository
        extends ExplicitRepository<DesignDocument, Long>, DocumentQueries {
    // Additional explicitly chosen query methods
}
~~~

The fragment validates tenant/cursor/limit (1..100), binds parameters, uses a complete tenant predicate, sorts by unique document ID and limits in the database with setMaxResults. It selects only id and title into an immutable [DocumentRow](../src/main/java/bg/hristomanov/education/repositorydesign/DocumentRow.java) record. The lab checks two successive pages, empty final page, separate tenant, rejected oversized page and no increase in Hibernate entity-load statistics. At the actual repository proxy, the fragment's IllegalArgumentException for an invalid limit is translated to InvalidDataAccessApiUsageException; the test checks the wrapper, cause and validation message. Validate caller-controlled inputs at the service/API boundary too, and map client errors explicitly instead of exposing persistence exceptions. This is projection correctness and a bounded query contract, not a latency or allocation benchmark. ID cursor assumes stable ordering and positive IDs, not snapshot pagination across arbitrary concurrent edits. See [keyset and nested projections](VM-13-NESTED-PROJECTIONS.md).

## 4. Derived queries: readability does not prove grouping

Our counterexample is deliberately small:

| id | tenant | status | title |
| --- | --- | --- | --- |
| 1 | 10 | OPEN | literal%_title |
| 2 | 10 | CLOSED | needle |
| 3 | 20 | CLOSED | needle |
| 4 | 10 | OPEN | literalXYtitle |
| 5 | 20 | OPEN | foreign-open |

~~~java
findTop20ByTenantIdAndStatusOrTitleOrderByIdAsc(10, "OPEN", "needle")
~~~

Equivalent predicate: (tenant = 10 AND status = 'OPEN') OR title = 'needle'. Result IDs 1,2,3,4; id 3 is foreign. A limit does not fix a missing authorization predicate. Desired predicate:

~~~jpql
select d from DesignDocument d
where d.tenantId = :tenant and (d.status = :status or d.title = :title)
order by d.id
~~~

Result IDs 1,2,4. The example uses explicit @Query and Pageable; the fragment uses a separately bounded DTO query. In production validate the maximum PageRequest and sort allowlist at service/API boundary, obtain tenant from trusted auth context, do not export the intentionally bad method. Complex dynamic filters belong in Specifications/QueryDSL or a custom fragment; avoid very long names with implicit grouping. Distinguish query derivation, declared @Query, named query and custom implementation; parse errors can occur at repository creation, wrong-but-valid predicates need data tests. Authorization is not a string naming convention.

### LIKE semantics and empty inputs

Containing/StartingWith/EndingWith derived predicates escape recognized wildcard characters for literal matching; Like accepts the pattern provided by the caller. Parameter binding helps protect against SQL injection but does not stop wildcard expansion. With a search literal "%_", Containing finds only id 1. Like with "%_%" matches all nonempty titles of tenant 10, including ids 2 and 4. Define user-visible semantics (literal search or pattern), validate length/blank terms, and check cost of leading wildcards. Escape the actual dialect/driver escape character and wildcard characters when manually constructing a literal pattern. SQL NULL follows three-valued logic; a derived equality method receiving null can produce IS NULL, not an optional ignored predicate. Guard empty collections/IN predicates deliberately; do not rely on provider-specific rewriting. A case-insensitive query and index may need explicit collation/function policy. See [Spring Data query methods](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html).

## 5. Service transaction: two repositories, one Unit of Work

[DocumentPublicationService](../src/main/java/bg/hristomanov/education/repositorydesign/DocumentPublicationService.java) is created as a bean and invoked through Spring's transaction proxy. It performs tenant-scoped lookup, calls publish() on the managed entity, persists the receipt through a second repository, then explicitly flushes in this teaching fixture. The explicit flush makes the negative case stronger: after SQL has executed, a runtime exception rolls back both rows. A successful call persists the new state, increments version, and creates the receipt. An invalid tenant/id cannot change the other tenant's document. Neither test runs within an enclosing test transaction.

Default CRUD methods inherit transaction settings from the base; declared query methods need their own transaction policy or an outer service transaction. The fragment has a read-only boundary, and persistNew has an explicit write boundary. With REQUIRED, outer transaction defines the actual participation and settings. Do not add readOnly at the entire repository interface if it would unintentionally override write metadata. A method call that bypasses the service proxy (self-invocation or unmanaged object) is a different contract. Read-only is a hint/optimization with enforcement depending on configuration and DB, not authorization. Use one transaction for related changes in one persistence unit, not one transaction per repository call; cross-resource atomicity needs separate JTA/outbox reasoning. See [Spring Data transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html).

The fixture has one receipt per document ID (a synthetic globally unique document ID). It does not implement full idempotent publishing, an outbox relay, authenticated user resolution, or concurrent version-conflict testing. Production designs with tenant-local IDs should carry the tenant in identity/foreign keys as appropriate; no receipt or event should be sent outside the transaction without an explicit delivery contract.

## 6. Jakarta Data is a related API, not a drop-in Spring Data JPA replacement

The 2024 article implements generated Jakarta Data repositories backed by Hibernate StatelessSession, plus custom Spring transaction/session binding. Jakarta Data 1.0 specifies repository APIs and query/lifecycle annotations; Hibernate 7.4 documents annotation-processor-generated implementations and stateless semantics. Standard Spring Data uses runtime repository composition and JPA persistence context. A StatelessSession has no stateful first-level cache or automatic dirty checking, and association fetching/cascade/operation semantics differ. Hibernate 7.4 can generate Spring-oriented injection through ObjectProvider where Spring is available; that does not mean a stateless session automatically shares the current Spring transaction. Scope it per actual transaction, never as one shared singleton. Close it and coordinate connection ownership, rollback and transaction propagation; do not hand-roll a transaction manager casually. Pin processor/API/runtime and verify generated implementation, commit, rollback, nested calls, concurrent requests, connection lifetime and stateless write semantics on each target DB. Do not adopt another repository stack unless compile-time query validation or a stateless access model solves a measured problem. No Jakarta Data processor, generated code, StatelessSession integration or runtime test has been added in this phase.

## 7. PostgreSQL 17 and Oracle 19c

| Concern | PostgreSQL | Oracle 19c |
| --- | --- | --- |
| Query grouping | SQL AND precedes OR | Same; tenant scope requires parentheses in both |
| Page/limit | Dialect chooses row limiting (LIMIT or FETCH FIRST) | FETCH FIRST/OFFSET supported; inspect actual Hibernate-generated SQL |
| Literal vs pattern | LIKE with escape; empty string distinct from NULL | LIKE with escape; empty VARCHAR2 treated as NULL |
| Case/collation | Collation/functions and index design | NLS/collation/functions and index design; do not assume same comparison |
| Numeric ID/version | bigint / bound Java Long | NUMBER with appropriate precision / explicit bind mapping |
| Failed DML | Error may abort transaction until rollback/savepoint | Ordinary statement failure can roll back just statement; service must still roll back entire unit |
| Isolation | READ COMMITTED statement snapshot | READ COMMITTED statement-level consistency; do not infer repeatable multi-query snapshot |

JPQL compilation and Spring repository creation alone do not prove real driver binding, generated SQL, execution plan or correctness. Use actual PostgreSQL tests here and review [Oracle19c manual exercises](../VM-16-ORACLE-REPOSITORY-EXERCISES.md). For row security and owner/session context, see [VM-32](VM-32-MULTI-TENANCY.md). For broader DB-specific transaction semantics see [dialect transactions](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). The Oracle fixture is separate manual SQL, not an Oracle execution of Spring proxies.

## 8. Evidence and next decision

[Seven shared tests](../src/test/java/bg/hristomanov/education/hperf/RepositoryDesignContract.java) executed by [H2](../src/test/java/bg/hristomanov/education/hperf/RepositoryDesignTest.java) and [real PostgreSQL17](../src/test/java/bg/hristomanov/education/hperf/PostgresRepositoryDesignIT.java), intended 14 executions. Scoped real ApplicationContext/EntityManagerFactory, real repositories, service proxy, synthetic DB data. CI guards require both reports. Run:

~~~bash
mvn -pl persistence/hibernate-performance -Dtest=RepositoryDesignTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresRepositoryDesignIT verify
~~~

No Oracle runtime, benchmark, Hypersistence runtime, Jakarta Data runtime or dependency addition. Earlier factory-level and Page/Slice/reference tests remain separate evidence. [Exercises](../EXERCISES-REPOSITORY-DESIGN.md) · [NotebookLM](../NOTEBOOKLM-REPOSITORY-DESIGN.md).

## Sources (reviewed 2026-12-01)

- Vlad Mihalcea: [BaseJpaRepository, 2023-01-17](https://vladmihalcea.com/basejparepository-hypersistence-utils/); [custom repository, 2021-12-22](https://vladmihalcea.com/custom-spring-data-repository/); [custom base, 2022-10-19](https://vladmihalcea.com/spring-data-base-repository/); [restricted JpaRepository, 2022-06-07](https://vladmihalcea.com/best-spring-data-jparepository/) (direct retrieval HTTP429; substantive search-index text inspected, PARTIAL_SOURCE); [findAll](https://vladmihalcea.com/spring-data-findall-anti-pattern/); [findById](https://vladmihalcea.com/spring-data-jpa-findbyid/); [Jakarta Data integration, 2024-08-19](https://vladmihalcea.com/jakarta-data-spring-hibernate/); [derived queries, 2023-03-14](https://vladmihalcea.com/spring-data-query-methods/).
- [Spring Data selective repository interfaces](https://docs.spring.io/spring-data/jpa/reference/repositories/definition.html), [fragments/base implementations](https://docs.spring.io/spring-data/jpa/reference/repositories/custom-implementations.html), [query methods](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html), [transactionality](https://docs.spring.io/spring-data/jpa/reference/jpa/transactions.html), [Hypersistence compatibility matrix](https://github.com/vladmihalcea/hypersistence-utils), [Jakarta Data 1.0](https://jakarta.ee/specifications/data/1.0/), [Hibernate Data Repositories 7.4](https://docs.hibernate.org/orm/7.4/repositories/html_single/). The original author's examples are historical; this chapter is an independent teaching fixture using current public APIs.

## Query by Example and composed Specification scope

[Advanced Spring Data queries](VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md) extends the tenant/AND-OR counterexample with QBE primitive defaults and matchingAny, a grouped Specification, dynamic projections and a transaction-owned stream. Nine shared H2/PG tests await CI; Oracle manual-only.

## Source recheck — restricted JpaRepository

The original restricted JpaRepository article (VM-SRC-236) was directly reopened on 2026-12-01 after the previous HTTP429. Its deliberate persist/merge design is already covered by this chapter and the existing explicit repository lab. Its historical Session.update and override examples are not recipes for Hibernate 7.4. No duplicate repository or Hypersistence dependency is needed. [Spring inventory reconciliation](../../../docs/sources/vlad-mihalcea/SPRING-INDEX-INVENTORY.md).
