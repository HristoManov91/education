# VM-07 · PostgreSQL advisory locks (P1)

## Production case
Два application instances искат да изпълнят една и съща background операция за tenant/resource, но още няма ред, който да заключим. Java synchronized работи само в една JVM; row lock изисква подходящ ред. Advisory lock е application-defined cooperative protocol в DB, не automatic row constraint.

```mermaid
sequenceDiagram
  participant A as Connection A
  participant DB as PostgreSQL
  participant B as Connection B
  A->>DB: begin; try xact lock (namespace,42)
  DB-->>A: true
  B->>DB: try xact lock same key
  DB-->>B: false
  A->>DB: commit or rollback
  B->>DB: try xact lock same key
  DB-->>B: true
```

Use pg_try_advisory_xact_lock(namespace, resourceId) in explicit transaction, check boolean, then perform short work using that same connection/transaction. The bigint keyspace is distinct from pair of int32 keys. Define stable namespace and collision policy. Blocking pg_advisory_xact_lock can wait; set bounded lock/statement timeout and whole-transaction retry policy. Shared locks permit shared holders but conflict with exclusive. Session lock persists across rollback, must be explicitly released (or physical session ends); returning a pooled connection does not end session. Reentrancy requires matching unlock count for session locks.

```sql
BEGIN;
SELECT pg_try_advisory_xact_lock(1001,42);
-- application proceeds only if true; enforce DB constraints regardless
COMMIT;
```

## Decision cards
| Technique | Кога / проблем | Кога НЕ | Печалба / цена | Алтернатива |
| --- | --- | --- | --- | --- |
| xact advisory | cooperative multi-instance critical section, logical resource | long HTTP calls, independent writers, global distributed resource spanning DBs | automatically released; connection/transaction occupied, all writers must cooperate | UNIQUE/conditional UPDATE or row lock |
| session advisory | explicit session-owned work beyond one transaction | pooled connections without guaranteed cleanup | flexible lifetime; leak/reentrant/ownership risk | xact lock or durable lease/job |
| try lock | fail-fast duplicate work/contended key | operation must queue reliably | bounded wait; caller needs retry/fallback | blocking with timeout / SKIP LOCKED |

Advisory lock cannot enforce data integrity against code which ignores the protocol. Keep unique constraints/idempotency and transaction semantics. Deadlocks still possible, order keys consistently; not a cross-database distributed lock or fencing token.

## Evidence
[PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java): transactionAdvisoryLocksAreCooperativeAndReleasedOnCommitOrRollback uses 2 physical JDBC connections, different namespace-key combinations, confirms non-cooperating insert succeeds and lock released by both commit/rollback. sessionAdvisoryLockSurvivesRollbackAndMustBeReleasedExplicitly uses explicit unlock. No timing sleeps and no blocked concurrent thread; try lock return is DB oracle. No real Hikari reuse test or distributed external resource.

Exit: choose key and conflict behavior for one scheduled job per tenant. Explain why DB constraint is necessary even with a lock. [VM-07](../../transaction-labs/docs/VM-07-LOCKING.md).

Sources: [Vlad advisory locks](https://vladmihalcea.com/how-do-postgresql-advisory-locks-work/), [PG17 explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html#ADVISORY-LOCKS).

## Oracle 19c — сравнение на диалектите

Oracle 19c има `DBMS_LOCK.REQUEST` с lock mode, timeout=0 и release_on_commit=>TRUE за аналогичен cooperative scope. Проверявай return code (0 success, 1 timeout, 4 already owned има отделна семантика). `ALLOCATE_UNIQUE` извършва COMMIT, затова не го викай в бизнес транзакцията; използвай предварително allocation или прецени ALLOCATE_UNIQUE_AUTONOMOUS. Нужни са права и collision policy; нито един user lock не спира non-cooperating writer.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#advisory). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.
