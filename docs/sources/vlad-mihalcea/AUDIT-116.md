# Issue #116 — incremental source coverage audit

Date: 2026-11-30. [Issue #116](https://github.com/HristoManov91/education/issues/116). Baseline: 30 planned VM lessons merged and 39 curated sources; not a complete article inventory. We inspect public indexes, then individual articles, map concept to canonical lesson and prove behavior. A link in an index is not evidence that the full article was reviewed.

## Phase A — all three index landing pages, selected SQL article review

Sources: [SQL](https://vladmihalcea.com/tutorials/sql/), [Hibernate](https://vladmihalcea.com/tutorials/hibernate/), [Spring](https://vladmihalcea.com/tutorials/spring/), accessed 2026-11-30. First pass is category-level triage; it does not assert completeness of article-level indexing or coverage.

| SQL index group | Existing canonical | Phase A / remaining |
| --- | --- | --- |
| Basics, modeling | VM-01/02/05/26 | replication, compact columns, UUID/one-to-one: pending detailed audit |
| Joins, subqueries, derived/CTE | VM-01/03 | LATERAL and all-required vs exact-set extended; join algorithms, ANY and dialect APPLY audit pending |
| Ordering, windows, pivot, fetching | VM-03/13/29 | top-N tie and empty parent extended; percentiles, pivot, random sort, MULTISET pending |
| Upsert, batching, JSON | VM-14/22/24 | existing themes; pgJDBC rewrite, vendor-specific JSON pending |
| Plans and indexes | VM-04/20/21 | index types/HOT and advanced indexes added; Auto Explain, PK/FK indexing, clustered index pending |
| Security | VM-01 and Spring Security | SQL injection source mapping pending |
| Transactions/concurrency | VM-05/06/07/24 | advisory locks added; write skew, trigger consistency, FOR NO KEY UPDATE, physical/logical clock pending |
| Stored procedures | VM-23 | PG function examples existing; Oracle/MySQL/SQL Server manual-only pending; jOOQ optional |
| Audit and CDC | VM-27 | audit triggers/CDC pending (actual CDC not demonstrated) |
| Monitoring and tuning | VM-21/26 | generic/custom plan added; tuning/PMM, transaction logging pending |
| Distributed SQL | existing System Design topics | Yugabyte-specific claims pending scope review; no cluster runtime |
| Spring partitioning category | VM-02/04/25 | VM-31 new DB lesson; Hibernate mapping and migrations still follow-up |

## Article-level reviewed subset (7 direct primary source URLs)
See `catalog.yaml` VM-SRC-040–046 for canonical URLs, publication date where verified, scope and implementation links. LATERAL, parent filters, index types, HOT, advisory locks and partitioning inspected; plan_cache_mode was reached by index click, follow-up returned HTTP 429, so precise plan behavior is sourced to PG17 PREPARE. Mark partial-source, not fully reviewed. No external paid material copied. Additional official docs are listed directly in each lesson.

| Article / concept | Outcome | Evidence |
| --- | --- | --- |
| LATERAL | EXTENDED VM-03 | actual top-N, left/inner and window parity test |
| Parent filter | EXTENDED VM-03 | at least one vs all required vs only allowed vs exact set |
| PG index types | EXTENDED VM-04 | six access methods + predicates; GiST/SP-GiST/BRIN official docs extension |
| HOT | EXTENDED VM-04 | transaction-local HOT counters |
| Advisory locks | EXTENDED VM-07 | transaction/session behavior, two JDBC connections |
| plan_cache_mode | EXTENDED VM-18 | forced plans/counters; PG17 docs primary evidence |
| Spring/Hibernate table partitioning | NEW VM-31 | RANGE routing and pruning, constraints; ORM variant remains architecture note |

[SQL lab](../../../database/sql-labs/README.md) contains 9 new real PostgreSQL IT methods and dedicated CI guard. Phase A merged in PR #126 (all three CI checks successful after isolating HOT statistics by physical connection). No latency claims.

## Remaining work / exit criteria

- Full article-by-article URL inventory and duplicate detection for all three indexes; continue from category triage and curated subset, do not claim all links validated.
- Finish SQL gaps, then Hibernate/JPA (types/associations, equals/hashCode, natural ID, dynamic update, StatelessSession, enhancement, query plan, soft delete), then Spring (connection management, routing, repository base, WindowIterator, read-only optimization, testing).
- For each remaining article record canonical URL and date/version when available; distinguish INDEXED_ONLY, COVERED (verified chapter/test), EXTENDED, NEW, OUTDATED, DUPLICATE, OUT_OF_SCOPE and MANUAL_ONLY; tag evidence, not just a topic name.
- Validate links, review code and tests, require green CI per block. Oracle 19c and external CDC remain manual/concept-only unless actually tested.
- #116 stays open until detailed audit and necessary lessons are reviewed/merged. Future articles are new maintenance, not reason to leave a completed bounded audit open forever.

## Phase B — SQL inventory and correctness extensions (2026-11-30)

[SQL index inventory](SQL-INDEX-INVENTORY.md): 108 distinct entries, topic mappings and evidence categories; this completes snapshot enumeration, not article-level URL verification. Catalog grows from 46 to 64 sources (+18, including 6 partial-source HTTP 429 cases); VM IDs stay 31. Four articles (auto_explain, tuning, MDC, replication) inform a manual/architecture note, not tested cluster. Six extension chapters, ten PG17 IT methods. Prior #126 implementation status reconciled to merged.

| Block | Evidence |
| --- | --- |
| VM-03 | Controlled three join plans, exact multiplicity, ANY/ALL, percentile and pivot |
| VM-06 | RR cross-row trigger write skew vs SSI, rollback and SQLSTATE |
| VM-07 | FK index metadata, strong vs weak lock and real child insertion |
| VM-14 | Server statement-level trigger distinguishes JDBC rewrite, duplicate rollback |
| VM-27 | Committed audit history vs rolled-back operation |
| VM-21/26 | Manual auto_explain, tuning, transaction correlation, replication; no runtime evidence |

New lab not run locally, targeted PG17 CI mandatory. Other SQL articles (including some vendor-specific and already-related material) still INDEXED_ONLY, full review outstanding. Proceed with remaining source triage and Hibernate/JPA then Spring, preserve #116 open. Source access failures are explicit in catalog; no claimed full article review of those six.

## Permanent database comparison requirement (#116, 2026-11-30)

All current and future DB-dependent SQL/Hibernate/JPA/Spring lessons must explain Oracle 19c alongside PostgreSQL 17 whenever SQL, runtime behavior, ORM dialect/driver, errors, consistency or operational trade-offs differ. For shared behavior note parity rather than duplicate. Give equivalent Oracle examples or explicitly no direct equivalent with alternative and trade-offs, official versioned sources and separate evidence. Oracle examples remain manual-only until real Oracle execution; no H2/PG proxy validation or invented performance claims.

[Advanced VM-20 comparison](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md) covers Phase A and Phase B, with links in all 11 advanced chapters and a [manual Oracle SQL script](../../../database/sql-labs/sql/oracle/vm116-advanced-sql.sql). This supplements the 19 PG17 ITs, does not claim additional Oracle CI. Applies to remaining SQL sources and future ORM/Spring blocks. [General learning contract](../../LEARNING-MODULE-TEMPLATE.md).

## Retrospective cross-engine coverage and navigation (2026-11-30)

User requirement: when opening a topic (e.g. transactions), the shared concept and PostgreSQL/Oracle differences must be discoverable there, without a separate Oracle silo. Retrospective pass over all 31 VM canonical chapters: concise in-topic DB comparison + link to detailed theme guide; root/module/learning indexes link to [database/README](../../../database/README.md). No duplicate Maven module. Five detailed comparative guides: [transactions](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md), [SQL types/constraints/DDL](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md), [advanced SQL](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md), [ORM/JDBC](../../../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md), [distributed persistence](../../../spring/messaging/POSTGRESQL-ORACLE-DISTRIBUTED-PERSISTENCE.md). Additional manual Oracle SQL scripts and two-session runbook; official Oracle 19c and PostgreSQL 17 docs ground differences. No Oracle environment/driver execution, no new automated Oracle tests; mark manual-only. This is coverage improvement, not completion of the full Vlad source audit. The 78 indexed-only SQL items and remaining ORM/Spring source audits remain outstanding.

## Phase C — Hibernate / JPA mappings and write/read models (2026-11-30)

Selected sections of 11 public Vlad articles, VM-SRC-065–075, reviewed; current Hibernate 7.4 guide/API used to adapt older examples (KeyType.NATURAL, @Generated events, @Synchronize limits). No paid course content copied. Source dates are recorded only where captured; a null date is not a fabricated date. This is a targeted mapping block, not a complete Hibernate article inventory.

| Extension | Evidence |
| --- | --- |
| [VM-10 identity and associations](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) | stable HashSet/detached/proxy equality, shared PK/FK, composite association key and negative duplicates |
| [VM-14 dynamic update](../../../persistence/hibernate-performance/docs/VM-14-DYNAMIC-UPDATE.md) | actual SET-list capture and version predicate, stale writer |
| [VM-19 Natural ID cache](../../../persistence/hibernate-performance/docs/VM-19-NATURAL-ID-CACHE.md) | separate H2 JCache sessions, key resolution + entity hits |
| [VM-22 calculated/read models](../../../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md) | generated default, formula refresh, @Synchronize, @Immutable |
| [VM-27 soft delete](../../../persistence/hibernate-performance/docs/VM-27-SOFT-DELETE.md) | ORM invisibility vs physical row and UNIQUE |

8 shared test methods on H2 and PG17 plus one H2 natural-ID cache method (17 new test executions intended); targeted CI requires each report, no new dependencies. [Oracle manual script](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) covers SQL constraints, versioned DML, conditional uniqueness, numeric flags, default and view; it does not run Hibernate on Oracle. No Oracle execution or benchmark. DB-specific explanations are linked locally and in [database index](../../../database/README.md). Local environment lacks Maven/JDK25/Docker; runtime validation pending CI.

Phase A (#126) and Phase B/cross-engine retrospective (#127) merged. Catalog: 75 source entries, 31 VM IDs; prior phase statuses reconciled. Remaining: 78 indexed-only SQL items and unresolved/partial-source entries; remaining Hibernate index (type converters/timezone, association fetching, enhancement, identifier variants, locking, query cache/plan, batch/stateless coverage review etc.) and Spring index still require article-level triage. StatelessSession already has runnable evidence in webinar chapter; extend only if genuine gap. #116 remains open; no exhaustive coverage claim.

## Phase D — advanced Hibernate performance (2026-11-30)

Phase C (#128) merged with all four CI checks successful; reconcile its catalog status. Phase D adapts ten selected public Vlad articles, VM-SRC-076–085, to actual Hibernate 7.4 APIs and adds five canonical topic extensions. The old Hibernate Maven enhancer coordinates, historical exact query cache miss counts and global fetch assumptions are not copied as current behavior.

| Topic | Evidence |
| --- | --- |
| [VM-09 bytecode enhancement](../../../persistence/hibernate-performance/docs/VM-09-BYTECODE-ENHANCEMENT.md) | enhanced/unenhanced basic lazy columns, separate lazy groups, inline dirty tracker and persisted version |
| [VM-12 fetching](../../../persistence/hibernate-performance/docs/VM-12-BATCH-SUBSELECT-FETCHING.md) | SELECT/BATCH/SUBSELECT/JOIN exact result parity and SQL counts |
| [VM-15 read-only entities](../../../persistence/hibernate-performance/docs/VM-15-READ-ONLY-ENTITIES.md) | scalar mutation ignored vs existing modifiable entity, explicit bulk DML remains possible |
| [VM-17 plan cache/padding](../../../persistence/hibernate-performance/docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md) | actual ORM hit/miss and SQL executions, 5/6/7 positive IN values same shape |
| [VM-14 versioned bulk](../../../persistence/hibernate-performance/docs/VM-14-BULK-OPTIMISTIC-LOCKING.md) | lost update reproduced and version increment rejects stale writer |

Seven shared methods intended on H2 and PG17 (14 executions); CI reports required. New build-only org.hibernate.orm:hibernate-maven-plugin uses Boot-managed Hibernate version and exact fixture include, no runtime dependency added. Bytecode test must fail if enhancement does not occur. Existing StatelessSession/Blaze/batching tests remain, not duplicated. Each new chapter has Oracle19c/PG17 comparison and manual validation paths reusing prior Oracle DML and transaction fixtures. No Oracle runtime, benchmark or DB plan-cache hit claim.

85 curated source entries, 31 VM IDs, no new Maven module. Targeted ORM performance block, not exhaustive Hibernate review. Remaining SQL indexed-only entries, unreviewed Hibernate mappings/identifiers/types/concurrency/tenancy and Spring source audit stay outstanding. #116 open; update inventory/coverage on later evidence.

## Phase E — Spring and Spring Data performance (2026-11-30)

Phase D (#129) merged after all three workflows passed; one earlier Maven Central HTTP 429 prevented model resolution, retry of failed job succeeded (not a test failure). Catalog phase D status reconciled. Phase E directly inspected eight extension articles and one Testcontainers article, VM-SRC-086–094 (94 curated total, 31 VM IDs). [Spring index snapshot](SPRING-INDEX-INVENTORY.md): 65 entries; 46 indexed-only and 2 HTTP 429 partial-source. Remaining sources not declared covered. Current API differences: Spring lazy read-only DataSource support, Boot 4.1 documented lazy property, Hibernate provider promise warning, no removed Session.update, modern WindowIterator.

| Extension | Evidence |
| --- | --- |
| [VM-05 lazy connections](../../../persistence/hibernate-performance/docs/VM-05-SPRING-LAZY-CONNECTIONS.md) | eager/lazy lease counts, resource-local provider promise and actual rollback |
| [VM-26 routing](../../../persistence/hibernate-performance/docs/VM-26-SPRING-READ-WRITE-ROUTING.md) | two independent targets, REQUIRED / REQUIRES_NEW, stale read, PG-only actual read-only 25006 |
| [VM-16 explicit repository and exists](../../../persistence/hibernate-performance/docs/VM-16-EXPLICIT-REPOSITORY-EXISTS.md) | actual JpaRepositoryFactory/custom base, persist/merge state, duplicate constraint, bounded ID projection |
| [VM-13 WindowIterator](../../../persistence/hibernate-performance/docs/VM-13-SPRING-DATA-WINDOW-ITERATOR.md) | stable tied sort keys, exact IDs, bounded SQL, no count |
| [VM-19 memoization](../../../persistence/hibernate-performance/docs/VM-19-REQUEST-MEMOIZATION.md) | explicit owned Java scope, cached null, failure retry, invalidation |
| [VM-21 transaction testing](../../../persistence/hibernate-performance/docs/VM-21-TRANSACTION-BOUNDARY-TESTING.md) | observed commit and rollback via independent connection, explicit cleanup |

8 shared methods for H2 and PG17 plus one PG-only and three pure Java memo tests (20 intended executions). Existing dependencies and CI report guards; no new runtime/build dependencies or Maven modules. Routing demonstrates independent data targets (H2 separate DBs, PG two schemas), not replication; factory test manually controls native ORM transactions, not Spring AOP. Reuse existing Spring proxy/propagation tests. Oracle19c comparisons and manual validation paths in every chapter, no Oracle runtime claims. No performance benchmark. Full SQL/Hibernate/Spring source-level audit remains open; indexed-only and HTTP 429 articles still need review, and remaining gaps must be checked before #116 closure.

## Phase F — domain types, UUID, and remaining source review (2026-11-30)

Phase E #130 merged after all three CI checks passed; catalog statuses reconciled. Reopened original three public indexes; [Hibernate category triage](HIBERNATE-INDEX-TRIAGE.md) added, not a full article-level inventory. Added 15 source records VM-SRC-095–109 (13 selected sections inspected, 2 partial due HTTP 429). Eight inspected type/key sources feed new extensions; five SQL articles map to already-covered concepts (logical order, relationships, natural/surrogate keys, LEFT JOIN, CTE and parent ranking); no duplicate lessons. Exact source-specific CTE fixture not reproduced. Other SQL articles opened but not fully reviewed are not counted.

- [VM-22 temporal and domain types](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md): offset/instant/region distinction, DST gap/overlap, half-open day range, explicit converters, leap-year sentinel, enum code/constraint.
- [VM-11 UUID and key storage](../../../persistence/hibernate-performance/docs/VM-11-UUID-AND-KEY-STORAGE.md): generated UUID, natural/surrogate/sequence/TSID trade-offs, PG scalar size vs Oracle NUMBER/RAW storage. No TSID implementation or benchmark.
- Five common contracts for H2 and PG17 plus two PostgreSQL-specific tests (12 intended executions), no dependencies, CI guards required. [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-domain-types.sql) for native temporal/RAW/check/NUMBER behavior; Oracle ORM not run.
- Updated SQL/Spring inventories: 71 SQL and 45 Spring entries remain indexed-only. Hibernate full article-level URL inventory still outstanding. 109 curated sources, 31 VM IDs; no source audit closure or personal learned status.

Next priorities: JPA lock mode/aggregate version and retry, multi-tenant database isolation, remaining query/projection and Oracle execution diagnostics; continue classification of every outstanding relevant source. No claim exhaustive coverage.

## Phase G — JPA advanced locking and aggregate versioning (2026-11-30)

Phase F #131 merged after three CI checks passed; catalog and inventory statuses reconciled. Directly reopened and inspected selected sections of 11 public articles VM-SRC-110–120. [JPA 3.2 locking spec](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [Hibernate 7.4 LockMode](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/LockMode.html), [OptimisticLocking](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/OptimisticLocking.html), Spring Data and official PG17/Oracle19c docs used for current contract. Historical internal listener and Session.update code not ported. Explicit root coordination is our adaptation; no guarantee automatic graph locking.

- [VM-07 JPA lock modes/aggregate](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md): normal vs explicit optimistic validation, deferred vs immediate force increment and rollback, child-level versions permit write skew (120 over capacity 100), shared-root versioned writer protocol prevents it (100 and loser child rollback), Spring Data @Lock query metadata, real PG row lock compatibility.
- [VM-07 versionless/retry](../../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md): ALL vs DIRTY disjoint updates, same-column rejection, detached merge negative case, fresh resource-local JPA contexts, bounded retry/no retry business errors. Native SQLSTATE/ORA errors documented separately; helper only retries known JPA optimistic failures.
- Nine shared tests in H2 and PG17 plus one PG-only compatibility test (19 intended executions), existing Maven dependency graph, CI guard for test counts. [Oracle manual setup](../../../database/sql-labs/sql/oracle/vm116-aggregate-locking.sql) and [two-session exercises](../../../database/transaction-labs/ORACLE-JPA-LOCKING-EXERCISES.md), no Oracle execution. No new module or performance benchmark.
- Catalog: 120 curated source records / 31 VM IDs; SQL 70 and Spring 44 indexed-only. Hibernate full article-level URL inventory and source verification remain open; topic-level triage only. #116 remains open. Next multi-tenant isolation, advanced query/projection, listeners/audit and Oracle diagnostics plus remaining source classification.

## Phase H — Multi-tenancy & Database Isolation (2026-11-30)

Phase G #132 initially failed because the native Hibernate 7.4 optimistic read-validation exception was not recognized by the assertion; fixed to accept the specific OptimisticEntityLockException without accepting arbitrary failures. All four checks then passed; merged. Inventory status reconciled. The three original Vlad multitenancy articles were directly reopened, VM-SRC-121–123, with public dates. Historical enum/default tenant and MySQL catalog API replaced by explicit tenant authorization and current Hibernate 7.4 API. Official Hibernate 7.4 guide/Javadocs and exact 7.4.5 source, PG17 schemas/RLS/CREATE POLICY, Oracle19c ALTER SESSION/DBMS_RLS/DBMS_SESSION consulted. RLS/VPD and test fixtures are original extensions, not attributed to Vlad.

- New independent [VM-32](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) is not a new Maven module: shared discriminator, per-schema/database routing, trusted authorization and scope, tenant-scoped unique/FK, pooled context state, RLS/VPD and ops decision contract.
- Five common H2/PG tests and five PG-only tests (15 intended executions); actual PG separate schemas and databases within one disposable server, same fixture credentials, no proof of separate hardware or hard schema privileges. Native SQL negative control, nonowner RLS test, bound transaction-local GUC, cross-tenant writes rejected and reuse same PID. GUC is mutable by runtime role: defense against missing WHERE, not arbitrary SQL or compromised credentials.
- [Oracle manual VPD](../../../database/sql-labs/sql/oracle/vm32-vpd-tenant.sql) and [manual exercises](../../../database/sql-labs/docs/VM-32-ORACLE-TENANT-EXERCISES.md): real SESSION_USER scope, update_check, edition/licensing/privileges, context cleanup. No Oracle execution.
- 123 curated original-source records / 32 VM IDs. SQL 70 and Spring 44 indexed-only, partial sources and full Hibernate article-level inventory remain outstanding. #116 open; next advanced HQL/JPQL/projections, listeners/audit and Oracle diagnostics, then bounded article review. No benchmark or personal learned claim.

## Phase I — Advanced HQL, JPQL & Projections (2026-11-30)

Phase H #133 merged after all four CI checks passed; VM-32 status reconciled. Reopened Hibernate public index and VM-SRC-009, inspected selected sections of 11 additional original Vlad articles (VM-SRC-124–134). [JPA 3.2 spec](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) §4.2.1.1 and §4.4.5, [HQL 7.4 guide](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/), exact 7.4.5 QueryProducer API, official PG17 aggregates and Oracle19c set/JSON operators used to adapt older examples. No copied source fixture or obsolete transformer/extra dependency.

- [VM-12 multiple collections](../../../persistence/hibernate-performance/docs/VM-12-MULTIPLE-COLLECTION-FETCH.md): actual multiple-bag negative control, relational product count, bounded parent ID page and split collection fetch in one stateful session.
- [VM-13 nested projections](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md): typed HQL records, empty parent and repeated child labels, TupleTransformer/ResultListTransformer, managed entity in record, native constructor mapping. Blaze MULTISET discussed; native PostgreSQL independent JSON aggregates tested, NOT Blaze MULTISET API.
- [VM-17 advanced queries](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md): JPA3.2 set/range joins, HQL windows/CTE/recursion, deterministic frame/order and bounded cyclic traversal (not cycle detection). SQL basics reused.
- Nine shared H2/PG17 methods plus two PG-specific (20 intended executions), same Maven module/dependencies. [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-advanced-queries.sql) includes native MINUS, JSON_ARRAYAGG/CLOB, ROW_NUMBER/SUM window and recursive factoring; no Oracle runtime execution. Exercises and NotebookLM.
- 134 curated source records / 32 VM IDs. 70 SQL and 41 Spring indexed-only. jOOQ MULTISET article not individually reopened; remains indexed-only. Hibernate full article-level inventory and partial sources outstanding; #116 stays open. Next listeners/audit and Oracle diagnostics. No performance benchmark or personal learning claim.

## Phase J — Entity Listeners & Auditing (2026-11-30)

#134 merged, all CI successful. Five public Vlad article sections inspected, VM-SRC-135–139. [VM-27 lifecycle auditing](../../../persistence/hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md) adapts reusable embeddable fields and entity listeners, historical GeneratorType to modern BeforeExecutionGenerator, custom Envers revision actor and ValidityAuditStrategy, Spring Data auditing with actual isolated Spring context. Historical root listener article linked to explicit root coordination rather than reproducing SPI; Spring Data Envers article reviewed as concept, no RevisionRepository integration claim. Six shared H2/PG tests plus one Spring H2 test (13 intended executions); actual flush/rollback, no-op, deletion, shared revision, REVEND, bulk/native bypass and missing actor controls. [Oracle manual trigger](../../../database/sql-labs/sql/oracle/vm116-audit-lifecycle.sql), no Oracle execution. No new dependencies or module. 139 curated records / 32 VM IDs; 70 SQL and 38 Spring indexed-only, partial sources and full Hibernate inventory unresolved. Next Oracle execution diagnostics, then remaining source classification. #116 open.

## Phase K — Oracle execution diagnostics (2026-11-30)

#135 merged with all three CI workflows successful; #116 reopened after premature automatic closure. Reopened VM-SRC-020 and individually inspected VM-SRC-140 (140 curated original records, 32 VM IDs). Oracle 19c DBMS_XPLAN, V$SQL/V$SESSION/V$SQL_PLAN_STATISTICS_ALL, DBMS_STATS, ACS, histograms and licensing; PG17 EXPLAIN/PREPARE; Hibernate 7.4 Query API. [VM-04/18/21](../../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) extends existing topics without new module. Manual Oracle script (10k synthetic rows, explicit correctness assertions), matching PG script, three PG17 integration tests for real skew cardinality and statistics, date boundaries and per-loop row semantics; CI pending. No new dependencies, no Oracle runtime proof, no Hibernate-on-Oracle integration claim or performance benchmark. Remaining article inventory and partial-source verification stay open.

## Phase L — transaction source audit and correctness gaps (2026-11-30)

#136 merged after all three CI workflows succeeded. Reviewed 11 additional accessible Vlad article sections, re-reviewed VM-SRC-056, and recorded 3 partial HTTP 429 entries (VM-SRC-143/149/151); not counted as reviewed. 154 curated source records / 32 VM IDs (including partial entries). [VM-06/07](../../../database/transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md) expands conditional debit and credit rollback, RC vs transaction-snapshot phantoms/read skew, RU behavior, failed statements/savepoints, low-precision timestamp vs numeric version. Seven PG17 integration tests, Oracle19c manual SQL and two-session exercises, no new dependencies. PG/Oracle comparison near each concept; official versioned docs; no Oracle runtime/benchmark claim. CI pending. SQL 55 indexed-only, 8 partial; Spring 38 indexed-only, 2 partial. Hibernate full inventory still outstanding. Issue #116 remains open.

## Phase M — Stored Procedures, Functions & JDBC integration (2026-11-30)

#137 merged with three successful workflows. Reopened the public SQL index, read selected sections of six routine articles (VM-SRC-155/157–161); SQL Server jOOQ article returned HTTP 429 (VM-SRC-156 partial). Current pgJDBC docs, PG17 CALL/cursors/transaction management, Oracle19c JDBC extensions/AUTHID/packages, Jakarta Persistence 3.2 and Hibernate 7.4 ProcedureCall API checked. Historical PG-only FUNCTION claim predates PG11. [VM-23](../../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md) extends existing topics with seven PG17 JDBC and two PG17 Hibernate tests (nine intended executions), manual Oracle package/REF CURSOR/IN OUT/transaction ownership and Java snippets, negative late-commit watermark control, exercises and NotebookLM. No new dependencies, Oracle runtime, jOOQ/Redis/CDC runtime or performance claim. SQL Server/MySQL notes reviewed only for shared contract. Source catalog: 161 unique records including partial entries, 32 VM IDs. Corrected SQL index inventory from 108 to 116 entries (eight omitted rows added as indexed-only); SQL 56 indexed-only, 9 partial. Spring unchanged, Hibernate full article inventory outstanding. CI pending. Keep #116 open.

## Phase N — JDBC statement caching and connection budgets (2026-11-30)

#138 merged after four successful workflows. Reopened SQL/Spring indexes, inspected seven original Vlad articles (VM-SRC-162–168, SQL and Spring cross-list counted once); one earlier catalog URL VM-SRC-027 could not be retrieved, retained as unresolved rather than claiming current review. Verified actual pgJDBC server-prepare/property docs, PG17 PREPARE/views/connection limits, Oracle19c JDBC statement-and-resultset-caching/OPEN_CURSORS/SESSION_CACHED_CURSORS/V$OPEN_CURSOR/V$RESOURCE_LIMIT/cursor sharing, Hikari docs and OWASP. Corrected old Oracle JDBC documentation URL. [VM-05/18/21/26](../../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) extends existing topics: seven PG17 integration tests for driver threshold, same-physical Hikari reuse, disabled cache, safe binds, parameter types, DDL result-shape failure and rollback, returned lease cleanup. Oracle manual standalone Java + read-only SQL; explicit cache and logging/attribution reviewed conceptually. No new dependencies, VM IDs, Oracle execution, MySQL runtime, Hypersistence Utils runtime or benchmark. 168 distinct catalog source records including partial/unresolved, 32 VM IDs. SQL 50 indexed-only, 9 partial; Spring 36 indexed-only, 2 partial. Hibernate full inventory still outstanding. CI pending. Keep #116 open.

## Phase O — Advanced Pagination & correct counts (2026-11-30)

#139 merged after four successful workflows. Reviewed four original public Vlad articles (VM-SRC-169–172; dates and canonical URLs checked), PG17 LIMIT/SELECT/row comparison/index docs, Oracle19c SELECT/ROWNUM/comparison/concurrency docs, Spring Data 4.1 scrolling/query methods. [VM-03/04/13/17 advanced pagination](../../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) reuses existing DTO/WindowIterator/Page/Slice/collection fetch material and extends only gaps: eight actual PG17 integration tests (fixed Top-N vs ties, mixed nullable seek, backwards traversal, separate-session insert/delete, mutable sort keys, 10k-row offset vs seek plan, correct parent/group/window count, RC vs RR count consistency). Two additional Spring/H2 QueryDSL tests of the internal typed PaymentCursor/PaymentSeekPage path, tied timestamp/filters/no count/last returned cursor/exact-size/empty/invalid size. PG real plans observe rows delivered to Limit, not physical scan or speed claim. Oracle19c manual PL/SQL assertions and two-session exercises with explicit OR predicates, FETCH FIRST/ROWNUM and READ ONLY; Oracle not executed. No new dependency/VM ID, no Blaze keyset runtime, no signed external cursor codec, no Oracle QueryDSL runtime claim. Exercises and NotebookLM prompt. 172 catalog source records including partial/unresolved, 32 VM IDs. SQL 47 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial. Hibernate full inventory still outstanding. CI pending. Keep #116 open.

## Phase P — Advanced JSON & relational integration (2026-11-30)

#140 initially had a QueryDSL invalid-page assertion failure because Spring repository exception translation wrapped IllegalArgumentException. Moved validation to service boundary, kept repository defensive check, all four workflows then succeeded and #140 merged. Opened SQL JSON index and Hibernate JSON category. Read selected sections of eight additional original Vlad articles (VM-SRC-173–180; exact dates from source), re-read existing VM-SRC-069 DynamicUpdate section, two follow-up source retrievals returned HTTP429 (VM-SRC-181/182 remain partial, not individually reviewed). Primary docs: PG17 JSON types and SQL/JSON functions, Oracle19c storage/strict keys/JSON_VALUE/QUERY/EXISTS/TABLE/indexes/mergepatch, Hibernate 7.4 JSON mapping. [VM-22/23/04](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) extends existing topics with seven PG17 JDBC contracts (JSON vs JSONB, missing/null/empty, typed/error policy, JSON_TABLE/lateral, controlled index eligibility, required domain constraints and idempotent backfill, stale replacement/patch/CAS) and three Hibernate PG17 tests (typed record/list round trip and defensive value, dynamic update SQL, native patch stale entity/refresh/rollback). Oracle19c manual script with strict/unique keys, CLOB, JSON_VALUE/TABLE, virtual column/function-based index, versioned backfill, MERGEPATCH null deletion and CAS. Oracle not executed; no Oracle ORM runtime, MySQL/SQL Server runtime, Hypersistence Utils dependency or benchmark. Exercises/NotebookLM and cross-topic links; 182 catalog records including partial/unresolved, 32 VM IDs. SQL 43 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; complete Hibernate URL inventory still outstanding. CI pending. Keep #116 open.

## Phase Q — Change Data Capture, audit and recovery (2026-11-30)

#141 merged after all four green workflows. Inspected four original Vlad articles (VM-SRC-183–186; dates and exact URLs from source), repeated PG audit trigger source VM-SRC-060 HTTP429, kept partial. Primary docs PG17 logical decoding/test_decoding/SQL functions/slots, Oracle19c LogMiner and DBMS_LOGMNR, current official Debezium PG/Oracle connector docs. [VM-27](../../../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) expands prior audit/CDC architecture note with five PG17 WAL tests (non-streaming committed DML only, shared business/outbox XID and rollback, replica identity before-image, peek/get and temporary slot lifecycle, commit order vs ID order); two real local SQL sink tests of complete versioned projection, durable inbox/duplicate fingerprint, tombstone and rollback/replay; one real PG multi-row audit/actor context test. [Operations runbook](../../../database/sql-labs/docs/VM-27-CDC-OPERATIONS-RUNBOOK.md) compares WAL/LSN/slots and Oracle redo/SCN/LogMiner, supplemental logging, snapshots, retention/heartbeat, failover and restart; config snippets and bounded Oracle mining are manual-only. Oracle sandbox trigger/outbox assertions and session actor reset, no Oracle runtime claim. No end-to-end Debezium/Kafka or Oracle connector execution, no new dependencies/VM ID, no benchmark. Exercises/NotebookLM and cross-topic navigation. 186 catalog records including partial/unresolved, 32 VM IDs. SQL 39 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; complete Hibernate URL inventory still outstanding. CI pending. Keep #116 open.

## Phase R — Advanced UPSERT, MERGE and bulk import/export (2026-11-30)

#142 merged after all three green workflows including eight CDC tests. Reopened SQL index and clicked articles VM-SRC-187–191, inspected selected sections and confirmed posted dates. Primary docs PG17 INSERT/MERGE/COPY, pgJDBC CopyManager API, Oracle19c MERGE/standard JDBC batching/PLSQL bulk SQL/SQL*Loader, Hibernate7.4 HQL. [VM-14/23/24/25](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) extends existing topics: eight PG17 JDBC contracts for conditional conflict/RETURNING, duplicate input 21000, PG17 MERGE actions and explicit complete-snapshot tenant deletion, actual observed competing unique-key lock with ON CONFLICT vs MERGE 23505, client CSV round-trip preserving null/empty/quotes/comma/newline/Unicode, COPY ON_ERROR conversion versus CHECK/rollback, bounded stage/dedupe/guard/receipt replay, input and target revision conflict and injected failure rollback. Receipt and target in one local TX; cooperating tenant owner required for precheck. Oracle19c manual MERGE/duplicate stage/PLSQL FORALL SAVE EXCEPTIONS assertions and two-session absent-key schedule, Oracle runtime not executed. MySQL/SQL Server batch, HQL conflict, Oracle loader/external tables and multi-chunk architecture described, no new runtime claim for them. No new dependencies/VM ID/benchmark. Exercises and NotebookLM plus cross-topic links. 191 catalog records including partial/unresolved, 32 VM IDs. SQL 34 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; full Hibernate URL inventory still outstanding. CI pending. Keep #116 open.

## Phase S — Advanced relational semantics and report cardinality (2026-11-30)

#143 merged after all four green workflows. Inspected selected public sections of seven new original articles VM-SRC-192–198 (dates and URLs verified), re-read existing EXISTS VM-SRC-025 and LATERAL VM-SRC-040; follow-up ANY and all-children articles HTTP429, retained historical evidence and explicit recheck limitations. Primary docs PG17 table expressions/subqueries/SELECT, Oracle19c SELECT/APPLY/USING/SAMPLE/scalar and correlated subqueries, Hibernate7.4 HQL. [VM-01/03](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md) extends existing topics with eight PG17 JDBC contracts: bounded CROSS grid/full composite tenant join, USING versus NATURAL, FULL reconciliation and null-safe equality, independent child fanout and preaggregation, scalar 0/1/many/chained LATERAL and empty aggregate, unqualified outer-column capture/NOT IN versus EXISTS, derived LAG rate and reset/zero time, random exact top-N versus seeded approximate sample. Oracle19c manual SQL assertions and dialect comparison; no Oracle runtime, HQL/jOOQ execution, benchmark, dependency or new VM ID. Exercises and NotebookLM plus cross-topic navigation. 198 catalog records including unresolved, 32 VM IDs. SQL 27 indexed-only, 9 partial; Spring 35 indexed-only, 2 partial; full Hibernate URL inventory outstanding. CI pending. Keep #116 open.
