# AGW-05 · Neo4j / Cypher / Java Driver

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 00:45–01:45, 18:12–20:00 и 25:00–37:00. Neo4j property graph: node labels, relationships with direction/type, properties. Cypher описва pattern и връща matching rows. Използваме Neo4j Community 5.26.34 LTS, Cypher 5 и Java driver 5.28.15, Java 25. Това са фиксирани версии, не latest claim; проверени release notes на 04.12.2026.

[Graph adapter](lab/src/main/java/bg/hristomanov/education/governed/Neo4jExposureStore.java) с driver/session/managed read transaction, explicit database и 5-second transaction timeout. Parametrize values, не concatenate untrusted Cypher. Graph reader проверява cardinality, enum source contracts, dependency membership и revision, след това Java compiler проверява acyclic topology. DB uniqueness constraints предпазват от duplicate key, но не гарантират всички задължителни свойства/edge types/cardinality. Учебният admin credential е synthetic в disposable Testcontainers database; production least privilege е отделна задача.

```cypher
MATCH p=(s:AGWStep {key:$key})-[:DEPENDS_ON*1..4]->(d:AGWStep)
RETURN DISTINCT d.id AS id ORDER BY id
```

Тази fixture заявка връща incidents и services за security step. Ограниченията на path length са важни за разхода. Production query трябва да scope-ва tenant/revision по целия path, не само anchor. Reader за workflow използва директни edges и валидира membership; bounded traversal е отделна controlled демонстрация.

[Neo4jGovernedWorkflowIT](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java): 8 сценария върху истински server/Bolt/Cypher — graph load, fixed source order, fifth dimension, path traversal, cross-revision links, scoped evidence, uniqueness/rollback, trajectory provenance. Transaction callbacks могат да се повторят от driver при transient error; не изпълнявай външни side effects вътре. Explicit rollback проверява, че незавършен запис не остава в базата. Всички fixture записи са локални; не използваме Aura.

## Neo4j vs PostgreSQL vs Oracle

| Аспект | Neo4j 5.26 Community | PostgreSQL | Oracle |
| --- | --- | --- | --- |
| Model | Nodes/relationships/properties | Tables + FK edges | Tables + FK edges |
| Traversal | Cypher patterns | WITH RECURSIVE, cycle/visited guard | CONNECT BY NOCYCLE или recursive subquery factoring + CYCLE |
| Integrity | Unique key, app/cardinality validation | PK/FK/unique/check | PK/FK/unique/check; engine-specific NULL/DDL |
| Transactions | Driver session, read/write tx, read-committed; explicit rollback | MVCC, read committed default; stronger isolation as needed | Read committed statement consistency; transaction semantics differ |
| Best fit | Relationship-heavy evolving graph | Existing relational system, joins/aggregates | Existing Oracle business data and hierarchy |

Примерен relational model: WORKFLOW(tenant,id,revision), STEP(tenant,workflow_id,revision,id), EDGE(tenant,workflow_id,revision,from_id,to_id) с composite FK към двете STEP страни. Recursive CTE трябва да scope-ва tenant/revision при всяка стъпка и да ограничава цикли. Oracle CONNECT BY използва PRIOR и NOCYCLE; не копирай PostgreSQL syntax. Сравнявай по realistic data/selectivity, execution plans, update/transaction cost и operational ownership; не твърдим, че graph DB винаги е по-бърза. SQL вариантите са design-only, не нови PG/Oracle runtime тестове.

[Official Java transactions](https://neo4j.com/docs/java-manual/current/transactions/), [Cypher manual](https://neo4j.com/docs/cypher-manual/5/), [constraints](https://neo4j.com/docs/cypher-manual/5/constraints/), [version guide](https://neo4j.com/docs/upgrade-migration-guide/current/), [PostgreSQL recursive queries](https://www.postgresql.org/docs/current/queries-with.html), [Oracle hierarchical queries](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Hierarchical-Queries.html).
