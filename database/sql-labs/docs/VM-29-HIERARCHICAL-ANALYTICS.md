# VM-29 — Recursive hierarchical SQL, cycle detection и window ranking

### Бърза справка: PostgreSQL и Oracle

PG WITH RECURSIVE и array path vs Oracle recursive subquery factoring без RECURSIVE, CONNECT BY NOCYCLE и CYCLE. И двете имат window analytics; cycle/path semantics и ORDER BY са отделен contract. Не копирай PostgreSQL array/path syntax в Oracle.

[Подробно сравнение, примери и доказателства](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#relational) · [Индекс по DB теми](../../README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Реален казус

Справка за organisational tree изпълнява Java рекурсия и прави N+1 отделни SQL заявки за всяко дете. При циклични manager записи traversal може да зацикли, а `LIMIT` върху JOIN връща разкъсана йерархия.

Друг endpoint иска top scorer по team; ако има равенство, `MAX(score)` не определя един човек.

## Bad → Good

**Bad:** за всяко node `SELECT children WHERE parent_id=?`, после recursive Java fetch, без cycle guard или max depth. **Good:** PostgreSQL recursive CTE с вързан `rootId` и `maximumDepth`, натрупан масив от visited IDs и `NOT child.id = ANY(visited)`.

[PostgresHierarchyReader.java](../src/main/java/bg/hristomanov/education/sql/PostgresHierarchyReader.java) връща само `(id, depth)`, не целия граф или ORM entities. Client не конкатенира ID в SQL. Алгоритъмът има explicit depth boundary, но **не е универсален graph traversal** за много родителски връзки; целта е parent/child tree с възможен лош цикъл.

Window functions:
- `ROW_NUMBER() OVER (PARTITION BY team ORDER BY score DESC, worker_id)` връща един deterministic winner.
- `RANK() OVER (PARTITION BY team ORDER BY score DESC)` дава **двама победители на първо място** при равни points.

## README → код и проверки

- [Java JDBC recursive reader](../src/main/java/bg/hristomanov/education/sql/PostgresHierarchyReader.java)
- [PostgresHierarchyAnalyticsIT](../src/test/java/bg/hristomanov/education/sql/PostgresHierarchyAnalyticsIT.java), 3 реални PostgreSQL tests:
  1. От root 1 виждаме nodes 1/2/4/3 в depth order; bound 1 връща първите 3.
  2. Изкуствен цикъл root→leaf е валиден FK state, но резултатът остава finite/без повторен root.
  3. `RANK` отчита двамата с equal score, `ROW_NUMBER` избира един по worker ID.
- [VM-03](VM-03-CTE-WINDOWS.md) е основният урок, който този разширява — няма отделен дублиращ Maven модул.

## Decision contract

| Въпрос | Решение |
|---|---|
| Проблем | N+1 recursion, цикли, недетерминистичен top-N |
| Кога | Йерархични SQL read models и grouped ranking |
| Кога НЕ | Силен cyclic graph с множество edges/paths без ясна business traversal policy |
| Печалба | Един SQL round-trip, bounded traversal, deterministic rank |
| Загуба | DB-specific array syntax, recursive memory/CPU и сложни plans |
| По-проста алтернатива | Fixed-level self-joins или materialized path, ако workload го оправдава |
| Доказателство | [PostgreSQL IT](../src/test/java/bg/hristomanov/education/sql/PostgresHierarchyAnalyticsIT.java) |

## Oracle сравнение

Oracle 19c предлага recursive subquery factoring без keyword `RECURSIVE` и `CONNECT BY NOCYCLE`; `CYCLE` има различна SQL форма. Нашият PostgreSQL array path не може да се копира директно. [Oracle manual example](../sql/oracle/vm29-hierarchy.sql) е за ръчна проверка в отделна схема; **няма Oracle CI**.

`mvn -pl database/sql-labs -Ppostgres-integration verify`

## Оригинални източници

- [Vlad — SQL recursive CTE](https://vladmihalcea.com/sql-recursive-with-cte/)
- [Vlad — Window functions](https://vladmihalcea.com/why-you-should-definitely-learn-sql-window-functions/)
- [PostgreSQL 17 WITH/recursive queries](https://www.postgresql.org/docs/17/queries-with.html)
- [Oracle 19c Hierarchical Queries](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Hierarchical-Queries.html)

## Recursive HQL and depth limits

[Практическо надграждане](../../../persistence/hibernate-performance/docs/VM-17-ADVANCED-HQL-JPQL.md) — current Hibernate 7.4 / Jakarta Persistence 3.2, actual H2/PG17 contracts and Oracle19c comparison where applicable. Oracle runtime manual-only.

## AH2b — ограничен ORM graph срещу recursive read model

[Fetching recursive associations (2024)](https://vladmihalcea.com/recursive-associations-jpa-hibernate/) compares fixed-depth fetch joins and dynamic ancestor retrieval using native SQL. A fixed depth can use explicit joins or nested subgraphs; an unbounded hierarchy is not an entity graph specification. A self-referencing FK does not prevent cycles. For unknown depth use recursive query with root and scope parameters, explicit cycle/depth limits, deterministic path/order and an immutable DTO; avoid partially populated managed collections and merge. Existing PG recursive JDBC and HQL depth/cycle exercises linked above are reused; the original article's lateral ancestor DTO fixture is not reproduced. Oracle19c uses recursive subquery factoring or CONNECT BY NOCYCLE; verify upward versus downward direction and scope at every step. No new Oracle execution. See [VM-12 nested graphs](../../../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md).
