# VM-07 · Foreign-key indexes and PostgreSQL row lock strength (P1)

## Production case
A request locks a parent order to update a non-key status. A different request inserts a child referencing the same parent and unexpectedly times out. At the same time the FK is not indexed on child side and parent deletion/update checks are expensive. Distinguish integrity, access paths and lock conflicts.

## 1. FK and indexes
PK and UNIQUE in PostgreSQL create supporting unique indexes (or may attach suitable existing indexes); FK references a valid unique key but does NOT automatically create the referencing-side index. Index child.parent_id when join/delete/update workload merits it. A FK remains enforced even without that index. If a composite index begins with the FK column(s), a separate index may be redundant; evaluate query shapes and write cost.

```sql
CREATE TABLE parent(id int PRIMARY KEY, code text UNIQUE);
CREATE TABLE child(id int PRIMARY KEY, parent_id int REFERENCES parent(id));
CREATE INDEX idx_child_parent ON child(parent_id);
```

[PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) foreignKeyDoesNotAutomaticallyIndexReferencingColumns checks catalog index counts before/after, SQLSTATE 23503 for invalid FK. No claim about runtime speed. Compare Oracle index management and locking separately, not extrapolated.

## 2. Row locks
| Requested / held | KEY SHARE | SHARE | NO KEY UPDATE | UPDATE |
| --- | --- | --- | --- | --- |
| KEY SHARE | compatible | compatible | compatible | conflict |
| SHARE | compatible | compatible | conflict | conflict |
| NO KEY UPDATE | compatible | conflict | conflict | conflict |
| UPDATE | conflict | conflict | conflict | conflict |

FK child INSERT normally acquires KEY SHARE on matching parent row; it conflicts with FOR UPDATE, but not FOR NO KEY UPDATE. A plain UPDATE that doesn't modify an eligible key typically takes NO KEY UPDATE; UPDATE of a qualifying unique FK-referenceable key and DELETE need stronger lock. Read access is not universally blocked by row locks; MVCC permits ordinary SELECT.

```sql
BEGIN;
SELECT id FROM parent WHERE id=1 FOR NO KEY UPDATE;
-- other TX can INSERT child referencing id=1
-- another NO KEY UPDATE on parent conflicts
COMMIT;
```

Choose the weakest lock that protects actual invariant. If parent deletion/key change or excluding child inserts is required, NO KEY UPDATE alone is wrong. If you need strict cross-row business semantics also enforce those; a weaker lock is not blanket optimization. Use NOWAIT/lock_timeout only with explicit retry or conflict behavior, rollback failed transaction. Standard JPA pessimistic write does not promise exact PostgreSQL SQL; inspect emitted dialect-specific SQL or native query. Don't replace all FOR UPDATE annotations based on one lab.

## Decision cards
- Child FK index: frequent child lookups and parent key operations; avoid redundant low-value indexes on write-heavy table. Benefit potential lower scan cost, cost disk/maintenance. Alternative compatible composite index.
- NO KEY UPDATE: non-key updates concurrent with FK insert; not if business rule requires blocking child creation. Benefit less unnecessary contention; cost PostgreSQL-specific query/semantic review. Alternative short FOR UPDATE transaction or conditional atomic update.
- KEY SHARE/SHARE: protect referenced identity / read-stability against relevant writers, not full business locks. Prefer ordinary MVCC reads when no locking needed.

[PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) noKeyUpdateAllowsForeignKeyInsertButStillBlocksConflictingUpdate: two sessions, bounded lock timeout → SQLSTATE 55P03 for FK insertion while strong parent lock held; weaker lock allows committed child; conflicting NOWAIT request still rejected. No sleep, real DB result. Lock timeout bounds negative test only, not timing benchmark.

Sources: [Vlad FOR UPDATE vs NO KEY UPDATE (2024)](https://vladmihalcea.com/postgresql-for-no-key-update/), [default key indexing](https://vladmihalcea.com/default-database-key-indexing/) (follow-up 429; PG docs primary), [PG17 explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [constraints](https://www.postgresql.org/docs/17/ddl-constraints.html). See [VM-02](VM-02-RELATIONAL-CONSTRAINTS.md) and [VM-07](../../transaction-labs/docs/VM-07-LOCKING.md).

## Oracle 19c — сравнение на диалектите

Oracle 19c: foreign key не създава автоматично child-side index; unindexed FK при parent key modification/delete (или MERGE) може да предизвика child-table lock и contention. Oracle няма четирите PostgreSQL row lock strengths и FOR NO KEY UPDATE syntax. Използвай SELECT FOR UPDATE [NOWAIT / WAIT n / SKIP LOCKED], или условен UPDATE според инварианта. ORA-00054/ORA-30006/ORA-00060 трябва да се обработват с оглед конкретния failure; Oracle row_limiting_clause не се комбинира с FOR UPDATE. Не копирай PG LIMIT ... FOR UPDATE SKIP LOCKED.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#fk). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Composite FK index metadata: leading key versus INCLUDE

[Advanced modeling](VM-02-ADVANCED-MODELING-INTEGRITY.md) adds actual PG17 catalog fixture: valid complete leading B-tree keys in either equality order, versus INCLUDE/trailing/partial variants. This is index candidate metadata, not plan or lock proof. Oracle19c USER_INDEXES/USER_IND_COLUMNS and different FK locking reviewed; manual-only.
