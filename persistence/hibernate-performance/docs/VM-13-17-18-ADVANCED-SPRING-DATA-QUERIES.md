# VM-13/16/17/18 — Advanced Spring Data JPA queries, projections and streaming

> Java 25 · Spring Data JPA 4.1 / Hibernate 7.4 (existing Boot 4.1.1 module). Nine shared test methods on H2 and real PostgreSQL17 (18 intended executions, CI pending). Oracle19c manual-only. No new dependency or VM ID.

[Repository Design](VM-16-REPOSITORY-DESIGN.md) · [Specification & QueryDSL](../../specification-querydsl/README.md) · [Page/Slice/Count](../../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) · [DTO and keyset](VM-13-DTO-PAGINATION.md) · [JDBC streaming](../../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md).

## 1. Production case — filtered lists, exports and edits

A multi-tenant inspection service lists documents with optional filters, returns a small read model, and exports rows without keeping them all in memory. A frontend later submits an edit. These are three different contracts: selection, representation, and command. A repository that combines them carelessly can drop an authorization predicate, load every large payload, return a stream after its connection is closed, or merge a partial DTO over existing state.

~~~mermaid
flowchart TD
 A["Trusted tenant + validated search input"] --> B["Predicate composition"]
 B --> C["Bounded query + deterministic ordering"]
 C --> D["Closed interface / scalar record DTO"]
 C --> E["Service-owned stream transaction"]
 E --> F["Consume + close before returning connection"]
 D --> G["Read API"]
 H["Separate edit command + expected version"] --> I["Transactional scoped lookup"]
 I --> J["Managed entity change + version predicate"]
~~~

The synthetic fixture has a globally unique id, tenant, status, title, primitive priority, large payload and version. All test entities/repositories are outside the existing application scan. This lab intentionally contains unsafe examples used only in negative tests. The tenant argument represents a trusted boundary, not a proof of authentication.

## 2. Specification composition: filtering is not authorization

The existing [PaymentSpecifications](../../specification-querydsl/src/main/java/bg/hristomanov/education/specification/search/PaymentSpecifications.java) and QueryDSL tests already cover reusable optional predicates, binding and paging. In Spring Data 4.x, use Specification.unrestricted() as an elided/no-op specification for absent optional input, rather than building a chain from null. It is not a predicate that literally returns SQL TRUE and not a deny-all sentinel. When an empty set must return no matches, construct an explicit disjunction/false predicate. Do not equate empty optional filters with missing mandatory access scope.

~~~java
return tenant(tenant).and(status(status).or(title(title)));
~~~

[EntrySearch](../src/test/java/bg/hristomanov/education/querycontracts/EntrySearch.java) keeps required tenant scope outside the optional OR. The fixture uses:

| ID | Tenant | Status | Title | Priority |
| --- | --- | --- | --- | --- |
| 1 | 10 | OPEN | needle | 0 |
| 2 | 10 | CLOSED | needle | 5 |
| 3 | 10 | OPEN | other | 7 |
| 4 | 20 | CLOSED | needle | 0 |
| 5 | 20 | OPEN | other | 0 |
| 6 | 10 | CLOSED | other | 0 |

For tenant 10 and (OPEN OR needle), expected IDs 1,2,3. Without optional filters: 1,2,3,6, still tenant-scoped. Unknown status without a title returns no rows. Validate input and construct the access predicate server-side; do not allow caller-supplied predicate objects to bypass it. This is query scope, not row-level security or a replacement for authorization.

The original 2023 Specification article shows composition and ordering within a Specification. Reuse its separation of predicates, but prefer predicate-only specifications, with ordering and pagination selected by the execution boundary. Fetch joins, DISTINCT and mutation of CriteriaQuery ordering may be inappropriate for a generated COUNT query. If necessary use an explicit count specification or separate count query with equivalent business filtering and correct root cardinality. A to-many JOIN can multiply roots: EXISTS or distinct root counting must follow the actual contract, not be added blindly. See [existing count and cardinality evidence](../../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) and [relational cardinality](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md).

Spring Data 4.0 introduced PredicateSpecification<T> (From plus CriteriaBuilder) for query-type-independent predicate composition. Specification<T> remains appropriate when select query context is necessary; UpdateSpecification/DeleteSpecification are separate mutation contracts. These additional APIs are a versioned design note, not new mutation tests here. Prefer metamodel or generated Q-types for larger refactor-sensitive code; the small fixture uses field-name strings and runs actual queries.

### Fluent execution, Slice and bounded projections

~~~java
var slice = repository.findBy(
    EntrySearch.search(10, "OPEN", "needle"),
    q -> q.as(EntryView.class)
          .slice(PageRequest.of(0, 2, Sort.by("id"))));
~~~

Select a terminal operation inside the findBy function; do not return the fluent query object for later execution. Page is appropriate when total count is part of the API (some short pages avoid a count); Slice needs only hasNext. The test asserts a two-row projected Slice with hasNext=true, one SELECT without COUNT or large_payload and no increase in entity-load statistics. The actual SQL, not the Java result type alone, matters. Cap page size, allowlist public sort fields and use a unique tie-breaker. Offset/Slice still has deep-offset and changing-data limitations; use [keyset/WindowIterator](VM-13-SPRING-DATA-WINDOW-ITERATOR.md) for a suitable traversal. No benchmark or index selection claim.

## 3. Query by Example — convenient simple matching, important limits

QBE separates a probe (field values) from matching rules. Null-valued probe properties are ignored by default; primitive fields cannot be null and are included unless their paths are explicitly ignored. A default false/zero may therefore silently narrow a search. A probe is a search input; do not persist/merge it.

~~~java
var probe = QueryEntry.probe(10, "needle");
var example = Example.of(probe,
    ExampleMatcher.matchingAll().withIgnorePaths("priority"));
~~~

The unmodified probe has priority=0. With default matching, IDs = [1]; explicitly ignoring priority gives [1,2]. The test uses a bounded fluent projected Page and verifies total=2. Be explicit which fields may be matched/ignored; withIncludeNullValues can create IS NULL predicates for properties you did not intend to search. Use nullable wrappers or a separate validated criteria object where "unset" differs from zero/false. Do not create the probe directly by binding unrestricted user JSON.

matchingAny() produces an OR across the included properties. With the fixture's tenant and title probe (priority ignored), it matches [1,2,3,4,6], including a foreign tenant. QBE cannot express arbitrary nested/grouped predicates, ranges, and joins with independent cardinality policy. It is not suitable for tenant AND (A OR B) authorization logic. Use Specification/QueryDSL, explicit JPQL or a scoped fragment instead. String matching support differs across stores; for exact/prefix/contains and case-folding define literal vs pattern semantics, escaping, collation, and search index policy. [VM-16 derived query pitfalls](VM-16-REPOSITORY-DESIGN.md) has separate LIKE tests.

## 4. Projections — choose a data contract, not just a Java type

| Projection | Use | Limits |
| --- | --- | --- |
| Entity | Domain update with managed invariants | Payload/hydration, lazy graph and transaction lifetime |
| Tuple | Ad hoc scalar selection | Aliases and runtime type casts |
| Closed interface | Small read API with accessor names | Proxy semantics; nested property access can materialize joins; inspect SQL |
| Record / constructor DTO | Explicit value result, immutable scalar fields | Constructor/type agreement; record immutability is shallow |
| Dynamic projection | Internal choice among approved shapes | Class parameter is a projection selector, not arbitrary client input |

[EntryRepository](../src/test/java/bg/hristomanov/education/querycontracts/EntryRepository.java) uses a dynamic derived query with Class<T> and Pageable, plus an explicit portable JPQL constructor query:

~~~java
<T> List<T> findByTenantIdOrderByIdAsc(
    Long tenantId, Class<T> projection, Pageable pageable);
~~~

Test both [EntryView](../src/test/java/bg/hristomanov/education/querycontracts/EntryView.java) and [EntryRow](../src/test/java/bg/hristomanov/education/querycontracts/EntryRow.java), and compare the record result to an explicitly constructed JPQL DTO. All three are bounded and omit large_payload; the test checks SQL and entity-load stats. Class<T> matching the return type is consumed as projection metadata; do not use that argument as a normal query bind. Avoid overriding CrudRepository base signatures hoping for projection behavior. Closed projections can select a narrower set of attributes; open SpEL projections may need the underlying object. Do not expose arbitrary projection class selection or entities as a public JSON contract. Stable aliases matter for interface/native projections, and constructor projections need compatible Java/JDBC types.

For records containing lists or mutable data, make defensive copies when appropriate; equals/hashCode do not make a mutable component immutable. A read DTO lacking fields must not be interpreted as a full replacement aggregate. The historical records article also reconstructs entities and merges complete DTO graphs; this assumes an explicit full-state write contract. In production prefer a distinct command with allowed fields, expected version, trusted tenant and explicit semantics for omission vs null vs removal. The new [EntryService](../src/test/java/bg/hristomanov/education/querycontracts/EntryService.java) loads the scoped managed entity and changes title only. Test proves payload and priority survive, version increments and stale/foreign-tenant command is rejected. This is a sequential stale-command test plus ORM versioned update, not a new concurrent lock benchmark or general PATCH implementation. See [nested projections](VM-13-NESTED-PROJECTIONS.md) and [association lifecycle](VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) for child replacement/orphan semantics.

## 5. Streaming: ownership from JDBC to application

A Stream return type is not a guarantee of cursor retrieval, low heap use or bounded results. JPA permits provider-dependent implementations; the actual ORM, driver and transaction determine retrieval. Fetch size is a driver hint, not a row limit. Mapping to DTO avoids entity accumulation in the persistence context, but collecting all rows into a List defeats bounded consumer memory. Query plans can sort/spill/materialize server-side before returning the first row.

~~~java
@Transactional(readOnly = true)
public void consumePrefix(long tenant, int cap, Consumer<EntryRow> sink) {
    // validate trusted tenant and bounded cap first
    try (var stream = repository.streamRows(tenant)) {
        stream.limit(cap).forEachOrdered(sink);
    }
}
~~~

This is a test-specific prefix-consumption cap, NOT SQL LIMIT. The repository's JPQL constructor query has a fetch-size hint of 2; no claim that the driver fetched exactly two rows per round trip. A direct repository stream call without an enclosing transaction is rejected by Spring Data. Invoke the service through its managed proxy; consume and close before the service returns, including early exit and failures. Do not return an open resource-backed stream from a transactional service to the controller, call .parallel() on it or pass managed entities/lazy state to another thread. Never queue unbounded work per row or perform slow HTTP requests under the held connection. The source article's asynchronous cache update example needs a separate bounded immutable DTO and task/resource ownership design.

The Hikari tests observe active transaction/readOnly state and an active connection while consuming; verify the pool is released after both early termination and a thrown consumer exception, then perform a fresh successful read. They also check that the record projection does not hydrate entities. readOnly is not a universal write-enforcement guarantee. Closing the stream is necessary even if all rows were consumed. The existing [actual PG JDBC tests](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresFetchingLabIT.java) compare fetch-size result semantics and failure cleanup; neither fixture measures wire packet counts, peak heap or latency.

### PostgreSQL 17 vs Oracle 19c

| Concern | PostgreSQL17 / pgJDBC | Oracle19c / ojdbc |
| --- | --- | --- |
| Incremental JDBC retrieval | Positive fetchSize, autoCommit=false, forward-only, single suitable statement; otherwise may buffer all results | Standard setFetchSize controls retrieval; row-prefetch default 10 in the 19c driver documentation; don't mix proprietary and standard settings |
| Connection ownership | Keep transaction and cursor open until closed | Still own JPA transaction/resources while consuming; no identical pgJDBC auto-commit prerequisite for JDBC prefetch |
| Long-running read | Old snapshots may delay VACUUM cleanup | Consistent reads need undo; ORA-01555 risk |
| Large payload | text/bytea and TOAST; choose narrow projection | CLOB/BLOB, separate LOB prefetch and locator lifetime; streaming columns may change prefetch |
| Empty strings | '' differs from NULL | '' for VARCHAR2 is NULL |
| Pagination | Dialect-specific LIMIT/FETCH FIRST | OFFSET/FETCH FIRST (19c restrictions); inspect emitted SQL |
| Date and time filter | Match timestamp type/time zone; half-open range | DATE includes time to seconds; explicit TIMESTAMP/time-zone mapping; avoid untested TRUNC/implicit casts |
| Large IN sets | Driver, SQL and plan-size limits | Ordinary single-column IN list max 1000 expressions in 19c; design bounded predicates/staging; don't assume all dialects expand identically |

Avoid functions such as date(created_at) on an indexed timestamp where an equivalent explicit half-open range using validated typed boundaries is appropriate. Verify semantic equivalence, time zone and actual plan; function-based indexes are also possible when justified. Inspect the driver and generated SQL, never transfer MySQL streaming switches to PG/Oracle. A long transaction consumes a scarce pool lease and may hold a database snapshot. For a long export with slow downstream, use bounded keyset chunks and separate short transactions when business consistency permits; explicitly design high-water mark/snapshot and retry semantics. A stream does not automatically provide backpressure across an HTTP/export pipeline.

[Oracle19c manual exercise](../VM-17-18-ORACLE-QUERY-EXERCISES.md) covers filtering, projection and a standard JDBC fetch/close procedure. It is not executed in CI.

## 6. Decision and evidence

- Simple optional exact/contains filters: QBE only with explicitly reviewed probe and mandatory scope.
- Composed business predicates or authorization with nested grouping: Specifications/QueryDSL/explicit query; separate predicate from paging/count and bind values.
- Bounded read models: closed interface or record; test actual SQL and values.
- Large sequential reads: resource-owned streaming or short keyset chunks; verify correctness, lease time and driver behavior before benchmarking.

[Nine shared methods](../src/test/java/bg/hristomanov/education/querycontracts/AdvancedSpringQueryContract.java), [H2](../src/test/java/bg/hristomanov/education/querycontracts/AdvancedSpringQueryTest.java), [real PG17](../src/test/java/bg/hristomanov/education/querycontracts/PostgresAdvancedSpringQueryIT.java). Both suites have CI report guards; CI pending. No new Oracle execution, throughput measurement, network round-trip or peak-heap claim.

~~~bash
mvn -pl persistence/hibernate-performance -Dtest=AdvancedSpringQueryTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresAdvancedSpringQueryIT verify
~~~

[Exercises](../EXERCISES-ADVANCED-SPRING-QUERIES.md) · [NotebookLM](../NOTEBOOKLM-ADVANCED-SPRING-QUERIES.md).

## Original sources (direct sections reviewed 2026-12-01)

- [The best way to use the Spring Data JPA Specification (2023-03-28)](https://vladmihalcea.com/spring-data-jpa-specification/)
- [The best way to use Spring Data JPA Stream methods (2023-10-11)](https://vladmihalcea.com/spring-data-jpa-stream/)
- [Spring Data Query By Example (2023-06-27)](https://vladmihalcea.com/spring-data-query-by-example/)
- [The best way to fetch a Spring Data JPA DTO Projection (2022-08-30)](https://vladmihalcea.com/spring-jpa-dto-projection/)
- [How to use Java Records with Spring Data JPA (2024-02-24)](https://vladmihalcea.com/records-spring-data-jpa/)

Current-series primary documentation: [Spring Data JPA 4.1 Specifications](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/specifications.html), [QBE](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-by-example.html), [Projections](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/projections.html), [query methods and streams](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html), [pgJDBC cursor fetch](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor), [Oracle19c row fetch](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/resultset.html), [Oracle19c prefetch/LOB limitations](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/performance-extensions.html). The examples are independent teaching fixtures, adapted to the pinned module versions, not a copy of the historical article implementations.
