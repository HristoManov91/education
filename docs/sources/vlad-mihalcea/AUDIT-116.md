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
