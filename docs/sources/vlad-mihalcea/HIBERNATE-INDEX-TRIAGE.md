# Hibernate public index — topic triage (2026-11-30)

Reopened [Hibernate index](https://vladmihalcea.com/tutorials/hibernate/) together with [SQL](https://vladmihalcea.com/tutorials/sql/) and [Spring](https://vladmihalcea.com/tutorials/spring/). Category-level triage only; the lengthy Hibernate index is not yet a complete canonical URL inventory. Existing source IDs are in [catalog.yaml](catalog.yaml). Labels below are our topic summaries, not a copied article list. INDEXED candidate is not article review. Do not mark coverage just because a heading matches.

**Phase AF update (2026-12-01):** use the new [article-level inventory](HIBERNATE-INDEX-INVENTORY.md) for the current queue. This older category triage and phase notes are retained as history; exact canonical reconciliation and individual reviews are still in progress.

| Group | Current material | Remaining candidate scope / decision |
| --- | --- | --- |
| General performance and portability | VM-21/30, webinar, PG/Oracle guides | Oracle-specific performance recommendations, doWork, slow-query attribution; verify article details and generated SQL |
| Bootstrap / schema | VM-25/30 | modern dialect discovery and schema validation; old Hibernate metadata/internal APIs version review |
| Types, date/time, JSON, collections | VM-22, Phase F | converters, offset/region, UUID added; deeper JSON/query binding, arrays, monetary values, Oracle native region and vendor-only mappings still review |
| Equality/associations/read mappings | VM-10/22/27, Phase C | many-to-one/bidirectional collection choice, JoinFormula, collection merge, listener callbacks and generation |
| Identifiers/inheritance | VM-11/28, Phase F | TSID/UUID concept added; current generator API, embeddable inheritance, composite generated IDs review |
| Connections/ORM lifecycle | VM-05/08/09/15/26, Phases D/E | connection release, transaction boundaries and flush ordering edge cases |
| Fetching/enhancement | VM-12/13/18, Phase D | multiple bags/split fetch, multi-ID loading, nested projection; historical advice compare 7.4 |
| Concurrency | VM-06/07/14/15, Phase G | lock modes, force increment, aggregate version, ALL/DIRTY, @Lock and bounded JPA retry added; remaining collection ownership/version, cascade locking, logical/physical clock, isolation/long conversation and exact source coverage still review |
| Batching/query APIs | VM-14/17/23, webinar | batch failure indexing, modern HQL set ops/window/CTE/RETURNING/upsert, timeout and result transformers; no removed APIs |
| Cache/diagnostics/audit | VM-19/21/27 | collection cache, projection/result layout, SQL source logging, callback audit and external writers |
| Multitenancy/partition | VM-31, VM-32 (Phase H) | independent VM-32 adds discriminator, actual PG schemas/databases, pool reset, same-tenant FK and RLS; Oracle VPD manual, cache/async/admin/backup end-to-end beyond fixture |
| Testing | VM-21, Phase E | leaks, actual Oracle integration option, older Docker speed claims; separate environment evidence |

## Phase F — selected source decisions
VM-SRC-095–102: directly inspected selected sections, new domain type/key lessons. VM-SRC-103/104: URL resolved but follow-up HTTP 429; partial-source, not fully reviewed. VM-SRC-105–109: selected SQL source sections compared with existing lessons, no duplicate lab. Original examples not copied; exact historical examples not all rerun. [Audit](AUDIT-116.md).

Next: article-level review of JPA lock modes, tenant isolation, advanced query/projection and Oracle execution diagnostics, then resolve remaining index URLs (including cross-list duplicates and vendor-specific/out-of-scope decisions). Keep issue open until scope and evidence reconciled. Do not imply this is all Hibernate articles.

## Phase G — locking source decisions
VM-SRC-110–120: selected sections of 11 public articles directly inspected. [JPA locking and aggregate coordination](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md), [versionless and retry](../../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md). Historical Hibernate internal listener/removed API examples not copied; explicit root protocol and current API used. Cross-listed SQL and Spring items share canonical source IDs. Remaining article inventory and individual verification are not complete; next high-value gap is multi-tenancy and database isolation.

## Phase H — multi-tenancy
VM-SRC-121–123: three exact public articles reopened, including older MySQL catalog and PG schema examples. They inform new independent [VM-32](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md); current Hibernate 7.4.5 source verified for connection provider and tenant filter API. New security extensions (authorization boundary, RLS/VPD, composite FK, pool negative controls) use versioned official documentation, not claimed author content. Hibernate index reopened; separate source search found the three articles, so they are not counted as resolved Hibernate index entries. Full article-level inventory remains open.

## Phase I — advanced query and projection sources

Existing VM-SRC-009 reopened; 11 new original public URLs VM-SRC-124–134 inspected (selected sections). [VM-12 multiple collections](../../../persistence/hibernate-performance/docs/VM-12-MULTIPLE-COLLECTION-FETCH.md), [VM-13 nested projections](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md), [VM-17 advanced HQL](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md). Hibernate 7.4 HQL guide and Jakarta Persistence 3.2 spec distinguish newer standard set operators and range joins from historical article limitations. Blaze MULTISET is reviewed concept + native PG JSON alternative only. Current source audit not exhaustive; remaining query hints/timeouts/custom types/functions, advanced Criteria, listeners, Oracle plans and other individual article gaps remain.

## Phase J — lifecycle auditing

VM-SRC-135–139 selected public sections inspected; [VM-27](../../../persistence/hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md) extends audit metadata, custom generators, revision actor, validity history and actual Spring auditing. Spring Data Envers and historical aggregate listener are reviewed notes rather than identical runtime reproductions. Remaining Oracle diagnostics and full source inventory open.

## Phase K/L — Oracle diagnostics and transaction semantics

#136 merged; Phase L [VM-06/07](../../../database/transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md) cross-links historical lost-update/long-conversation and timestamp-version articles to current Hibernate/JDBC contracts. Source coverage remains topic-level, not a complete Hibernate article inventory.

## Phase M — routine API and JDBC ownership

[VM-23](../../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md) integrates current Hibernate 7.4 ProcedureCall AutoCloseable and explicit flush/refresh with real PG17 contracts; Oracle examples manual-only. Historical articles reviewed, no claim of full Hibernate inventory.

## Phase N — driver caching and SQL attribution

[VM-18](../../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) separates Hibernate interpretation cache from driver and DB plan/cursor lifecycle. SQL source attribution article VM-SRC-168 is a reviewed concept; no Hypersistence Utils compatibility or runtime claim. Full Hibernate article inventory remains open.

## Phase O — pagination contracts

[VM-13 advanced pagination](../../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) links existing Hibernate DTO/collection fetch/WindowIterator labs with new SQL pagination correctness and typed QueryDSL seek. Oracle examples manual-only, actual PG plans not benchmarks. Full Hibernate article inventory unresolved.

## Phase P — JSON category source decisions

[Advanced JSON](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) maps reviewed String/JsonNode/record/Oracle JSON articles to modern built-in Hibernate JSON mapping. Collections and Java Map articles follow-up 429 remain partial, not covered based on title. Existing VM-SRC-069 DynamicUpdate section re-read, no duplicate record. Other JSON articles (polymorphism, encryption, serializer, SQL Server, historical JDBC issues) remain for individual review; no full Hibernate inventory claim.

## Phase Q — committed audit and CDC distinction

[VM-27 CDC](../../../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) adds actual PG logical decoder and independent local sink/audit tests alongside existing Envers. Debezium/Kafka and Oracle runtime remain manual/concept-only; no new Hibernate source review in this batch or full Hibernate index claim.

## Phase R — bulk and HQL conflict boundaries

[VM-24 advanced bulk import](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) ties historical UPSERT and driver batch articles to current Hibernate 7.4 HQL conflict clause (concept only), native PG17 SQL tests and Oracle19c manual comparisons. Not a new Hibernate article inventory or runtime HQL upsert test.

## Phase U — data access testing and lifecycle

[VM-21/25](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) covers four reviewed testing articles from the shared SQL/Hibernate/Spring index (VM-SRC-094, VM-SRC-202–204), real PG17 isolation/storage contracts and existing Spring lifecycle evidence. Additional Hibernate-only testing articles remain to be individually assessed; no full inventory claim.


## Phase AG1a — Domain values, JSON collections, SQL ARRAY and native binding (2026-12-01)

#157 merged after Verify passed. [Chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [7 PG17 tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-DOMAIN-TYPE-BINDING.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-DOMAIN-TYPE-BINDING.md) · [Hibernate inventory](HIBERNATE-INDEX-INVENTORY.md). Five public original articles' selected sections inspected (VM-SRC-181/182 refreshed after previous HTTP429, VM-SRC-258–260 new); native parameter article VM-SRC-261 and custom enum article VM-SRC-103 still partial after direct HTTP429. JPA 3.2 EnumeratedValue, built-in Hibernate 7.4 JSON/ARRAY, NativeQuery typed bind API, PG17 and Oracle19c official docs checked. Isolated PG17 fixture: physical JSONB vs array types; in-place Map/List JSON changes with dynamic/versioned SQL; equal replacement no-op; basic List/Integer[] mutation and null/empty; stable enum code and HQL parameter; native varchar-vs-jsonb negative/positive controls and invalid JSON rollback. Seven intended tests and mandatory report guard; CI pending. No new dependency, production entity, native named enum, custom Type/POJO bind, Hypersistence Utils runtime, Oracle runtime or plan/benchmark claim. 261 unique catalog records, 32 VM IDs. 354 Hibernate visible positions retained; 5 EXTENDED_PENDING_CI, 1 new PARTIAL_SOURCE, 157 INDEXED_ONLY. Further AG1b: remaining type/temporal/advanced JSON articles and gaps, then AG2 mapping. Keep #116 open.


## Phase AG1b1 — Custom UserType, native range, INET and interval (2026-12-01)

#158 merged after Verify and Hibernate Performance/PostgreSQL & QueryDSL workflows passed (including all seven PG17 methods and report guard). Five AG1a articles now EXTENDED; both catalog implementation-in-review statuses reconciled. [Chapter](../../../persistence/hibernate-performance/docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) · [7 PG17 test methods](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) · [Oracle19c manual](../../../persistence/hibernate-performance/VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md) · [Exercises](../../../persistence/hibernate-performance/EXERCISES-NATIVE-DOMAIN-TYPES.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-NATIVE-DOMAIN-TYPES.md) · [Inventory](HIBERNATE-INDEX-INVENTORY.md). Three original articles' selected sections inspected (VM-SRC-262/263/265: historical UserType, inet and interval examples), one partial HTTP429 range article (VM-SRC-264); independent official Hibernate 7.4 UserType/JavaType/JdbcType/SqlTypes and PG17/Oracle19c docs supply current technical evidence. Mutable BitSet UserType with canonical bounded codec, explicit deep copy/cache value/replace contract (not L2 runtime), dirty SQL and version/no-op, empty vs NULL; immutable finite nonempty int4range UserType using typed PGobject and canonicalization/containment/overlap, DB rejection of empty; built-in host-only InetAddress with native INET predicates and prefix constraints, IPv4/IPv6; built-in fixed-second Duration/INTERVAL at tested microsecond precision. Seven integration methods and mandatory report guard; CI pending. No new dependency, global type registry, Oracle runtime, full prefix/range/interval mapping, named enum runtime or benchmark. 265 unique catalog records, 32 VM IDs, 354 Hibernate visible positions retained. AG1b2 remaining: temporal/money, native enum/specialized arrays and advanced JSON; then AG2. Keep #116 open.


## AG1b2 — focused calendar and money pass; reuse canonical material (2026-12-01)

#159 merged after Verify and Hibernate Performance/PostgreSQL & QueryDSL passed, including all seven new PG methods and report guard. AG1b1 status reconciled. Directly inspected eight original article sections (VM-SRC-096/097/098 rechecked, VM-SRC-266–270 new). Four REVIEWED_EXISTING (date/timestamp, Java time, converter, offset), two REVIEWED_NOTE (Oracle region JDBC manual, current Year/Month API); two extensions only (YearMonth and money). Three newly attempted URLs returned HTTP429 (VM-SRC-271–273); custom enum retry also unavailable (VM-SRC-103). All partial states explicit. Updated [existing VM-22 chapter](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md), [existing TypeExamples and shared H2/PG test contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java), existing [Oracle SQL](../../../database/sql-labs/sql/oracle/vm116-domain-types.sql), exercises and NotebookLM; added a navigation table in canonical VM-22. No new lesson file, test suite, dependency or VM ID. New contracts: bounded first-day YearMonth DATE conversion + CHECK and cross-year bound half-open query; exact signed NUMERIC(19,4) and EUR/USD embeddable, group by currency, no silent Java rounding/overflow; direct SQL invalid month/currency rejection. Three shared methods (six H2/PG executions), guard 8 H2/10 PG; CI pending. Oracle manual-only; no Moneta/CompositeType runtime, provider-wide or benchmark claim. 273 unique catalog records, 32 VM IDs. 354 Hibernate visible positions retained. Continue selective remaining advanced JSON/named enum/array review, then AG2. #116 remains open.


## AG1b3 — selective specialized JSON/ENUM/ARRAY review (2026-12-01)

#160 merged after all three workflows passed, including the updated version-applicability policy. Calendar/money statuses reconciled. Nine new JSON/array URLs checked: five articles' selected sections directly reviewed (VM-SRC-274/275/277/279/281), four HTTP429 (276/278/280/282). Five existing JSON source sections directly rechecked (024/069/177/179/180); EAV retry 429, prior Phase P review retained without fresh-read claim. Reuse [VM-22/17 chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md), [existing PG contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java), Oracle manual, exercises and NotebookLM. Add only three new methods: explicit logical JSON kind/known subtypes and unknown-kind rejection (Jackson3), scalar Hibernate named enum plus typed JDBC enum-array ANY bind, SQL multidimensional shape/rectangularity/explicit CHECK. Original enum-array article partial; independent official docs support scalar/JDBC contract, not ORM enum-array. Encryption, custom ObjectMapper and historical native scalar mapping are reviewed notes only. Version matrix: Hibernate 6.0 built-in JSON/basic arrays; 6.3 NAMED_ENUM; 6.5 global preference; current 7.4 and Jackson2/3 API difference, PG17/Oracle19c. 10 total methods in existing suite, mandatory guard updated, CI pending. No new chapter/file/dependency, no Oracle runtime, benchmark or crypto implementation. 282 unique catalog records, 32 VM IDs, 354 visible Hibernate positions. Next AG2 mapping/association/equality gap review. #116 stays open; remaining partial/indexed sources tracked.


## AG2a — candidate keys and derived associations (2026-12-01)

#161 merged after Verify, SQL Labs PostgreSQL and Hibernate Performance/PostgreSQL & QueryDSL all passed. Specialized type status reconciled. Twelve original association/equality article sections reviewed (11 directly opened, non-PK article from substantive indexed content after direct 429); two further URLs partial after HTTP429. Four existing-topic decisions, five notes and three sources extended with shared evidence (VM-SRC-283–296). [Existing VM-10 chapter](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md), [MappingExamples](../../../persistence/hibernate-performance/src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [existing MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java), existing [Oracle SQL](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql), exercises and NotebookLM updated in place. Three shared methods (six H2/PG executions), 11/11 report guards; CI pending. Stable business-key equality, non-PK unique FK integrity, deterministic latest-child JoinFormula with tie-break/missing child and stale managed association until reload. JPA 3.2 non-PK support optional, historical 2017 native formula, Hibernate 6.0+ DialectOverride, current Hibernate 7.4 and PG17/Oracle19c syntax. No new module/chapter/suite/dependency, no Oracle runtime, benchmark or blanket provider compatibility. 296 unique source records, 32 VM IDs, 354 visible Hibernate positions. Remaining AG2 topics and partial sources tracked, not automatically treated as covered. #116 open.
