# SQL tutorial index — coverage inventory (2026-11-30)

Original public [SQL index](https://vladmihalcea.com/tutorials/sql/) opened 2026-11-30. This is a point-in-time inventory of its **116 distinct article entries** (Phase M corrected the earlier incomplete 108-row snapshot) (the UPSERT and prepared-statement articles occur twice in the index, consolidated here). IDs are local stable snapshot IDs, not web URL paths; short topic labels are ours. Existing/new catalogued URLs and evidence are in [catalog.yaml](catalog.yaml). For INDEXED_ONLY rows the link itself has not yet been individually resolved or reviewed; the original index provides navigation. Candidate VM mapping is a triage hypothesis, **not** verified coverage. Do not count INDEXED_ONLY as completed. Links/versions for those rows remain outstanding.

- CATALOGUED: matched to existing canonical URL in catalog (not newly re-read).
- EXTENDED_PENDING_CI: article inspected, lesson/test extension in this PR.
- PARTIAL_SOURCE: link resolved, individual inspection incomplete (HTTP 429); PostgreSQL official docs used for technical evidence.
- REVIEWED_NOTE: article inspected, manual/architecture note; no runtime claim.
- INDEXED_ONLY: remaining source, not fully verified, no conclusion about coverage or obsolescence.

| Local ID | Group | Topic | Candidate VM | Status | Source ID |
| --- | --- | --- | --- | --- | --- |
| SQL-001 | Basics | SQL operation order | 01 | REVIEWED_EXISTING | VM-SRC-105 |
| SQL-002 | Basics | SQL and prepared statement execution | 18 | EXTENDED | VM-SRC-162 |
| SQL-003 | Basics | Single-primary replication | 26 | REVIEWED_NOTE | VM-SRC-064 |
| SQL-004 | Basics | Modern SQL vs SQL-92 | 01 | EXTENDED | VM-SRC-192 |
| SQL-005 | Modeling | Table relationships | 02 | REVIEWED_EXISTING | VM-SRC-106 |
| SQL-006 | Modeling | Natural/surrogate keys | 02 | REVIEWED_EXISTING | VM-SRC-107 |
| SQL-007 | Modeling | Compact columns | 02 | EXTENDED | VM-SRC-102 |
| SQL-008 | Modeling | UUID PK type | 11 | EXTENDED | VM-SRC-101 |
| SQL-009 | Modeling | MySQL CHECK for inheritance | 28 | EXTENDED | VM-SRC-199 |
| SQL-010 | Modeling | MariaDB sequences | 11 | REVIEWED_NOTE | VM-SRC-200 |
| SQL-011 | Modeling | One-to-one table relationship | 10 | EXTENDED | VM-SRC-201 |
| SQL-012 | JOIN | CROSS JOIN | 01 | EXTENDED | VM-SRC-193 |
| SQL-013 | JOIN | INNER JOIN | 01 | EXTENDED | VM-SRC-194 |
| SQL-014 | JOIN | LEFT JOIN | 01 | REVIEWED_EXISTING | VM-SRC-108 |
| SQL-015 | JOIN | JOIN USING | 01 | EXTENDED | VM-SRC-195 |
| SQL-016 | JOIN | LATERAL JOIN | 03 | REVIEWED_EXISTING | VM-SRC-040 |
| SQL-017 | JOIN | CROSS APPLY | 03/20 | EXTENDED | VM-SRC-196 |
| SQL-018 | JOIN | Nested Loop | 03 | EXTENDED | VM-SRC-047 |
| SQL-019 | JOIN | Hash Join | 03 | EXTENDED | VM-SRC-048 |
| SQL-020 | JOIN | Merge Join | 03 | EXTENDED | VM-SRC-049 |
| SQL-021 | Subqueries/CTE | EXISTS / NOT EXISTS | 01 | REVIEWED_EXISTING | VM-SRC-025 |
| SQL-022 | Subqueries/CTE | ANY operator | 03 | REVIEWED_EXISTING | VM-SRC-050 |
| SQL-023 | Subqueries/CTE | All children match | 03 | REVIEWED_EXISTING | VM-SRC-041 |
| SQL-024 | Subqueries/CTE | Derived table | 03 | EXTENDED | VM-SRC-197 |
| SQL-025 | Subqueries/CTE | CTE | 03 | REVIEWED_EXISTING | VM-SRC-109 |
| SQL-026 | Subqueries/CTE | Recursive CTE | 03/29 | REVIEWED_EXISTING | VM-SRC-023 |
| SQL-027 | Ordering/analytics | Random sort | 03 | EXTENDED | VM-SRC-198 |
| SQL-028 | Ordering/analytics | Window functions | 03 | REVIEWED_EXISTING | VM-SRC-022 |
| SQL-029 | Ordering/analytics | PERCENTILE_CONT | 03 | EXTENDED | VM-SRC-051 |
| SQL-030 | Ordering/analytics | UPSERT / MERGE | 24 | EXTENDED | VM-SRC-187 |
| SQL-031 | Ordering/analytics | PIVOT / CASE | 03 | EXTENDED | VM-SRC-052 |
| SQL-032 | Plans/indexes | Oracle plan | 04/18/20/21 | EXTENDED | VM-SRC-020 |
| SQL-033 | Plans/indexes | SQL Server plan | 20 | REVIEWED_NOTE | VM-SRC-221 |
| SQL-034 | Plans/indexes | Oracle actual plan with Hibernate hints | 04/18/21 | EXTENDED | VM-SRC-140 |
| SQL-035 | Plans/indexes | Auto Explain | 21 | REVIEWED_NOTE | VM-SRC-061 |
| SQL-036 | Plans/indexes | Default PK/FK/unique indexing | 02/07 | REVIEWED_EXISTING | VM-SRC-053 |
| SQL-037 | Plans/indexes | Selectivity | 04 | REVIEWED_EXISTING | VM-SRC-021 |
| SQL-038 | Plans/indexes | PG index types | 04 | REVIEWED_EXISTING | VM-SRC-042 |
| SQL-039 | Plans/indexes | HOT update | 04 | REVIEWED_EXISTING | VM-SRC-043 |
| SQL-040 | Plans/indexes | Clustered index | 04/20 | EXTENDED | VM-SRC-222 |
| SQL-041 | Plans/indexes | SQL Server Unicode bind | 20 | REVIEWED_NOTE | VM-SRC-223 |
| SQL-042 | Batching/fetching | pgJDBC batch rewrite | 14 | EXTENDED | VM-SRC-059 |
| SQL-043 | Batching/fetching | MySQL batch rewrite | 14/20 | REVIEWED_NOTE | VM-SRC-188 |
| SQL-044 | Batching/fetching | SQL Server bulk copy batch | 14/20 | REVIEWED_NOTE | VM-SRC-189 |
| SQL-045 | Batching/fetching | Pagination practices | 13 | REVIEWED_NOTE | VM-SRC-169 |
| SQL-046 | Batching/fetching | Top-N | 13 | EXTENDED | VM-SRC-170 |
| SQL-047 | Batching/fetching | Seek pagination | 13 | EXTENDED | VM-SRC-171 |
| SQL-048 | Batching/fetching | jOOQ MULTISET | 12/13 | EXTENDED | VM-SRC-224 |
| SQL-049 | JSON/security | MySQL JSON_TABLE | 22/23 | REVIEWED_NOTE | VM-SRC-173 |
| SQL-050 | JSON/security | SQL Server OPENJSON | 22/23 | REVIEWED_NOTE | VM-SRC-174 |
| SQL-051 | JSON/security | PG JSON property | 22 | EXTENDED | VM-SRC-175 |
| SQL-052 | JSON/security | MySQL JSON index | 22 | REVIEWED_NOTE | VM-SRC-176 |
| SQL-053 | JSON/security | SQL injection prevention | 01/17 | EXTENDED | VM-SRC-164 |
| SQL-054 | Transactions | Max DB connections | 26 | REVIEWED_NOTE | VM-SRC-165 |
| SQL-055 | Transactions | Flexcoin race | 06/07 | EXTENDED | VM-SRC-141 |
| SQL-056 | Transactions | ACID | 06 | REVIEWED_EXISTING | VM-SRC-142 |
| SQL-057 | Transactions | Optimistic vs pessimistic | 07 | EXTENDED | VM-SRC-120 |
| SQL-058 | Transactions | Deadlock | 07 | REVIEWED_EXISTING | VM-SRC-143 |
| SQL-059 | Transactions | 2PL | 06 | REVIEWED_EXISTING | VM-SRC-144 |
| SQL-060 | Transactions | MVCC | 06 | REVIEWED_EXISTING | VM-SRC-145 |
| SQL-061 | Transactions | Transaction ID | 21 | EXTENDED | VM-SRC-225 |
| SQL-062 | Transactions | Advisory lock | 07 | REVIEWED_EXISTING | VM-SRC-044 |
| SQL-063 | Transactions | SKIP LOCKED | 07 | REVIEWED_EXISTING | VM-SRC-012 |
| SQL-064 | Transactions | NOWAIT | 07 | REVIEWED_EXISTING | VM-SRC-146 |
| SQL-065 | Transactions | FOR NO KEY UPDATE | 07 | EXTENDED | VM-SRC-054 |
| SQL-066 | Transactions | Lost update | 07 | REVIEWED_EXISTING | VM-SRC-147 |
| SQL-067 | Transactions | Long conversation lost update | 07 | REVIEWED_EXISTING | VM-SRC-148 |
| SQL-068 | Transactions | Dirty read | 06 | REVIEWED_EXISTING | VM-SRC-149 |
| SQL-069 | Transactions | Nonrepeatable read | 06 | REVIEWED_EXISTING | VM-SRC-150 |
| SQL-070 | Transactions | Phantom read | 06 | REVIEWED_EXISTING | VM-SRC-151 |
| SQL-071 | Transactions | Read/write skew | 06 | EXTENDED | VM-SRC-056 |
| SQL-072 | Transactions | Serializability | 06 | REVIEWED_EXISTING | VM-SRC-152 |
| SQL-073 | Transactions | Write skew / 2PL / MVCC | 06 | EXTENDED | VM-SRC-055 |
| SQL-074 | Transactions | Pessimistic locks and DML | 07 | REVIEWED_EXISTING | VM-SRC-153 |
| SQL-075 | Transactions | Logical vs physical clock | 07 | EXTENDED | VM-SRC-154 |
| SQL-076 | Transactions | Trigger consistency | 06 | REVIEWED_EXISTING | VM-SRC-057 |
| SQL-077 | Transactions | Triggers/isolation | 06 | EXTENDED | VM-SRC-058 |
| SQL-078 | Transactions | SQL Server deadlock trace flags | 20 | PARTIAL_SOURCE | VM-SRC-226 |
| SQL-079 | Transactions | SQL Server FK locking | 20 | REVIEWED_NOTE | VM-SRC-227 |
| SQL-080 | Procedures/audit | JPA stored procedure | 23 | EXTENDED | VM-SRC-155 |
| SQL-081 | Procedures/audit | SQL Server jOOQ procedure | 23 | REVIEWED_NOTE | VM-SRC-156 |
| SQL-082 | Procedures/audit | jOOQ/PG function cache sync | 23 | EXTENDED | VM-SRC-157 |
| SQL-083 | Procedures/audit | Oracle JPA procedure | 23 | REVIEWED_NOTE | VM-SRC-158 |
| SQL-084 | Procedures/audit | SQL Server JPA procedure | 23 | REVIEWED_NOTE | VM-SRC-159 |
| SQL-085 | Procedures/audit | PG JPA function | 23 | EXTENDED | VM-SRC-160 |
| SQL-086 | Procedures/audit | MySQL JPA procedure | 23 | REVIEWED_NOTE | VM-SRC-161 |
| SQL-087 | Procedures/audit | CDC introduction | 27 | EXTENDED | VM-SRC-183 |
| SQL-088 | Procedures/audit | PG audit triggers | 27 | REVIEWED_EXISTING | VM-SRC-060 |
| SQL-089 | Procedures/audit | MySQL audit triggers | 27 | REVIEWED_NOTE | VM-SRC-184 |
| SQL-090 | Procedures/audit | SQL Server audit triggers | 27 | REVIEWED_NOTE | VM-SRC-185 |
| SQL-091 | Procedures/audit | MySQL Kafka Debezium | 27 | REVIEWED_NOTE | VM-SRC-186 |
| SQL-092 | Monitoring/caching/logging | Percona PMM | 21 | REVIEWED_NOTE | VM-SRC-205 |
| SQL-093 | Monitoring/caching/logging | MySQL performance schema | 21 | REVIEWED_NOTE | VM-SRC-206 |
| SQL-094 | Monitoring/caching/logging | PG tuning settings | 26 | REVIEWED_NOTE | VM-SRC-062 |
| SQL-095 | Monitoring/caching/logging | MySQL Releem tuning | 26 | REVIEWED_NOTE | VM-SRC-207 |
| SQL-096 | Monitoring/caching/logging | MySQL Releem query tuning | 21 | REVIEWED_NOTE | VM-SRC-208 |
| SQL-097 | Monitoring/caching/logging | PG JDBC statement cache | 18 | EXTENDED | VM-SRC-163 |
| SQL-098 | Monitoring/caching/logging | plan_cache_mode | 18 | REVIEWED_EXISTING | VM-SRC-045 |
| SQL-099 | Monitoring/caching/logging | MySQL statement cache | 18 | REVIEWED_NOTE | VM-SRC-166 |
| SQL-100 | Monitoring/caching/logging | CLI SQL formatting | 21 | REVIEWED_NOTE | VM-SRC-209 |
| SQL-101 | Monitoring/caching/logging | DB transaction ID MDC | 21 | REVIEWED_NOTE | VM-SRC-063 |
| SQL-102 | Monitoring/caching/logging | Spring Boot SQL logging | 21 | REVIEWED_NOTE | VM-SRC-167 |
| SQL-103 | Distributed SQL | Yugabyte architecture | system-design | REVIEWED_NOTE | VM-SRC-213 |
| SQL-104 | Distributed SQL | Yugabyte introduction | system-design | REVIEWED_NOTE | VM-SRC-214 |
| SQL-105 | Distributed SQL | Yugabyte consistency | system-design/06 | REVIEWED_NOTE | VM-SRC-215 |
| SQL-106 | Distributed SQL | Yugabyte column locks | system-design/07 | REVIEWED_NOTE | VM-SRC-216 |
| SQL-107 | Distributed SQL | Yugabyte distributed audit log | system-design/27 | REVIEWED_NOTE | VM-SRC-217 |
| SQL-108 | Distributed SQL | Yugabyte connection pooling | system-design/26 | REVIEWED_NOTE | VM-SRC-218 |
| SQL-109 | Distributed SQL | Spring scaling with YugabyteDB | system-design | REVIEWED_NOTE | VM-SRC-219 |
| SQL-110 | Distributed SQL | Spring Data Yugabyte fault tolerance | system-design | REVIEWED_NOTE | VM-SRC-220 |
| SQL-111 | Testing | Data access testing | 21 | EXTENDED | VM-SRC-202 |
| SQL-112 | Testing | Testcontainers database integration | 21 | EXTENDED | VM-SRC-094 |
| SQL-113 | Testing | Faster DB integration tests | 21 | EXTENDED | VM-SRC-203 |
| SQL-114 | Testing | Docker tmpfs integration tests | 21 | EXTENDED | VM-SRC-204 |
| SQL-115 | Import/export | CSV import into PostgreSQL | 23/25 | EXTENDED | VM-SRC-190 |
| SQL-116 | Import/export | PostgreSQL COPY query result to file | 23/25 | EXTENDED | VM-SRC-191 |

**Next:** resolve canonical URLs and publication/version for remaining entries; compare with chapter, tests and actual evidence; mark covered/extended/new/outdated/out-of-scope only after review. Separate other DB vendor material, paid/promotional and architecture-only articles; do not assume all vendor-specific topics need executable PostgreSQL analogues. Hibernate and Spring index inventories are separate.


## Phase F reconciliation (2026-11-30)

EXTENDED = earlier extension merged after relevant CI. REVIEWED_EXISTING = selected article sections compared with canonical material; concept sufficiently covered, not exact original fixture reproduced. CTE ranking source is covered by VM-03 ranking and VM-13 parent-before-child limiting together. New compact/UUID sources remain EXTENDED_PENDING_CI. Current status counts: REVIEWED_EXISTING=5; INDEXED_ONLY=71; PARTIAL_SOURCE=6; EXTENDED_PENDING_CI=2; CATALOGUED=12; EXTENDED=9; REVIEWED_NOTE=3. Earlier snapshot counts remain historical. Remaining indexed-only rows require individual URL/content review.


## Phase G reconciliation (2026-11-30)

Phase F compact column/UUID lessons merged in #131. Optimistic versus pessimistic article inspected and linked to existing locking foundations and new VM-07 extensions; current CI pending. Current status counts: REVIEWED_EXISTING=5; INDEXED_ONLY=70; PARTIAL_SOURCE=6; EXTENDED=11; CATALOGUED=12; REVIEWED_NOTE=3; EXTENDED_PENDING_CI=1. Earlier snapshot counts are historical. Other indexed-only and partial rows remain unresolved.


## Phase H reconciliation (2026-11-30)

Phase G merged in #132 after four CI checks passed. Current status counts: REVIEWED_EXISTING=5; INDEXED_ONLY=70; PARTIAL_SOURCE=6; EXTENDED=12; CATALOGUED=12; REVIEWED_NOTE=3. Earlier snapshot counts are historical. The new VM-32 multi-tenancy sources were found by separate public article search and reopened; not falsely mapped to unreviewed index entries.

## Phase K reconciliation (2026-11-30)

Oracle plan article VM-SRC-020 re-reviewed; Hibernate hint article VM-SRC-140 individually reviewed. Both linked to [new VM-04/18/21 runbook](../../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md). PG contracts require CI; Oracle manual-only. Current inventory counts (108 rows): REVIEWED_EXISTING=5; INDEXED_ONLY=69; PARTIAL_SOURCE=6; EXTENDED=12; CATALOGUED=11; EXTENDED_PENDING_CI=2; REVIEWED_NOTE=3. Other indexed-only and partial sources are not declared covered.

## Phase L reconciliation (2026-11-30)

#136 merged after three successful CI workflows (SQL-032/034 -> EXTENDED). Reviewed 11 new accessible article sections and re-reviewed VM-SRC-056; 3 rate-limited articles retained as PARTIAL_SOURCE, not declared read. Historical article details adapted with PG17/Oracle19c official docs. New [VM-06/07 extension](../../../database/transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md) with PG runtime CI pending; Oracle manual-only. Counts (108 rows): REVIEWED_EXISTING=14; INDEXED_ONLY=55; PARTIAL_SOURCE=8; EXTENDED=14; CATALOGUED=11; REVIEWED_NOTE=3; EXTENDED_PENDING_CI=3. Remaining articles unresolved.

## Phase M reconciliation and index completeness correction (2026-11-30)

#137 merged after three green workflows (SQL-055/071/075 -> EXTENDED). Reopened the original public SQL index: the visible article links numbered 4–119 contain 116 distinct entries (repeated UPSERT and prepared-statement links consolidated). Previous 108-row snapshot omitted two distributed Spring entries and the Testing and Import/Export sections; added SQL-109–116 as INDEXED_ONLY, not reviewed. Six routine articles' selected sections inspected, one SQL Server jOOQ article returned 429 (SQL-081 partial). Oracle, SQL Server and MySQL notes are not runtime evidence; SQL Server/MySQL vendor specifics not ported. [VM-23 extension](../../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md). Counts (116 rows): REVIEWED_EXISTING=14; INDEXED_ONLY=56; PARTIAL_SOURCE=9; EXTENDED=17; CATALOGUED=11; REVIEWED_NOTE=6; EXTENDED_PENDING_CI=3. Earlier snapshot counts historical. Full canonical URL reconciliation and Hibernate inventory still open.

## Phase N reconciliation (2026-11-30)

#138 merged with four green workflows (SQL-080/082/085 now EXTENDED). Reopened public SQL index and read selected sections of six matching articles; current pgJDBC/PG17, Oracle19c and OWASP docs used. SQL logging/max connections/MySQL cache are reviewed notes, not runtime demonstrations of the exact source. [VM-18](../../../database/transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) extends existing topics with seven PG17 contracts; CI pending. Counts (116 rows): REVIEWED_EXISTING=14; EXTENDED_PENDING_CI=3; PARTIAL_SOURCE=9; INDEXED_ONLY=50; EXTENDED=20; CATALOGUED=11; REVIEWED_NOTE=9. Earlier snapshot counts historical. Full source audit stays open.

## Phase O reconciliation (2026-11-30)

#139 merged with all four green workflows (SQL-002/053/097 now EXTENDED). Reopened public SQL index and read three pagination articles, VM-SRC-169–171. [VM-13 advanced pagination](../../../database/sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) extends existing topics with eight PG17 tests for Top-N/ties, mixed/null keyset, backwards navigation, insert/delete and mutable-key anomalies, real deep-page row-source evidence, parent/group counts and statement/transaction snapshots. Oracle19c manual lab; no latency or runtime Oracle claim. Counts (116 rows): REVIEWED_EXISTING=14; EXTENDED=23; PARTIAL_SOURCE=9; INDEXED_ONLY=47; CATALOGUED=11; REVIEWED_NOTE=10; EXTENDED_PENDING_CI=2. Earlier snapshot counts historical.

## Phase P reconciliation (2026-11-30)

#140 merged after correcting service-boundary page-size validation and all four workflows passed; SQL-046/047 now EXTENDED. Reopened SQL JSON section, read four original articles VM-SRC-173–176. MySQL JSON_TABLE/index and SQL Server OPENJSON are reviewed concept notes, not runtime vendor implementations. [Advanced JSON](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) adapts PG17 and Oracle19c SQL/JSON contracts, seven PG17 JDBC tests and manual Oracle SQL. Counts (116 rows): REVIEWED_EXISTING=14; EXTENDED=25; PARTIAL_SOURCE=9; INDEXED_ONLY=43; CATALOGUED=11; REVIEWED_NOTE=13; EXTENDED_PENDING_CI=1. Earlier snapshot counts historical.

## Phase Q reconciliation (2026-11-30)

#141 merged with all four green workflows (SQL-051 now EXTENDED). Reviewed four original CDC/audit articles VM-SRC-183–186; PostgreSQL audit trigger article VM-SRC-060 again returned HTTP 429 and SQL-088 remains PARTIAL_SOURCE. [VM-27 CDC](../../../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) adds actual PG17 non-streaming test_decoding, separate local durable consumer and multi-row audit tests, Oracle19c manual audit/outbox and bounded mining runbook. MySQL/SQL Server notes and historical Debezium 0.5 article adapted conceptually, not their runtime implementations. Counts (116 rows): REVIEWED_EXISTING=14; EXTENDED=26; PARTIAL_SOURCE=9; INDEXED_ONLY=39; CATALOGUED=11; REVIEWED_NOTE=16; EXTENDED_PENDING_CI=1. Earlier snapshot counts historical.

## Phase R reconciliation (2026-11-30)

#142 merged after three green workflows (SQL-087 now EXTENDED). Reopened public SQL index and read selected sections of five original articles VM-SRC-187–191. The 2017 UPSERT article predates PG15 MERGE; compare current PG17 MERGE/INSERT and Oracle19c MERGE, HQL 7.4 conflict clause and JPA merge. MySQL/SQL Server driver-specific batch articles reviewed notes only. Historical server-file CSV import/export and benchmark replaced by a client-side pgJDBC lab, no reproduction of original benchmark. [VM-14/23/24/25](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) adds eight PG17 tests and Oracle manual script. Counts (116 rows): REVIEWED_EXISTING=14; EXTENDED=27; PARTIAL_SOURCE=9; INDEXED_ONLY=34; CATALOGUED=11; EXTENDED_PENDING_CI=3; REVIEWED_NOTE=18. Earlier snapshot counts historical.

## Phase S reconciliation (2026-11-30)

#143 merged with four green workflows (SQL-030/115/116 -> EXTENDED). Reopened public SQL index and read selected sections of seven new sources VM-SRC-192–198, plus existing EXISTS and LATERAL (SQL-016/021 -> REVIEWED_EXISTING, existing evidence retained; new extension under review). SQL-022 ANY and SQL-023 all children match returned HTTP429 on repeat opening; prior status/evidence preserved, no new review claimed. [VM-01/03](../../../database/sql-labs/docs/VM-01-03-RELATIONAL-CARDINALITY.md) adds eight PG17 tests for report grain and correlated queries; Oracle19c manual lab. Counts (116 rows): REVIEWED_EXISTING=16; EXTENDED=30; PARTIAL_SOURCE=9; EXTENDED_PENDING_CI=7; INDEXED_ONLY=27; CATALOGUED=9; REVIEWED_NOTE=18. Earlier snapshot counts historical.

## Phase T reconciliation (2026-12-01)

#144 merged with three green workflows (SQL-004/012/013/015/017/024/027 -> EXTENDED). Reviewed accessible article sections for SQL-009/010/011, VM-SRC-199–201; historical MariaDB sequence article reviewed conceptually and linked to existing tests, not MariaDB execution. SQL-036 VM-SRC-053: indexed excerpt inspected; direct retrieval HTTP429 again, PARTIAL_SOURCE retained. [Advanced modeling](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) adds eight PG17 JDBC tests and Oracle19c manual lab; CI pending. Counts (116 rows): REVIEWED_EXISTING=16; EXTENDED=37; PARTIAL_SOURCE=9; EXTENDED_PENDING_CI=2; REVIEWED_NOTE=19; CATALOGUED=9; INDEXED_ONLY=24. Earlier snapshot counts historical.

## Phase U reconciliation (2026-12-01)

#145 merged after all four green workflows, including a correction to the older temporary-slot cleanup test (SQL-009/011 -> EXTENDED). Reviewed four original testing articles, VM-SRC-202–204 and existing VM-SRC-094 (publication date confirmed); SQL-111–114 extended pending CI. Historical speed claims and relaxed durability settings are not adopted. [VM-21/25](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) adds six actual PG17 contracts in normal and opt-in tmpfs modes, existing Spring lifecycle material and Oracle19c manual JDBC harness. Counts (116 rows): REVIEWED_EXISTING=16; EXTENDED=39; PARTIAL_SOURCE=9; REVIEWED_NOTE=19; CATALOGUED=9; INDEXED_ONLY=20; EXTENDED_PENDING_CI=4. Earlier snapshot counts historical.

## Phase V reconciliation (2026-12-01)
#146 merged after all four green workflows (SQL-111–114 now EXTENDED). Reviewed five original monitoring/logging articles (VM-SRC-205–209), concept-only for vendor products and offline-only SQL formatting. New [VM-21/26 monitoring chapter](../../../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md) with four independent PG17 contracts awaiting CI and Oracle19c manual queries. Counts: {"REVIEWED_EXISTING":16,"EXTENDED":43,"PARTIAL_SOURCE":9,"REVIEWED_NOTE":24,"CATALOGUED":9,"INDEXED_ONLY":15}. Historical counts above are snapshots.

## Phase W reconciliation (2026-12-01)
#147 merged after all four green workflows (four PG monitoring contracts verified). Reopened public SQL index Distributed SQL section; seven accessible original YB article sections (VM-SRC-213–215,217–220); SQL-106 VM-SRC-216 indexed text inspected but direct retrieval HTTP429, PARTIAL_SOURCE. New [SD-09/11/12](../../../system-design/08-DISTRIBUTED-SQL.md) covers all eight themes with explicit model/local/architecture/manual evidence. No YB or Oracle execution; reviewed notes rather than vendor-runtime coverage. Counts (116 rows): {"REVIEWED_EXISTING":16,"EXTENDED":43,"PARTIAL_SOURCE":10,"REVIEWED_NOTE":31,"CATALOGUED":9,"INDEXED_ONLY":7}.

## Phase X reconciliation (2026-12-01)
#148 merged after all five green workflows (8 model + 3 PG tests). All 7 previously indexed-only entries inspected; 10 earlier partial entries rechecked. Six formerly partial sources directly accessible; four original articles and SQL-078 trace flags available as substantive indexed copies but direct access still returned HTTP429. Five rows retain PARTIAL_SOURCE strictly for direct canonical retrieval follow-up (SQL-003/068/070/076/078); their content-level review is not missing. Three new EXTENDED_PENDING_CI rows are linked to [new nested SQL, layout and identity contracts](../../../database/sql-labs/docs/VM-13-NESTED-SQL-AND-IDENTITY.md); vendor-specific SQL Server material reviewed conceptually. Counts (116 rows): {"REVIEWED_EXISTING":20,"EXTENDED":43,"PARTIAL_SOURCE":5,"REVIEWED_NOTE":36,"CATALOGUED":9,"EXTENDED_PENDING_CI":3}. Zero INDEXED_ONLY. Do not equate content reviewed / existing evidence / manual notes / CI pending / direct retrieval with one another.

## Phase Y reconciliation (2026-12-01)
#149 merged after all four green workflows, including six new PG17 tests (SQL-040/048/061 now EXTENDED). SQL inventory remains 116 rows, zero indexed-only and five partial direct-page follow-ups. Counts: {"REVIEWED_EXISTING":20,"EXTENDED":46,"PARTIAL_SOURCE":5,"REVIEWED_NOTE":36,"CATALOGUED":9}. No additional SQL source retrieval claimed.

## AJ4 — final snapshot reconciliation (2026-12-02)

#177 merged with all three workflows successful; VM-27 AJ3 and HIB-341 now implemented/EXTENDED (seven guarded H2 and seven PG17 audit methods). AJ4 directly rechecked 14 of 24 Hibernate partial sources; ten remain PARTIAL_SOURCE despite substantive indexed original sections. Reconciled all 14 SQL partial/catalogued-only rows: 13 direct original articles, one indexed-access exception remains PARTIAL_SOURCE. Prior evidence matched, no new runtime or dependency. Updated temporal/direct JDBC, Optional access, custom JSON/array types, generated composite ID, boot/quoted identifiers and PG plan cache notes. Source catalog: 456 distinct IDs and URLs; 32 VM IDs. All 535 snapshot positions across Hibernate/SQL/Spring have dispositions (not distinct articles); no unresolved catalog IDs, indexed-only/candidate/catalogued-only or pending-CI rows. See [final reconciliation and per-source decisions](FINAL-RECONCILIATION.md). Historical counts above retained. Oracle19c manual-only. #116 remains open pending PR verification and resolution/acceptance of the 11 direct-source exceptions; no paid or whole-site completeness claim.

| Current disposition | Hibernate | SQL | Spring | Total |
| --- | ---: | ---: | ---: | ---: |
| REVIEWED_NOTE | 109 | 37 | 16 | 162 |
| REVIEWED_EXISTING | 160 | 32 | 11 | 203 |
| EXTENDED | 74 | 46 | 38 | 158 |
| PARTIAL_SOURCE | 10 | 1 | 0 | 11 |
| DUPLICATE_ALIAS | 1 | 0 | 0 | 1 |
| Total | 354 | 116 | 65 | 535 |

## Final access pass — after merged #178 (2026-12-02)

#178 merged after all three workflows succeeded. Retried all 11 residual original URLs; direct reader access still unavailable, but substantive indexed original sections retrieved and compared with canonical lessons for all eleven exact URLs. Keep PARTIAL_SOURCE for direct access; indexed review is a distinct evidence dimension. [Final ledger](FINAL-RECONCILIATION.md#final-access-pass--after-merged-pr-178-2026-12-02) records individual decisions. Extend existing VM-22 with one shared Optional accessor test (9 H2/11 PG methods guarded, pending CI), explicit FIELD/PROPERTY access, String metamodel, null/query/update and committed JDBC checks; no duplicate module, dependency, Optional-valued mapping or lazy proxy/serialization claim. Added version notes for historical SQL Server JSON/HSQLDB ARRAY and SQL Server deadlock diagnostics; PG17/Oracle19c distinctions, Oracle manual-only. No new source IDs; 456 unique catalog IDs/URLs, 32 VM IDs and 535 classified index positions. The remaining 11 direct access exceptions are documented, not a thematic backlog. Close #116 when final PR is green and merged; future sources or genuinely new gaps are separate scoped work.
