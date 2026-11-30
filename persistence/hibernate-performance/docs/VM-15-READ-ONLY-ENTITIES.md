# VM-15 — Read-only entities, sessions, transactions and database enforcement (P1)

> [Spring propagation](../../repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md) · [Transaction comparison](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md) · [DB index](../../../database/README.md).

## Case
A report loads managed entities just to serialize them. Avoid needless state tracking; another service incorrectly uses readOnly=true as access control. Separate five layers.

| Mechanism | What it controls | What it does NOT guarantee |
| --- | --- | --- |
| DTO projection | selected fields; no managed entity snapshot | DB transaction read-only |
| Hibernate Session.setDefaultReadOnly(true) | subsequently loaded entities/proxies are read-only; ordinary scalar dirty checking/snapshot not maintained | affects previously loaded entities; immutable Java object; no DML |
| Query.setReadOnly(true) / org.hibernate.readOnly | read-only mode for newly loaded results in that query | global security or no lazy SQL |
| FlushMode.MANUAL | suppress automatic flush according to contract | explicit flush/DML impossible |
| Spring @Transactional(readOnly=true) | transaction-manager/provider hint, often Hibernate default read-only/flush optimization | DB-enforced read-only, replica routing, rollback of arbitrary external side effects |

Database transaction read-only is separate from all above. Use actual DB transaction manager configuration and appropriate grants for enforcement. Entity read-only still participates in persistence context; collection changes, cascades, remove and bulk DML have distinct behavior; do not generalize our scalar fixture to all associations. Setting default read-only after find does not retroactively change existing managed entity; setReadOnly on a specific entity before mutation if needed. Avoid toggling modified state to escape version checks.

```java
session.setDefaultReadOnly(true);
TaskRow task = session.find(TaskRow.class, id);
task.rename("local change"); // Java field changes; ordinary scalar flush does not persist
```

## Decision contract
DTO for ordinary read-only reports (smaller row shape, no entity management); Hibernate read-only when entity graph needed but no scalar edits, not write workflow or authorization; read-only transaction hint for genuinely read-only use case, not routing/security; use actual DB mode/grants when requirement demands rejection of writes. Cost: local vs stored-state mismatch, accidental writes via other pathways, provider-specific behavior, long-lived resource retention. Separate command/query boundaries.

## PostgreSQL 17 ↔ Oracle 19c
Same ORM read-only semantics, different JDBC/engine contracts. PG SET TRANSACTION READ ONLY controls access mode independently of isolation (normal default RC statement snapshots), rejects ordinary writes to persistent tables (SQLSTATE 25006); Oracle SET TRANSACTION READ ONLY must be first statement of transaction, establishes transaction-consistent view and disallows normal DML (typically ORA-01456; not SYS). Do not assume JDBC Connection.setReadOnly(true) universally enforces these; Spring manager/dialect/driver must be verified. No replica selection follows automatically. PG old snapshots/vacuum and Oracle undo/ORA-01555 matter for long reports. Manual: in disposable schema after setup/commit run SET TRANSACTION READ ONLY, SELECT fixture, attempt UPDATE of persistent fixture, capture error and explicitly rollback; compare concurrent second SELECT in RC vs Oracle READ ONLY. [Oracle two-session guide](../../../database/transaction-labs/ORACLE-TRANSACTION-EXERCISES.md), [PG transaction tests](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java). Oracle runtime manual-only.

## Evidence
[Shared contract](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) readOnlyEntityDoesNotDirtyFlushButReadOnlySessionIsNotDatabaseAuthorization proves default flag does not change already-loaded entity; one normal scalar UPDATE, local read-only mutation not persisted, explicit bulk DML still succeeds in ordinary transaction. This is native Hibernate H2/PG, not a Spring proxy/DB-enforcement test; compare VM-15 and VM-26 existing labs. Spring article describes historical 5.1 improvement, not proof of every transaction manager in modern Spring.

Sources: [Vlad Spring read-only, 2018](https://vladmihalcea.com/spring-read-only-transaction-hibernate-optimization/), [Hibernate Session read-only](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html), [Spring Data JPA transactionality](https://docs.spring.io/spring-data/jpa/reference/jpa/transactions.html), [PG17 SET TRANSACTION](https://www.postgresql.org/docs/17/sql-set-transaction.html), [Oracle19c SET TRANSACTION](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SET-TRANSACTION.html).
