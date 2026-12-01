# VM-31 · Table partitioning and pruning (P1)

### Бърза справка: PostgreSQL и Oracle

PG17 RANGE bounds се задават FROM/TO и partitioned unique constraint трябва да включва partition key. Oracle 19c VALUES LESS THAN, interval, local/global indexes и глобална uniqueness имат различен design/maintenance contract. Oracle DDL implicit commit, PSTART/PSTOP, privileges/edition/licensing изискват проверка. Не приемай PG partition integration tests за Oracle evidence.

[Подробно сравнение, примери и доказателства](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#partition) · [Индекс по DB теми](../../README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Production case
История на vehicle events расте с милиони редове месечно. Най-честите справки имат date window, а retention премахва цели месеци. Single heap with index може да остане достатъчен, но големи retention DELETE операции създават много dead tuples и maintenance. Искаме физическо разделение с един logical table.

```mermaid
flowchart TD
  Q["INSERT / SELECT measurements"] --> R["Partitioned parent: RANGE(day)"]
  R --> J["January: [Jan 1, Feb 1)"]
  R --> F["February: [Feb 1, Mar 1)"]
  R --> X["Outside bounds: error unless default"]
```

```sql
CREATE TABLE measurements(
  id bigint, day date NOT NULL, PRIMARY KEY(id,day)
) PARTITION BY RANGE(day);
CREATE TABLE measurements_jan PARTITION OF measurements
FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');
CREATE TABLE measurements_feb PARTITION OF measurements
FOR VALUES FROM ('2026-02-01') TO ('2026-03-01');
SELECT id FROM measurements
WHERE day >= DATE '2026-02-01' AND day < DATE '2026-03-01';
```

RANGE bounds lower inclusive/upper exclusive; LIST for discrete categories, HASH for distribution across buckets. Partitioning within a PostgreSQL database ≠ sharding across independent servers. Partition pruning excludes partitions using partition bounds; doesn't need index, though each relevant partition may benefit from one. Direct key filters and compatible types help, functions/expressions on key can obscure eligibility. No promise of scan type/latency. Excessive partitions increase planning/catalog/operations. Primary/unique constraint on PG17 partitioned table must include all partition-key columns (with applicable restrictions). Composite id permits same id in different partitions; global id uniqueness requires different design/central registry etc. Don't accidentally change domain identity. Hibernate composite @EmbeddedId/@IdClass and FK to partitioned entity require aligned partition key and identifier semantics; manage DDL via Flyway, query predicates through repository, not a naive ORM-generated create. This lab is JDBC only, not a Hibernate mapping implementation.

## Decision contract
| Variant | Кога / проблем | Кога НЕ | Печалба | Цена / алтернатива |
| --- | --- | --- | --- | --- |
| RANGE | time-range queries, retention by interval | mostly unrelated key lookups | pruning, partition maintenance | lifecycle automation, hot newest partition; indexed non-partitioned table |
| LIST | natural bounded groups/regions | changing unbounded category count | group isolation/pruning | skew, partition provisioning; composite index |
| HASH | distribute key workload into fixed buckets | retention by timestamp / date scans | spread storage/activity | limited range pruning, difficult rebalance; B-tree |

Partition DDL must anticipate future bounds or explicitly choose default with monitoring; retention detach/drop has locking and data-loss implications, check FK/backup, retention law and staging evidence. Table growth alone doesn't justify partitioning. Compare with BRIN for correlated append-only histories; BRIN doesn't solve retention lifecycle. For Oracle 19c compare local/global index/partition rules and syntax manually, not PG assumptions.

## Evidence
[PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java) partitionsRouteRowsPruneByKeyAndRejectMissingRange verifies tableoid, boundary dates, EXPLAIN with pruning on/off, SQLSTATE 23514 for missing partition and 23505 for duplicate composite key. Same id in separate partitions deliberately succeeds. PG17 runtime only; no Oracle, ORM, production migration or performance benchmark. Use actual EXPLAIN, maintenance window, archive and backup evidence before deployment.

## Exit
Design monthly future provisioning and retention runbook; decide what identifier guarantees business uniqueness. Explain why partition pruning and index scan are independent. Compare regular table + composite/BRIN index with RANGE and quantify maintenance rather than assuming improvement.

Sources: [Vlad partitioning with Spring/Hibernate](https://vladmihalcea.com/table-partitioning-spring-hibernate/) (LIST-based example); our RANGE test is a separate adaptation per [PG17 partitioning](https://www.postgresql.org/docs/17/ddl-partitioning.html). Related [VM-04](VM-04-INDEXES-AND-PLANS.md), [VM-25](VM-25-FLYWAY-MIGRATIONS.md).

## Oracle 19c — сравнение на диалектите

Oracle 19c RANGE syntax е `PARTITION ... VALUES LESS THAN (...)` с implicit lower bound; за Jan/Feb parity дефинирай отделен initial partition преди Jan. Oracle поддържа и interval partitioning, local и global indexes. Local unique index трябва да включва partition key, но глобален unique index позволява уникалност върху id без day — различно от PG17 partitioned unique constraint. Проверявай PSTART/PSTOP и static/dynamic pruning. Partition maintenance може да изисква global-index maintenance; DDL implicit commits и licensing/edition ограничения са отделни от SQL синтаксиса.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#partition). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Partitioning versus tenant isolation

Partitioning е физическа организация, не access control. За discriminator, separate schema/database и RLS/VPD виж независимия урок. [VM-32 — Multi-tenancy](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.

## Spring article recheck (VM-SRC-046)

The original list-partitioning article uses an ORM filter and provider-specific persist listener for partition key propagation. This lab retains actual JDBC physical partition/composite-key evidence, not that Hibernate listener implementation. Partition pruning, ORM filtering and authorization are distinct; a missing filter or native/direct-ID access must not leak other tenants. See [VM-32 tenant boundaries](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) and [Spring inventory reconciliation](../../../docs/sources/vlad-mihalcea/SPRING-INDEX-INVENTORY.md).
