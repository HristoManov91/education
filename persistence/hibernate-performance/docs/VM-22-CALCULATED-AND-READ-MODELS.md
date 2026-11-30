# VM-22 — @Formula, @Generated and immutable @Subselect read models (P1)

> [VM-22 advanced types](VM-22-ADVANCED-TYPES.md) · [VM-13 DTO](VM-13-DTO-PAGINATION.md) · [VM-23 native SQL](../../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md). [MappingExamples](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [test contract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java). Hibernate-specific features; database SQL is not automatically portable.

## Production case
A pricing row contains quantity and unit_price. The application needs a computed amount for reports, a database-owned initial state, and a read-only projection of the row. Duplicating computed totals in writable fields can leave inconsistent state. A read model does not require the same lifecycle as write entity.

```mermaid
flowchart TD
  W["PriceLine: quantity, price"] --> T["audit_price_line"]
  T --> F["@Formula: expression on SELECT"]
  T --> G["DB default + @Generated: read back on insert"]
  T --> R["@Subselect + @Immutable: read projection"]
```

### 1. @Formula — calculation when reading
```java
@Formula("quantity * unit_price")
private BigDecimal total;
```
Hibernate reads an SQL expression rather than mapped writable column. SQL is native; column names and types must match actual schema. Formula doesn't recompute every time Java changes a field; flush and refresh/new load to see DB-derived value. Avoid heavy per-row correlated formulas or non-deterministic expressions without measured plan/cache policy. Prefer Java getter for pure in-memory deterministic calculation or explicit DTO projection for a specific query. Use generated DB column when indexed/stored/generated semantics are required.

### 2. @Generated — database owns value
```java
@Generated
@ColumnDefault("'NEW'")
@Column(name = "db_state", updatable = false, nullable = false)
private String dbState;
```
This fixture uses Hibernate-generated schema in isolated lab; production migration must actually define default. @Generated defaults to insert event in current API, Hibernate retrieves generated value after insert. For insert/update events use @Generated(event={EventType.INSERT, EventType.UPDATE}) only when generation really happens then. Older GenerationTime.ALWAYS syntax in source article is historical. @GeneratedColumn is appropriate for generated-always DB columns. Retrieval may use returning/generated keys or follow-up SELECT depending on dialect/driver. Don't expect identical SQL count on Oracle/PG. No claim of automatic synchronization for external writes.

### 3. @Subselect + @Immutable + @Synchronize
```java
@Entity
@Immutable
@Subselect("select id, quantity * unit_price as total from audit_price_line")
@Synchronize("audit_price_line")
class LineView { /* stable unique @Id + read attributes */ }
```
A Hibernate read entity maps native SQL instead of ordinary table. Stable unique ID required; duplicate result IDs break identity semantics. @Synchronize registers query space for auto flush in stateful session; it does not refresh already-loaded view objects or make two mapped representations coherent under all schedules. Prefer separate read boundary/DTO or StatelessSession where appropriate; explicitly refresh/clear after write before relying on previously loaded views. @Immutable ignores entity dirty writes; it does not make Java fields immutable, prevent native SQL/DDL or replace database read-only grants. A DB view mapped with @Table and reviewed migration is a simpler alternative if multiple consumers need it.

| Technique | When | When NOT / cost |
| --- | --- | --- |
| @Formula | SQL-derived scalar on read | costly per-row expression or portable Java calculation suffices; extra SELECT work |
| @Generated | database default/trigger owns stored value | domain owns value; retrieval SQL/driver overhead |
| Generated column | DB-owned expression with schema-level contract | dialect-specific restrictions, migration/index/write cost |
| @Subselect + @Immutable | legacy read-only model needing entity API | DTO simpler; aliasing, native SQL and ID/query space maintenance |
| Database view | shared reporting contract for multiple consumers | schema ownership/permissions/refresh lifecycle; materialized view is different |

## PostgreSQL 17 ↔ Oracle 19c

Arithmetic expression in fixture and literal default work on both, but SQL result types (numeric/NUMBER), rounding, NULL and time semantics must be checked. PG stored generated column in 17 vs Oracle virtual column syntax/semantics; do not copy PG GENERATED ALWAYS AS (...) STORED into Oracle19c. Both can define default values and views; function syntax differs (PG date_part/age vs Oracle date arithmetic/months_between, not equivalent for all boundaries). Formula/subselect are native SQL strings; use portable expressions or dialect-specific overrides only where justified. Oracle RETURNING INTO/JDBC retrieval differs from PG RETURNING; assert hydrated values not identical statement count. DDL commits implicitly on Oracle; use reviewed migration. [SQL types](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types) · [manual Oracle SQL arithmetic/default/view](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql).

## Evidence
[MappingAuditContract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) databaseGeneratedDefaultIsReadBackAndFormulaIsCalculatedOnLoad checks default hydration, computed total and refresh after quantity change. synchronizedSubselectAutoFlushesButImmutableIsNotJavaImmutability tests actual auto-flush before HQL projection, attempted in-memory mutation ignored by ORM and fresh persisted total unchanged. H2 and PG17 intended CI. Does not prove arbitrary native expressions or Oracle generated value retrieval.

Sources: [Vlad @Formula](https://vladmihalcea.com/how-to-map-calculated-properties-with-jpa-and-hibernate-formula-annotation/), [Vlad @Generated](https://vladmihalcea.com/how-to-map-calculated-properties-with-hibernate-generated-annotation/), [Vlad View/Subselect](https://vladmihalcea.com/map-jpa-entity-to-view-or-sql-query-with-hibernate/). Modern APIs and synchronization caveat: [Generated](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/Generated.html), [Subselect](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/Subselect.html), [Synchronize](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/Synchronize.html). [PG generated columns](https://www.postgresql.org/docs/17/ddl-generated-columns.html), [Oracle CREATE TABLE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CREATE-TABLE.html).
