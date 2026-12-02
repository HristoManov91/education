# VM-23 — Native SQL, functions, procedures и безопасно result mapping

### Бърза справка: PostgreSQL и Oracle

PG SQL/PLpgSQL function/table return и Oracle PL/SQL procedure/package/SYS_REFCURSOR имат различни call contracts. Oracle CallableStatement с OracleTypes.CURSOR и ResultSet е пример за vendor-specific API; close и statement/connection lifecycle са задължителни. Package state може да остане във физическа pooled сесия. Не COMMIT-вай в routine, която трябва да участва в caller business TX.

[Подробно сравнение, примери и доказателства](../../../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#routines) · [Индекс по DB теми](../../README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Production казус

JPA Criteria/QueryDSL са удобни за бизнес филтри, но отчетът използва PostgreSQL-specific JSON/array operators и database function. Разработчикът започва да изгражда SQL чрез string concatenation, загубва tenant isolation и разчита на column order без проверка на types.

## Mental model

- **JPQL/Criteria** описват entity model и Hibernate генерира SQL.
- **Native SQL** изразява dialect features директно. Hibernate/JDBC не правят автоматична portability.
- **SQL function** връща scalar или result set, обичайно се използва във `SELECT`.
- **Stored procedure** има отделен invocation, transaction и parameter contract (`CALL` / `CallableStatement`, DB-specific).
- **Result mapping** е изрична отговорност на application слоя: JDBC types и `NULL` обработка, а не unchecked cast.

## Bad → good

**Bad:** `"SELECT * FROM invoice WHERE tenant_id=" + tenantId`, `SELECT *` със positional assumptions, и „безопасно е, защото id е число“. При dynamic SQL стойностите са параметри, identifier-и за таблици/колони се allowlist-ват, а бизнес constraints важат и при native writes.

**Good:** JDBC `PreparedStatement` със `tenant_id = ?`, explicit selected columns, `OffsetDateTime` за PostgreSQL `TIMESTAMPTZ`, record DTO и проверка, че резултатът не пресича tenant boundary.

В [PostgresNativeSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresNativeSqlIT.java) имаме `vm23_invoice` със `CHECK(amount >= 0)` и typed SQL function `vm23_invoice_count(p_tenant BIGINT)`. Тестовете доказват:
- свързването на bind parameter и record mapping връща **само tenant 10** и два реда;
- function с bind `20` връща 1;
- PostgreSQL `int[] @>` array containment;
- negative native INSERT с отрицателна сума получава `SQLSTATE 23514`.

Тези доказателства са за **PostgreSQL 17**, не Oracle 19c. Oracle може да използва `CallableStatement`/PLSQL, `SYS_REFCURSOR` и различни types. SQL `SELECT function(?)` в този lab не е доказателство за portable JDBC stored procedure `CALL`.

## Decision contract

| Въпрос | Избор |
|---|---|
| Проблем | ORM abstraction не представя добре DB-specific query/report/function |
| Кога | Complex analytics, vendor SQL features, добре дефинирани stored logic |
| Кога НЕ | Прост `findById`, CRUD, където JPQL/Specifications са по-четими |
| Печалба | Full DB feature access и точен SQL shape |
| Загуба | Dialect lock-in, ръчен DTO mapping, миграции и safety review |
| Алтернатива | JPQL projection, QueryDSL или database view + read-only entity |
| Доказателство | [JDBC + PostgreSQL тестове](../src/test/java/bg/hristomanov/education/sql/PostgresNativeSqlIT.java) |

## Проверка на production use case

Дефинирай input/output schema, privileges (function execution), SQL injection surface, transaction scope, retries, cursor lifecycle, DB query plan, error SQLSTATE и versioned migration на function. Не скривай business-critical stored logic в production, ако никой не version-control-ва deployment-а ѝ.

## Оригинални източници

- [Vlad SQL tutorials](https://vladmihalcea.com/tutorials/sql/)
- [PostgreSQL functions](https://www.postgresql.org/docs/17/sql-createfunction.html)
- [JDBC CallableStatement](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/CallableStatement.html)
- [Hibernate 7.4 native SQL](https://docs.hibernate.org/orm/7.4/userguide/html_single/#sql)

`mvn -pl database/sql-labs -Ppostgres-integration verify`

## Native constructor mappings and nested DTOs

[Практическо надграждане](../../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.

## Практическо надграждане — Stored Procedures, Functions & JDBC

[VM-23 routine contracts](VM-23-STORED-ROUTINES-JDBC.md): PG17 CALL vs functions, Oracle19c package/REF CURSOR/IN OUT, CallableStatement lifetime, transaction ownership, Hibernate flush/refresh and cache checkpoint failure. PG17 runtime tests; Oracle manual-only.

## SQL/JSON and relational reporting

[Advanced JSON](VM-22-23-ADVANCED-JSON.md) — PG17 and Oracle19c JSON_VALUE/QUERY/EXISTS/TABLE, lateral extraction, ordinality, empty children, bound values/fixed path, indexed scalar and typed error policy. Actual PG tests and Oracle manual SQL.

## Native bulk transfer and typed staging

[VM-14/23/24/25](VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) covers PG17 client CopyManager import/export, CSV null/empty/quoting, conversion vs constraint error, Oracle19c standard JDBC batch, SQL*Loader and PL/SQL FORALL. No arbitrary SQL/path concatenation or Oracle runtime claim.

## AI1b — Native SQL namespace, parameter and result contracts

### Default schema is not connection search path

Hibernate default_schema qualifies mapped table references generated for HQL; a literal native table name is resolved by the database connection. Hibernate-specific {h-schema}, {h-catalog}, {h-domain} placeholders refer to configured global namespace components (not bind parameters). [Original article](https://vladmihalcea.com/how-to-resolve-the-hibernate-global-database-schema-and-catalog-for-native-sql-queries/).

```java
var title = session.createNativeQuery(
    "select slug from {h-schema}qa_hit where id=:id", String.class)
    .setParameter("id", 1L).getSingleResult();
```

The PG17 test creates a dedicated schema and one same-named table in the existing disposable container, with the same ID as a public-schema row but a different slug. An isolated SessionFactory has default_schema=qa_native_scope, no automatic DDL and no shared L2 cache; the connection's transaction-local search_path is explicitly public. HQL and {h-schema} must return the qualified row; unqualified native SQL returns the public row. Cleanup drops only the dedicated table and schema. h-catalog/h-domain are documented concepts, not separately executed. These placeholders are for trusted configuration, not arbitrary tenant names; database permissions and scoped predicates remain necessary.

PostgreSQL17 has databases containing schemas and search_path; a connection ordinarily accesses one database. Oracle19c schema corresponds to an owner/user, object names resolve through current schema and synonyms, and changing CURRENT_SCHEMA does not grant privileges. Do not translate a PostgreSQL catalog into an Oracle database link or copy CREATE SCHEMA syntax; choose a pre-provisioned disposable owner and required grants. Manually compare owner-qualified vs unqualified reads and capture generated Hibernate SQL. [PG schemas](https://www.postgresql.org/docs/17/ddl-schemas.html) · [Oracle resolution](https://docs.oracle.com/en/database/oracle/oracle-database/19/admin/managing-schema-objects.html). No Oracle runtime.

### Explicit types: JDBC binding and SQL casting solve different problems

The historical [PostgreSQL double-colon article (2017)](https://vladmihalcea.com/how-do-solve-the-postgresql-cast-operator-issue-with-jpa-and-hibernate/) describes the collision between a named parameter and :: syntax in old Hibernate. Prefer CAST(:value AS date) rather than relying on parser escaping, especially in shared code. We do not assert that every current parser rejects ::.

```java
var date = session.createNativeQuery("select cast(:dateText as date)", LocalDate.class)
    .setParameter("dateText", "2026-02-28").getSingleResult();
var type = session.createNativeQuery("select cast(pg_typeof(:probe) as text)", String.class)
    .setParameter("probe", new TypedParameterValue<>(StandardBasicTypes.INTEGER, null))
    .getSingleResult();
```

The PG-only test expects a LocalDate, invalid date text with SQLSTATE 22007 followed by rollback/fresh work, and database-observed integer type for typed NULL. This is a simple modern typed-binding adaptation, not a recreation of the old custom array type. For ordinary date input prefer validated Java LocalDate rather than locale-dependent text conversion. Oracle DATE includes time to seconds; use typed parameters or explicit TO_DATE(text,'YYYY-MM-DD') where text conversion is required; consider NLS, time zone and null/empty-string policy. Oracle has no pg_typeof, and Oracle19c scalar SELECT generally needs FROM dual. Compare explicit JDBC bind type, returned Java type and error policy; [Oracle CAST](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CAST.html).

The [2018 custom type article](https://vladmihalcea.com/bind-custom-hibernate-parameter-type-jpa-query/) uses Hibernate 5 @TypeDef, third-party IntArrayType and explicit parameter binding. Current Hibernate 7.4 [TypedParameterValue](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/TypedParameterValue.html) and setParameter overloads accept an explicit bindable type where inference is insufficient. SQL CAST controls the DB expression type, not Java serialization; native SQL does not infer a column mapping from arbitrary SQL text. See [VM-22/17](../../../persistence/hibernate-performance/docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) for existing real PG JSONB/ARRAY and enum bindings. No new custom type or Hypersistence library.

### Native query result selection

Use typed scalar/record/entity selection or an explicit @SqlResultSetMapping depending on the output; createNativeMutationQuery for native DML. Native entity results are managed, and partial entity selects are not generally valid entity mappings. Use a DTO if the report needs a subset. Declare stable aliases and query spaces where needed; reuse AH1 flush/refresh and bulk DML contracts. [Current QueryProducer](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/QueryProducer.html) · [NativeQuery](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/NativeQuery.html). [PG tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java), new methods await CI.
