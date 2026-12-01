# SQL fundamentals, types, constraints & changes — PostgreSQL 17 ↔ Oracle 19c

> Вход: [Database index](../../README.md), [VM-01 SQL semantics](VM-01-SQL-SEMANTICS.md), [VM-02 constraints](VM-02-RELATIONAL-CONSTRAINTS.md), [VM-20 baseline](VM-20-POSTGRESQL-ORACLE-COMPARISON.md). Това е тематично надграждане, не отделен Oracle курс. PG automated evidence се ползва от съществуващите labs. Oracle examples са manual-only, version 19c.

<a id="semantics"></a>

## 1. NULL, string comparison and implicit conversion

Production: ID „00123“ е external string, но Java го bind-ва като number. Oracle може да преобразува character column към number, да върне ORA-01722 при друг запис и да загуби подходящ index access path. Друг екран търси empty string, но след migration резултатът се променя.

| Concept | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Empty string | '' ≠ NULL | '' for VARCHAR2/CHAR treated as NULL |
| Boolean in SQL | boolean type and predicates projected | SQL predicate works, no SQL BOOLEAN column in 19c; PL/SQL BOOLEAN exists |
| CHAR vs variable length | char(n) blank padded; text/varchar semantics differ | CHAR/NCHAR and literals can use blank-padded comparisons; VARCHAR2/NVARCHAR2 nonpadded |
| Conversions | explicit types/casts preferred; different coercion rules | implicit numeric/date conversions can depend on context and NLS |
| Concatenation | NULL propagates with `||` | concatenation with null commonly returns other operand; both null yields null |
| Equality with NULL | IS NULL, IS NOT DISTINCT FROM | IS NULL, or explicit null-safe equality with OR (19c) |

Prefer matching JDBC bind type to column type: setString for identifier, setBigDecimal for monetary decimal, typed date/timestamp binding with documented driver contract. Don't wrap indexed column in TO_NUMBER/TO_CHAR indiscriminately. Avoid implicit TO_DATE conversion using session NLS; use typed parameter or explicit DATE literal/TO_DATE format. For day range use half-open interval >= start AND < next day, not equality on Oracle DATE with time. For null-safe equality portable expression `(a=b OR (a IS NULL AND b IS NULL))` matches intended rows in WHERE; a projected boolean/three-valued expression requires explicit CASE if exact truth value matters.

Decision: shared normalized domain policy (e.g. trim/empty-to-null if intended) at boundary, DB NOT NULL and matching types. If distinction empty vs absent is required, model presence explicitly in Oracle 19c; do not silently use placeholder string that collides with real data. Native functions useful for actual vendor need; cost portability and index shape. [Oracle comparison rules](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Type-Comparison-Rules.html), [Oracle data types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html), [PG data types](https://www.postgresql.org/docs/17/datatype.html).

<a id="constraints"></a>

## 2. Constraints, uniqueness, nullable keys and deferral

DB constraint is correctness barrier, even with JPA bean validation. Both engines have PK, UNIQUE, FK, CHECK, NOT NULL. CHECK evaluated UNKNOWN does not reject: add NOT NULL if missing value invalid. Index referenced-side key and evaluate referencing FK separately; FK does not imply child index. See [row locks/FK](VM-07-FOREIGN-KEY-LOCKING.md).

| Rule | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Single nullable unique | multiple nulls by default; optional NULLS NOT DISTINCT | multiple nulls possible (ordinary B-tree omits all-null key) |
| Composite unique (tenant, external_id) | by default NULL distinct, so duplicate (1,NULL) allowed | duplicate partly-null key with same non-null parts can violate uniqueness; all-null keys allowed |
| Conditional uniqueness | unique partial index WHERE predicate | function-based unique index with CASE returning NULL for excluded rows |
| Deferral | UNIQUE/PK/FK/exclusion can be DEFERRABLE; CHECK/NOT NULL not | deferrable PK/UNIQUE/FK; Oracle also documents deferred NOT NULL; do not assume the PG restriction applies to Oracle |
| Violation | SQLSTATE 23505/23503/23514/23502 | ORA-00001, ORA-02291/02292, ORA-02290, ORA-01400 (update to null may ORA-01407) |
| Commit after error | explicit TX failed until rollback/savepoint | ordinary failed DML statement undone, prior work may remain |

For cross-engine business keys prefer NOT NULL on all key parts and define normalization. PG NULLS NOT DISTINCT is not simply Oracle default across all null patterns. Deferrable FK allows temporary child-before-parent insertion, but checks must pass at SET CONSTRAINTS ... IMMEDIATE or COMMIT. Use only for workflows genuinely needing deferred invariant (cyclic relationships, controlled bulk replacement); costs later error handling and possible nonunique supporting indexes. Do not rely on deferred uniqueness for immediate upsert conflict detection: PostgreSQL ON CONFLICT cannot use a deferrable constraint as arbiter. Oracle can use nonunique supporting index for deferrable unique; inspect metadata instead of inferring solely from index. Ordinary unique constraints for idempotent claims should be immediate.

```sql
-- Oracle 19c and PostgreSQL: create parent first, then child
CREATE TABLE vm_demo_parent(id INTEGER PRIMARY KEY);
CREATE TABLE vm_demo_child(id INTEGER PRIMARY KEY, parent_id INTEGER NOT NULL,
  CONSTRAINT vm_demo_fk FOREIGN KEY(parent_id) REFERENCES vm_demo_parent(id)
    DEFERRABLE INITIALLY IMMEDIATE);
-- explicit transaction; SET CONSTRAINTS vm_demo_fk DEFERRED;
-- INSERT child, INSERT parent, COMMIT only when invariant satisfied
```

Oracle DDL commits implicitly: create test objects separately. PostgreSQL may put DDL in TX. Negative cases and statement/transaction behavior: [transaction guide](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure). [Oracle constraint](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/constraint.html), [Oracle constraint timing](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-integrity.html), [PG constraints](https://www.postgresql.org/docs/17/ddl-constraints.html), [PG INSERT](https://www.postgresql.org/docs/17/sql-insert.html).

<a id="types"></a>

## 3. SQL types and ORM mapping contracts

| Java/domain | PostgreSQL 17 | Oracle 19c | Risk to test |
| --- | --- | --- | --- |
| String | varchar(n), text | VARCHAR2(n BYTE/CHAR), CLOB | empty/null; Unicode byte length; configured MAX_STRING_SIZE |
| long/decimal | bigint/numeric(p,s) | NUMBER(p,s) | precision/scale, overflow and rounding; BigDecimal for money |
| boolean | boolean | NUMBER(1) CHECK IN (0,1), or CHAR convention | no native SQL Boolean 19c; explicit mapping and constraints |
| LocalDate | date | DATE includes hours/minutes/seconds | date-only invariant, midnight, binding |
| LocalDateTime | timestamp without time zone | TIMESTAMP / DATE for seconds | precision and no offset |
| Instant / OffsetDateTime | timestamptz (instant; original zone not retained) | TIMESTAMP WITH TIME ZONE or normalized UTC contract | original region/offset and driver behavior; do not assume same |
| Session-local display | timezone-dependent rendering of timestamptz | TIMESTAMP WITH LOCAL TIME ZONE normalized to DB TZ, retrieved in session TZ | NLS/session state |
| JSON | jsonb/json and operators @>, ->> | VARCHAR2/CLOB/BLOB + IS JSON; JSON_VALUE/JSON_EXISTS/JSON_TABLE | default NULL ON ERROR, native JSON not general 19c feature |
| Binary/text LOB | bytea/text or PG large object APIs | BLOB/CLOB locators | streaming/lifecycle and memory; no direct JDBC mapping assumption |
| Collection | native arrays and operators | named VARRAY/nested table SQL types | driver/vendor mapping; normalized child table often simpler |
| UUID | uuid | RAW(16) or CHAR/VARCHAR2 encoding | byte order/format, bind and index behavior |

Oracle 19c JSON storage default is not PostgreSQL JSONB. Choose appropriate data type and size; JSON column validity via IS JSON (and NOT NULL when needed). JSON_VALUE default can hide type/path errors; choose explicit RETURNING + error/empty policy. JSON null vs SQL NULL vs missing property cannot be inferred merely from JSON_VALUE returning NULL. Use JSON_EXISTS to distinguish path existence; for domain-required fields validate appropriate shape/types and constraints. For indexed scalar use supported function-based index matching query expression. Avoid unsupported generic JSON operator emulation. Native Oracle JSON type belongs to later versions; review actual release. 19c special OSON support is deployment-dependent; not assumed here.

```sql
-- Oracle 19c
CREATE TABLE vm_demo_json(id NUMBER PRIMARY KEY,
  payload CLOB NOT NULL CHECK (payload IS JSON));
SELECT JSON_VALUE(payload,'$.risk' RETURNING VARCHAR2(20)
       ERROR ON ERROR NULL ON EMPTY)
FROM vm_demo_json WHERE JSON_EXISTS(payload,'$.risk');
```

Prefer JPA standard types/AttributeConverter for stable portable mapping; DB-specific JSON/ARRAY and LOB APIs only when actual use case merits them. Test both generated DDL and JDBC round trip on real DB including null, empty, DST/offset, length limits, precision and update/dirty tracking. H2/PG tests don't establish Oracle mapping. [Oracle JSON storage](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/overview-of-storage-and-management-of-JSON-data.html), [JSON_VALUE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/JSON_VALUE.html), [Oracle data types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html), [Oracle LOB JDBC](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/LOBs-and-BFiles.html), [PG datetime](https://www.postgresql.org/docs/17/datatype-datetime.html), [VM-22](../../../persistence/hibernate-performance/docs/VM-22-ADVANCED-TYPES.md).

<a id="changes"></a>

## 4. Upsert, migrations and rollback

PG INSERT ... ON CONFLICT DO UPDATE uses an appropriate immediate unique arbiter; Oracle MERGE matches source against target and conditionally updates/inserts. Both are one SQL statement, but concurrent MERGE into same absent key may wait then fail ORA-00001. Do not interpret MERGE as same concurrency contract as ON CONFLICT. Oracle MERGE is deterministic within one statement (target row may not be updated twice); ensure source cardinality by unique key and define conflict action. Use binds, immediate unique constraint, and explicit retry/re-read after rollback depending on business intent (idempotent create ≠ increment). Don't use exception retry as dedupe without checking exact constraint and fingerprint. [VM-24](VM-24-ATOMIC-UPSERT.md), [two-session MERGE](../../transaction-labs/ORACLE-TRANSACTION-EXERCISES.md), [Oracle MERGE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/MERGE.html).

Flyway: PostgreSQL many DDL statements rollback with migration TX, except nontransactional operations like CREATE INDEX CONCURRENTLY. Oracle syntactically valid DDL commits earlier DML even on execution error; successful DDL commits again. A failed migration can leave schema partially changed. Separate engine-specific migration locations with same logical version contracts; validate on each engine. Inventory actual schema and Flyway history after failure, don't blindly repair or rerun; repair history only after reconciling actual objects/approved forward fix. Prefer small idempotent-by-design migration stages, expand/contract, compatible releases, tested restore strategy and preflight locks/privileges. No automatic Oracle rollback guarantee. [VM-25](VM-25-FLYWAY-MIGRATIONS.md), [Oracle COMMIT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/COMMIT.html).

## Practice

[Oracle SQL fundamentals script](../sql/oracle/vm116-sql-fundamentals.sql) has manual assertions for empty strings, partially-null uniqueness, deferred FK, JSON and date. [Oracle transactions](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#manual) covers error/DDL recovery. [PG SQL tests](../src/test/java/bg/hristomanov/education/sql/PostgresSqlLabIT.java) and [PG upsert tests](../src/test/java/bg/hristomanov/education/sql/PostgresUpsertLabIT.java) are existing evidence; exact Oracle-specific outcomes here are expected, not observed.

## Advanced JSON validity, null/type contracts and schema migration

[VM-22/23/04](VM-22-23-ADVANCED-JSON.md) — PG17 JSONB and standard SQL/JSON functions, Oracle19c CLOB/BLOB/VARCHAR2 + strict/unique keys, missing vs JSON null vs SQL NULL, CHECK UNKNOWN and explicit domain constraints. Oracle manual-only; PG17 real tests.

## Advanced source cardinality, MERGE and bulk loading

[VM-24](VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) adds PG17 real concurrent absent-key race, conditional conflict update, duplicate source rejection, scoped complete snapshot and staged revision/receipt contract. Oracle19c MERGE no RETURNING, DELETE WHERE semantics, FORALL and manual SQL; Oracle execution not claimed.

## Advanced integrity comparison

[VM-02/07/10/11/25/28](VM-02-ADVANCED-MODELING-INTEGRITY.md) compares PG17 MATCH FULL and selective SET NULL with Oracle19c explicit all-or-none check and independent nullable FK pair; shared-PK optionality, subtype invariants, deferred uniqueness, staged constraint validation and FK index metadata. Real PG tests and Oracle manual assertions.
