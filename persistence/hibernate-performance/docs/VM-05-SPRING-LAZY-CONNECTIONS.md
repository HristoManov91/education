# VM-05 — Spring lazy connections и Hibernate autocommit contract (P1)

> [JDBC/pool basics](../../../database/transaction-labs/docs/VM-05-JDBC-POOL.md) · [Spring propagation](../../repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md) · [DB index](../../../database/README.md). Java 25, Spring Boot 4.1.1, Hibernate 7.4; test contracts H2/PG17, Oracle19c manual-only.

## Production case
Service boundary starts a transaction, validates or computes something and sometimes never executes SQL. An eagerly acquired physical connection is unavailable to other requests throughout this work. Distinguish application transaction boundary, logical connection proxy, pool lease and database transaction. Avoid HTTP calls while holding a DB connection; ideally do remote work before starting local atomic DB unit if consistency permits. Lazy acquisition is not a license to wrap arbitrary I/O in @Transactional.

```mermaid
sequenceDiagram
    participant App
    participant TX as TransactionManager
    participant P as Lazy proxy
    participant Pool
    App->>TX: begin
    TX->>P: logical connection / settings
    App->>App: validate / compute
    App->>P: first SQL statement
    P->>Pool: borrow physical connection
    App->>TX: commit or rollback
    TX->>Pool: release lease
```

## 1. Spring DataSource proxy
Spring's LazyConnectionDataSourceProxy can hold the transaction settings and defer actual checkout to first statement. Explicit default properties must match the pool, otherwise default detection or incorrect assumptions defeat correctness. Some metadata/unwrap/driver calls and transaction-manager configuration can force acquisition earlier. With TransactionAwareDataSourceProxy it must be outermost; JdbcTemplate/DataSourceUtils already participate in Spring-bound resources. Use the same logical DataSource for transaction manager and JDBC/JPA access.

```java
var lazy = new LazyConnectionDataSourceProxy(pool);
lazy.setDefaultAutoCommit(true); // only if actual pool default is true
lazy.setDefaultTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
var manager = new DataSourceTransactionManager(lazy);
var jdbc = new JdbcTemplate(lazy);
```

Spring Boot 4.1 documentation also exposes `spring.datasource.connection-fetch=lazy` for auto-configured pooled DataSource. Check effective version/configuration before using. This lab explicitly constructs the Spring proxy and does not test Boot property auto-configuration. Inspect real pool metrics rather than assuming annotation means no checkout. Startup metadata accesses are not request leases; tests reset counters after bootstrap.

## 2. Hibernate resource-local optimization
Ordinarily Hibernate may borrow at begin to inspect/disable autocommit. The explicit provider promise:
```properties
spring.datasource.hikari.auto-commit=false
spring.jpa.properties.hibernate.connection.provider_disables_autocommit=true
```
is valid only if **every connection returned by the provider really has autocommit disabled**. It is not a switch that disables autocommit itself. With delayed acquisition and compatible resource-local transaction configuration, it can skip the early check. If configured incorrectly, SQL may be committed independently and rollback semantics can fail. The default promise is false. Spring JpaTransactionManager/HibernateJpaDialect may independently acquire early to apply isolation/read-only; verify the entire stack. Do not mix JTA/XA handling, or switch global settings without checking nontransactional JDBC callers. Alternatives: narrow transaction scope, lazy proxy, DTO/caching for eligible reads, improve SQL/pool admission.

| Decision | Use when | Avoid / cost |
| --- | --- | --- |
| Narrow transactional method | almost always preferred where business invariant allows | don't split atomic business writes just for pool utilization |
| Lazy proxy | conditional DB access, non-DB work before first statement | earlier metadata, explicit read-only SQL or unwrap may borrow; proxy config complexity |
| Provider promise | verified manual-commit connections and resource-local delayed handling | unsafe if any source hands out autocommit=true; affects caller assumptions |
| Increase pool | measured need and DB budget | may worsen lock contention or resource exhaustion |

## PostgreSQL 17 ↔ Oracle 19c
Pool/proxy mechanism is framework behavior, not a DB feature. Both drivers expose JDBC autocommit; Oracle DDL commits implicitly regardless of this promise and PG many DDL statements are transactional. PG read-only modes and Oracle SET TRANSACTION READ ONLY differ; explicit SQL enforcement can force early checkout. Oracle session/process/cursor resources and undo differ from PG backend connections and MVCC snapshots. Validate real connection defaults, DML rollback, state reset and pool sizing for both actual drivers. [DB transaction differences](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md) · [JDBC guide](../POSTGRESQL-ORACLE-PERSISTENCE.md#jdbc).

## Evidence
[Shared tests](../src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java): eager no-SQL transaction borrows one, lazy empty commit/rollback no borrow with known defaults; provider flag false/true comparison uses actual manual-commit pool and resource-local Hibernate Session, performs one INSERT, rolls back, asserts no row via independent connection. The test deliberately does not enable false provider promise on a real application DB. H2/PG intended; no Oracle runtime, benchmark or full Spring JPA Boot property assertion.

Sources: [Vlad lazy acquisition (2024-10-25)](https://vladmihalcea.com/lazyconnectiondatasourceproxy-spring-data-jpa/), [provider contract (2017-05-17)](https://vladmihalcea.com/why-you-should-always-use-hibernate-connection-provider_disables_autocommit-for-resource-local-jpa-transactions/), [Spring JDBC connection management](https://docs.spring.io/spring-framework/reference/data-access/jdbc/connections.html), [LazyConnectionDataSourceProxy](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/datasource/LazyConnectionDataSourceProxy.html), [Spring Boot 4.1 lazy proxy](https://docs.spring.io/spring-boot/4.1/reference/data/sql.html), [Hibernate 7.4 JdbcSettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/JdbcSettings.html#CONNECTION_PROVIDER_DISABLES_AUTOCOMMIT).

## Local participation and suspended resource lifetime

[VM-05/06/15](VM-05-06-15-TRANSACTION-BOUNDARIES.md) checks JPA/JdbcTemplate participation on the same DataSource, shared backend/XID and rollback after flush, and a suspended NOT_SUPPORTED outer transaction retaining its original lease. An independently obtained raw pool connection is not enlisted automatically.

## AI2c — Physical lease release is separate from transaction completion

The [aggressive release article](https://vladmihalcea.com/hibernate-aggressive-connection-release/) describes historical Hibernate connection release settings and container-managed transactions. For current Hibernate use hibernate.connection.handling_mode and PhysicalConnectionHandlingMode, not the old release_mode examples.

| Mode | Physical connection lifecycle |
| --- | --- |
| IMMEDIATE_ACQUISITION_AND_HOLD | Borrow on session open; hold until close |
| DELAYED_ACQUISITION_AND_HOLD | Borrow when needed; hold until session close |
| DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION | Borrow when needed; release at transaction completion |
| DELAYED_ACQUISITION_AND_RELEASE_AFTER_STATEMENT | Aggressive release when supported by provider and transaction/resource contract |

Delayed acquisition still needs the real autocommit contract described above. An open ResultSet/stream or explicitly acquired resource can prevent aggressive release; ConnectionProvider.supportsAggressiveRelease and the coordinator determine applicability. JTA typically uses after-statement release with resource reassociation; it does not mean an arbitrary resource-local transaction can continue on a different physical backend. Never close or commit a Hibernate/Spring-owned Connection inside doWork. Closing a pool lease differs from disconnecting the database session. No change to global application configuration.

New [shared test](../src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) uses an isolated Hikari pool with autoCommit=false, a truthful provider promise, and both delayed release-after-transaction and hold modes. An INSERT is executed within a resource-local transaction. After rollback, while Session remains open, the former returns its lease while the latter retains it; both release on Session close. An independent JDBC read confirms rollback. Bootstrap accesses are excluded; no timing assertions. H2/PG17 tests await CI.

Oracle19c manual repeat: use a pre-created table and actual Oracle JDBC datasource with autoCommit=false, never DDL inside the business transaction; check active lease count before/after DML and rollback, then Session close and a separate committed read. JTA/XA/container-specific aggressive release remains conceptual. PostgreSQL17 backend pid and Oracle session identity are DB observations, not the count of Java wrappers. [PhysicalConnectionHandlingMode](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/PhysicalConnectionHandlingMode.html) · [ConnectionProvider](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/engine/jdbc/connections/spi/ConnectionProvider.html) · [Hibernate user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/). See [pool sizing](../../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md).
