# VM-02/07/10/11/25/28 — Database modeling and integrity: constraints, ownership and migration

> Extend existing [VM-02 constraints](VM-02-RELATIONAL-CONSTRAINTS.md), [VM-10 identity and associations](../../../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md), [VM-28 inheritance](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md). [8 PG17 JDBC integration tests](../src/test/java/bg/hristomanov/education/sql/PostgresDataIntegrityIT.java) with mandatory CI report; [Oracle19c manual lab](../sql/oracle/vm116-modeling-integrity.sql), not executed against Oracle. No new module or dependency. [Database index](../../README.md).

## 1. Production case — inspection protocol and optional details

A protocol has stable identity, tenant, status, separately updated details, many measurements, references to independent users and one of several subtype-specific attributes. Multiple application instances, imports and direct SQL write the same schema. The Java class model looks valid but invalid rows appear: two details rows for one protocol, a partially populated composite reference, orphan subtype, unexpected cascade and a new constraint that has never been validated on historical data.

State each invariant precisely, including who owns a child, whether absence is legal, whether business keys are mutable and what must hold after a statement versus at commit. A DB constraint is the last line of defense across normal writers. Java/Bean Validation is useful for fast feedback and domain transitions but is not a concurrency boundary. Privileged operators can disable constraints; security, audit and data integrity are separate. Check actual schema from migrations and catalog; Hibernate annotations or hbm2ddl validation alone do not prove all constraints exist.

## 2. Identity and relationship cardinality

| Relationship | Relational contract | What it does not guarantee |
| --- | --- | --- |
| Many-to-one | FK on child, nullable if optional | parent has a child; child FK index |
| Optional one-to-one | FK + UNIQUE, or child PK also FK | every parent has a child |
| Mandatory child-to-parent | NOT NULL FK | reverse mandatory participation |
| Many-to-many | link table, two FKs, PK/UNIQUE for pair | delete shared endpoints; all traversal indexes |
| Association with own lifecycle/history | link entity with stable key and explicit business uniqueness | historical intervals cannot overlap without another invariant |

~~~sql
-- PostgreSQL17 / Oracle19c using INTEGER for illustration.
CREATE TABLE account(id INTEGER PRIMARY KEY);
-- A plain FK allows two details rows for one account:
CREATE TABLE weak_details(id INTEGER PRIMARY KEY,
 account_id INTEGER NOT NULL REFERENCES account(id));
-- Separate identity and explicit uniqueness:
CREATE TABLE unique_details(id INTEGER PRIMARY KEY,
 account_id INTEGER NOT NULL UNIQUE REFERENCES account(id));
-- Shared primary key:
CREATE TABLE shared_details(account_id INTEGER PRIMARY KEY REFERENCES account(id));
~~~

A shared PK is not the only way to enforce one-to-one cardinality. A separate unique non-null FK also guarantees at most one child per parent, but allows a distinct child identity and adds a key/index. Choose shared PK if child identity and lifetime belong to parent; map via JPA @MapsId, avoid a second ID generator. Existing VM-10 tests already prove the Hibernate mapping. @OneToOne, optional=false and cascade are not substitutes for actual DDL. Even with a shared PK, parent without details is valid. For genuinely mandatory shared attributes with identical access/lifecycle, one table with NOT NULL is often simpler. A design requiring a child after every transaction needs an explicit total-participation invariant (possibly circular deferred FKs with carefully designed keys or an owned write protocol); do not infer it from child FK.

Splitting an optional group of attributes into a separate table lets required fields inside that group be NOT NULL when the row exists. Separating independently updated data can reduce conflicts on the same row and allow separate @Version domains/caches. It also adds joins and write steps, possibly extra N+1 checks. If an invariant spans both parts, independent optimistic versions alone do not protect it: use a consistent transaction/locking/version contract. No one-to-one performance guarantee; test actual SQL, contention and cache behavior. Avoid creating a table per Java class mechanically.

Natural key (e.g. immutable external system + tenant + reference) has business meaning; surrogate stable PK simplifies references when attributes change. Preserve natural/business uniqueness even with surrogate PK. If external reference may be reused, define scope/version/history deliberately. For tenant-scoped relations, use a full composite FK including tenant, even when id alone is globally unique, if the schema must prevent cross-tenant references. Authorization remains separate. Existing [UUID/key storage](../../../persistence/hibernate-performance/docs/VM-11-UUID-AND-KEY-STORAGE.md), [natural ID cache](../../../persistence/hibernate-performance/docs/VM-19-NATURAL-ID-CACHE.md), [multi-tenancy](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) and [report grain](VM-01-03-RELATIONAL-CARDINALITY.md) cover adjacent trade-offs.

## 3. Composite FK: optional relation is an explicit policy

For a referenced key (tenant_id,id), PostgreSQL MATCH SIMPLE (default) does not require a matching parent if any FK component is NULL. Oracle19c ordinary composite FK has the same escape condition. That is not equivalent to requiring a complete optional pair. An accidentally missing id can hide an invalid tenant. Choose:

~~~sql
-- PostgreSQL: optional pair, all-or-none.
FOREIGN KEY(tenant_id,parent_id) REFERENCES parent(tenant_id,id) MATCH FULL

-- Oracle19c: same logical invariant via ordinary FK and explicit CHECK.
FOREIGN KEY(tenant_id,parent_id) REFERENCES parent(tenant_id,id),
CHECK((tenant_id IS NULL AND parent_id IS NULL)
   OR (tenant_id IS NOT NULL AND parent_id IS NOT NULL))
~~~

MATCH FULL accepts (NULL,NULL), rejects mixed null/non-null, checks the complete non-null pair. Oracle CHECK uses total truth values from IS NULL/IS NOT NULL, not a comparison that can silently be UNKNOWN. Required relationship: both NOT NULL. Optional author within a mandatory tenant has a different rule: tenant NOT NULL and independently constrained to tenant table; author NULL is legal. PG17 allows selective ON DELETE SET NULL(author_id) on composite FK, preserving tenant. Oracle19c SET NULL applies to the whole FK; use separate nullable author_tenant_id and author_id with all-or-none CHECK and author_tenant_id=tenant_id when present, as in the manual lab, or explicitly clear optional reference through an owned transaction. Do not copy the PG column-list syntax to Oracle. Review Oracle empty-string-to-NULL policy for text business keys.

## 4. Referential actions and lifecycle

~~~mermaid
erDiagram
  TENANT ||--o{ USER_ACCOUNT : contains
  USER_ACCOUNT ||--o| OWNED_DETAILS : owns
  USER_ACCOUNT o|--o{ DOCUMENT : optional_author
  USER_ACCOUNT ||--o{ REFERENCE : independent_record
~~~

- ON DELETE CASCADE: DB-owned lifetime, not a generic convenience for deleting related data. Direct SQL parent deletion also removes child rows. In the lab rollback restores both. Do not cascade delete shared entities or required historical records.
- ON DELETE SET NULL: independent record with optional reference; preserve mandatory keys. Not legal with conflicting NOT NULL checks. Use explicit null policy.
- NO ACTION/default restriction: preserve independent records, require deliberate reassign/delete sequence. PG NO ACTION can be deferred where defined, RESTRICT cannot. Oracle default prohibits orphaning; Oracle19c has no native ON UPDATE CASCADE or SET DEFAULT referential action. Prefer immutable parent keys, plan migrations rather than ad hoc trigger emulation.
- JPA CascadeType.REMOVE propagates ORM removal and orphanRemoval is managed association behavior. Neither equals DB ON DELETE CASCADE. Direct SQL/bulk DML may bypass entity callbacks/Envers and leave managed objects stale; DB cascade also may bypass ORM-level callbacks. Use correct cache/refresh/audit policy and check CDC delete handling. See [mapping lifecycle](../../../persistence/repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md), [bulk versioning](../../../persistence/hibernate-performance/docs/VM-14-BULK-OPTIMISTIC-LOCKING.md), [CDC](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md).

## 5. Inheritance: discriminator and subtype constraints

SINGLE_TABLE has nullable subtype columns because other subtypes do not use them. A weak CHECK(kind <> 'VAN' OR capacity > 0) accepts a VAN with NULL capacity: CHECK rejects FALSE, not UNKNOWN. Require discriminator NOT NULL, allowed kinds and explicitly required/excluded attributes:

~~~sql
CREATE TABLE asset(
 id INTEGER PRIMARY KEY, kind VARCHAR(10) NOT NULL,
 capacity INTEGER, flight_minutes INTEGER,
 CHECK(
   (kind='VAN' AND capacity IS NOT NULL AND capacity>0 AND flight_minutes IS NULL)
   OR
   (kind='DRONE' AND flight_minutes IS NOT NULL AND flight_minutes>0 AND capacity IS NULL)
 )
);
~~~

Test valid VAN/DRONE, reject NULL required capacity, incompatible extra data, unknown/null discriminator and invalid update. Both DBs support the explicit branch checks; use VARCHAR2 in Oracle DDL and chosen decimal/length types. Do not simply make all subtype fields NOT NULL. If subtype fields rarely change or are wide, consider JOINED or composition; measure actual polymorphic query shapes, not a blanket performance ranking. The 2019 MySQL source describes CHECK enforcement beginning with MySQL 8.0.16; old MySQL behavior must not be copied as current or as Oracle/PG behavior. No MySQL runtime proof here.

JOINED gives subtype-local NOT NULL but ordinary child PK/FK alone does not ensure a subtype matches discriminator, excludes other subtypes or guarantees an actual subtype row. One possible stricter schema:
~~~sql
CREATE TABLE base_asset(
 id INTEGER PRIMARY KEY, kind VARCHAR(10) NOT NULL CHECK(kind IN('VAN','DRONE')),
 UNIQUE(id,kind));
CREATE TABLE van(
 id INTEGER PRIMARY KEY,
 kind VARCHAR(10) NOT NULL CHECK(kind='VAN'),
 capacity INTEGER NOT NULL CHECK(capacity>0),
 FOREIGN KEY(id,kind) REFERENCES base_asset(id,kind));
~~~
Drone uses constant DRONE and matching FK. This prevents a VAN base being a DRONE child and prevents both mismatched subtypes, but still allows a base row with no child (the PG test demonstrates it). It is a deliberate relational design, **not automatically generated by JOINED mapping**; ORM configuration/migrations must match. If strict total participation is required, consider SINGLE_TABLE with explicit checks, composition, or a separately designed deferred/circular or transactional invariant tested under concurrency. A cross-table CHECK or naive trigger reading other rows is not a portable concurrency guarantee. Existing [VM-28](../../../persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md) covers Hibernate mapping strategies and [VM-06/07](../../transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md) covers transaction correctness.

## 6. Identifier allocation, deferrable constraints and conflict timing

Sequence/identity values identify rows, not gap-free business numbers, creation order or commit order. The MariaDB 10.3 sequence article is historical: native sequences enable allocation before INSERT in suitable ORM configurations, unlike legacy table-based generation and common IDENTITY batching limitations. PostgreSQL17 and Oracle19c already support native sequences and identity. MariaDB-specific syntax, older Hibernate dialect classes and AUTO fallback are not portable configuration advice. Use existing tested [VM-11](../../../persistence/hibernate-performance/docs/VM-11-IDENTIFIERS.md), sequence increment/allocationSize agreement and explicit DB migration. Oracle sequence CACHE/ORDER and PG cache do not imply Hibernate allocation size or commit order. No new MariaDB execution.

Deferrable unique constraint allows an otherwise transient violation, e.g. swapping positions 1 and 2 in two statements:

~~~sql
-- PostgreSQL17 and Oracle19c
ALTER TABLE positions ADD CONSTRAINT uq_pos UNIQUE(position)
 DEFERRABLE INITIALLY IMMEDIATE;
-- begin an application-owned transaction
SET CONSTRAINTS uq_pos DEFERRED;
UPDATE positions SET position=2 WHERE id=1;
UPDATE positions SET position=1 WHERE id=2;
SET CONSTRAINTS uq_pos IMMEDIATE; -- validate before reporting success
-- commit
~~~

The PG test first proves immediate violation, then successful swap, then unresolved conflict failing commit and preserving committed positions. Deferral changes check timing, not final invariant. Immediate PG unique constraints can check each row, not just end of statement; choose explicit timing when needed. Deferrable constraints may use different physical indexes; don't inspect only uniqueness flag. PG ON CONFLICT cannot use a deferrable unique constraint as arbiter (test verifies SQLSTATE 55000). Use immediate unique identity for idempotent create. PG17 CHECK/NOT NULL cannot be deferred, while Oracle constraint support differs (Oracle supports deferred NOT NULL; consult exact constraint type). Deferred errors can appear during ORM flush or commit, outside a repository method. Translate specific errors at correct transaction boundary, not by catching and committing partial state. Oracle may raise ORA-02091 with underlying ORA-00001 at failed deferred commit. See [VM-24](VM-24-ATOMIC-UPSERT.md) and [transaction error semantics](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure).

## 7. Adding constraints to legacy tables safely

Case: legacy table already has amount=-5. Need amount>=0 for all records without pretending historical data was valid. PG17 CHECK/FK NOT VALID and Oracle19c ENABLE NOVALIDATE for applicable constraints enforce new constrained DML while deferring historical validation:

~~~sql
-- PG17
ALTER TABLE vm116_di_legacy ADD CONSTRAINT vm116_di_amount CHECK(amount>=0) NOT VALID;
-- new bad writes fail; old bad row remains
ALTER TABLE vm116_di_legacy VALIDATE CONSTRAINT vm116_di_amount;
-- fails while old data is invalid
-- repair through approved business backfill, then validate again

-- Oracle19c
ALTER TABLE vm116_di_legacy ADD CONSTRAINT vm116_di_amount CHECK(amount>=0) ENABLE NOVALIDATE;
-- repair/commit approved backfill, then:
ALTER TABLE vm116_di_legacy ENABLE VALIDATE CONSTRAINT vm116_di_amount;
~~~

PG test checks pg_constraint.convalidated before/after, rejects new invalid row, fails validation, repairs fixture value and validates. Oracle manual uses USER_CONSTRAINTS.STATUS/VALIDATED and expected errors. The test changes -5 to 0 only for synthetic data; never silently correct actual money or legal records. Inventory/reconcile violations, approve repair, use bounded transactions, validate, monitor locks and re-check. PG17 NOT VALID only for CHECK and FK (with specific partition restrictions), not a shortcut for all constraints. PG ADD CHECK may need ACCESS EXCLUSIVE briefly even without scan; VALIDATE uses SHARE UPDATE EXCLUSIVE, FK validation additional referenced-table lock. It is not zero-lock DDL. For unique constraints consider CREATE UNIQUE INDEX CONCURRENTLY then attach eligible existing index using constraint; concurrent index creation has its own restrictions, failure cleanup and migration transaction boundaries. Oracle enables/validates with different lock and optimizer rules; ENABLE NOVALIDATE is not DISABLE, and RELY can affect optimizer assumptions. Do not set RELY or disable enforcement as a substitute for clean data. Oracle DDL implicitly commits; separate migrations from business DML. [VM-25](VM-25-FLYWAY-MIGRATIONS.md).

## 8. Indexes and integrity are related but different

PK and UNIQUE usually create or use supporting indexes. PostgreSQL creates unique B-tree indexes for ordinary PK/UNIQUE, Oracle can reuse appropriate indexes and deferrable uniqueness may be enforced with nonunique indexes. Neither automatically creates a child FK index solely because FK exists. The original source comparing engines is still partially accessible (search excerpt, direct retrieval HTTP429); official DB docs and actual catalogs are primary evidence. FK check of existing parent benefits from referenced key. Index child referencing columns based on parent delete/update, joins, cascades, query predicates and concurrency. Unindexed FK can force child scans on parent changes; in Oracle it can also cause stronger child table locks in particular parent-key DML. Don't infer PG lock behavior from Oracle. Existing [VM-07 FK locking](VM-07-FOREIGN-KEY-LOCKING.md) covers locking details.

Composite FK (tenant_id,parent_id): a full B-tree with both columns in its leading key positions, in either order for equality on both, is a reasonable conservative candidate. The same index may not support all other filters/sort directions. INCLUDE(parent_id) is not a leading search key; a partial index is not general coverage for all tenants. Index (id,tenant_id,parent_id) with unrelated leading key is not equivalent to (tenant_id,parent_id) in PG17; an optimizer might use it under particular conditions, but don't count as full leading-key coverage. Association PK(team_id,member_id) can support team lookup; reverse member lookup may need another index. Avoid redundant indexes that cost storage, WAL/redo, update and vacuum work.

PG lab catalog query inspects pg_index.indnkeyatts, indkey, valid/ready, predicate and access method (fixture-specific attnums 2/3). It asserts two candidate indexes versus none initially and after INCLUDE/trailing/partial variants. This is metadata proof, not a plan/lock/latency test. For a production analyzer resolve FK column attnums from pg_constraint.conkey, index leading key expressions/operator families/validity and partial predicate suitability; don't hardcode column numbers. Oracle review USER_CONSTRAINTS, USER_CONS_COLUMNS, USER_INDEXES and USER_IND_COLUMNS for actual index status and column order (function-based/partitioned cases need extra metadata). Manual script prints metadata before/after explicit index. Use actual EXPLAIN / DBMS_XPLAN and workload evidence before adding/dropping indexes.

## 9. PostgreSQL17 ↔ Oracle19c quick reference

| Contract | PostgreSQL17 | Oracle19c |
| --- | --- | --- |
| Partial-null composite FK | MATCH SIMPLE default | ordinary FK |
| All-or-none composite FK | MATCH FULL | ordinary FK + CHECK |
| Optional reference selective clearing | ON DELETE SET NULL(column list) | clears all FK columns; separate optional pair or explicit DML |
| Parent-key update cascade | ON UPDATE CASCADE supported | no native equivalent |
| Conditional subtype rule | explicit CHECK/NOT NULL | explicit CHECK/NOT NULL |
| Deferred uniqueness | DEFERRABLE, SET CONSTRAINTS | DEFERRABLE, SET CONSTRAINTS |
| Online-style validation | NOT VALID (eligible CHECK/FK) → VALIDATE | ENABLE NOVALIDATE → ENABLE VALIDATE |
| Child FK index | explicit | explicit |
| Unique/FK/check/null errors | 23505/23503/23514/23502 | ORA-00001/02291/02292/02290/01400 |
| Catalog validation | pg_constraint, pg_index | USER_CONSTRAINTS, USER_INDEXES |

## 10. Decision contract / evidence

| Technique | Problem / use | When not / trade-off |
| --- | --- | --- |
| Shared PK or unique FK | at most one child | mandatory reverse participation needs more; separate ID if truly independent |
| Explicit composite null policy | prevent broken optional keys | intentional partial null with independently validated tenant |
| DB cascade | owned dependent rows | independent records/history; restrict or explicitly clear |
| Discriminator check / typed subtype FK | DB-level subtype correctness | JOINED total participation still needs separate invariant |
| Deferral | temporary reorder/cyclic references | immediate idempotency/UPSERT key; errors later at commit |
| Staged validation | legacy cleanup with new-write guard | not all constraints eligible; locks/repair/review |
| FK index review | joins and parent-key DML | unnecessary/redundant index costs, measure |

Run `mvn -pl database/sql-labs -Ppostgres-integration verify` (Docker). [Eight actual PG17 integration tests](../src/test/java/bg/hristomanov/education/sql/PostgresDataIntegrityIT.java) assert DB row state, SQLSTATEs and catalog status, including negative controls. CI must pass before calling tested. [Oracle manual SQL](../sql/oracle/vm116-modeling-integrity.sql), [exercises](../EXERCISES-MODELING-INTEGRITY.md), [NotebookLM](../NOTEBOOKLM-MODELING-INTEGRITY.md). No new ORM, Oracle, MariaDB or MySQL runtime proof; existing Hibernate mapping tests linked. No benchmark or inferred speedup.

## Sources reviewed 2026-12-01

- Vlad: [One-to-one table relationships, 2023-06-14](https://vladmihalcea.com/one-to-one-table-relationships/); [MySQL 8 custom CHECK constraints, 2019-07-03](https://vladmihalcea.com/mysql-custom-sql-check-constraints/); [MariaDB sequences, 2018-06-06](https://vladmihalcea.com/mariadb-10-3-database-sequences/). Accessible article sections inspected; historical vendor examples adapted to our PostgreSQL/Oracle contracts, not reproduced. [Default key indexing](https://vladmihalcea.com/default-database-key-indexing/) search excerpt available; direct re-open returned HTTP429, kept partial VM-SRC-053, no full review claim.
- [PG17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html), [CREATE TABLE](https://www.postgresql.org/docs/17/sql-createtable.html), [ALTER TABLE](https://www.postgresql.org/docs/17/sql-altertable.html), [INSERT](https://www.postgresql.org/docs/17/sql-insert.html), [pg_index](https://www.postgresql.org/docs/17/catalog-pg-index.html).
- [Oracle19c SQL constraints](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/constraint.html), [database application integrity](https://docs.oracle.com/en/database/oracle/oracle-database/19/adfns/data-integrity.html), [data integrity concepts](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-integrity.html). [Hibernate 7.4 user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) and existing linked project tests for ORM behavior, not a new ORM claim.
