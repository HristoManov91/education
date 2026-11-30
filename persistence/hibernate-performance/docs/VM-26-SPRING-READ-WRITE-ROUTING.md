# VM-26 — Read/write DataSource routing, transaction boundaries and consistency (P1)

> [VM-26 pool/backpressure](../../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md), [VM-05 lazy connections](VM-05-SPRING-LAZY-CONNECTIONS.md), [VM-15 read-only entities](VM-15-READ-ONLY-ENTITIES.md). Oracle19c/PG17 differences explained in topic; real replication not provisioned.

## Production case
Primary is saturated by reports. A new read pool may scale suitable reads, but a user who just wrote order status needs read-your-writes. A read-only method does not automatically mean eventual consistency is acceptable. Route by business consistency contract as well as read/write intent.

```mermaid
flowchart TD
    A["Service transactional scope"] --> C{"Physical connection acquisition"}
    C -->|"write / primary-required"| P["Primary pool"]
    C -->|"eligible read-only"| R["Read pool"]
    P --> DB[("Primary")]
    R --> S[("Read destination")]
    DB -. "asynchronous replay may lag" .-> S
```

Historical Spring routing article uses AbstractRoutingDataSource keyed by TransactionSynchronizationManager. If lookup occurs before transaction synchronization/read-only flag is established, it can pick wrong target; place lazy acquisition appropriately and test actual transaction manager. Modern Spring (since 6.1.2) also supports simple read-only target directly on LazyConnectionDataSourceProxy:

```java
var source = new LazyConnectionDataSourceProxy(primaryPool);
source.setReadOnlyDataSource(readPool);
```

Read pool must have appropriate defaults, including read-only flag; isolation and autocommit defaults must match primary as documented. Routing isn't write protection: validate privileges and actual DB enforcement. Configure failure policy explicitly (fail closed for write to read-only, no indiscriminate fallback, health/lag/fencing checks). Nontransactional access defaults to primary in this lab; same physical transaction cannot migrate connections mid-flight.

## Propagation, consistency and tests
- REQUIRED read-only method participating in an outer write transaction uses outer connection and definition. It does not get a fresh replica snapshot.
- REQUIRES_NEW can acquire a different connection and see different committed state; outer connection remains held. Do not introduce it merely for read routing: semantics and pool pressure change.
- Routing must be selected before the first physical checkout. A primary-required read can remain on primary (e.g. ordinary read-write transaction policy in this simple demo, more explicit consistency-aware router in production).
- Replica may be stale despite primary commit; route critical read to primary or use a properly designed and verified replay fence. Cache/stickiness windows are not absolute correctness guarantees. Actual replication failover, lag and reconnect require dedicated tests.

[Shared test contract](../src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) seeds two independent logical targets with different values. On real PG17 they are two schemas in a single Testcontainers server, not a primary/standby topology; H2 uses two separate memory DBs. Captures borrow counts, physical lease active counts, first statement routing, stable route inside a transaction, outer REQUIRED and independent REQUIRES_NEW, and stale result on reader after primary commit. No sleeps, no claim of actual lag.

## PostgreSQL 17 ↔ Oracle 19c
| Concern | PostgreSQL | Oracle |
| --- | --- | --- |
| Read-only enforcement | SET TRANSACTION READ ONLY rejects ordinary persistent-table DML (25006) | SET TRANSACTION READ ONLY normally rejects DML (ORA-01456), transaction-consistent view |
| Primary/standby | streaming replication/WAL replay, pg_is_in_recovery(), replay LSN | Data Guard redo transport/apply, database role and apply lag (privileges/licensing) |
| Snapshot | RC statement snapshot by default; read-only mode separate from isolation | READ ONLY transaction-level snapshot, statement must be first in TX |
| Routing | distinct URL/pool, least privilege | distinct service/pool; Active Data Guard read-with-apply requires appropriate licensing |

[PG-only test](../src/test/java/bg/hristomanov/education/hperf/PostgresSpringPersistenceAuditIT.java) uses DataSourceTransactionManager.setEnforceReadOnly(true), actual SHOW transaction_read_only and DML rejection 25006. Explicit enforcement executes SQL during begin, so zero borrow for empty transaction is not promised in this mode. Oracle manual: [transaction exercises](../../../database/transaction-labs/ORACLE-TRANSACTION-EXERCISES.md), [read-only entity chapter](VM-15-READ-ONLY-ENTITIES.md); on a disposable authorized schema run SET TRANSACTION READ ONLY first, SELECT, attempt INSERT, capture ORA error, rollback. Do not use SYS or a production standby. No Oracle or replication runtime evidence.

Decision: use read pool only for well-defined eligible read workloads and with health/lag/consistency policy. Not for immediate read-after-write or payment decisions without an appropriate fence. Cost another pool, operational complexity, stale data and propagation risk. Alternative primary-only with indexes, DTO/read models, bounded cache or separate reporting data.

Sources: [Vlad read/write routing (2020-06-16)](https://vladmihalcea.com/read-write-read-only-transaction-routing-spring/), [Spring LazyConnectionDataSourceProxy](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/datasource/LazyConnectionDataSourceProxy.html), [DataSourceTransactionManager](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/datasource/DataSourceTransactionManager.html), [PG17 read-only](https://www.postgresql.org/docs/17/sql-set-transaction.html), [Oracle19c SET TRANSACTION](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SET-TRANSACTION.html), [replication comparison](../../../database/sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#diagnostics).

## Tenant routing versus replica routing

Read/write routing и tenant routing са отделни измерения; не променяй tenant в активна транзакция, без fallback. [VM-32 — Multi-tenancy](VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.
