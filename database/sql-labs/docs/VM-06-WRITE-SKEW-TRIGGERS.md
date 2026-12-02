# VM-06 · Write Skew, SSI и cross-row invariants (P1)

## Production incident
Две дежурства са активни; поне едно трябва да остане. Два requests прочитат count=2 и всеки изключва своя запис. Дори AFTER UPDATE trigger проверява, че още има дежурен. И двата transactions са коректни поотделно; заедно нарушават бизнес инвариант.

```mermaid
sequenceDiagram
  participant A as TX A (snapshot)
  participant DB as PostgreSQL
  participant B as TX B (snapshot)
  A->>DB: count active = 2
  B->>DB: count active = 2
  A->>DB: deactivate row 1; trigger sees row 2 active
  B->>DB: deactivate row 2; trigger sees row 1 active
  A->>DB: COMMIT
  B->>DB: COMMIT or 40001 with SSI
```

Write skew = conflicting read/write dependencies on different rows, not two writes to same row (lost update). @Version per entity does not detect this conflict. PostgreSQL REPEATABLE READ uses snapshot isolation, sees stable snapshot but can allow write skew. READ COMMITTED gets a new snapshot each statement; it does not guarantee cross-row invariants either. A trigger can enforce a condition under its snapshot but is not a lock or magically serializable. In our lab it is intentionally a simplified UPDATE-only trigger, not a production invariant covering INSERT/DELETE/initialization. A single TX updating both rows is rejected (23514), but concurrent overlapping RR transactions may both commit.

PostgreSQL SERIALIZABLE uses SSI to detect unsafe dependencies. Both participants must use correct transaction isolation and read/check invariant before changing data; serializable does not invent business logic. A transaction that performs blind writes in an otherwise valid serial execution can still break business logic. SSI may abort during statement or commit (40001). Retry the entire transaction with bounded backoff and fresh state, not just failed statement. Side effects outside database require idempotency/outbox. Oracle/MySQL/SQL Server isolation behavior and lock strategies differ; historical source examples are not PG17 or cross-engine proof.

## Decision contract
| Technique | When | When NOT / cost | Alternative |
| --- | --- | --- | --- |
| SERIALIZABLE | multi-row/predicate invariant with participating transactions and retry policy | long high-contention transactions without retry/side-effect design | explicit locked invariant owner |
| Lock one invariant owner row | all relevant writers coordinate in same DB transaction | no shared owner or inconsistent lock protocol | atomic conditional UPDATE |
| DB constraints | declarative invariant such as unique/FK/exclusion | arbitrary cross-row count expressed as CHECK | redesign aggregate/owner |
| Trigger | centralized logic across writers | assume snapshot query alone guarantees concurrency | transaction isolation + locking/constraint |

Practical alternative: store remaining quota in a single owner row, atomic `UPDATE ... SET quota=quota-1 WHERE quota>0`, check affected rows and mutate dependent row in same TX. More contention on owner but explicit atomic invariant. For aggregate reconciliation use additional consistency check; don't duplicate state without a maintenance contract.

## Evidence
[PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java): repeatableReadAllowsWriteSkewEvenWithCrossRowTrigger creates two independent JDBC connections and establishes both snapshots before changing distinct rows. Both commits, final active count=0. serializableRejectsWriteSkewWithWholeTransactionFailure repeats with SSI, allows a statement/commit serialization error only, asserts exactly one commit and final count=1. Single-transaction negative test asserts 23514 and rollback. No sleep or racy thread coordination. Actual PostgreSQL 17 only.

Exit: design cross-row invariant for resource allocation; explain why locking affected rows is not enough; state retry idempotency contract. [VM-06](../../transaction-labs/docs/VM-06-MVCC-ISOLATION.md), [VM-07](../../transaction-labs/docs/VM-07-LOCKING.md).

Sources: [Vlad write skew (2017)](https://vladmihalcea.com/write-skew-2pl-mvcc/), [triggers/isolation](https://vladmihalcea.com/postgresql-triggers-isolation-levels/), [read/write skew](https://vladmihalcea.com/a-beginners-guide-to-read-and-write-skew-phenomena/) and [trigger check](https://vladmihalcea.com/postgresql-trigger-consistency-check/) (index links, follow-up 429). [PG17 isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [serialization failure handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html), [trigger behavior](https://www.postgresql.org/docs/17/trigger-definition.html). Our on-call fixture is independent adaptation.

## Oracle 19c — сравнение на диалектите

Oracle 19c: READ COMMITTED е statement snapshot; SERIALIZABLE използва transaction snapshot и може да върне ORA-08177 при опит за промяна на ред, променен след началото на транзакцията. Няма PostgreSQL SSI predicate-dependency гаранцията; не очаквай PG SQLSTATE 40001 при write skew на различни редове. За cross-row invariant предпочитай shared invariant owner/atomic conditional DML, задължително координирани writers. Oracle row trigger, който чете mutating table, може да получи ORA-04091; statement/compound trigger решава timing проблема, но сам по себе си не гарантира concurrency. Виж двусесийния manual lab и whole-transaction retry policy.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#isolation). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Related single-row and read-snapshot scenarios

[VM-06/07 transaction anomalies](../../transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md) adds conditional debit/credit and read skew/phantom tests. An atomic row predicate is not a substitute for the cross-row invariant protocol above. PG17 / Oracle19c differences in the same chapter.

AJ4: [original trigger consistency check (2019-11-19)](https://vladmihalcea.com/postgresql-trigger-consistency-check/) is now directly accessible. The trigger checks a cross-row budget in its observed snapshot; the existing concurrent negative-control test is still necessary. Adding a trigger alone does not serialize different-row writers. PG17 explicit shared invariant owner/SSI policy and Oracle19c explicit coordination differ. Oracle manual-only; earlier access warning historical.
