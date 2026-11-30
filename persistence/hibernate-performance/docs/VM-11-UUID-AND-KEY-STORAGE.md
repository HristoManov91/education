# VM-11 — UUID, numeric identifiers and physical key storage (P1)

> [VM-11 sequences and identity](VM-11-IDENTIFIERS.md) · [VM-02 relational constraints](../../../database/sql-labs/docs/VM-02-RELATIONAL-CONSTRAINTS.md) · [DB index](../../../database/README.md).

## Production case
A service generates IDs before inserting rows, another needs merge/import from multiple writers. Choosing every ID as VARCHAR(36) or BIGINT without capacity/storage assessment can waste index/FK bytes or make identity allocation hard. Separate generation, physical representation, uniqueness, ordering and public API.

```java
@Id
@GeneratedValue(strategy = GenerationType.UUID)
private UUID id;
```

JPA UUID strategy is standard; the Hibernate 7.4 fixture uses default random UUID generation (test checks version 4, not a JPA promise for all providers). Avoid old @GenericGenerator strings from historical articles. Assigned UUID is also legitimate; decide persist vs merge and Spring Data isNew using nullable version/explicit Persistable when appropriate. UUID can be available before INSERT; DB UNIQUE/PK still required. UUID is not authentication or authorization token. Random identifiers can worsen B-tree insert locality; time-ordered UUIDv7/TSID-style generators may improve locality for some write patterns but require clock/collision/node/counter strategy and actual measurement. They are not commit ordering, gap-free business numbering or globally monotonic across nodes. No TSID dependency added; treat library-specific generator setup as concept-only.

| Strategy | Good for | Trade-off |
| --- | --- | --- |
| SEQUENCE + pooled allocation | one authoritative DB, bulk insert | allocation/schema coordination, gaps, DB dependency |
| IDENTITY | simple DB-managed key | ordinary ORM insert batching limits |
| UUID v4 | distributed ID generation, stable opaque identifier | 128 bits, random index locality |
| Time-ordered ID | locality where workload justifies | clock/node/counter/privacy and migration concerns |
| Natural key | immutable genuine business identity | normalization, evolution, wide FKs |

## PostgreSQL 17 ↔ Oracle 19c

| Type | PostgreSQL | Oracle |
| --- | --- | --- |
| Small/normal/large integers | smallint 2, integer 4, bigint 8 bytes for scalar value | NUMBER(p,0), variable internal size; precision does not specify fixed 2/4/8 bytes |
| UUID | native uuid 16-byte scalar | RAW(16) typically, or explicit text encoding; no native UUID type in 19c |
| Business key | NOT NULL UNIQUE, composite if tenant scope | same invariant; empty character string becomes NULL |

Oracle NUMBER(19,0) can represent values outside signed Java long. Use explicit bounds if needed, test typed bind/extract and overflow; don't choose precision from Java type name alone. On Oracle RAW(16) choose consistent byte order and test actual Hibernate dialect/driver; SYS_GUID is RAW but do not assume RFC UUID version semantics. Keep text formatting at API boundary unless database interoperability requires stored text. FK columns must match key contract. Key width affects all repeated FKs and indexes, but total table/index size depends on row headers, alignment/padding, compression, nulls, block/page fill, distribution and index structure. Oracle NUMBER differs from fixed PG integer width; measure Oracle VSIZE for representative values and actual segment/index sizes where permitted, not PG estimates. Never narrow a key just to save bytes without documented max cardinality/growth and migration safety. For Oracle compare actual DDL/metadata, RAWTOHEX/HEXTORAW and JDBC round trip; [manual SQL](../../../database/sql-labs/sql/oracle/vm116-domain-types.sql).

## Evidence and exercise
[TypeExamples](../src/main/java/bg/hristomanov/education/typeaudit/TypeExamples.java) plus [shared tests](../src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) verify generated UUID, fresh session lookup and stable domain code; [PG-only tests](../src/test/java/bg/hristomanov/education/hperf/PostgresTypeAuditIT.java) verify native uuid type, 16-byte scalar and 2/4/8-byte integer scalar sizes. These do not measure table/index disk size or insertion latency. Extend on a disposable DB with equal row counts, distribution and indexes, actual relation sizes (pg_relation_size/pg_total_relation_size or Oracle USER_SEGMENTS with privileges), and repeatable write/read workload. No universal speed claim. Compare with [existing sequence and batching tests](VM-11-IDENTIFIERS.md). Oracle manual-only.

## Sources
[Vlad UUID identifiers](https://vladmihalcea.com/hibernate-and-uuid-identifiers/) (historical generator examples), [UUID/TSID PK](https://vladmihalcea.com/uuid-database-primary-key/), [compact columns](https://vladmihalcea.com/compact-table-columns/), [natural/surrogate keys](https://vladmihalcea.com/database-primary-key-flavors/). [PG17 numeric](https://www.postgresql.org/docs/17/datatype-numeric.html), [UUID](https://www.postgresql.org/docs/17/datatype-uuid.html), [Oracle19c types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html), [Hibernate 7.4 identifiers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers). Follow-up article on UUID generation returned HTTP 429; current generator based on Hibernate docs, not an asserted article review.
