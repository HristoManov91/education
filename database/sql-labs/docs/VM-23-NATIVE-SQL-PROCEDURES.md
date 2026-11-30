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
