# VM-14 — Static vs dynamic UPDATE and optimistic locking (P1)

> [VM-14 batching/bulk](VM-14-BATCH-BULK.md) · [VM-09 dirty checking](../../repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md) · [DB index](../../../database/README.md). Hibernate 7.4 examples: [MappingExamples](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [tests](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java).

## Production case
We modify a title on a profile with a large metadata payload. Dirty checking detects the change, but default Hibernate UPDATE often includes the mapped updatable columns even when unchanged. Repeatedly binding large values can waste CPU/bytes; changing SQL shape dynamically can also reduce statement cache reuse and batching.

Our static and dynamic entities share the same fields, including @Version. Representative SQL shape (not exact captured log):
```sql
-- default static
UPDATE audit_static_profile
SET large_payload=?, title=?, version=?
WHERE id=? AND version=?;
-- @DynamicUpdate (only title changed)
UPDATE audit_dynamic_profile
SET title=?, version=?
WHERE id=? AND version=?;
```

```mermaid
flowchart TD
  C["Managed entity change"] --> D["Dirty check"]
  D --> S["Static SQL: mapped updatable columns"]
  D --> Y["Dynamic SQL: dirty columns"]
  S --> V["Version predicate and row count"]
  Y --> V
```

Dynamic SQL is still parameterized. @DynamicUpdate does not implement optimistic locking, authorize patch fields, or turn detached merge into safe PATCH. Retain @Version/conditional update for concurrent modifications. Read-modify-write invariants spanning rows require [transaction strategy](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). A stale writer updating a different column is still stale under version-based optimistic locking; don't bypass version because SQL updates fewer columns.

| Technique | When | When NOT / trade-off |
| --- | --- | --- |
| Default static update | narrow entities, repeated similar writes, stable statement shape | large rarely changed values; extra bindings |
| @DynamicUpdate | measured sparse updates on wide entities, large JSON/LOB or expensive mapped values | many dirty-column combinations may hurt SQL shape reuse/batching; runtime generation overhead |
| Targeted JPQL/SQL update | known operation, atomic counter/version rule, no entity graph needed | bypasses managed-state synchronization/listeners as applicable; explicitly refresh/clear/cache and version strategy |
| Split cold attributes into separate table | independent lifecycle/access pattern and high payload overhead | extra join/mapping/transaction complexity |

@DynamicInsert is the analogous insert-column selection feature (not tested in this block). Omitted null-valued column can let a DB default apply; explicit SQL NULL and omitted column are not equivalent. Prefer explicit domain initialization or [@Generated](VM-22-CALCULATED-AND-READ-MODELS.md) when database owns generated value. Don't assume @DynamicInsert refreshes a default in Java.

## Database specifics (PG17 / Oracle19c)

Hibernate controls SET list on both. PG MVCC creates a new tuple; HOT eligibility depends on actual indexed values and page space (see [VM-04](../../../database/sql-labs/docs/VM-04-ADVANCED-INDEXES-HOT.md)), not a guarantee from @DynamicUpdate. An unchanged value in SET is not proof every index entry is physically rewritten. Oracle uses undo/redo and different block/index mechanics (PCTFREE, row growth); no direct HOT equivalent. Oracle 19c JSON storage typically VARCHAR2/CLOB/BLOB + IS JSON; PG jsonb is different; driver LOB/JSON bindings and partial JSON update syntax are vendor-specific. Omitting unchanged large values may help, but actual IO, redo/WAL, parse count and batch grouping must be measured independently. Statement/column-sensitive triggers may observe different SET lists. No benchmark or universal faster claim.

[Manual Oracle SQL example](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) checks version predicate and untouched payload with explicit SQL (not ORM validation). [PG/Oracle persistence guide](../POSTGRESQL-ORACLE-PERSISTENCE.md#jdbc).

## Evidence and exercise

[MappingAuditContract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) dynamicUpdateOmitsUnchangedPayloadButRetainsVersionPredicate captures actual Hibernate SQL, checks that static update includes payload and dynamic excludes it, verifies version increment and actual values. dynamicUpdateDoesNotReplaceOptimisticLocking reads from two sessions, commits winner and expects stale writer failure. These run on H2 and PG17 after CI; no Oracle runtime evidence.

Exercise: update two different column subsets in repeated batches; inspect SQL shape count, batch executions and database plans/IO with comparable fixtures. Compare against targeted DML. Keep version/concurrency test mandatory.

Sources: [Vlad — DynamicUpdate](https://vladmihalcea.com/how-to-update-only-a-subset-of-entity-attributes-using-jpa-and-hibernate/) (2016), [Vlad — DynamicUpdate for JSON](https://vladmihalcea.com/hibernate-dynamic-update-json-properties/), [Hibernate 7.4 user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [Oracle JSON storage](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/overview-of-storage-and-management-of-JSON-data.html), [PG HOT](https://www.postgresql.org/docs/17/storage-hot.html). Our payload is plain bounded text, not a JSON benchmark.

## Versionless optimistic locking

[ALL срещу DIRTY и опасностите при detached merge](VM-07-VERSIONLESS-LOCKING-AND-RETRY.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.

## Large JSON attribute as a concrete dynamic-update case

[VM-22/23 Advanced JSON](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) demonstrates typed record/list JSON mapping, @Version and @DynamicUpdate SQL with unchanged versus replaced payload on PG17. Dynamic update is not a JSON patch or in-place physical update guarantee. Oracle19c manual-only.

## AJ2 — ROWID is a physical locator, not a business key

The [2017 Oracle row-update article](https://vladmihalcea.com/the-fastest-way-to-update-a-table-row-when-using-hibernate-and-oracle/) compares a primary-key index access path with a ROWID locator. Direct article content retry unavailable; substantive original indexed SQL/plan discussion inspected. In Hibernate 7.4 [@RowId](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/RowId.html) requests a row locator when supported; the dialect determines an implicit pseudocolumn name, and unsupported dialects fall back to the primary key. Do not treat the article's historical UPDATE-only behavior as current CRUD semantics. Keep the actual @Id and optimistic version checks; a physical locator is not a durable identity or authorization boundary.

Oracle19c ROWID can change or be reused after row movement/delete/reinsert; PG17 ctid identifies a physical row version and changes on UPDATE or table rewrite. Neither is a stable API cursor, business ID, or substitute for a PK. Do not port Oracle ROWID SQL to PostgreSQL by simply renaming the token. If considering a provider-supported locator optimization, test actual SQL, row movement and version conflict behavior on the target version; compare actual row-source plans and representative write workload. [Oracle19c ROWID](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/ROWID-Pseudocolumn.html) · [PG17 system columns](https://www.postgresql.org/docs/17/ddl-system-columns.html). Concept/manual only; no new @RowId mapping, Oracle/PG locator runtime or speed claim.
