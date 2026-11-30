# VM-27 — Soft delete, uniqueness, lifecycle and audit (P1)

> [VM-27 auditing](VM-27-AUDITING-CDC.md) · [VM-10 associations](VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) · [DB index](../../../database/README.md). [Model](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [test contract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java).

## Production case
An asset is retired, but invoices reference it and history must remain. Calling remove() should hide the active record without physically deleting history. A plain boolean field plus WHERE deleted=false in one repository is easy to forget in other reads; soft delete is not an authorization boundary.

```java
@SoftDelete(columnName = "deleted_flag",
            converter = NumericBooleanConverter.class)
```

Hibernate introduced @SoftDelete in 6.4; in 7.4 the default DELETED strategy treats true as deleted, NumericBooleanConverter maps false/true to 0/1. ACTIVE reverses indicator interpretation, TIMESTAMP records deletion time (not combined with Boolean converter). Use one explicit convention. ORM remove emits an UPDATE; ORM lookup/query filters retired rows. Native SQL and external systems do not automatically apply filter. Physical FK still points at retained row; ordinary UNIQUE still reserves code. No restore/purge API is implied. DB history, audit actor/time, retention/legal erasure, authorization, CDC and referential policy are separate decisions.

Associations: a non-null FK may point to a logically retired parent. Decide what active child means; restrict retirement, explicitly retire dependent rows, or read a separate history view. Do not copy old association workaround as universal; check actual Hibernate version and SQL. Hibernate supports soft-delete mapping on collection table rows (@ElementCollection / @ManyToMany); @OneToMany association annotation itself is unsupported, entity may be soft-deletable. Cascade/remove, orphanRemoval and optimistic version behavior must be independently tested for domain model. Our fixture deliberately has no association or @Version. If retirement must participate in optimistic locking, design explicit state transition with @Version or verify actual generated version predicate and stale writer behavior; do not assume hidden flag alone guarantees concurrency. Historical custom @SQLDelete with version predicate and filtering is separate, not code copied from Hibernate 5.

| Design | When | Avoid / cost |
| --- | --- | --- |
| Hibernate @SoftDelete | normal ORM queries must hide rows, retained history | native queries, restore/admin access, association/unique semantics require explicit policy |
| Domain status + explicit queries/transition | retirement is real business workflow, versioned state/restore | query discipline required; clearer state model |
| Archive + hard delete | retention/legal policy permits separate history | archive consistency and FK changes |
| Envers/audit + hard delete | change history required but no retained active row | audit retention and privacy; entity history ≠ access control |

## Database specifics — PG17 and Oracle19c

If code must never be reused, keep ordinary NOT NULL UNIQUE. Both engines enforce it even for soft-deleted physical rows. If requirements explicitly permit reuse after retirement, change constraint design, not just ORM flag. PostgreSQL partial unique index vs Oracle function-based unique B-tree excluding all-null keys:

```sql
-- Alternative schema only: remove unconditional UNIQUE through reviewed migration.
-- PG17
CREATE UNIQUE INDEX ux_live_asset ON asset(asset_code) WHERE deleted_flag=0;
-- Oracle19c
CREATE UNIQUE INDEX ux_live_asset ON asset(
  CASE WHEN deleted_flag=0 THEN asset_code ELSE NULL END);
```

Use NOT NULL code, flag in (0,1); Oracle empty string becomes NULL. These indexes enforce active-only uniqueness, not audit/history or referential correctness. Restore may conflict with a new active code; explicit conflict resolution. Preserve FK pointing to stable surrogate ID, not reusable code. Oracle SQL19c has no general SQL BOOLEAN column; numeric converter is useful with explicit schema. PG supports boolean or numeric flag. Check actual schema/index migrations, rollback and error classification separately. [Index comparison](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#indexes). [Oracle manual script](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) tests both ordinary and conditional uniqueness in separate tables, not Oracle Hibernate execution.

## Evidence
[MappingAuditContract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) softDeleteHidesEntityButRetainsPhysicalRowAndUniqueKey captures UPDATE not DELETE, native JDBC row and flag, fresh ORM find/HQL exclusion, duplicate code failure. H2 and PG17 intended CI evidence. No claim of cascade, restore, purge or stale-writer protection for this fixture.

Sources: [Vlad — Hibernate @SoftDelete](https://vladmihalcea.com/hibernate-softdelete-annotation/), [Vlad — soft delete with version property](https://vladmihalcea.com/soft-delete-jpa-version/), [Hibernate 7.4 SoftDelete](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/SoftDelete.html), [PG partial indexes](https://www.postgresql.org/docs/17/indexes-partial.html), [Oracle CREATE INDEX](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-INDEX.html).
