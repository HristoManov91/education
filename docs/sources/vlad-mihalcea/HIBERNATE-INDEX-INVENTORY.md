# Hibernate public tutorial index — article inventory (2026-12-01)

Source: [original public Hibernate index](https://vladmihalcea.com/tutorials/hibernate/), opened on 2026-12-01. This snapshot enumerates **354 visible article entries in 30 topic groups** (one verified repeated destination; other duplicates may remain). Topic labels are independent summaries in source order. IDs HIB-001 onward are stable within this snapshot, not author identifiers. Candidate VM numbers refer to existing [catalog](catalog.yaml) modules; they are routing hypotheses, not a proof of coverage.

## Evidence contract

- `URL_MATCH_CONFIRMED`: link clicked from this index and destination URL equals existing catalog URL; not a new content-level disposition.
- `URL_MATCH_429`: exact destination agrees with catalog, but article retrieval returned HTTP 429; earlier evidence remains distinct.
- `CATALOG_MATCH_CANDIDATE`: title/concept matched to an existing catalog record; displayed URL is the existing catalog URL, not an independently verified index destination. Review exact URL and article before declaring coverage.
- `CATALOG_PARTIAL_CANDIDATE`: same candidate match with known prior partial article evidence.
- `URL_RESOLVED`: index destination opened successfully, not yet individually reviewed against implementation; no source ID until audit decision.
- `DUPLICATE_ALIAS`: two visible labels lead to the same resolved URL; retain both index positions, review once.
- `REVIEWED_EXISTING`: selected original sections inspected and matched to a current canonical chapter/contract; no duplicate implementation.
- `REVIEWED_NOTE`: reviewed compatibility, architecture or manual/vendor-specific note; no new runtime claim.
- `EXTENDED`: article sections inspected, extension merged and runtime CI passed.
- `EXTENDED_PENDING_CI`: article sections inspected; extension written; runtime evidence awaits CI.
- `PARTIAL_SOURCE`: exact source URL known, direct article content unavailable (e.g. HTTP429); independent official API/DB evidence does not mark the article as read.
- `INDEXED_ONLY`: visible item, unresolved destination; no guessed URLs, no inferred article coverage.

The web view exposes a limited number of link targets on the long index. Direct HTML fetch and WordPress API retrieval were unavailable in this session. Thus this is a full **visible-entry** inventory, not yet full canonical URL reconciliation. The JSONB parameter error entry and the query parameter guide point to the same URL; keep the two labels but one source review. The visible JSON tree label resolves to the already catalogued schema-less EAV article (VM-SRC-178), not a newly invented JsonNode source. No existing source records duplicated and no paid material reproduced.

## Phase AF snapshot counts (historical)

| Status | Entries |
| --- | ---: |
| INDEXED_ONLY | 157 |
| CATALOG_MATCH_CANDIDATE | 129 |
| URL_RESOLVED | 42 |
| URL_MATCH_429 | 3 |
| URL_MATCH_CONFIRMED | 19 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |

**154 distinct catalog candidate records** (including confirmed matches), **42 newly resolved distinct destinations**, 22 clicked existing matches. These are reconciliation counts, not content coverage. The denominator for unique canonical URLs will be established only after unresolved and candidate matches have been checked.

| Group | Visible entries | Catalog matches | New resolved | Unresolved | Duplicate alias |
| --- | ---: | ---: | ---: | ---: | ---: |
| Practices | 13 | 5 | 0 | 8 | 0 |
| Performance | 15 | 4 | 0 | 11 | 0 |
| Bootstrap | 9 | 1 | 0 | 8 | 0 |
| Schema | 3 | 2 | 0 | 1 | 0 |
| Basic types | 21 | 8 | 13 | 0 | 0 |
| JSON | 15 | 8 | 7 | 0 | 0 |
| Arrays | 5 | 0 | 5 | 0 | 0 |
| Equality | 3 | 1 | 2 | 0 | 0 |
| Associations | 16 | 6 | 10 | 0 | 0 |
| Naming | 2 | 0 | 0 | 2 | 0 |
| Advanced mappings | 14 | 5 | 3 | 6 | 0 |
| Identifiers | 23 | 7 | 1 | 15 | 0 |
| Inheritance | 7 | 1 | 1 | 5 | 0 |
| Connections | 9 | 3 | 0 | 6 | 0 |
| Persistence context | 17 | 5 | 0 | 12 | 0 |
| Fetching | 33 | 14 | 0 | 19 | 0 |
| Enhancement | 3 | 2 | 0 | 1 | 0 |
| Concurrency | 48 | 40 | 0 | 8 | 0 |
| Batching | 12 | 4 | 0 | 8 | 0 |
| Queries | 32 | 13 | 0 | 18 | 1 |
| Statement caching | 3 | 3 | 0 | 0 | 0 |
| Bulk DML | 3 | 1 | 0 | 2 | 0 |
| Criteria | 9 | 0 | 0 | 9 | 0 |
| Routines | 5 | 5 | 0 | 0 | 0 |
| Cache | 14 | 3 | 0 | 11 | 0 |
| Logging | 2 | 1 | 0 | 1 | 0 |
| Statistics | 2 | 0 | 0 | 2 | 0 |
| Audit | 4 | 3 | 0 | 1 | 0 |
| Tenancy | 4 | 4 | 0 | 0 | 0 |
| Testing | 8 | 5 | 0 | 3 | 0 |
| Total | 354 | 154 | 42 | 157 | 1 |

## Article-level queue

| Local ID | Group | Topic | Candidate VM | Status | Source ID or alias | Destination / catalog candidate |
| --- | --- | --- | --- | --- | --- | --- |
| HIB-001 | Practices | Hibernate history | 20/21/22/26/30 | REVIEWED_NOTE | VM-SRC-435 | [article](https://vladmihalcea.com/20-years-of-hibernate/) |
| HIB-002 | Practices | Data access survey | 20/21/22/26/30 | REVIEWED_NOTE | VM-SRC-436 | [article](https://vladmihalcea.com/java-data-access-technology/) |
| HIB-003 | Practices | JPA adoption decision | 20/21/22/26/30 | REVIEWED_EXISTING | VM-SRC-437 | [article](https://vladmihalcea.com/why-and-when-use-jpa/) |
| HIB-004 | Practices | Prevent ORM performance regressions | 20/21/22/26/30 | EXTENDED | VM-SRC-438 | [article](https://vladmihalcea.com/jpa-hibernate-performance-issues/) |
| HIB-005 | Practices | Association fetch validator | 20/21/22/26/30 | EXTENDED | VM-SRC-439 | [article](https://vladmihalcea.com/jpa-association-fetching-validator/) |
| HIB-006 | Practices | Example repository orientation | 20/21/22/26/30 | REVIEWED_NOTE | VM-SRC-440 | [article](https://vladmihalcea.com/high-performance-java-persistence-github-repository/) |
| HIB-007 | Practices | SQL injection | 01/17/18 | REVIEWED_EXISTING | VM-SRC-164 | [catalog article](https://vladmihalcea.com/a-beginners-guide-to-sql-injection-and-how-you-should-prevent-it/) |
| HIB-008 | Practices | Application time-zone policy | 22 | REVIEWED_EXISTING | VM-SRC-099 | [catalog article](https://vladmihalcea.com/time-zones-java-web-application/) |
| HIB-009 | Practices | Vendor features and portability | 20/21/22/26/30 | PARTIAL_SOURCE | VM-SRC-441 | [partial source](https://vladmihalcea.com/database-specific-hibernate-features-portability/) |
| HIB-010 | Practices | UTC JDBC timestamps | 22 | REVIEWED_EXISTING | VM-SRC-095 | [catalog article](https://vladmihalcea.com/how-to-store-date-time-and-timestamps-in-utc-time-zone-with-jdbc-and-hibernate/) |
| HIB-011 | Practices | JDBC work via Session | 20/21/22/26/30 | EXTENDED | VM-SRC-442 | [article](https://vladmihalcea.com/hibernate-session-dowork-doreturningwork/) |
| HIB-012 | Practices | PG configuration | 26 | REVIEWED_EXISTING | VM-SRC-062 | [catalog article](https://vladmihalcea.com/postgresql-performance-tuning-settings/) |
| HIB-013 | Practices | MySQL configuration | 26 | REVIEWED_NOTE | VM-SRC-207 | [catalog article](https://vladmihalcea.com/mysql-performance-tuning-releem/) |
| HIB-014 | Performance | Persistence performance checklist | 14/18/21/26 | REVIEWED_EXISTING | VM-SRC-443 | [article](https://vladmihalcea.com/14-high-performance-java-persistence-tips/) |
| HIB-015 | Performance | Commercial optimizer detection | 14/18/21/26 | REVIEWED_NOTE | VM-SRC-444 | [article](https://vladmihalcea.com/hypersistence-optimizer-initial-release/) |
| HIB-016 | Performance | MySQL persistence tuning | 14/18/21/26 | REVIEWED_NOTE | VM-SRC-445 | [article](https://vladmihalcea.com/9-high-performance-tips-when-using-mysql-with-jpa-and-hibernate/) |
| HIB-017 | Performance | Petclinic optimizer example | 21 | REVIEWED_NOTE | VM-SRC-212 | [catalog article](https://vladmihalcea.com/spring-petclinic-hypersistence-optimizer/) |
| HIB-018 | Performance | PG persistence tuning | 14/18/21/26 | REVIEWED_EXISTING | VM-SRC-446 | [article](https://vladmihalcea.com/9-postgresql-high-performance-performance-tips/) |
| HIB-019 | Performance | Application tuning | 14/18/21/26 | PARTIAL_SOURCE | VM-SRC-447 | [partial source](https://vladmihalcea.com/hibernate-application-performance-tuning/) |
| HIB-020 | Performance | Oracle persistence tuning | 14/18/21/26 | REVIEWED_NOTE | VM-SRC-448 | [article](https://vladmihalcea.com/tips-oracle-jpa-hibernate/) |
| HIB-021 | Performance | Query tuning | 14/18/21/26 | REVIEWED_NOTE | VM-SRC-449 | [article](https://vladmihalcea.com/hypersistence-optimizer-runtime-scanner/) |
| HIB-022 | Performance | Slow SQL logger | 14/18/21/26 | REVIEWED_NOTE | VM-SRC-450 | [article](https://vladmihalcea.com/hibernate-slow-query-log/) |
| HIB-023 | Performance | Boot performance tuning | 21/26 | REVIEWED_NOTE | VM-SRC-210 | [catalog article](https://vladmihalcea.com/spring-boot-performance-tuning/) |
| HIB-024 | Performance | Boot monitoring | 21 | REVIEWED_NOTE | VM-SRC-211 | [catalog article](https://vladmihalcea.com/spring-boot-performance-monitoring/) |
| HIB-025 | Performance | ORM tuning checklist | 14/18/21/26 | REVIEWED_EXISTING | VM-SRC-451 | [article](https://vladmihalcea.com/hibernate-performance-tuning-tips/) |
| HIB-026 | Performance | N+1 detection tests | 12/21 | REVIEWED_EXISTING | VM-SRC-007 | [article](https://vladmihalcea.com/how-to-detect-the-n-plus-one-query-problem-during-testing/) |
| HIB-027 | Performance | VisualVM JDBC profiling | 14/18/21/26 | REVIEWED_NOTE | VM-SRC-452 | [article](https://vladmihalcea.com/jdbc-profiling-visualvm/) |
| HIB-028 | Performance | Oracle row update optimization | 14/18/21/26 | PARTIAL_SOURCE | VM-SRC-453 | [partial source](https://vladmihalcea.com/the-fastest-way-to-update-a-table-row-when-using-hibernate-and-oracle/) |
| HIB-029 | Bootstrap | Persistence XML | 25/30 | REVIEWED_NOTE | VM-SRC-426 | [article](https://vladmihalcea.com/jpa-persistence-xml/) |
| HIB-030 | Bootstrap | Hibernate bootstrap without XML | 25/30 | REVIEWED_EXISTING | VM-SRC-427 | [article](https://vladmihalcea.com/how-to-bootstrap-hibernate-without-the-persistence-xml-file/) |
| HIB-031 | Bootstrap | Programmatic JPA bootstrap | 25/30 | EXTENDED | VM-SRC-428 | [article](https://vladmihalcea.com/how-to-bootstrap-jpa-programmatically-without-the-persistence-xml-configuration-file/) |
| HIB-032 | Bootstrap | JDBC URL formats | 25/30 | PARTIAL_SOURCE | VM-SRC-429 | [partial source](https://vladmihalcea.com/jdbc-driver-connection-url-strings/) |
| HIB-033 | Bootstrap | JDBC dependency coordinates | 25/30 | REVIEWED_NOTE | VM-SRC-430 | [article](https://vladmihalcea.com/jdbc-driver-maven-dependency/) |
| HIB-034 | Bootstrap | Dialect selection | 25/30 | REVIEWED_EXISTING | VM-SRC-431 | [article](https://vladmihalcea.com/hibernate-dialect/) |
| HIB-035 | Bootstrap | Hibernate 5 table metadata | 25/30 | REVIEWED_NOTE | VM-SRC-432 | [article](https://vladmihalcea.com/how-to-get-access-to-database-table-metadata-with-hibernate-5/) |
| HIB-036 | Bootstrap | Entity-to-table metadata | 25/30 | EXTENDED | VM-SRC-433 | [article](https://vladmihalcea.com/how-to-get-the-entity-mapping-to-database-table-binding-metadata-from-hibernate/) |
| HIB-037 | Bootstrap | Jakarta Data integration | 16/30 | REVIEWED_NOTE | VM-SRC-237 | [catalog article](https://vladmihalcea.com/jakarta-data-spring-hibernate/) |
| HIB-038 | Schema | Flyway migrations | 25 | REVIEWED_EXISTING | VM-SRC-248 | [catalog article](https://vladmihalcea.com/flyway-database-schema-migrations/) |
| HIB-039 | Schema | Schema generation settings | 25/30 | EXTENDED | VM-SRC-434 | [article](https://vladmihalcea.com/hibernate-hbm2ddl-auto-schema/) |
| HIB-040 | Schema | DDL validation | 25/30 | REVIEWED_EXISTING | VM-SRC-249 | [catalog article](https://vladmihalcea.com/validate-ddl-schema-spring-hibernate/) |
| HIB-041 | Basic types | Custom UserType | 22 | EXTENDED | VM-SRC-262 | [article](https://vladmihalcea.com/how-to-implement-a-custom-basic-type-using-hibernate-usertype/) |
| HIB-042 | Basic types | Attribute conversion | 22 | REVIEWED_EXISTING | VM-SRC-096 | [catalog URL](https://vladmihalcea.com/jpa-attributeconverter/) |
| HIB-043 | Basic types | Computed Formula | 22 | REVIEWED_EXISTING | VM-SRC-073 | [catalog URL](https://vladmihalcea.com/how-to-map-calculated-properties-with-jpa-and-hibernate-formula-annotation/) |
| HIB-044 | Basic types | DB-generated attributes | 22 | REVIEWED_EXISTING | VM-SRC-074 | [catalog URL](https://vladmihalcea.com/how-to-map-calculated-properties-with-hibernate-generated-annotation/) |
| HIB-045 | Basic types | Historical actor generator | 27 | REVIEWED_EXISTING | VM-SRC-138 | [catalog URL](https://vladmihalcea.com/how-to-emulate-createdby-and-lastmodifiedby-from-spring-data-using-the-generatortype-hibernate-annotation/) |
| HIB-046 | Basic types | Legacy date/timestamp mapping | 22 | REVIEWED_EXISTING | VM-SRC-266 | [article](https://vladmihalcea.com/date-timestamp-jpa-hibernate/) |
| HIB-047 | Basic types | Direct JDBC Java time | 22 | REVIEWED_NOTE | VM-SRC-271 | [article](https://vladmihalcea.com/hibernate-type-java_time_use_direct_jdbc/) |
| HIB-048 | Basic types | JPA 2.2 temporal support | 22 | REVIEWED_EXISTING | VM-SRC-267 | [article](https://vladmihalcea.com/whats-new-in-jpa-2-2-java-8-date-and-time-types/) |
| HIB-049 | Basic types | Offset storage | 22 | REVIEWED_EXISTING | VM-SRC-097 | [catalog URL](https://vladmihalcea.com/offsetdatetime-zoneoffset-hibernate-timezonecolumn/) |
| HIB-050 | Basic types | Optional accessor mapping | 22 | PARTIAL_SOURCE | VM-SRC-272 | [partial source](https://vladmihalcea.com/the-best-way-to-map-a-java-1-8-optional-entity-attribute-with-jpa-and-hibernate/) |
| HIB-051 | Basic types | Enum mapping | 22 | EXTENDED | VM-SRC-258 | [article](https://vladmihalcea.com/the-best-way-to-map-an-enum-type-with-jpa-and-hibernate/) |
| HIB-052 | Basic types | Stable custom enum values | 22 | PARTIAL_SOURCE | VM-SRC-103 | [catalog URL](https://vladmihalcea.com/java-enum-custom-values/) |
| HIB-053 | Basic types | View/subquery entity | 22 | REVIEWED_EXISTING | VM-SRC-075 | [catalog URL](https://vladmihalcea.com/map-jpa-entity-to-view-or-sql-query-with-hibernate/) |
| HIB-054 | Basic types | PG inet | 22 | EXTENDED | VM-SRC-263 | [article](https://vladmihalcea.com/postgresql-inet-type-hibernate/) |
| HIB-055 | Basic types | PG range | 22 | REVIEWED_EXISTING | VM-SRC-264 | [article](https://vladmihalcea.com/map-postgresql-range-column-type-jpa-hibernate/) |
| HIB-056 | Basic types | Oracle timestamp zone | 22 | REVIEWED_NOTE | VM-SRC-098 | [catalog URL](https://vladmihalcea.com/oracle-timestamp-with-time-zone-jpa/) |
| HIB-057 | Basic types | YearMonth conversion | 22 | EXTENDED | VM-SRC-268 | [article](https://vladmihalcea.com/java-yearmonth-jpa-hibernate/) |
| HIB-058 | Basic types | Year and Month conversion | 22 | REVIEWED_NOTE | VM-SRC-269 | [article](https://vladmihalcea.com/java-time-year-month-jpa-hibernate/) |
| HIB-059 | Basic types | PG interval Duration | 22 | EXTENDED | VM-SRC-265 | [article](https://vladmihalcea.com/map-postgresql-interval-java-duration-hibernate/) |
| HIB-060 | Basic types | Money and currency | 22 | EXTENDED | VM-SRC-270 | [article](https://vladmihalcea.com/monetaryamount-jpa-hibernate/) |
| HIB-061 | Basic types | Identifier quoting | 22 | REVIEWED_NOTE | VM-SRC-273 | [article](https://vladmihalcea.com/escape-sql-reserved-keywords-jpa-hibernate/) |
| HIB-062 | JSON | Generic JSON mapping | 22 | REVIEWED_EXISTING | VM-SRC-024 | [catalog URL](https://vladmihalcea.com/how-to-map-json-objects-using-generic-hibernate-types/) |
| HIB-063 | JSON | JSON string mapping | 22 | REVIEWED_NOTE | VM-SRC-177 | [catalog URL](https://vladmihalcea.com/map-string-jpa-property-json-column-hibernate/) |
| HIB-064 | JSON | JSON tree label resolves to schema-less EAV | 22 | REVIEWED_EXISTING | VM-SRC-178 | [catalog URL](https://vladmihalcea.com/how-to-store-schema-less-eav-entity-attribute-value-data-using-json-and-hibernate/) |
| HIB-065 | JSON | JSON collection mapping | 22 | EXTENDED | VM-SRC-181 | [catalog URL](https://vladmihalcea.com/how-to-map-json-collections-using-jpa-and-hibernate/) |
| HIB-066 | JSON | JSON Map mapping | 22 | EXTENDED | VM-SRC-182 | [catalog URL](https://vladmihalcea.com/java-map-json-jpa-hibernate/) |
| HIB-067 | JSON | Record JSON mapping | 22/14 | REVIEWED_EXISTING | VM-SRC-179 | [catalog URL](https://vladmihalcea.com/java-records-json-hibernate/) |
| HIB-068 | JSON | Polymorphic JSON | 22/14/17 | EXTENDED | VM-SRC-274 | [article](https://vladmihalcea.com/polymorphic-json-objects-hibernate/) |
| HIB-069 | JSON | Encrypted JSON | 22/14/17 | REVIEWED_NOTE | VM-SRC-275 | [article](https://vladmihalcea.com/encrypt-decrypt-json-jpa/) |
| HIB-070 | JSON | JSON DynamicUpdate | 14 | REVIEWED_EXISTING | VM-SRC-069 | [catalog URL](https://vladmihalcea.com/hibernate-dynamic-update-json-properties/) |
| HIB-071 | JSON | Oracle JSON | 22/23 | REVIEWED_NOTE | VM-SRC-180 | [catalog URL](https://vladmihalcea.com/oracle-json-jpa-hibernate/) |
| HIB-072 | JSON | SQL Server JSON | 22/14/17 | PARTIAL_SOURCE | VM-SRC-276 | [partial source](https://vladmihalcea.com/sql-server-json-hibernate/) |
| HIB-073 | JSON | Custom Jackson mapper | 22/14/17 | REVIEWED_NOTE | VM-SRC-277 | [article](https://vladmihalcea.com/hibernate-types-customize-jackson-objectmapper/) |
| HIB-074 | JSON | Custom JSON serializer | 22/14/17 | REVIEWED_NOTE | VM-SRC-278 | [article](https://vladmihalcea.com/how-to-customize-the-json-serializer-used-by-hibernate-types/) |
| HIB-075 | JSON | Legacy JDBC type resolution error | 22/14/17 | REVIEWED_NOTE | VM-SRC-279 | [article](https://vladmihalcea.com/hibernate-no-dialect-mapping-for-jdbc-type/) |
| HIB-076 | JSON | JSONB parameter type mismatch | 22/14/17 | REVIEWED_EXISTING | VM-SRC-261 | [article](https://vladmihalcea.com/jpa-query-setparameter-hibernate/) |
| HIB-077 | Arrays | PG array as List | 22/17 | EXTENDED | VM-SRC-259 | [article](https://vladmihalcea.com/postgresql-array-java-list/) |
| HIB-078 | Arrays | Java and SQL array mapping | 22/17 | EXTENDED | VM-SRC-260 | [article](https://vladmihalcea.com/how-to-map-java-and-sql-arrays-with-jpa-and-hibernate/) |
| HIB-079 | Arrays | PG enum array | 22/17 | REVIEWED_NOTE | VM-SRC-280 | [article](https://vladmihalcea.com/map-postgresql-enum-array-jpa-entity-property-hibernate/) |
| HIB-080 | Arrays | Multidimensional arrays | 22/17 | EXTENDED | VM-SRC-281 | [article](https://vladmihalcea.com/multidimensional-array-jpa-hibernate/) |
| HIB-081 | Arrays | HSQLDB arrays | 22/17 | PARTIAL_SOURCE | VM-SRC-282 | [partial source](https://vladmihalcea.com/hibernate-hsqldb-array-type/) |
| HIB-082 | Equality | Entity equality and string representation | 10 | REVIEWED_EXISTING | VM-SRC-283 | [article](https://vladmihalcea.com/the-best-way-to-implement-equals-hashcode-and-tostring-with-jpa-and-hibernate/) |
| HIB-083 | Equality | Equality based on surrogate ID | 10 | REVIEWED_EXISTING | VM-SRC-065 | [catalog URL](https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/) |
| HIB-084 | Equality | Equality based on business ID | 10 | EXTENDED | VM-SRC-284 | [article](https://vladmihalcea.com/hibernate-facts-equals-and-hashcode/) |
| HIB-085 | Associations | Relational cardinalities | 02/10 | REVIEWED_EXISTING | VM-SRC-106 | [catalog URL](https://vladmihalcea.com/database-table-relationships/) |
| HIB-086 | Associations | Many-to-one mapping | 10/12 | REVIEWED_EXISTING | VM-SRC-015 | [catalog URL](https://vladmihalcea.com/manytoone-jpa-hibernate/) |
| HIB-087 | Associations | One-to-one entity mapping | 10 | REVIEWED_EXISTING | VM-SRC-066 | [catalog URL](https://vladmihalcea.com/the-best-way-to-map-a-onetoone-relationship-with-jpa-and-hibernate/) |
| HIB-088 | Associations | List versus Set for bidirectional collections | 10/12/14 | REVIEWED_NOTE | VM-SRC-285 | [article](https://vladmihalcea.com/set-bidirectional-onetomany/) |
| HIB-089 | Associations | Shared PK column naming | 10/12/14 | REVIEWED_EXISTING | VM-SRC-286 | [article](https://vladmihalcea.com/change-one-to-one-primary-key-column-jpa-hibernate/) |
| HIB-090 | Associations | Optional one-to-one | 10/12/14 | REVIEWED_NOTE | VM-SRC-287 | [article](https://vladmihalcea.com/best-way-onetoone-optional/) |
| HIB-091 | Associations | Relational one-to-one | 02/10 | REVIEWED_EXISTING | VM-SRC-201 | [catalog URL](https://vladmihalcea.com/one-to-one-table-relationships/) |
| HIB-092 | Associations | One-to-many mapping | 10/12/14 | REVIEWED_EXISTING | VM-SRC-288 | [article](https://vladmihalcea.com/the-best-way-to-map-a-onetomany-association-with-jpa-and-hibernate/) |
| HIB-093 | Associations | Many-to-many mapping | 10/12/14 | REVIEWED_NOTE | VM-SRC-289 | [article](https://vladmihalcea.com/the-best-way-to-use-the-manytomany-annotation-with-jpa-and-hibernate/) |
| HIB-094 | Associations | Join entity with attributes | 10 | REVIEWED_EXISTING | VM-SRC-067 | [catalog URL](https://vladmihalcea.com/the-best-way-to-map-a-many-to-many-association-with-extra-columns-when-using-jpa-and-hibernate/) |
| HIB-095 | Associations | Bidirectional synchronization | 10/12/14 | REVIEWED_EXISTING | VM-SRC-290 | [article](https://vladmihalcea.com/jpa-hibernate-synchronize-bidirectional-entity-associations/) |
| HIB-096 | Associations | Association helper methods | 10 | REVIEWED_EXISTING | VM-SRC-239 | [catalog URL](https://vladmihalcea.com/jpa-bidirectional-sync-methods/) |
| HIB-097 | Associations | FK to unique non-PK | 10/12/14 | EXTENDED | VM-SRC-291 | [article](https://vladmihalcea.com/how-to-map-a-manytoone-association-using-a-non-primary-key-column/) |
| HIB-098 | Associations | JoinFormula custom predicate | 10/12/14 | REVIEWED_NOTE | VM-SRC-292 | [article](https://vladmihalcea.com/how-to-customize-an-entity-association-join-on-clause-with-hibernate-joinformula/) |
| HIB-099 | Associations | JoinFormula computed reference | 10/12/14 | REVIEWED_NOTE | VM-SRC-293 | [article](https://vladmihalcea.com/how-to-map-a-jpa-manytoone-relationship-to-a-sql-query-using-the-hibernate-joinformula-annotation/) |
| HIB-100 | Associations | Unidirectional collection optimization | 10/12/14 | REVIEWED_NOTE | VM-SRC-294 | [article](https://vladmihalcea.com/how-to-optimize-unidirectional-collections-with-jpa-and-hibernate/) |
| HIB-101 | Naming | Physical naming strategy | 25/30 | EXTENDED | VM-SRC-297 | [article](https://vladmihalcea.com/hibernate-physical-naming-strategy/) |
| HIB-102 | Naming | Camel-to-snake naming | 25/30 | EXTENDED | VM-SRC-298 | [article](https://vladmihalcea.com/map-camel-case-properties-snake-case-column-names-hibernate/) |
| HIB-103 | Advanced mappings | Fluent entity construction | 10/22/27 | REVIEWED_NOTE | VM-SRC-299 | [article](https://vladmihalcea.com/fluent-api-entity-building-with-jpa-and-hibernate/) |
| HIB-104 | Advanced mappings | Immutable entity | 10/22/27 | REVIEWED_NOTE | VM-SRC-295 | [article](https://vladmihalcea.com/immutable-entity-jpa-hibernate/) |
| HIB-105 | Advanced mappings | Latest child via formula | 10/22/27 | EXTENDED | VM-SRC-296 | [article](https://vladmihalcea.com/how-to-map-the-latest-child-of-a-parent-entity-using-hibernate-joinformula/) |
| HIB-106 | Advanced mappings | Multiple entity mappings on same table | 10/22/27 | EXTENDED | VM-SRC-300 | [article](https://vladmihalcea.com/map-multiple-jpa-entities-one-table-hibernate/) |
| HIB-107 | Advanced mappings | Alternate same-table mappings | 10/22/27 | REVIEWED_NOTE | VM-SRC-301 | [article](https://vladmihalcea.com/multiple-entities-on-same-table/) |
| HIB-108 | Advanced mappings | Dynamic update | 14 | REVIEWED_EXISTING | VM-SRC-068 | [catalog URL](https://vladmihalcea.com/how-to-update-only-a-subset-of-entity-attributes-using-jpa-and-hibernate/) |
| HIB-109 | Advanced mappings | External XML mapping | 10/22/27 | REVIEWED_NOTE | VM-SRC-302 | [article](https://vladmihalcea.com/how-to-use-external-xml-mappings-files-outside-of-jar-with-jpa-and-hibernate/) |
| HIB-110 | Advanced mappings | Transparent encryption | 10/22/27 | REVIEWED_NOTE | VM-SRC-303 | [article](https://vladmihalcea.com/how-to-encrypt-and-decrypt-data-with-hibernate/) |
| HIB-111 | Advanced mappings | SoftDelete annotation | 27 | REVIEWED_EXISTING | VM-SRC-071 | [catalog URL](https://vladmihalcea.com/hibernate-softdelete-annotation/) |
| HIB-112 | Advanced mappings | Legacy soft-delete mapping | 10/22/27 | REVIEWED_NOTE | VM-SRC-304 | [article](https://vladmihalcea.com/the-best-way-to-soft-delete-with-hibernate/) |
| HIB-113 | Advanced mappings | Versioned soft delete | 27 | EXTENDED | VM-SRC-072 | [catalog URL](https://vladmihalcea.com/soft-delete-jpa-version/) |
| HIB-114 | Advanced mappings | Schema type mismatch | 10/22/27 | REVIEWED_NOTE | VM-SRC-305 | [article](https://vladmihalcea.com/how-to-fix-wrong-column-type-encountered-schema-validation-errors-with-jpa-and-hibernate/) |
| HIB-115 | Advanced mappings | Embedded audit listener | 27 | REVIEWED_EXISTING | VM-SRC-135 | [catalog URL](https://vladmihalcea.com/how-to-audit-entity-modifications-using-the-jpa-entitylisteners-embedded-and-embeddable-annotations/) |
| HIB-116 | Advanced mappings | Embeddable callbacks | 27 | REVIEWED_EXISTING | VM-SRC-136 | [catalog URL](https://vladmihalcea.com/prepersist-preupdate-embeddable-jpa-hibernate/) |
| HIB-117 | Identifiers | Default sequence naming | 11/19 | REVIEWED_EXISTING | VM-SRC-311 | [article](https://vladmihalcea.com/hibernate-default-entity-sequence/) |
| HIB-118 | Identifiers | Natural vs surrogate keys | 02/11 | REVIEWED_EXISTING | VM-SRC-107 | [catalog URL](https://vladmihalcea.com/database-primary-key-flavors/) |
| HIB-119 | Identifiers | Identity sequence table comparison | 11/19 | REVIEWED_NOTE | VM-SRC-312 | [article](https://vladmihalcea.com/hibernate-identity-sequence-and-table-sequence-generator/) |
| HIB-120 | Identifiers | Sequence mapping | 11 | REVIEWED_EXISTING | VM-SRC-014 | [catalog URL](https://vladmihalcea.com/jpa-entity-identifier-sequence/) |
| HIB-121 | Identifiers | TSID generation | 11/19 | REVIEWED_NOTE | VM-SRC-313 | [article](https://vladmihalcea.com/tsid-identifier-jpa-hibernate/) |
| HIB-122 | Identifiers | Replacement for GenericGenerator | 11/19 | EXTENDED | VM-SRC-306 | [article](https://vladmihalcea.com/replace-deprecated-genericgenerator/) |
| HIB-123 | Identifiers | Batch sequence allocation | 11/19 | REVIEWED_NOTE | VM-SRC-314 | [article](https://vladmihalcea.com/hibernate-batch-sequence-generator/) |
| HIB-124 | Identifiers | Composite PK | 11/19 | REVIEWED_NOTE | VM-SRC-309 | [article](https://vladmihalcea.com/the-best-way-to-map-a-composite-primary-key-with-jpa-and-hibernate/) |
| HIB-125 | Identifiers | Partially generated composite ID | 11/19 | REVIEWED_NOTE | VM-SRC-310 | [article](https://vladmihalcea.com/how-to-map-a-composite-identifier-using-an-automatically-generatedvalue-with-jpa-and-hibernate/) |
| HIB-126 | Identifiers | Hi-lo | 11/19 | REVIEWED_NOTE | VM-SRC-315 | [article](https://vladmihalcea.com/the-hilo-algorithm/) |
| HIB-127 | Identifiers | Pooled and pooled-lo | 11 | EXTENDED | VM-SRC-013 | [catalog URL](https://vladmihalcea.com/hibernate-hidden-gem-the-pooled-lo-optimizer/) |
| HIB-128 | Identifiers | Enhanced generator internals | 11/19 | REVIEWED_NOTE | VM-SRC-316 | [article](https://vladmihalcea.com/from-jpa-to-hibernates-legacy-and-enhanced-identifier-generators/) |
| HIB-129 | Identifiers | Hi-lo migration | 11/19 | REVIEWED_NOTE | VM-SRC-308 | [article](https://vladmihalcea.com/migrate-hilo-hibernate-pooled/) |
| HIB-130 | Identifiers | TABLE generator costs | 11/19 | REVIEWED_NOTE | VM-SRC-317 | [article](https://vladmihalcea.com/why-you-should-never-use-the-table-identifier-generator-with-jpa-and-hibernate/) |
| HIB-131 | Identifiers | MySQL AUTO generation | 11/19 | REVIEWED_NOTE | VM-SRC-318 | [article](https://vladmihalcea.com/why-should-not-use-the-auto-jpa-generationtype-with-mysql-and-hibernate/) |
| HIB-132 | Identifiers | Portable identity vs sequence | 11/19 | REVIEWED_NOTE | VM-SRC-319 | [article](https://vladmihalcea.com/how-to-replace-the-table-identifier-generator-with-either-sequence-or-identity-in-a-portable-way/) |
| HIB-133 | Identifiers | PG serial vs identity | 11/19 | EXTENDED | VM-SRC-320 | [article](https://vladmihalcea.com/postgresql-serial-column-hibernate-identity/) |
| HIB-134 | Identifiers | Assigned or generated ID | 11/19 | REVIEWED_NOTE | VM-SRC-321 | [article](https://vladmihalcea.com/how-to-combine-the-hibernate-assigned-generator-with-a-sequence-or-an-identity-column/) |
| HIB-135 | Identifiers | String sequence identifier | 11/19 | REVIEWED_NOTE | VM-SRC-322 | [article](https://vladmihalcea.com/how-to-implement-a-custom-string-based-sequence-identifier-generator-with-hibernate/) |
| HIB-136 | Identifiers | MariaDB sequences | 11 | REVIEWED_EXISTING | VM-SRC-200 | [catalog URL](https://vladmihalcea.com/mariadb-10-3-database-sequences/) |
| HIB-137 | Identifiers | UUID mapping | 11 | REVIEWED_EXISTING | VM-SRC-100 | [catalog URL](https://vladmihalcea.com/hibernate-and-uuid-identifiers/) |
| HIB-138 | Identifiers | JVM or DB UUID | 11 | REVIEWED_NOTE | VM-SRC-104 | [catalog URL](https://vladmihalcea.com/uuid-identifier-jpa-hibernate/) |
| HIB-139 | Identifiers | NaturalId | 19 | REVIEWED_EXISTING | VM-SRC-070 | [catalog URL](https://vladmihalcea.com/the-best-way-to-map-a-naturalid-business-key-with-jpa-and-hibernate/) |
| HIB-140 | Inheritance | Inheritance strategy choice | 28 | REVIEWED_EXISTING | VM-SRC-323 | [article](https://vladmihalcea.com/the-best-way-to-use-entity-inheritance-with-jpa-and-hibernate/) |
| HIB-141 | Inheritance | Single-table mapping | 28 | EXTENDED | VM-SRC-324 | [article](https://vladmihalcea.com/the-best-way-to-map-the-single_table-inheritance-with-jpa-and-hibernate/) |
| HIB-142 | Inheritance | Embeddable inheritance | 28 | EXTENDED | VM-SRC-307 | [article](https://vladmihalcea.com/embeddable-inheritance-jpa-hibernate/) |
| HIB-143 | Inheritance | MySQL discriminator checks | 02/28 | REVIEWED_EXISTING | VM-SRC-199 | [catalog URL](https://vladmihalcea.com/mysql-custom-sql-check-constraints/) |
| HIB-144 | Inheritance | Discriminator column | 28 | EXTENDED | VM-SRC-325 | [article](https://vladmihalcea.com/the-best-way-to-map-the-discriminatorcolumn-with-jpa-and-hibernate/) |
| HIB-145 | Inheritance | MappedSuperclass | 28 | REVIEWED_EXISTING | VM-SRC-326 | [article](https://vladmihalcea.com/how-to-inherit-properties-from-a-base-class-entity-using-mappedsuperclass-with-jpa-and-hibernate/) |
| HIB-146 | Inheritance | Ordering by subtype | 28 | EXTENDED | VM-SRC-327 | [article](https://vladmihalcea.com/how-to-order-entity-subclasses-by-their-class-type-using-jpa-and-hibernate/) |
| HIB-147 | Connections | Scalability model | 05/15/26 | REVIEWED_NOTE | VM-SRC-408 | [article](https://vladmihalcea.com/the-simple-scalability-equation/) |
| HIB-148 | Connections | Maximum DB sessions | 05/26 | REVIEWED_EXISTING | VM-SRC-165 | [catalog article](https://vladmihalcea.com/maximum-database-connections/) |
| HIB-149 | Connections | Pool sizing | 05/26 | REVIEWED_EXISTING | VM-SRC-001 | [catalog article](https://vladmihalcea.com/optimal-connection-pool-size/) |
| HIB-150 | Connections | Pool internals | 05/15/26 | REVIEWED_EXISTING | VM-SRC-409 | [article](https://vladmihalcea.com/the-anatomy-of-connection-pooling/) |
| HIB-151 | Connections | FlexyPool admission | 05/15/26 | PARTIAL_SOURCE | VM-SRC-410 | [partial source](https://vladmihalcea.com/flexy-pool-reactive-connection-pooling/) |
| HIB-152 | Connections | FlexyPool monitoring | 05/15/26 | REVIEWED_NOTE | VM-SRC-411 | [article](https://vladmihalcea.com/connection-pool-sizing-with-flexy-pool/) |
| HIB-153 | Connections | Java EE DataSource monitoring | 05/15/26 | REVIEWED_NOTE | VM-SRC-412 | [article](https://vladmihalcea.com/how-to-monitor-a-java-ee-datasource/) |
| HIB-154 | Connections | Delayed acquisition via autocommit contract | 05 | REVIEWED_EXISTING | VM-SRC-088 | [catalog article](https://vladmihalcea.com/why-you-should-always-use-hibernate-connection-provider_disables_autocommit-for-resource-local-jpa-transactions/) |
| HIB-155 | Connections | Aggressive connection release | 05/15/26 | EXTENDED | VM-SRC-413 | [article](https://vladmihalcea.com/hibernate-aggressive-connection-release/) |
| HIB-156 | Persistence context | First-level cache | 08 | REVIEWED_EXISTING | VM-SRC-002 | [catalog URL](https://vladmihalcea.com/jpa-hibernate-first-level-cache/) |
| HIB-157 | Persistence context | Entity state transitions | 08 | REVIEWED_EXISTING | VM-SRC-003 | [catalog URL](https://vladmihalcea.com/a-beginners-guide-to-jpa-hibernate-entity-state-transitions/) |
| HIB-158 | Persistence context | Cascade semantics | 08/09/10/27 | REVIEWED_EXISTING | VM-SRC-328 | [article](https://vladmihalcea.com/a-beginners-guide-to-jpa-and-hibernate-cascade-types/) |
| HIB-159 | Persistence context | Event-based unidirectional delete | 10/27 | REVIEWED_EXISTING | VM-SRC-242 | [catalog URL](https://vladmihalcea.com/cascade-delete-hibernate-events/) |
| HIB-160 | Persistence context | Orphan removal | 08/09/10/27 | REVIEWED_EXISTING | VM-SRC-329 | [article](https://vladmihalcea.com/orphanremoval-jpa-hibernate/) |
| HIB-161 | Persistence context | Flush strategies | 09 | REVIEWED_EXISTING | VM-SRC-004 | [catalog URL](https://vladmihalcea.com/a-beginners-guide-to-jpahibernate-flush-strategies/) |
| HIB-162 | Persistence context | Persist versus merge | 08/09/10/27 | REVIEWED_EXISTING | VM-SRC-330 | [article](https://vladmihalcea.com/jpa-persist-and-merge/) |
| HIB-163 | Persistence context | Historical native save and update APIs | 08/09/10/27 | REVIEWED_NOTE | VM-SRC-331 | [article](https://vladmihalcea.com/jpa-persist-merge-hibernate-save-update-saveorupdate/) |
| HIB-164 | Persistence context | Collection reconciliation | 08/09/10/27 | EXTENDED | VM-SRC-332 | [article](https://vladmihalcea.com/merge-entity-collections-jpa-hibernate/) |
| HIB-165 | Persistence context | AUTO flush behavior | 09 | EXTENDED | VM-SRC-005 | [catalog URL](https://vladmihalcea.com/how-does-the-auto-flush-work-in-jpa-and-hibernate/) |
| HIB-166 | Persistence context | Session flush mode override | 08/09/10/27 | EXTENDED | VM-SRC-333 | [article](https://vladmihalcea.com/override-hibernate-default-session-flushmode/) |
| HIB-167 | Persistence context | JPA vs Hibernate AUTO modes | 08/09/10/27 | REVIEWED_NOTE | VM-SRC-334 | [article](https://vladmihalcea.com/how-do-jpa-and-hibernate-define-the-auto-flush-mode/) |
| HIB-168 | Persistence context | Flush action ordering | 08/09/10/27 | EXTENDED | VM-SRC-335 | [article](https://vladmihalcea.com/hibernate-facts-knowing-flush-operations-order-matters/) |
| HIB-169 | Persistence context | Entity cloning | 08/09/10/27 | REVIEWED_NOTE | VM-SRC-336 | [article](https://vladmihalcea.com/clone-duplicate-entity-jpa-hibernate/) |
| HIB-170 | Persistence context | ORM event interception | 08/09/10/27 | REVIEWED_NOTE | VM-SRC-337 | [article](https://vladmihalcea.com/hibernate-event-listeners/) |
| HIB-171 | Persistence context | Dirty-checking mechanism | 08/09/10/27 | REVIEWED_EXISTING | VM-SRC-338 | [article](https://vladmihalcea.com/the-anatomy-of-hibernate-dirty-checking/) |
| HIB-172 | Persistence context | Custom dirty checking | 08/09/10/27 | REVIEWED_NOTE | VM-SRC-339 | [article](https://vladmihalcea.com/how-to-customize-hibernate-dirty-checking-mechanism/) |
| HIB-173 | Fetching | Pagination practices | 13/17 | REVIEWED_EXISTING | VM-SRC-169 | [article](https://vladmihalcea.com/pagination-best-practices/) |
| HIB-174 | Fetching | Keyset SQL | 04/13/17 | REVIEWED_EXISTING | VM-SRC-171 | [article](https://vladmihalcea.com/sql-seek-keyset-pagination/) |
| HIB-175 | Fetching | JPA keyset pagination | 12/13/18/29 | EXTENDED | VM-SRC-345 | [article](https://vladmihalcea.com/keyset-pagination-jpa-hibernate/) |
| HIB-176 | Fetching | Default fetch plan | 12/13/18/29 | EXTENDED | VM-SRC-340 | [article](https://vladmihalcea.com/jpa-default-fetch-plan/) |
| HIB-177 | Fetching | Entity graphs | 12/13/18/29 | EXTENDED | VM-SRC-341 | [article](https://vladmihalcea.com/jpa-entity-graph/) |
| HIB-178 | Fetching | Find versus reference | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-346 | [article](https://vladmihalcea.com/entitymanager-find-getreference-jpa/) |
| HIB-179 | Fetching | N+1 | 12/21 | REVIEWED_EXISTING | VM-SRC-006 | [article](https://vladmihalcea.com/n-plus-1-query-problem/) |
| HIB-180 | Fetching | Multi-ID retrieval | 12/13/18/29 | EXTENDED | VM-SRC-342 | [article](https://vladmihalcea.com/multiple-entities-id-jpa/) |
| HIB-181 | Fetching | Fetch strategies | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-347 | [article](https://vladmihalcea.com/hibernate-facts-the-importance-of-fetch-strategy/) |
| HIB-182 | Fetching | Eager mapping pitfalls | 12 | REVIEWED_EXISTING | VM-SRC-079 | [article](https://vladmihalcea.com/eager-fetching-is-a-code-smell/) |
| HIB-183 | Fetching | Override eager with fetch graph | 12/13/18/29 | EXTENDED | VM-SRC-343 | [article](https://vladmihalcea.com/fetchtype-eager-fetchgraph/) |
| HIB-184 | Fetching | Records in persistence | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-348 | [article](https://vladmihalcea.com/java-records-jpa-hibernate/) |
| HIB-185 | Fetching | DTO projection | 13 | REVIEWED_EXISTING | VM-SRC-008 | [article](https://vladmihalcea.com/the-best-way-to-map-a-projection-query-to-a-dto-with-jpa-and-hibernate/) |
| HIB-186 | Fetching | Compact DTO query | 13 | REVIEWED_EXISTING | VM-SRC-127 | [article](https://vladmihalcea.com/dto-projection-jpa-query/) |
| HIB-187 | Fetching | Nested DTO projection | 13 | REVIEWED_EXISTING | VM-SRC-126 | [article](https://vladmihalcea.com/one-to-many-dto-projection-hibernate/) |
| HIB-188 | Fetching | Spring record projections | 13/16 | REVIEWED_EXISTING | VM-SRC-247 | [article](https://vladmihalcea.com/records-spring-data-jpa/) |
| HIB-189 | Fetching | Record projection join emulation | 13/17 | REVIEWED_EXISTING | VM-SRC-128 | [article](https://vladmihalcea.com/emulate-left-join-fetch-using-projections/) |
| HIB-190 | Fetching | LazyInitializationException | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-349 | [article](https://vladmihalcea.com/the-best-way-to-handle-the-lazyinitializationexception/) |
| HIB-191 | Fetching | Recursive association retrieval | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-350 | [article](https://vladmihalcea.com/recursive-associations-jpa-hibernate/) |
| HIB-192 | Fetching | Lazy basic fields | 09 | REVIEWED_EXISTING | VM-SRC-076 | [article](https://vladmihalcea.com/the-best-way-to-lazy-load-entity-attributes-using-jpa-and-hibernate/) |
| HIB-193 | Fetching | Historical LazyToOne | 12/13/18/29 | REVIEWED_NOTE | VM-SRC-351 | [article](https://vladmihalcea.com/hibernate-lazytoone-annotation/) |
| HIB-194 | Fetching | Proxy initialization | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-352 | [article](https://vladmihalcea.com/initialize-lazy-proxies-collections-jpa-hibernate/) |
| HIB-195 | Fetching | Extra-lazy collection caveats | 12/13/18/29 | EXTENDED | VM-SRC-353 | [article](https://vladmihalcea.com/hibernate-extra-lazy-collections/) |
| HIB-196 | Fetching | JDBC fetch size | 12/13/18/29 | REVIEWED_EXISTING | VM-SRC-354 | [article](https://vladmihalcea.com/resultset-statement-fetching-with-jdbc-and-hibernate/) |
| HIB-197 | Fetching | Multiple bag fetch | 12/13 | REVIEWED_EXISTING | VM-SRC-009 | [article](https://vladmihalcea.com/hibernate-multiplebagfetchexception/) |
| HIB-198 | Fetching | Blaze MULTISET | 12/13 | REVIEWED_NOTE | VM-SRC-125 | [article](https://vladmihalcea.com/blaze-persistence-multiset/) |
| HIB-199 | Fetching | Deep fetch graph | 12/13/18/29 | EXTENDED | VM-SRC-355 | [article](https://vladmihalcea.com/hibernate-facts-multi-level-fetching/) |
| HIB-200 | Fetching | OSIV | 12 | REVIEWED_EXISTING | VM-SRC-080 | [article](https://vladmihalcea.com/the-open-session-in-view-anti-pattern/) |
| HIB-201 | Fetching | Lazy load outside transaction | 12/13/18/29 | REVIEWED_NOTE | VM-SRC-356 | [article](https://vladmihalcea.com/the-hibernate-enable_lazy_load_no_trans-anti-pattern/) |
| HIB-202 | Fetching | MySQL streaming | 12/13/18/29 | REVIEWED_NOTE | VM-SRC-357 | [article](https://vladmihalcea.com/how-does-mysql-result-set-streaming-perform-vs-fetching-the-whole-jdbc-resultset-at-once/) |
| HIB-203 | Fetching | Proxy and unproxy | 12/13/18/29 | EXTENDED | VM-SRC-344 | [article](https://vladmihalcea.com/how-does-a-jpa-proxy-work-and-how-to-unproxy-it-with-hibernate/) |
| HIB-204 | Fetching | Collection paging warning | 13 | REVIEWED_EXISTING | VM-SRC-010 | [article](https://vladmihalcea.com/fix-hibernate-hhh000104-entity-fetch-pagination-warning-message/) |
| HIB-205 | Fetching | Fail-fast collection pagination | 12/13/18/29 | REVIEWED_NOTE | VM-SRC-358 | [article](https://vladmihalcea.com/hibernate-query-fail-on-pagination-over-collection-fetch/) |
| HIB-206 | Enhancement | Build-time enhancement plugin | 09 | REVIEWED_EXISTING | VM-SRC-077 | [article](https://vladmihalcea.com/maven-gradle-hibernate-enhance-plugin/) |
| HIB-207 | Enhancement | Enhanced dirty tracking | 09 | REVIEWED_EXISTING | VM-SRC-078 | [article](https://vladmihalcea.com/how-to-enable-bytecode-enhancement-dirty-checking-in-hibernate/) |
| HIB-208 | Enhancement | Historical Hibernate 4.3 enhancement | 09/12 | PARTIAL_SOURCE | VM-SRC-359 | [partial source](https://vladmihalcea.com/hibernate-4-bytecode-enhancement/) |
| HIB-209 | Concurrency | Flexcoin race | 06/07 | REVIEWED_EXISTING | VM-SRC-141 | [catalog article](https://vladmihalcea.com/race-condition/) |
| HIB-210 | Concurrency | Data knowledge layers | 06/07/15/21/26 | REVIEWED_NOTE | VM-SRC-400 | [article](https://vladmihalcea.com/the-data-knowledge-stack/) |
| HIB-211 | Concurrency | ACID | 06 | REVIEWED_EXISTING | VM-SRC-142 | [catalog article](https://vladmihalcea.com/a-beginners-guide-to-acid-and-database-transactions/) |
| HIB-212 | Concurrency | Optimistic vs pessimistic | 07 | REVIEWED_EXISTING | VM-SRC-120 | [catalog article](https://vladmihalcea.com/optimistic-vs-pessimistic-locking/) |
| HIB-213 | Concurrency | Deadlocks | 07 | REVIEWED_EXISTING | VM-SRC-143 | [catalog article](https://vladmihalcea.com/database-deadlock/) |
| HIB-214 | Concurrency | Two-phase locking | 06/07 | REVIEWED_NOTE | VM-SRC-144 | [catalog article](https://vladmihalcea.com/2pl-two-phase-locking/) |
| HIB-215 | Concurrency | MVCC | 06 | REVIEWED_EXISTING | VM-SRC-145 | [catalog article](https://vladmihalcea.com/how-does-mvcc-multi-version-concurrency-control-work/) |
| HIB-216 | Concurrency | DB transaction identity | 21 | REVIEWED_EXISTING | VM-SRC-225 | [catalog article](https://vladmihalcea.com/current-database-transaction-id/) |
| HIB-217 | Concurrency | Transaction MDC | 21 | REVIEWED_EXISTING | VM-SRC-063 | [catalog article](https://vladmihalcea.com/log-database-transaction-id-mdc-logging/) |
| HIB-218 | Concurrency | Detached merge and version | 06/07/15/21/26 | EXTENDED | VM-SRC-401 | [article](https://vladmihalcea.com/jpa-entity-version-property-hibernate/) |
| HIB-219 | Concurrency | Optimistic version | 07 | REVIEWED_EXISTING | VM-SRC-011 | [catalog article](https://vladmihalcea.com/optimistic-locking-version-property-jpa-hibernate/) |
| HIB-220 | Concurrency | Version attribute mapping | 06/07/15/21/26 | REVIEWED_NOTE | VM-SRC-402 | [article](https://vladmihalcea.com/best-way-map-entity-version-jpa-hibernate/) |
| HIB-221 | Concurrency | PG advisory locks | 07 | REVIEWED_EXISTING | VM-SRC-044 | [catalog article](https://vladmihalcea.com/how-do-postgresql-advisory-locks-work/) |
| HIB-222 | Concurrency | Queue locking | 07 | REVIEWED_EXISTING | VM-SRC-012 | [catalog article](https://vladmihalcea.com/database-job-queue-skip-locked/) |
| HIB-223 | Concurrency | NOWAIT | 07 | REVIEWED_EXISTING | VM-SRC-146 | [catalog article](https://vladmihalcea.com/sql-no-wait/) |
| HIB-224 | Concurrency | PG weaker update lock | 07 | REVIEWED_EXISTING | VM-SRC-054 | [catalog article](https://vladmihalcea.com/postgresql-for-no-key-update/) |
| HIB-225 | Concurrency | Lost update | 07 | REVIEWED_EXISTING | VM-SRC-147 | [catalog article](https://vladmihalcea.com/a-beginners-guide-to-database-locking-and-the-lost-update-phenomena/) |
| HIB-226 | Concurrency | Long conversation concurrency | 07 | REVIEWED_EXISTING | VM-SRC-148 | [catalog article](https://vladmihalcea.com/preventing-lost-updates-in-long-conversations/) |
| HIB-227 | Concurrency | Dirty read | 06 | REVIEWED_EXISTING | VM-SRC-149 | [article](https://vladmihalcea.com/dirty-read/) |
| HIB-228 | Concurrency | Non-repeatable read | 06 | REVIEWED_EXISTING | VM-SRC-150 | [catalog article](https://vladmihalcea.com/non-repeatable-read/) |
| HIB-229 | Concurrency | Phantom read | 06 | REVIEWED_EXISTING | VM-SRC-151 | [article](https://vladmihalcea.com/phantom-read/) |
| HIB-230 | Concurrency | Read/write skew | 06 | REVIEWED_EXISTING | VM-SRC-056 | [catalog article](https://vladmihalcea.com/a-beginners-guide-to-read-and-write-skew-phenomena/) |
| HIB-231 | Concurrency | Serializability | 06 | REVIEWED_EXISTING | VM-SRC-152 | [catalog article](https://vladmihalcea.com/serializability/) |
| HIB-232 | Concurrency | Linearizability | 06/07/15/21/26 | REVIEWED_NOTE | VM-SRC-403 | [article](https://vladmihalcea.com/linearizability/) |
| HIB-233 | Concurrency | Write skew across engines | 06 | REVIEWED_EXISTING | VM-SRC-055 | [catalog article](https://vladmihalcea.com/write-skew-2pl-mvcc/) |
| HIB-234 | Concurrency | DML under pessimistic locks | 07 | REVIEWED_EXISTING | VM-SRC-153 | [catalog article](https://vladmihalcea.com/how-does-database-pessimistic-locking-interact-with-insert-update-and-delete-sql-statements/) |
| HIB-235 | Concurrency | UPSERT vs MERGE | 24/17 | REVIEWED_EXISTING | VM-SRC-187 | [catalog article](https://vladmihalcea.com/how-do-upsert-and-merge-work-in-oracle-sql-server-postgresql-and-mysql/) |
| HIB-236 | Concurrency | Logical and physical clock | 07 | REVIEWED_NOTE | VM-SRC-154 | [catalog article](https://vladmihalcea.com/logical-vs-physical-clock-optimistic-locking/) |
| HIB-237 | Concurrency | Retry optimistic conflict | 07/15 | REVIEWED_EXISTING | VM-SRC-119 | [catalog article](https://vladmihalcea.com/optimistic-locking-retry-with-jpa/) |
| HIB-238 | Concurrency | Resource-local transaction | 05/15 | REVIEWED_EXISTING | VM-SRC-252 | [catalog article](https://vladmihalcea.com/resource_local-jpa-transaction-type/) |
| HIB-239 | Concurrency | JTA transaction | 05/15 | REVIEWED_EXISTING | VM-SRC-253 | [catalog article](https://vladmihalcea.com/jta-transaction-type/) |
| HIB-240 | Concurrency | Identity map repeatable reads | 06/07/15/21/26 | EXTENDED | VM-SRC-404 | [article](https://vladmihalcea.com/hibernate-application-level-repeatable-reads/) |
| HIB-241 | Concurrency | Collection version behavior | 06/07/15/21/26 | EXTENDED | VM-SRC-405 | [article](https://vladmihalcea.com/hibernate-collections-optimistic-locking/) |
| HIB-242 | Concurrency | OptimisticLockException handling | 06/07/15/21/26 | REVIEWED_NOTE | VM-SRC-406 | [article](https://vladmihalcea.com/an-entity-modeling-strategy-for-scaling-optimistic-locking/) |
| HIB-243 | Concurrency | Versionless optimistic lock | 07/14 | REVIEWED_EXISTING | VM-SRC-118 | [catalog article](https://vladmihalcea.com/how-to-prevent-optimisticlockexception-using-hibernate-versionless-optimistic-locking/) |
| HIB-244 | Concurrency | Enterprise transaction isolation | 06/15 | REVIEWED_EXISTING | VM-SRC-254 | [catalog article](https://vladmihalcea.com/a-beginners-guide-to-transaction-isolation-levels-in-enterprise-java/) |
| HIB-245 | Concurrency | JPA locking overview | 07 | REVIEWED_EXISTING | VM-SRC-110 | [catalog article](https://vladmihalcea.com/a-beginners-guide-to-java-persistence-locking/) |
| HIB-246 | Concurrency | Optimistic lock mode | 07 | REVIEWED_EXISTING | VM-SRC-111 | [catalog article](https://vladmihalcea.com/hibernate-locking-patterns-how-does-optimistic-lock-mode-work/) |
| HIB-247 | Concurrency | Optimistic race with pessimistic lock | 07 | REVIEWED_NOTE | VM-SRC-112 | [catalog article](https://vladmihalcea.com/how-to-fix-optimistic-locking-race-conditions-with-pessimistic-locking/) |
| HIB-248 | Concurrency | Optimistic force increment | 07/10 | REVIEWED_EXISTING | VM-SRC-113 | [catalog article](https://vladmihalcea.com/hibernate-locking-patterns-how-does-optimistic_force_increment-lock-mode-work/) |
| HIB-249 | Concurrency | Pessimistic force increment | 07 | REVIEWED_EXISTING | VM-SRC-114 | [catalog article](https://vladmihalcea.com/hibernate-locking-patterns-how-does-pessimistic_force_increment-lock-mode-work/) |
| HIB-250 | Concurrency | Shared/exclusive pessimistic modes | 07 | REVIEWED_EXISTING | VM-SRC-115 | [catalog article](https://vladmihalcea.com/hibernate-locking-patterns-how-do-pessimistic_read-and-pessimistic_write-work/) |
| HIB-251 | Concurrency | Lock cascade | 06/07/15/21/26 | REVIEWED_NOTE | VM-SRC-407 | [article](https://vladmihalcea.com/hibernate-cascadetype-lock-gotchas/) |
| HIB-252 | Concurrency | Parent version propagation | 07/10 | REVIEWED_EXISTING | VM-SRC-116 | [catalog article](https://vladmihalcea.com/how-to-increment-the-parent-entity-version-whenever-a-child-entity-gets-modified-with-jpa-and-hibernate/) |
| HIB-253 | Concurrency | Spring read-only optimization | 15 | REVIEWED_EXISTING | VM-SRC-081 | [catalog article](https://vladmihalcea.com/spring-read-only-transaction-hibernate-optimization/) |
| HIB-254 | Concurrency | Read/write routing | 26 | REVIEWED_EXISTING | VM-SRC-087 | [catalog article](https://vladmihalcea.com/read-write-read-only-transaction-routing-spring/) |
| HIB-255 | Concurrency | SQL Server FK locking | 07/20 | REVIEWED_NOTE | VM-SRC-227 | [catalog article](https://vladmihalcea.com/sql-server-foreign-key-locking/) |
| HIB-256 | Concurrency | Yugabyte consistency | 06 | REVIEWED_NOTE | VM-SRC-215 | [catalog article](https://vladmihalcea.com/strong-consistency-yugabytedb/) |
| HIB-257 | Batching | Batch processing design | 14/24 | REVIEWED_EXISTING | VM-SRC-414 | [article](https://vladmihalcea.com/scheduled-jobs-best-practices/) |
| HIB-258 | Batching | ORM batch processing | 14/24 | REVIEWED_EXISTING | VM-SRC-415 | [article](https://vladmihalcea.com/the-best-way-to-do-batch-processing-with-jpa-and-hibernate/) |
| HIB-259 | Batching | Insert/update batching | 14/24 | EXTENDED | VM-SRC-416 | [article](https://vladmihalcea.com/how-to-batch-insert-and-update-statements-with-hibernate/) |
| HIB-260 | Batching | MySQL insert batching | 14 | REVIEWED_NOTE | VM-SRC-240 | [catalog article](https://vladmihalcea.com/batch-insert-mysql-hibernate/) |
| HIB-261 | Batching | Delete batching | 14/24 | EXTENDED | VM-SRC-417 | [article](https://vladmihalcea.com/how-to-batch-delete-statements-with-hibernate/) |
| HIB-262 | Batching | Per-context batch size | 14/24 | EXTENDED | VM-SRC-418 | [article](https://vladmihalcea.com/how-to-customize-the-jdbc-batch-size-for-each-persistence-context-with-hibernate/) |
| HIB-263 | Batching | StatelessSession batches | 14/24 | EXTENDED | VM-SRC-419 | [article](https://vladmihalcea.com/hibernate-statelesssession-jdbc-batching/) |
| HIB-264 | Batching | Locate failed JDBC batch element | 14/24 | EXTENDED | VM-SRC-420 | [article](https://vladmihalcea.com/how-to-find-which-statement-failed-in-a-jdbc-batch-update/) |
| HIB-265 | Batching | Historical merge/update batching | 14/24 | REVIEWED_NOTE | VM-SRC-421 | [article](https://vladmihalcea.com/how-to-optimize-the-merge-operation-using-update-while-batching-with-jpa-and-hibernate/) |
| HIB-266 | Batching | PG batch rewrite | 14 | REVIEWED_EXISTING | VM-SRC-059 | [catalog article](https://vladmihalcea.com/postgresql-multi-row-insert-rewritebatchedinserts-property/) |
| HIB-267 | Batching | MySQL batch rewrite | 14 | REVIEWED_NOTE | VM-SRC-188 | [catalog article](https://vladmihalcea.com/mysql-rewritebatchedstatements/) |
| HIB-268 | Batching | SQL Server bulk copy batch | 14 | REVIEWED_NOTE | VM-SRC-189 | [catalog article](https://vladmihalcea.com/sql-server-usebulkcopyforbatchinsert/) |
| HIB-269 | Queries | Semantic query model | 03/13/17/18/23/24 | EXTENDED | VM-SRC-360 | [article](https://vladmihalcea.com/hibernate-sqm-semantic-query-model/) |
| HIB-270 | Queries | Query parameter typing (also JSONB mismatch) | 03/13/17/18/23/24 | DUPLICATE_ALIAS | HIB-076 | [same URL](https://vladmihalcea.com/jpa-query-setparameter-hibernate/) |
| HIB-271 | Queries | Query hints | 03/13/17/18/23/24 | EXTENDED | VM-SRC-361 | [article](https://vladmihalcea.com/jpa-hibernate-query-hints/) |
| HIB-272 | Queries | HQL window functions | 03/17 | REVIEWED_EXISTING | VM-SRC-131 | [catalog article](https://vladmihalcea.com/hibernate-jpql-window-functions/) |
| HIB-273 | Queries | Recursive HQL | 17/29 | REVIEWED_EXISTING | VM-SRC-132 | [catalog article](https://vladmihalcea.com/hibernate-with-recursive-query/) |
| HIB-274 | Queries | Stateless upsert | 03/13/17/18/23/24 | EXTENDED | VM-SRC-376 | [article](https://vladmihalcea.com/hibernate-statelesssession-upsert/) |
| HIB-275 | Queries | HQL conflict clause | 03/13/17/18/23/24 | EXTENDED | VM-SRC-377 | [article](https://vladmihalcea.com/hibernate-on-conflict-do-clause/) |
| HIB-276 | Queries | HQL set operations | 17 | REVIEWED_EXISTING | VM-SRC-133 | [catalog article](https://vladmihalcea.com/hibernate-union-intersect-except/) |
| HIB-277 | Queries | Query timeouts | 03/13/17/18/23/24 | EXTENDED | VM-SRC-362 | [article](https://vladmihalcea.com/query-timeout-jpa-hibernate/) |
| HIB-278 | Queries | SQL result mapping | 13/23 | REVIEWED_EXISTING | VM-SRC-130 | [article](https://vladmihalcea.com/jpa-sqlresultsetmapping/) |
| HIB-279 | Queries | Map-shaped results | 03/13/17/18/23/24 | EXTENDED | VM-SRC-366 | [article](https://vladmihalcea.com/jpa-query-map-result/) |
| HIB-280 | Queries | JPQL EXISTS | 03/13/17/18/23/24 | EXTENDED | VM-SRC-363 | [article](https://vladmihalcea.com/exists-subqueries-jpa-hibernate/) |
| HIB-281 | Queries | IN padding | 17 | REVIEWED_EXISTING | VM-SRC-083 | [catalog article](https://vladmihalcea.com/improve-statement-caching-efficiency-in-clause-parameter-padding/) |
| HIB-282 | Queries | Interpretation plan cache | 17 | REVIEWED_EXISTING | VM-SRC-082 | [catalog article](https://vladmihalcea.com/hibernate-query-plan-cache/) |
| HIB-283 | Queries | Plan cache statistics | 17 | REVIEWED_EXISTING | VM-SRC-084 | [catalog article](https://vladmihalcea.com/optimize-jpql-criteria-api-query-plans-hibernate-statistics/) |
| HIB-284 | Queries | StatementInspector | 03/13/17/18/23/24 | EXTENDED | VM-SRC-364 | [article](https://vladmihalcea.com/hibernate-statementinspector/) |
| HIB-285 | Queries | JPQL distinct semantics | 03/13/17/18/23/24 | EXTENDED | VM-SRC-365 | [article](https://vladmihalcea.com/jpql-distinct-jpa-hibernate/) |
| HIB-286 | Queries | Unrelated entity joins | 17 | REVIEWED_EXISTING | VM-SRC-134 | [catalog article](https://vladmihalcea.com/how-to-join-unrelated-entities-with-jpa-and-hibernate/) |
| HIB-287 | Queries | Native schema/catalog tokens | 03/13/17/18/23/24 | EXTENDED | VM-SRC-367 | [article](https://vladmihalcea.com/how-to-resolve-the-hibernate-global-database-schema-and-catalog-for-native-sql-queries/) |
| HIB-288 | Queries | Pivot or CASE | 03 | REVIEWED_EXISTING | VM-SRC-052 | [catalog article](https://vladmihalcea.com/how-to-map-table-rows-to-columns-using-sql-pivot-or-case-expressions/) |
| HIB-289 | Queries | Native SQL API | 03/13/17/18/23/24 | EXTENDED | VM-SRC-368 | [article](https://vladmihalcea.com/the-jpa-entitymanager-createnativequery-is-a-magic-wand/) |
| HIB-290 | Queries | TupleTransformer | 13 | REVIEWED_EXISTING | VM-SRC-129 | [article](https://vladmihalcea.com/hibernate-tupletransformer/) |
| HIB-291 | Queries | Legacy transformer customization | 03/13/17/18/23/24 | REVIEWED_EXISTING | VM-SRC-369 | [article](https://vladmihalcea.com/why-you-should-use-the-hibernate-resulttransformer-to-customize-result-set-mappings/) |
| HIB-292 | Queries | Legacy ResultTransformer | 03/13/17/18/23/24 | REVIEWED_EXISTING | VM-SRC-370 | [article](https://vladmihalcea.com/hibernate-resulttransformer/) |
| HIB-293 | Queries | SQL windows | 03 | REVIEWED_EXISTING | VM-SRC-022 | [catalog article](https://vladmihalcea.com/why-you-should-definitely-learn-sql-window-functions/) |
| HIB-294 | Queries | JPA query pagination | 03/13/17/18/23/24 | REVIEWED_EXISTING | VM-SRC-371 | [article](https://vladmihalcea.com/query-pagination-jpa-hibernate/) |
| HIB-295 | Queries | JPA result streaming | 03/13/17/18/23/24 | REVIEWED_EXISTING | VM-SRC-372 | [article](https://vladmihalcea.com/whats-new-in-jpa-2-2-stream-the-result-of-a-query-execution/) |
| HIB-296 | Queries | Oracle actual plan hints | 04/18/21 | REVIEWED_NOTE | VM-SRC-140 | [catalog article](https://vladmihalcea.com/execution-plan-oracle-hibernate-query-hints/) |
| HIB-297 | Queries | PG cast syntax | 03/13/17/18/23/24 | EXTENDED | VM-SRC-373 | [article](https://vladmihalcea.com/how-do-solve-the-postgresql-cast-operator-issue-with-jpa-and-hibernate/) |
| HIB-298 | Queries | Multiargument SQL function | 03/13/17/18/23/24 | REVIEWED_NOTE | VM-SRC-374 | [article](https://vladmihalcea.com/sql-functions-multiple-parameters-jpql-hibernate/) |
| HIB-299 | Queries | Parent filter all children | 03 | REVIEWED_EXISTING | VM-SRC-041 | [catalog article](https://vladmihalcea.com/sql-query-parent-rows-all-children-match-filtering-criteria/) |
| HIB-300 | Queries | Custom typed query parameters | 03/13/17/18/23/24 | EXTENDED | VM-SRC-375 | [article](https://vladmihalcea.com/bind-custom-hibernate-parameter-type-jpa-query/) |
| HIB-301 | Statement caching | SQL and prepared execution | 05/18/21 | REVIEWED_EXISTING | VM-SRC-162 | [catalog article](https://vladmihalcea.com/relational-database-sql-prepared-statements/) |
| HIB-302 | Statement caching | PG JDBC statement cache | 05/18 | REVIEWED_EXISTING | VM-SRC-163 | [catalog article](https://vladmihalcea.com/postgresql-jdbc-statement-caching/) |
| HIB-303 | Statement caching | MySQL JDBC statement cache | 18 | REVIEWED_NOTE | VM-SRC-166 | [catalog article](https://vladmihalcea.com/mysql-jdbc-statement-caching/) |
| HIB-304 | Bulk DML | Bulk update and delete | 14/17 | REVIEWED_EXISTING | VM-SRC-378 | [article](https://vladmihalcea.com/bulk-update-delete-jpa-hibernate/) |
| HIB-305 | Bulk DML | Criteria bulk operations | 14/17 | EXTENDED | VM-SRC-379 | [article](https://vladmihalcea.com/jpa-criteria-api-bulk-update-delete/) |
| HIB-306 | Bulk DML | Bulk version checks | 14 | REVIEWED_EXISTING | VM-SRC-085 | [catalog article](https://vladmihalcea.com/bulk-update-optimistic-locking/) |
| HIB-307 | Criteria | Blaze criteria | 17 | REVIEWED_NOTE | VM-SRC-380 | [article](https://vladmihalcea.com/blaze-persistence-jpa-criteria-queries/) |
| HIB-308 | Criteria | Blaze bulk DML | 17 | REVIEWED_NOTE | VM-SRC-381 | [article](https://vladmihalcea.com/bulk-update-delete-blaze-persistence/) |
| HIB-309 | Criteria | Historical Codota criteria | 17 | REVIEWED_NOTE | VM-SRC-382 | [article](https://vladmihalcea.com/codota-jpa-criteria-api/) |
| HIB-310 | Criteria | Static metamodel | 17 | REVIEWED_NOTE | VM-SRC-383 | [article](https://vladmihalcea.com/jpa-criteria-metamodel/) |
| HIB-311 | Criteria | Subtype predicate | 17 | EXTENDED | VM-SRC-384 | [article](https://vladmihalcea.com/query-entity-type-jpa-criteria-api/) |
| HIB-312 | Criteria | Generated SQL review | 17 | EXTENDED | VM-SRC-385 | [article](https://vladmihalcea.com/hibernate-facts-always-check-criteria-api-sql-queries/) |
| HIB-313 | Criteria | SQL functions in criteria | 17 | REVIEWED_NOTE | VM-SRC-386 | [article](https://vladmihalcea.com/hibernate-sql-function-jpql-criteria-api-query/) |
| HIB-314 | Criteria | Class-loading overhead in old parsers | 17 | REVIEWED_NOTE | VM-SRC-387 | [article](https://vladmihalcea.com/the-performance-penalty-of-class-forname-when-parsing-jpql-and-criteria-queries/) |
| HIB-315 | Criteria | Criteria literals | 17 | REVIEWED_EXISTING | VM-SRC-388 | [article](https://vladmihalcea.com/how-does-hibernate-handle-jpa-criteria-api-literals/) |
| HIB-316 | Routines | Procedure invocation | 23 | REVIEWED_EXISTING | VM-SRC-155 | [catalog article](https://vladmihalcea.com/best-way-call-stored-procedure-jpa-hibernate/) |
| HIB-317 | Routines | Oracle functions and procedures | 23 | REVIEWED_NOTE | VM-SRC-158 | [catalog article](https://vladmihalcea.com/how-to-call-oracle-stored-procedures-and-functions-from-hibernate/) |
| HIB-318 | Routines | SQL Server routines | 23 | REVIEWED_NOTE | VM-SRC-159 | [catalog article](https://vladmihalcea.com/how-to-call-sql-server-stored-procedures-and-functions-from-hibernate/) |
| HIB-319 | Routines | PG routines | 23 | REVIEWED_EXISTING | VM-SRC-160 | [catalog article](https://vladmihalcea.com/how-to-call-postgresql-functions-from-hibernate/) |
| HIB-320 | Routines | MySQL routines | 23 | REVIEWED_NOTE | VM-SRC-161 | [catalog article](https://vladmihalcea.com/how-to-call-mysql-stored-procedures-and-functions-with-jpa-and-hibernate/) |
| HIB-321 | Cache | Second-level cache | 19 | REVIEWED_EXISTING | VM-SRC-028 | [article](https://vladmihalcea.com/jpa-hibernate-second-level-cache/) |
| HIB-322 | Cache | Cache synchronization | 19 | REVIEWED_NOTE | VM-SRC-389 | [article](https://vladmihalcea.com/a-beginners-guide-to-cache-synchronization-strategies/) |
| HIB-323 | Cache | Enterprise caching trade-offs | 19 | REVIEWED_NOTE | VM-SRC-390 | [article](https://vladmihalcea.com/things-to-consider-before-jumping-to-enterprise-caching/) |
| HIB-324 | Cache | Cache design | 19 | REVIEWED_NOTE | VM-SRC-391 | [article](https://vladmihalcea.com/caching-best-practices/) |
| HIB-325 | Cache | Cache entry layout | 19 | REVIEWED_EXISTING | VM-SRC-030 | [article](https://vladmihalcea.com/how-does-hibernate-store-second-level-cache-entries/) |
| HIB-326 | Cache | Read-only strategy | 19 | REVIEWED_NOTE | VM-SRC-392 | [article](https://vladmihalcea.com/how-does-hibernate-read_only-cacheconcurrencystrategy-work/) |
| HIB-327 | Cache | Nonstrict read-write strategy | 19 | REVIEWED_NOTE | VM-SRC-393 | [article](https://vladmihalcea.com/how-does-hibernate-nonstrict_read_write-cacheconcurrencystrategy-work/) |
| HIB-328 | Cache | Read-write strategy | 19 | EXTENDED | VM-SRC-394 | [article](https://vladmihalcea.com/how-does-hibernate-read_write-cacheconcurrencystrategy-work/) |
| HIB-329 | Cache | Transactional strategy | 19 | REVIEWED_NOTE | VM-SRC-395 | [article](https://vladmihalcea.com/how-does-hibernate-transactional-cacheconcurrencystrategy-work/) |
| HIB-330 | Cache | Collection region | 19 | REVIEWED_NOTE | VM-SRC-396 | [article](https://vladmihalcea.com/how-does-hibernate-collection-cache-work/) |
| HIB-331 | Cache | Query cache | 19 | REVIEWED_EXISTING | VM-SRC-029 | [article](https://vladmihalcea.com/how-does-hibernate-query-cache-work/) |
| HIB-332 | Cache | DTO query cache | 19 | EXTENDED | VM-SRC-397 | [article](https://vladmihalcea.com/hibernate-query-cache-dto-projection/) |
| HIB-333 | Cache | Query cache N+1 | 19 | EXTENDED | VM-SRC-398 | [article](https://vladmihalcea.com/hibernate-query-cache-n-plus-1-issue/) |
| HIB-334 | Cache | Negative lookup caching | 19 | EXTENDED | VM-SRC-399 | [article](https://vladmihalcea.com/jpa-hibernate-cache-non-existing-entity-fetch-results/) |
| HIB-335 | Logging | JDBC statement logging | 21 | REVIEWED_EXISTING | VM-SRC-422 | [article](https://vladmihalcea.com/the-best-way-to-log-jdbc-statements/) |
| HIB-336 | Logging | SQL source tracing | 21 | REVIEWED_NOTE | VM-SRC-168 | [catalog article](https://vladmihalcea.com/source-sql-query-hibernate/) |
| HIB-337 | Statistics | Hibernate statistics | 21 | REVIEWED_EXISTING | VM-SRC-423 | [article](https://vladmihalcea.com/hibernate-statistics/) |
| HIB-338 | Statistics | JMX statistics | 21 | REVIEWED_NOTE | VM-SRC-424 | [article](https://vladmihalcea.com/hibernate-statistics-jmx/) |
| HIB-339 | Audit | CDC overview | 27 | REVIEWED_EXISTING | VM-SRC-183 | [catalog URL](https://vladmihalcea.com/a-beginners-guide-to-cdc-change-data-capture/) |
| HIB-340 | Audit | MySQL trigger audit | 27 | REVIEWED_NOTE | VM-SRC-184 | [catalog URL](https://vladmihalcea.com/mysql-audit-logging-triggers/) |
| HIB-341 | Audit | Envers auditing | 27 | EXTENDED | VM-SRC-454 | [article](https://vladmihalcea.com/the-best-way-to-implement-an-audit-log-using-hibernate-envers/) |
| HIB-342 | Audit | MySQL Debezium to Kafka | 27 | REVIEWED_NOTE | VM-SRC-186 | [catalog URL](https://vladmihalcea.com/how-to-extract-change-data-events-from-mysql-to-kafka-using-debezium/) |
| HIB-343 | Tenancy | Database tenancy | 32 | REVIEWED_EXISTING | VM-SRC-121 | [catalog URL](https://vladmihalcea.com/database-multitenancy/) |
| HIB-344 | Tenancy | Catalog tenancy | 32 | REVIEWED_NOTE | VM-SRC-123 | [catalog URL](https://vladmihalcea.com/hibernate-database-catalog-multitenancy/) |
| HIB-345 | Tenancy | Schema tenancy | 32 | REVIEWED_EXISTING | VM-SRC-122 | [catalog URL](https://vladmihalcea.com/hibernate-database-schema-multitenancy/) |
| HIB-346 | Tenancy | Table partitioning | 31 | REVIEWED_EXISTING | VM-SRC-046 | [catalog URL](https://vladmihalcea.com/table-partitioning-spring-hibernate/) |
| HIB-347 | Testing | Data access tests | 21 | REVIEWED_EXISTING | VM-SRC-202 | [catalog URL](https://vladmihalcea.com/test-data-access-layer/) |
| HIB-348 | Testing | Test cleanup | 21 | REVIEWED_EXISTING | VM-SRC-093 | [catalog URL](https://vladmihalcea.com/clean-up-test-data-spring/) |
| HIB-349 | Testing | Testcontainers | 21 | REVIEWED_EXISTING | VM-SRC-094 | [catalog URL](https://vladmihalcea.com/testcontainers-database-integration-testing/) |
| HIB-350 | Testing | ORM integration strategies | 21/25 | REVIEWED_EXISTING | VM-SRC-455 | [article](https://vladmihalcea.com/hibernate-facts-integration-testing-strategies/) |
| HIB-351 | Testing | Faster integration tests | 21 | REVIEWED_NOTE | VM-SRC-203 | [catalog URL](https://vladmihalcea.com/how-to-run-database-integration-tests-20-times-faster/) |
| HIB-352 | Testing | Docker tmpfs | 21 | REVIEWED_EXISTING | VM-SRC-204 | [catalog URL](https://vladmihalcea.com/how-to-run-integration-tests-at-warp-speed-with-docker-and-tmpfs/) |
| HIB-353 | Testing | Connection leak detection | 21/25 | REVIEWED_NOTE | VM-SRC-425 | [article](https://vladmihalcea.com/the-best-way-to-detect-database-connection-leaks/) |
| HIB-354 | Testing | DB2 Express-C container | 21/25 | REVIEWED_NOTE | VM-SRC-456 | [article](https://vladmihalcea.com/how-to-install-db2-express-c-on-docker-and-set-up-the-jdbc-connection-properties/) |

## Priority batches (after inventory)

| Batch | Target existing VM | Review and runtime gaps to verify |
| --- | --- | --- |
| AG1 | VM-22/17 | Current typed native query parameters, enum storage, mutable JSON snapshots, array/inet/range/time-zone round trips; distinguish built-in Hibernate from optional Hypersistence Utils. PostgreSQL 17 runtime; Oracle19c VARCHAR2/NUMBER, JSON/LOB, named collections and timestamp semantics manual. |
| AG2 | VM-10/22/27 | JoinFormula predicates/latest-child determinism, immutable/read-model behavior, alternate mappings, soft-delete uniqueness/version and bulk SQL bypass; Oracle19c vs PG17 generated values/function and conditional uniqueness syntax. |
| AG3 | VM-11/28 | Current generator SPI vs legacy, sequence allocation and mixed writer safety, composite key portability and embeddable inheritance. Oracle19c sequences and identity manual. |
| AH1 | VM-08/09/10 | Collection merge, orphan lifecycle, flush dependency order, dirty checks, managed/detached transitions; prove actual SQL/rollback rather than repeat intro labs. |
| AH2 | VM-12/13/18/29 | Proxy/reference, graph semantics, multi-ID, bytecode enhancement, recursion and fetch limits; verify current API before porting historical examples. |
| AI1 | VM-14/17/18/24 | Batch failure localization, StatelessSession, typed queries, timeouts, functions, transformers; PG/Oracle driver and SQL differences. |
| AI2 | VM-07/19/21/26 | Collection version/lock semantics, cache region/negative lookup/invalidation, connection release, observability and vendor plans; vendor-specific or commercial content gets explicit decision rather than dependency by default. |
| AJ | All | Reconcile remaining URL matches, review previously catalogued/partial SQL articles, verify cross-links, CI evidence and source dates; keep #116 open until complete. |

Rules: don't treat an existing topic name as sufficient evidence; inspect the original and the current Hibernate/JPA API. Extend existing modules unless a genuine independent topic requires a new one. Record original URL/date where verified, current API version, runtime/concept/manual-only disposition, test and docs links; no Oracle runtime claim without execution, no author benchmark claims.

## Phase AG1a — historical article dispositions (2026-12-01)

#157 merged after Verify passed. Five original articles had selected sections inspected (HIB-051/065/066/077/078), including two previously partial JSON articles. VM-SRC-258–260 added, VM-SRC-181/182 evidence refreshed. HIB-076/270 is one native parameter source VM-SRC-261, still HTTP429 and PARTIAL_SOURCE; HIB-052 custom enum still HTTP429. Official current JPA/Hibernate and PG17/Oracle19c docs supply independent technical evidence. The [new chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) and [7 PG17 test methods](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) await CI. No duplicate paid/course material, no new dependencies.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 157 |
| CATALOG_MATCH_CANDIDATE | 129 |
| URL_RESOLVED | 38 |
| URL_MATCH_429 | 2 |
| URL_MATCH_CONFIRMED | 18 |
| EXTENDED_PENDING_CI | 5 |
| PARTIAL_SOURCE | 1 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

158 catalog-linked candidate/reviewed records, 38 unresolved-review but URL-resolved entries, 157 indexed-only entries, one alias. Exact-match and candidate counts are not content coverage. Remaining AG1b: other domain types, named enum, temporal/interval, custom JDBC types and advanced JSON; then AG2 mappings. Keep #116 open.

## Phase AG1b1 — historical article dispositions (2026-12-01)

#158 merged after Verify and Hibernate Performance/PostgreSQL & QueryDSL workflows passed; seven PG17 methods and mandatory no-skip report guard passed. HIB-051/065/066/077/078 -> EXTENDED. Three original articles' selected sections inspected (HIB-041/054/059; VM-SRC-262/263/265); HIB-055/VM-SRC-264 remains partial after HTTP429, official PG17 range documentation used independently. [New chapter](../../../persistence/hibernate-performance/docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) · [7 PG17 methods](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) · [Oracle manual](../../../persistence/hibernate-performance/VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md). No new dependencies or module IDs; no Oracle runtime, L2 runtime or benchmark. CI pending for AG1b1.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 157 |
| CATALOG_MATCH_CANDIDATE | 129 |
| EXTENDED_PENDING_CI | 3 |
| URL_MATCH_429 | 2 |
| URL_MATCH_CONFIRMED | 18 |
| URL_RESOLVED | 34 |
| EXTENDED | 5 |
| PARTIAL_SOURCE | 2 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

162 distinct catalog-linked records, 34 URL-resolved entries still awaiting content review, 157 indexed-only positions, one alias. Next AG1b2: temporal/money, native enum/specialized arrays and advanced JSON sources before AG2. #116 remains open.

## AG1b2 — focused calendar/money pass; historical article dispositions (2026-12-01)

#159 merged after both workflows and all seven PG methods passed; HIB-041/054/059 -> EXTENDED. Eight original articles' selected sections directly inspected (five new URLs, three existing source rechecks); four are REVIEWED_EXISTING, two REVIEWED_NOTE, two EXTENDED_PENDING_CI. Reuse the [existing VM-22 temporal/domain chapter](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) and [existing shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) rather than a new chapter or suite. HIB-046/048 old temporal APIs add no separate lesson; HIB-042/049 already have real tests; HIB-056 Oracle region mapping remains manual/concept-only; HIB-058 corrects historical Year support and Month encoding. Only YearMonth first-day/date predicates and exact multi-column money add new contracts (3 shared methods, six intended H2/PG executions). Three newly attempted URLs remain partial after HTTP429 (HIB-047/050/061), existing HIB-052 retry unavailable; no content-review claim. No new dependency, module, JavaMoney or Oracle runtime.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 157 |
| CATALOG_MATCH_CANDIDATE | 129 |
| EXTENDED | 8 |
| REVIEWED_EXISTING | 4 |
| URL_MATCH_CONFIRMED | 16 |
| PARTIAL_SOURCE | 6 |
| REVIEWED_NOTE | 2 |
| EXTENDED_PENDING_CI | 2 |
| URL_RESOLVED | 26 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

170 distinct catalog-linked records, 26 URL-resolved entries still awaiting content review, 157 indexed-only positions, one alias. Exact-match/candidate states are not content coverage. Remaining advanced JSON/native enum and specialized arrays require selective gap review, not mandatory new tests for every source. Then AG2. #116 remains open.

## AG1b3 — selective specialized JSON/ENUM/ARRAY review (2026-12-01)

#160 merged after all three workflows passed, including repeated CI after the version-applicability contract; HIB-057/060 -> EXTENDED. Nine remaining JSON/array URLs checked: five original articles' selected sections directly inspected (polymorphic JSON, encrypted JSON, custom ObjectMapper, native scalar type resolution and multidimensional arrays), four returned HTTP429. Five already-catalogued original JSON sources directly rechecked; EAV/JsonNode recheck returned 429, so HIB-064 retains the documented Phase P content review rather than claiming a new read. Existing generic/record/EAV and DynamicUpdate material reused; String and Oracle JSON mapping are existing notes. Only two newly read articles justify an extension: polymorphic JSON and multidimensional SQL shape. Scalar native enum/typed JDBC array evidence comes independently from official Hibernate 6.3/7.4 and PG17 docs, original enum-array article remains PARTIAL_SOURCE. [Existing VM-22/17 chapter](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [Existing PG17 contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java). Three additional methods, 10 total, CI pending. No new lesson, suite, dependency, custom serializer, encryption or Oracle runtime. No claimed ORM enum-array/multidimensional mapping. Version-specific table added, including Hibernate 6.0/6.3/6.5/7.4 and Jackson 2/3.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 157 |
| CATALOG_MATCH_CANDIDATE | 129 |
| EXTENDED | 10 |
| REVIEWED_EXISTING | 8 |
| URL_MATCH_CONFIRMED | 10 |
| PARTIAL_SOURCE | 10 |
| REVIEWED_NOTE | 7 |
| EXTENDED_PENDING_CI | 2 |
| URL_RESOLVED | 17 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

179 distinct catalog-linked records, 17 URL-resolved entries still awaiting content review, 157 indexed-only positions, one alias. Exact-match/candidate states are not content coverage. Remaining inaccessible and previously matched type sources tracked for follow-up; next AG2 mapping/association/equality gap review, no mandatory lab per article. #116 remains open.

## AG2a — candidate keys and derived associations (2026-12-01)

#161 merged after all three workflows passed, including 10-method PG type suite guard. HIB-068/080 -> EXTENDED. Reviewed selected sections of 12 original association/equality articles (11 directly opened, non-PK ManyToOne from substantive indexed article content after direct HTTP429); two other article URLs remained partial (custom JOIN ON and immutable entity). Four REVIEWED_EXISTING, five REVIEWED_NOTE, three EXTENDED_PENDING_CI. Reuse [existing VM-10 chapter](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) and [shared MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java). Three additional shared methods, six intended H2/PG executions: stable business-key equality, unique non-PK FK and real constraint rejection; deterministic latest-child formula with parent scope and null result; stale managed association after flush, clear/reload. JPA 3.2 optional non-PK support, Hibernate-specific JoinFormula (2017 historical example) and DialectOverride.JoinFormula since 6.0; PG17 LIMIT and Oracle19c FETCH FIRST manual. No new lesson, suite, dependency, module or Oracle runtime. CI pending. Remaining AG2 naming, alternate same-table mapping, soft-delete/audit and association candidates require selective source comparison.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 157 |
| CATALOG_MATCH_CANDIDATE | 129 |
| EXTENDED | 12 |
| REVIEWED_EXISTING | 12 |
| URL_MATCH_CONFIRMED | 10 |
| PARTIAL_SOURCE | 12 |
| REVIEWED_NOTE | 12 |
| EXTENDED_PENDING_CI | 3 |
| URL_RESOLVED | 3 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

193 distinct catalog-linked records; 3 URL-resolved entries still awaiting content review, 157 indexed-only positions, one alias. Exact-match/candidate states are not content coverage. Keep #116 open.


## AG2b — physical naming, same-table entities and versioned logical deletion (2026-12-01)

#162 merged after all three workflows passed; HIB-084/097/105 -> EXTENDED. Fifteen original article sections opened and reviewed: nine new catalog sources (VM-SRC-297–305) plus six rechecks (068/071/072/135/136/295, including immutable article after earlier 429). Four sources extend three concrete contracts, four are REVIEWED_EXISTING and seven REVIEWED_NOTE. Reuse [same-table read models](../../../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md), [versioned soft delete](../../../persistence/hibernate-performance/docs/VM-27-SOFT-DELETE.md), [naming and schema validation](../../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md), [existing MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java), existing exercises and Oracle manual script. Three shared H2/PG17 methods (six intended executions), guard 14 per database. Same-row independent managed identities and reload; explicit versioned custom SQLDelete with row-count verification and both stale edit/remove cases; Hibernate 7.0+ PhysicalNamingStrategySnakeCaseImpl with physical names and quoted name preservation. Hibernate 6.3 SQLRestriction, 6.4 SoftDelete, 6.5 deprecated SQLDelete.check and 7.0 deprecated CamelCaseToUnderscoresNamingStrategy specified; current 7.4 tests await CI. No native SoftDelete versioning proof, Oracle runtime, benchmark, global naming change, new dependency or lesson. Historical fluent style, XML mappings, encryption, immutable bulk mode and wrong-column-type advice remain notes; audit/dynamic-update/unversioned soft delete use existing evidence. #116 open; next AG3 identifiers/inheritance after CI.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 149 |
| CATALOG_MATCH_CANDIDATE | 125 |
| EXTENDED | 15 |
| REVIEWED_EXISTING | 16 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 11 |
| REVIEWED_NOTE | 19 |
| EXTENDED_PENDING_CI | 4 |
| URL_RESOLVED | 2 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

202 distinct catalog-linked records; exact-match/candidate states are not content coverage. Remaining partial/indexed sources tracked for follow-up.


## AG3a — identifier generation and embeddable inheritance (2026-12-01)

#163 merged after Verify, SQL Labs PG and Hibernate PG/QueryDSL passed. AG2b evidence reconciled. Resumed saved branch with three existing Java/CI commits rather than duplicating work. Six original article sections reviewed directly: pooled/pooled-lo, sequence mapping, GenericGenerator replacement, embeddable inheritance, hilo migration and composite key; partially generated composite identifier direct access returned 429, indexed content and independent official Hibernate 7.4 documentation support a portability note only. Three article extensions share three additional H2/PG17 test methods (17 per database): explicit pooled-lo disjoint allocation with two SessionFactories and direct JDBC writer, typed IdGeneratorType/BeforeExecutionGenerator reference, singular polymorphic Embedded owner lifecycle and subtype switch. Existing sequence timing and composite identity/FK material reused; migration and partially generated keys are notes, not runtime proof. [VM-11](../../../persistence/hibernate-performance/docs/VM-11-IDENTIFIERS.md) · [VM-28](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) · [existing MappingAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [Oracle manual SQL](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql). Version specifics: Hibernate 6.0 implicit sequence naming and IdGeneratorType, 6.5 deprecated GenericGenerator, 6.6 embeddable inheritance, current 7.4 APIs; PostgreSQL17 and Oracle19c sequence/DDL differences. No new lesson/suite/dependency, TSID runtime, Oracle runtime, benchmark or live migration. 310 unique source records, 32 VM IDs. CI pending. Remaining AG3 identifier/inheritance sources will be triaged against existing evidence before AH1. Keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 146 |
| CATALOG_MATCH_CANDIDATE | 123 |
| EXTENDED | 19 |
| REVIEWED_EXISTING | 17 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 12 |
| REVIEWED_NOTE | 21 |
| EXTENDED_PENDING_CI | 3 |
| CATALOG_PARTIAL_CANDIDATE | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

207 distinct catalog-linked records; exact-match/candidate states are not content coverage.


## AG3b — identity import and entity inheritance (2026-12-02)

#164 merged after Verify, SQL Labs PG and Hibernate PG/QueryDSL passed (17 H2/17 PG mapping tests and mandatory report guard). AG3a evidence reconciled. The current public Hibernate index was reopened and selected original sections of 23 remaining identifier/inheritance articles inspected: 17 newly cataloged URLs (VM-SRC-311–327) and six existing source rechecks (070/100/104/107/199/200). The previous partial UUID article VM-SRC-104 was accessible; review is now a decision note, not a DB UUID runtime claim. Four new source extensions share only two new test methods: native PG17 SERIAL/BY DEFAULT/ALWAYS import rules (explicit ID 100 does not advance sequence, NULL and ALWAYS rejection, OVERRIDING SYSTEM VALUE), and H2/PG SINGLE_TABLE integer discriminator with TYPE filter, explicit CASE business priority and ID tie-breaker, physical subtype columns. Reuse earlier IDENTITY/SEQUENCE, pooled-lo, UUID, natural-ID, JOINED, MappedSuperclass and subtype CHECK/FK evidence. TABLE generator transaction/pool cost, batch sequence fetch (distinct from pooled allocation), TSID library compatibility, mixed IDs and historical XML/SPI are decision notes, not duplicate runtime labs. Version boundaries: PG10 identity columns, Oracle19c BY DEFAULT ON NULL, Hibernate 5-to-6 sequence naming, 6.5 allowAssignedIdentifiers and 7.0 conditional before-execution API; actual project Hibernate 7.4. [VM-11](../../../persistence/hibernate-performance/docs/VM-11-IDENTIFIERS.md) · [VM-28](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) · [shared mapping test](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [PG-only test](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresMappingAuditIT.java). 18 H2/19 PG guarded tests (three extra executions), CI pending. Oracle SQL manual-only. No new lesson/suite/dependency, benchmark, third-party generator runtime or live import migration. 327 unique source records, 32 VM IDs. Identifier/inheritance positions HIB-117–146 classified; HIB-125 remains explicitly partial from AG3a, not falsely closed. Next AH1 persistence-context internals. Keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 129 |
| CATALOG_MATCH_CANDIDATE | 118 |
| EXTENDED | 22 |
| REVIEWED_EXISTING | 25 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 12 |
| REVIEWED_NOTE | 32 |
| EXTENDED_PENDING_CI | 4 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

224 distinct catalog-linked records; exact-match/candidate states are not content coverage.


## AH1 — persistence context internals (2026-12-02)

#165 merged after Verify, SQL Labs PG and Hibernate PG/QueryDSL passed (18 H2/19 PG mapping report guard); AG3b evidence reconciled. Reopened the original Hibernate index and resolved all HIB-156–172 URLs. Sixteen articles' relevant sections inspected this pass (12 new catalog records VM-SRC-328–339 and four rechecks 002/003/004/005); HIB-159 retains earlier scoped-listener review VM-SRC-242, not counted as new content review. Four source extensions share only three new shared test methods: ordinary INSERT-before-DELETE immediate UNIQUE failure and rollback, in-place update or explicit intermediate flush; synchronized native query with NO_FLUSH/AUTO/COMMIT/FLUSH and query-local override; validated managed collection replacement, one insert/update/delete, unchanged child and foreign/duplicate-ID rejection before mutation. [VM-08](../../../persistence/repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md) · [VM-09](../../../persistence/repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md) · [VM-10](../../../persistence/repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md) · [mapping contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [association contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java). Version boundaries: Hibernate 6 legacy lifecycle methods deprecated, 7.0 save/update/saveOrUpdate and native SAVE_UPDATE/DELETE cascade removed; 7.0 QueryFlushMode with later 7.4 Javadoc deprecation note for Jakarta Persistence 4.0 equivalent, current stack 7.4 and JPA 3.2. Existing identity, merge, cascade, event and enhancement evidence reused; clone and custom dirtiness SPI are decision notes, no new runtime. Oracle19c manual SQL only, no global config, new lesson/suite/dependency or benchmark. Mapping guards 20 H2/21 PG; association 9 per engine; six additional executions await CI. 339 unique source records, 32 VM IDs. Next AH2 fetching; #116 remains open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 117 |
| CATALOG_MATCH_CANDIDATE | 113 |
| EXTENDED | 26 |
| REVIEWED_EXISTING | 33 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 12 |
| REVIEWED_NOTE | 37 |
| EXTENDED_PENDING_CI | 4 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

236 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AH2a — fetch graphs, multi-ID and proxy lifecycle (2026-12-02)

#166 merged after all three workflows passed, including the 20 H2/21 PG mapping and nine-per-engine association guards. Fixed the lazy proxy field identity assertion using PersistenceUnitUtil.getIdentifier; no weakened ownership check. AH1 evidence reconciled. AH2a deliberately addresses only five of the 36 fetching/enhancement positions (HIB-176/177/180/183/203). Five original articles directly opened and relevant sections inspected, VM-SRC-340–344. [Existing VM-12 chapter](../../../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [exercises](../../../persistence/hibernate-performance/EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](../../../persistence/hibernate-performance/NOTEBOOKLM-ORM-PERFORMANCE.md). Three added shared methods: default and explicit query plan, empty fetchgraph and selected association loadgraph/fetchgraph; ordered findMultiple with missing and duplicate keys, identity and fewer SQL than find loop; uninitialized reference, identifier without SELECT, unproxy, collection initialization and detached failure. JPA 2.1/3.0/3.2 and Hibernate 5.2.10/5.5/6.3/7.0/7.4 differences stated. PG17 array vs Oracle19c IN limit and manual diagnostic exercise; no Oracle runtime, benchmark, global setting, new lesson, suite or dependency. Existing N+1, projection, pagination, enhancement and batch/subselect lessons reused. Ten performance tests per engine guarded; CI pending. 344 unique catalog records, 32 VM IDs, 354 inventory positions. Remaining fetching/enhancement positions (31, including existing catalog candidates) require further source reconciliation; AH2b before AI1. Keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 112 |
| CATALOG_MATCH_CANDIDATE | 113 |
| EXTENDED | 30 |
| REVIEWED_EXISTING | 33 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 12 |
| REVIEWED_NOTE | 37 |
| EXTENDED_PENDING_CI | 5 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

241 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AH2b — remaining fetching and enhancement (2026-12-02)

#167 merged after Verify and Hibernate Performance/PostgreSQL and QueryDSL passed, including ten performance methods per H2/PG engine. AH2a five source dispositions and catalog status reconciled. AH2b resolves all 31 remaining HIB-173–208 positions: 16 existing catalog candidates matched to the original index URLs and existing evidence (selected sections rechecked where retrieved, prior reviews retained otherwise); 15 new records VM-SRC-345–359, 12 content-level dispositions, three explicit PARTIAL_SOURCE (HIB-181/184/208: direct HTTP429 or content retrieval retry 429, substantive indexed text inspected). Reuse previous N+1, projection, pagination, recursive SQL, split collection, L2, JDBC and enhancement contracts. Three new shared methods in [PerformanceAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java): selected nested subgraph plus warm identity and detached initialized children, explicit lazy collection size/membership/empty probes vs traversal, native Hibernate keyed page with ties, scoped exclusion, forward/backward and short final page without count. [VM-12](../../../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md) · [VM-13](../../../persistence/hibernate-performance/docs/VM-13-DTO-PAGINATION.md) · [VM-09](../../../persistence/hibernate-performance/docs/VM-09-BYTECODE-ENHANCEMENT.md) · [VM-18](../../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md) · [VM-29](../../../database/sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md). Version-specific: 6.1.1 size/contains/get, 6.3 Page/Order, 6.5 incubating keyed API, 7.0 isEmpty and removed LazyCollection/LazyToOne, JPA 3.2 record embeddables, 5.2.13 fail-fast and 7.4 SQL pagination vs fallback. PG17/Oracle19c generated SQL, cursor/prefetch/LOB and recursive syntax differences; Oracle manual-only, MySQL and historical enhancement concept-only. No new dependency/module/suite, benchmark, global setting, fallback runtime or legacy annotation reproduction. 13 H2/13 PG performance methods targeted, six new executions await CI. All 36 fetching/enhancement rows now classified, three partial direct-source follow-ups retained. 359 unique catalog records, 32 VM IDs, 354 inventory positions. Next AI1 advanced query performance after CI; #116 remains open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 97 |
| CATALOG_MATCH_CANDIDATE | 97 |
| EXTENDED | 35 |
| REVIEWED_EXISTING | 53 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 15 |
| REVIEWED_NOTE | 42 |
| EXTENDED_PENDING_CI | 3 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

256 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AI1a — query semantics and execution controls (2026-12-02)

#168 merged after all four workflows passed; fixed Java String.contains multi-argument compilation error without weakening assertions. AH2b's 13 H2/13 PG performance methods passed; HIB-175/195/199 and module statuses reconciled, three partial sources remain. AI1a reviews six original articles (VM-SRC-360–365; HIB-269/271/277/280/284/285) and current Hibernate 6.0 migration/7.4 Javadocs, PostgreSQL17 statement_timeout, JDBC25 Statement and Oracle19c JDBC cancellation documentation. [VM-17 advanced queries](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-21 observability](../../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) · [PG-specific test](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java). Four added shared tests: scalar join multiplication vs DISTINCT/EXISTS with parameterized Criteria and equal SQL shapes; semantic rejection before SQL; Hibernate 6+ fetch-root dedup vs scalar DISTINCT and SQL passthrough; session-scoped StatementInspector returning null, no bind disclosure or global SQL rewrite. One PG-only method exercises JPA query timeout and server SET LOCAL statement_timeout in separate disposable transactions, expects SQLSTATE 57014, prior insert rollback and fresh work success. Nine additional intended executions, 13 H2/16 PG advanced-query methods guarded; CI pending. Version-specific Hibernate 6 SQM and passDistinctThrough removal, current 7.4 hints, Jakarta timeout milliseconds vs JDBC seconds; Oracle19c manual lock/cancel and LOB DISTINCT limitations. Reuse earlier plan cache, windows, CTE, native mapping, fetching and transaction evidence. No new lesson/suite/dependency/global setting, Oracle runtime, benchmark or hard deadline claim. 365 unique catalog records, 32 VM IDs, 354 inventory positions. Further AI1 native SQL, result mapping and Criteria/bulk/source reconciliation remain; keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 91 |
| CATALOG_MATCH_CANDIDATE | 97 |
| EXTENDED | 38 |
| REVIEWED_EXISTING | 53 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 15 |
| REVIEWED_NOTE | 42 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| EXTENDED_PENDING_CI | 6 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

262 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AI1b — native SQL and result mapping (2026-12-02)

#169 merged after both workflows passed; fixed ambiguous SessionBuilder.statementInspector lambda by explicitly selecting StatementInspector. 13 H2/16 PG advanced-query methods passed; AI1a six rows and module statuses reconciled. AI1b directly reviewed relevant sections of ten new original articles VM-SRC-366–375 and rechecked existing SqlResultSetMapping and TupleTransformer sources (VM-SRC-130/129). [VM-13 nested projections](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md) · [VM-17 latest-state query](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-23 native namespace and types](../../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md) · [VM-18 stream](../../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md) · [shared contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) · [PG contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java). Two new shared methods: bounded HQL/native Tuple map with zero child count and duplicate-key rejection, and native latest-row per account with cutoff/tie-breaker and filter-before-ranking negative control. Two PG17-only methods: explicit typed integer NULL observed via pg_typeof, date CAST and invalid-input SQLSTATE/rollback; isolated default_schema/h-schema versus transaction-local public search_path with same-ID rows. Six intended additional executions, 15 H2/20 PG advanced-query report guards; CI pending. JPA 2.2 stream, Hibernate 5.2 legacy transformer deprecation vs 6+ modern APIs, 6+ typed parameter APIs and current 7.4 FunctionContributor distinguished. No legacy runtime, custom SPI, third-party type, h-catalog/h-domain runtime, new lesson/dependency, benchmark or Oracle runtime. Oracle19c owner/name resolution, quoted aliases/NUMBER, DATE/TO_DATE, stream/prefetch and ranking comparisons manual-only. 375 unique catalog sources, 32 VM IDs, 354 inventory positions; 12 AI1b dispositions (five extensions pending CI, six existing incl two rechecks, one note). Remaining AI1c source reconciliation incl Criteria/bulk, upsert, other query/caching candidates; keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 81 |
| CATALOG_MATCH_CANDIDATE | 95 |
| EXTENDED | 44 |
| REVIEWED_EXISTING | 59 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 15 |
| REVIEWED_NOTE | 43 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| EXTENDED_PENDING_CI | 5 |
| Total | 354 |

272 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AI1c — Criteria, bulk operations and ORM upsert (2026-12-02)

#170 merged after all four workflows passed; AI1b five pending source rows and VM-13/17/23 statuses reconciled. AI1c adds 13 source records VM-SRC-376–388, directly opened or substantive retrieved sections inspected; the Blaze bulk direct retrieval initially failed but a retry succeeded. Reopened the original Hibernate index; matched 20 remaining query/statement-caching/bulk/routine labels to existing catalog records and prior content evidence (not a new direct review of all 20). VM-SRC-022 and 041 were directly rechecked, including prior 041 access issue. [VM-17 Criteria](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-14](../../../persistence/hibernate-performance/docs/VM-14-BULK-OPTIMISTIC-LOCKING.md) · [VM-28](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) · [VM-24 ORM upsert](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md). Two shared methods in existing [mapping](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) and [performance](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) contracts: runtime typed metamodel, Path.type, explicit treat, supported lower, bound SQL shape; CriteriaUpdate/CriteriaDelete with ID/state/version, zero stale count, context staleness and clear, unrelated rows retained. Two [PG17-only methods](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java): assigned-ID StatelessSession.upsert insert/update/rollback; HQL conflict update/ignore affected counts. Six intended new executions; guards mapping 21 H2/22 PG, performance 14/14, advanced-query 15 H2/22 PG. JPA 2.1 bulk, Hibernate 5.2.12 literal handling vs 6.0 value handling, 6.3 stateless upsert, 6.5 HQL conflict, 7.0 explicit Criteria treat and stateless changes, current 7.4 processor/API distinction. No new module/suite/dependency, generated static metamodel, custom function SPI, historical parser benchmark, Blaze Criteria/DML or Oracle runtime; historical sponsored Codota disclosed. Oracle19c MERGE and version/manual comparisons; existing native PG concurrency evidence not generalized to ORM upsert. All HIB-269–320 positions classified incl one duplicate alias; no query-block indexed-only or candidate rows remain. 388 unique catalog records, 32 VM IDs, 354 inventory positions; CI pending. Next AI2 caching, locking, connections and remaining batching; #116 remains open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 68 |
| CATALOG_MATCH_CANDIDATE | 75 |
| EXTENDED | 49 |
| REVIEWED_EXISTING | 76 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 15 |
| REVIEWED_NOTE | 54 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| EXTENDED_PENDING_CI | 5 |
| Total | 354 |

285 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AI2a — cache boundaries and query layout (2026-12-02)

#171 merged after all three workflows passed; AI1c five source rows and VM-14/17/24/28 statuses reconciled. AI2a reviews 11 new original cache articles VM-SRC-389–399 through substantive retrieved article sections and reopens three existing sources VM-SRC-028–030. All 14 cache inventory positions HIB-321–334 classified, with four new extensions awaiting CI, three existing evidence matches, seven conceptual notes. [VM-19](../../../persistence/hibernate-performance/docs/VM-19-HIBERNATE-CACHE.md) · [Natural ID](../../../persistence/hibernate-performance/docs/VM-19-NATURAL-ID-CACHE.md) · [existing H2/JCache suite](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java). Four added tests: explicitly SHALLOW query hit may reconstruct entities with SQL after entity-only eviction; cached scalar record and external version-incrementing JDBC change show independent entity and named query-region eviction; repeated missing find versus cached empty query and ORM insert invalidation; READ_WRITE flush and rollback, verify committed entity/version, DTO and DB value. Ten H2 cache methods guarded, runtime awaits CI. Hibernate 6.0 FULL and 6.5+ configurable layout/AUTO corrected against official migration guides and 7.4 CacheLayout/Cache API. Historical strategies and collection membership vs element cache explained; no new READ_ONLY/NONSTRICT/TRANSACTIONAL/collection, multi-node, XA, provider-specific timeout, PG17/Oracle19c cache runtime or benchmark. Existing Caffeine JCache test dependency and fixture only; explicit SHALLOW is test-local, not production change. PG17/Oracle19c manual repeat and DB buffers/plan/cursor vs ORM cache differences. 399 unique catalog records, 32 VM IDs and 354 inventory positions. Further AI2 locking, connections, batching and diagnostics, then AJ; #116 remains open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 57 |
| CATALOG_MATCH_CANDIDATE | 72 |
| EXTENDED | 54 |
| REVIEWED_EXISTING | 79 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 15 |
| REVIEWED_NOTE | 61 |
| CATALOG_PARTIAL_CANDIDATE | 2 |
| DUPLICATE_ALIAS | 1 |
| EXTENDED_PENDING_CI | 4 |
| Total | 354 |

296 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AI2b — locking, identity and version boundaries (2026-12-02)

#172 merged after Verify and Hibernate Performance/PostgreSQL and QueryDSL succeeded (10 H2 cache methods); four pending cache dispositions and VM-19 status reconciled. AI2b directly opened and inspected relevant sections of eight new original concurrency articles VM-SRC-400–407, resolving the eight previously indexed-only entries from the public index. Matched 40 other concurrency positions to existing catalog records and prior evidence (38 reviewed/notes, two partial). The dirty/phantom direct-source retries remained inaccessible; VM-SRC-149/151 retain PARTIAL_SOURCE, not fresh full reads. Existing SQL/transaction/locking, versionless, retry, routing, XA and distributed evidence reused; no new direct read of all 40 articles. [VM-06 isolation](../../../database/transaction-labs/docs/VM-06-MVCC-ISOLATION.md) · [VM-07 lock/ownership](../../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [VM-07 versioned merge](../../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) · [VM-08](../../../persistence/repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md) · [existing shared locking contract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java). Three new shared methods: stale versioned detached merge rejects and rolls back earlier flushed unrelated update, then fresh reviewed merge; actual READ COMMITTED entity identity/predicate vs scalar current value, refresh/clear; separate versioned owner fixture with owned ElementCollection addition/removal and inverse child insert/scalar update. Six intended H2/PG17 executions; report guards 12 H2/13 PG locking methods. JPA 3.1 vs 3.2 version types and Hibernate-native CascadeType deprecation since 7, JPA lock scope vs aggregate protocol, version-width and linearizability caveats explained. No new module/suite/dependency, historical cascade reattachment, EXTENDED scope runtime, version rollover, timestamp-generator or distributed proof. Oracle19c statement snapshots, NUMBER, locking and manual two-session comparisons; no Oracle runtime or benchmark. All 48 HIB-209–256 positions classified, two partial retained. 407 unique catalog records, 32 VM IDs and 354 inventory positions; CI pending. Next AI2c connections, batching and diagnostics, then final audit; keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 49 |
| CATALOG_MATCH_CANDIDATE | 34 |
| EXTENDED | 58 |
| REVIEWED_EXISTING | 112 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 17 |
| REVIEWED_NOTE | 71 |
| EXTENDED_PENDING_CI | 3 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

304 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AI2c — connections, JDBC batching and diagnostics (2026-12-02)

#173 merged after Verify, Transactions/PostgreSQL and Hibernate Performance/PostgreSQL and QueryDSL succeeded (12 H2/13 PG locking methods); three pending dispositions and VM-06/07/08/10 statuses reconciled. AI2c revisits the public Hibernate index, resolves 18 previously indexed-only entries VM-SRC-408–425, reads relevant retrieved original sections/search excerpts (one partial: VM-SRC-410 FlexyPool direct retrieval unavailable, substantive indexed article retained), and matches eight previously cataloged rows to earlier review/evidence without a fresh direct-read claim for all eight. Covers all HIB-147–155 (connections), HIB-257–268 (batching), HIB-335–338 (logging/statistics) and HIB-353 (leak detection). [VM-05](../../../persistence/hibernate-performance/docs/VM-05-SPRING-LAZY-CONNECTIONS.md) · [VM-14](../../../persistence/hibernate-performance/docs/VM-14-BATCH-BULK.md) · [VM-21](../../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md) · [VM-26](../../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md). Two shared methods in existing [SpringPersistenceAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) and [PerformanceAuditContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java): truthful provider promise with Hikari HOLD vs release-after-transaction rollback while session remains open; assigned-ID versioned INSERT/UPDATE/DELETE with session-local size 0 vs 3, JDBC batch execution events and unaffected factory defaults. Two PG17-only methods in [PostgresPerformanceAuditIT](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresPerformanceAuditIT.java) and [PostgresAdvancedQueryIT](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java): duplicate-key JDBC batch with rewrite off/on, SQLSTATE 23505/25P02, count-vector caveat and whole-transaction rollback; explicit stateless insert/update/delete with committed values and rollback/commit. Six intended additional executions, guards 15 H2/16 PG performance, 9 H2/10 PG Spring persistence, 15 H2/23 PG advanced query. Hibernate 5.2 local batch size, 6.0 JMX integration removal, 7.0 stateless changes and removed Session.update, current 7.4 API and physical release modes. PG17 vs Oracle19c standard JDBC batching (proprietary Oracle update batching no-op from 12.2 driver), session budgets, statement failure vs transaction abort, manual-only Oracle comparisons. No new dependencies, global production settings, FlexyPool resizing, JTA aggressive release, JMX exporter, global leak detector, Oracle/MySQL/SQL Server runtime or benchmark. 425 unique catalog records, 32 VM IDs and 354 inventory positions. CI pending. Remaining general practices, bootstrap, mapping URL-only, audit/tenancy/testing and partial sources require explicit AJ reconciliation before closing #116.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 31 |
| CATALOG_MATCH_CANDIDATE | 26 |
| EXTENDED | 61 |
| REVIEWED_EXISTING | 121 |
| URL_MATCH_CONFIRMED | 9 |
| PARTIAL_SOURCE | 18 |
| REVIEWED_NOTE | 81 |
| EXTENDED_PENDING_CI | 6 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

322 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AJ1 — bootstrap, schema actions and mapping metadata (2026-12-02)

#174 merged after Verify, Transactions/PostgreSQL and Hibernate Performance/PostgreSQL and QueryDSL succeeded; six pending AI2c dispositions and VM-05/14 statuses reconciled. AJ1 starts the final reconciliation with all 12 HIB-029–040 bootstrap/schema positions. Nine new source records VM-SRC-426–434 resolved against the original index. Seven original articles' substantive sections accessed directly; HIB-032/035 direct content retries unavailable but substantive original indexed sections retrieved and inspected, so PARTIAL_SOURCE retained for these two. Three existing records VM-SRC-237/248/249 matched to prior documented evidence (Jakarta Data concept-only, Flyway and mapping validation actual tests); no new direct review claim for those three. [VM-30 bootstrap and metadata](../../../persistence/hibernate-performance/docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) · [VM-25/30 schema actions](../../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) · [existing PG schema suite](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java). Two additional PG17-only methods: JPA 3.2 PersistenceConfiguration with explicit managed types, standard database.action=validate, automatically detected PostgreSQL dialect, committed row and rolled-back flushed row with application-managed transaction helpers; native boot MetadataSources mapping compared with independent JDBC DatabaseMetaData before/after intentional physical column drift, requiring schema validation failure. Registry/factory closed; nine PG methods guarded, CI pending. JPA 2.2 XML vs Jakarta 3.0/3.2 XML and property namespace, 3.2 PersistenceConfiguration/transaction helpers and standard database.action=validate, native create versus standard create, Hibernate 6 dialect auto-detection and current 7.4 boot API. PG17/Oracle19c JDBC URL/service/owner/metadata, actual driver/JDK/server compatibility and DDL differences; Oracle manual-only. No new module/suite/dependency, XML/container/JTA runtime, Oracle runtime, old Integrator reproduction or benchmark. 434 unique catalog records, 32 VM IDs and 354 inventory positions. Remaining 54 indexed/candidate/URL-only positions plus 20 partial sources; finish practices/performance, mapping, audit/tenancy/testing and partial-source reconciliation before closure. Keep #116 open.

| Current status | Entries |
| --- | ---: |
| INDEXED_ONLY | 22 |
| CATALOG_MATCH_CANDIDATE | 23 |
| REVIEWED_NOTE | 84 |
| REVIEWED_EXISTING | 125 |
| EXTENDED_PENDING_CI | 3 |
| PARTIAL_SOURCE | 20 |
| EXTENDED | 67 |
| URL_MATCH_CONFIRMED | 9 |
| DUPLICATE_ALIAS | 1 |
| Total | 354 |

331 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AJ2 — general performance and best practices (2026-12-02)

#175 merged after both workflows passed and all nine schema lifecycle integration tests succeeded. Corrected the PersistenceConfiguration constructor in code and docs, and explicitly allowlisted the existing Blaze Persistence synthetic ValuesEntity while keeping the application-entity isolation assertion. Reconciled the three pending AJ1 source dispositions and VM-25/30 statuses. AJ2 reconciles all 28 HIB-001–028 general practices/performance positions. 19 new records VM-SRC-435–453: 15 directly accessed original article sections (including successful retries of the initial/runtime Hypersistence Optimizer articles); four PARTIAL_SOURCE because direct retries for HIB-006/009/019/028 failed, although substantive original indexed sections were inspected. Nine existing records matched to prior documented evidence; VM-SRC-007 directly rechecked, no claim of fresh direct review of all nine. [VM-21 performance workflow](../../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md) · [VM-12 declaration policy](../../../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md) · [VM-05/06/15 JDBC boundary](../../../persistence/hibernate-performance/docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) · [VM-14 row locators](../../../persistence/hibernate-performance/docs/VM-14-DYNAMIC-UPDATE.md) · [shared performance suite](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java). Two new shared methods: declaration-level metamodel inspection identifies implicit and explicit EAGER to-one mappings against an exact intentional allowlist (not the original runtime validator or a complete metadata scan); doWork/doReturningWork observes pending title before/after flush, version-guarded direct JDBC mutation and stale managed state, refresh and rollback of ORM/JDBC work. Four intended H2/PG17 executions; guards 17 H2/18 PG performance methods. Existing query-count, projection, batching, cache, locking, plan and pool contracts reused. Historical survey not representative market share, commercial optimizer not installed or licensed, 2020 passDistinctThrough and old Criteria settings corrected, slow query threshold since Hibernate 5.4.5 versus current 7.4 JdbcSettings, VisualVM concept-only. PG17/Oracle19c prepared plan/cursor/statement cache, prefetch, transaction/driver and physical ROWID/ctid differences; Oracle manual-only; no new dependencies, global configuration, profiler, vendor-locator or commercial scanner runtime or benchmark. 453 unique source records, 32 VM IDs and 354 inventory positions. New tests await CI. Remaining AJ3 mapping/auditing/tenancy/testing and AJ4 partial sources and final reconciliation; #116 remains open.

| Current status | Entries |
| --- | ---: |
| REVIEWED_NOTE | 96 |
| REVIEWED_EXISTING | 134 |
| EXTENDED_PENDING_CI | 3 |
| PARTIAL_SOURCE | 24 |
| EXTENDED | 70 |
| URL_MATCH_CONFIRMED | 9 |
| CATALOG_MATCH_CANDIDATE | 14 |
| DUPLICATE_ALIAS | 1 |
| INDEXED_ONLY | 3 |
| Total | 354 |

350 distinct catalog-linked records; exact-match/candidate states are not content coverage.

## AJ3 — mapping, auditing, multitenancy and testing (2026-12-02)

#176 merged after Verify and Hibernate Performance/PostgreSQL and QueryDSL succeeded (17 H2/18 PG performance methods). Three pending AJ2 source dispositions and VM-05/12/21 statuses reconciled. AJ3 classifies all 26 remaining URL-only, candidate and indexed-only Hibernate positions. Reopened the original public index and confirmed mapping destinations HIB-043/044/045/053/083/085/086/087/091/094/096; matched earlier documented mapping contracts, including directly rechecked ManyToOne VM-SRC-015 (no fresh full read claim for all other articles). The remaining audit, tenancy, partitioning and testing candidates match the earlier catalog and documented reviews, with MySQL/old catalog routing/historical speed claims treated as notes. Three new original records VM-SRC-454–456: Envers 2017 default vs validity, integration strategies 2013 (direct retry succeeded), DB2 Express-C 2017 historical note. See [VM-10](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md), [VM-22](../../../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md), [VM-27](../../../persistence/hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md), [VM-32](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md), [VM-31](../../../database/sql-labs/docs/VM-31-TABLE-PARTITIONING.md), [VM-21/25](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md). One shared [AuditLifecycleContract](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/AuditLifecycleContract.java) method adds multiple flushes within one committed transaction, a revision gap from another entity, point-in-time state and physical half-open REVEND intervals. Seven H2/PG17 audit methods guarded; two new executions await CI. Hibernate 7.4 Envers vs old 2017 article, JPA 2.0/Bitronix vs current Jakarta 3.2 and Flyway/real engine, historical DB2 image not a current deployment recommendation. PG17/Oracle19c revision sequence, audit SQL/DDL and test-engine boundaries; Oracle manual-only. No new module, dependency, DB2/MySQL/Oracle runtime, legacy JTA, global audit strategy change, migration execution or benchmark. 456 unique source records, 32 VM IDs and 354 inventory positions; all 26 remaining candidates classified (not all independently reopened), 24 PARTIAL_SOURCE remain for AJ4. Keep #116 open until final reconciliation.

| Current status | Entries |
| --- | ---: |
| REVIEWED_NOTE | 101 |
| REVIEWED_EXISTING | 154 |
| EXTENDED | 73 |
| PARTIAL_SOURCE | 24 |
| DUPLICATE_ALIAS | 1 |
| EXTENDED_PENDING_CI | 1 |
| Total | 354 |

353 distinct catalog-linked records; partial access and pending CI are not equivalent to confirmed content or runtime coverage.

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
