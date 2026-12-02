# VM-05/06/15 — Spring transaction boundaries, RESOURCE_LOCAL and XA

> Java 25 · Spring Framework 7.x / existing Boot 4.1.1 + Hibernate 7.4 module. Seven new actual Spring/JPA/JDBC PG17 contracts and two raw pgJDBC XA participant contracts; nine intended executions, CI pending. Oracle19c manual-only. No new dependency, global JTA coordinator, multi-RM integration or performance claim.

[Propagation foundations](../../repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md) · [JDBC pool](../../../database/transaction-labs/docs/VM-05-JDBC-POOL.md) · [MVCC/isolation](../../../database/transaction-labs/docs/VM-06-MVCC-ISOLATION.md) · [XA/Outbox/Saga](../../../spring/messaging/integration-patterns/consistency/06-KAFKA-XA-2PC.md).

## 1. Production case — one business operation, which physical transaction?

A reporting service parses a document, persists a domain record through JPA, writes an integration receipt using JdbcTemplate, and sends a notification. Putting @Transactional around all four steps neither guarantees atomic external notification nor prevents racing business decisions. The parsing/network steps may hold a limited pool lease unnecessarily. A raw connection obtained from the pool may commit independently even while the Spring transaction later rolls back.

~~~mermaid
flowchart TD
 A["Nontransactional preparation / bounded validation"] --> B["Call managed service proxy"]
 B --> T["JpaTransactionManager: one local transaction"]
 T --> E["JPA EntityManager, flush"]
 T --> J["JdbcTemplate on same DataSource"]
 E --> C["Same JDBC connection and DB transaction"]
 J --> C
 C --> D["Commit or rollback both"]
 T -. "Raw pool getConnection: NOT enlisted" .-> X["Independent local transaction"]
 D --> O["For external delivery: durable outbox + relay"]
~~~

Keep CPU work, file parsing and slow remote calls outside the DB transaction when the business contract allows it. Revalidate mutable DB-dependent decisions inside the transaction. Merely moving a remote call after commit does not guarantee delivery; store an outbox intent atomically if that matters. Use a separate proxied service or TransactionTemplate for the short DB operation; this is not a request-wide transaction. A transaction timeout is not a universal wall-clock cancellation of arbitrary Java/network work.

## 2. RESOURCE_LOCAL with JPA and JDBC

JPA resource-local transaction uses EntityTransaction/provider/JDBC local commit and rollback. Spring JpaTransactionManager manages one EntityManagerFactory and can expose its transactional connection for JDBC on the same DataSource with the appropriate JpaDialect. Use a managed @PersistenceContext or shared EntityManager and JdbcTemplate/DataSourceUtils (or a correctly configured TransactionAwareDataSourceProxy). Match the actual underlying DataSource; a URL alone is not resource identity. Ordinary HikariDataSource.getConnection() returns a pool lease, not an automatically enlisted Spring resource.

The new [actual PG17 boundary test](../src/test/java/bg/hristomanov/education/transactionboundaries/PostgresSpringTransactionBoundaryIT.java) starts an isolated Spring ApplicationContext and Hikari pool, then persists and flushes a document. JPA and JdbcTemplate query pg_backend_pid() and pg_current_xact_id_if_assigned() and must observe the same backend and assigned XID. JDBC sees the uncommitted ORM insert after flush; the receipt shares the same commit/rollback. The negative path explicitly obtains a second connection from the raw pool, commits a separate receipt table and throws: the JPA transaction rolls back but the second row survives. This is deliberate local-transaction misuse, not two Spring transaction managers or a JTA test. Use one transaction owner, not two independent commits.

Do not confuse the persistence context with JDBC transaction visibility. Pending managed changes may not be flushed before JDBC reads; explicitly flush required ORM work before direct JDBC in the same transaction. Conversely JDBC/bulk/native modifications may leave managed state stale; refresh/clear deliberately after preserving pending changes and check version/audit semantics. The shared ID and PID are diagnostic evidence for this PG fixture, not a global event ID, business key or portable JDBC protocol. Hikari resets supported connection state on return; application-managed SQL session settings may need explicit cleanup. Existing [connection acquisition/routing evidence](VM-05-SPRING-LAZY-CONNECTIONS.md) and [monitoring](../../../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md) remain separate.

## 3. Propagation and transaction entry policy

Existing VM-15 tests already cover REQUIRED rollback-only, REQUIRES_NEW independent commit, JDBC NESTED savepoint, self-invocation and the default checked-exception policy. Reuse those tests; new real PG service proxies demonstrate:
- NEVER rejects a call when an actual transaction exists. It suits a genuinely nontransactional entry point whose caller must not hold an outer transaction. The internal DB operation must be called through a separate proxy/explicit template. Annotation on this.method() is not an enforcement mechanism.
- MANDATORY requires an existing transaction; use for helper operations whose lifecycle must be owned by a caller.
- NOT_SUPPORTED suspends the current Spring transaction and resumes it on return, but suspension is not commit, rollback or releasing its connection/locks. The PG test obtains a separate raw lease in the suspended method, proves a different backend, then observes the original backend and active outer lease after resumption.
- SUPPORTS may participate if there is an existing transaction, but does not guarantee one. Transaction synchronization can be active without an actual transaction; check the correct state.

REQUIRES_NEW also suspends the outer transaction but opens a new transaction and can require another connection, creating independent outcomes and pool saturation risk. NESTED JDBC savepoints are not nested JPA entity-state transactions; a rollback to savepoint does not rewind the persistence context. See [existing H2 proof](../../repository-unit-of-work/src/test/java/bg/hristomanov/education/uow/VladSpringTransactionsTest.java). Do not use NOT_SUPPORTED as a shortcut to make a slow call safe when the caller still owns an active DB transaction.

### Rollback policy is a contract, not just Java exception type

Default Spring rule rolls back for unchecked exceptions and Error, not every checked exception. Since Spring 6.2, a configuration can select RollbackOn.ALL_EXCEPTIONS in @EnableTransactionManagement. Per-method rollbackFor/noRollbackFor rules can override the default. Choose intentionally: an application changing this policy must regression-test business exceptions that previously committed.

~~~java
@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)
~~~

The isolated new test configuration opts in; one checked IOException after flush rolls back, while a method with noRollbackFor=IOException.class commits its row and still throws to the caller. No global setting changed elsewhere in the repository. Do not equate any exception with proof that no commit occurred (commit itself can fail or have unknown outcome). Avoid broad exception-name pattern rules; validate database failure handling separately, and do not expect an annotation to undo an already committed resource. For commit failure after business method returns, the transaction proxy owns the outcome, not the method's local catch.

## 4. Isolation selection and invariants

The historical Spring transaction best-practices transfer example demonstrates that service-level atomicity alone does not enforce the balance invariant under concurrent stale authorizations. Its relative debit is not the classic overwritten-value lost-update pattern; two accepted decrements can both be applied and still overdraw the account. Distinguish stale check-then-act, lost update, write skew and atomicity. Use existing [PG anomaly contracts](../../../database/transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md), versioned updates, a conditional debit with affected-row check (and credit only after success, in same transaction), or a proven lock/serializable retry policy. All competing writers must participate in the invariant protocol. Isolation is not a substitute for constraints/domain rules. Retry the whole transaction from outside the failing proxy with fresh state, bounded attempts and idempotent side effects. Do not retry every exception.

REQUIRED joining an existing transaction normally inherits its actual isolation and readOnly/timeout settings. An inner annotation declaring SERIALIZABLE does not upgrade a READ COMMITTED transaction. To reject incompatible declarations, use setValidateExistingTransaction(true) on the appropriate transaction manager. The new test executes SHOW transaction_isolation through the actual bound JDBC connection: inner REQUIRED sees read committed; strict mode rejects the mismatch; independently invoked method begins serializable, and the next lease restores the pool default. Strict validation also rejects an inner read-write scope joining a read-only transaction; it is not DB write enforcement or an all-settings equivalence checker. No claim that all managers/providers can apply every custom isolation level.

The old 2014 article demonstrates Hibernate connection providers and JTA isolation routing using historical XML/Bitronix APIs. Keep the lesson (measure actual JDBC/database isolation and distinguish defaults from per-transaction overrides), not the legacy configuration. JTA standard does not expose portable per-transaction isolation selection; Spring JtaTransactionManager normally rejects non-default isolation. allowCustomIsolationLevels=true alone is not proof that the resource uses that isolation. A provider-specific integration/routing policy needs actual DB verification and recovery tests.

| Isolation / failure | PostgreSQL17 | Oracle19c |
| --- | --- | --- |
| READ UNCOMMITTED | Behaves like READ COMMITTED | Not a distinct supported JDBC isolation |
| READ COMMITTED | New statement snapshot | Statement-level read consistency |
| REPEATABLE READ | Transaction snapshot, no phantom in ordinary snapshot reads; write skew possible | Not a separately supported level |
| SERIALIZABLE | SSI detects unsafe dependency patterns, 40001 retry | Transaction snapshot; ORA-08177 conflict when updating data changed after snapshot; do not infer PG SSI cross-row protection |
| Statement error | Explicit TX generally aborted until rollback/savepoint | Failed DML normally rolls back statement; application/JPA may still require whole-unit rollback |
| Read-only | SET TRANSACTION READ ONLY can enforce DB restriction | SET TRANSACTION READ ONLY provides transaction-level read consistency and restrictions; distinct from Spring hint |
| Driver/pool | pgJDBC isolation, autocommit and connection state | ojdbc supported levels, actual session/transaction settings; avoid unsupported REPEATABLE READ |

See [DB comparison](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md) and [Oracle manual](../VM-15-ORACLE-TRANSACTION-BOUNDARY-EXERCISES.md). A first-level cached entity can hide DB changes independent of isolation; use a scalar DB query for the relevant snapshot proof. Read-only routing is a separate policy and replica visibility can lag.

## 5. JTA is coordination; XA is a participant contract

| Layer | Responsibility |
| --- | --- |
| Spring @Transactional / TransactionInterceptor | Declarative boundary and selection of configured transaction manager |
| RESOURCE_LOCAL / JpaTransactionManager | One local JPA resource transaction, compatible JDBC access |
| Spring JtaTransactionManager | Spring adapter to an actual Jakarta Transactions provider |
| JTA provider (e.g. Narayana / managed server) | Global transaction lifecycle, enlist/delist, coordinator decision and recovery |
| XADataSource / XAResource / Xid | Driver and resource-manager branch protocol |
| DB prepared transaction | Durable participant-side prepared state, locks and outcome |

A second DataSource or another transaction-manager qualifier does not automatically enlist it in one atomic global unit. Real JTA needs compatible Jakarta APIs, a supported coordinator and XA-aware connection/resource wrappers, JTA persistence unit/provider integration, resource identity and recovery configuration. Use stable resource names, persistent decision logs, appropriate permissions, compatible drivers and actual recovery tests. A Kafka producer transaction, REST request or email is not automatically an XA resource. For a single DB, a local transaction is simpler; outbox + idempotent consumers may suit DB+messaging, Saga a long-running business workflow. XA is appropriate for a genuinely required atomic commit decision across supported transactional resources with operational readiness.

~~~mermaid
sequenceDiagram
 participant C as Durable coordinator
 participant A as XA participant A
 participant B as XA participant B
 C->>A: start / end / prepare
 C->>B: start / end / prepare
 A-->>C: XA_OK
 B-->>C: XA_OK
 C->>C: Persist commit decision
 C->>A: commit(xid, false)
 C->>B: commit(xid, false)
 Note over C,B: Recover incomplete branches using durable decision
~~~

Before a durable commit decision a failed prepare can require rolling back all branches. After that decision, recovery completes it; do not guess rollback based on a timeout or age. Prepared work may hold locks and obstruct maintenance. A read-only vote can omit phase two; one-phase optimization has a different contract. XA coordinates commit outcome, not necessarily a globally synchronized read snapshot; existing [prepared SQL test](../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java) demonstrates the visibility gap when independent participants are resolved sequentially. Heuristic/unknown outcomes require operational reconciliation.

### Actual driver-level evidence, not a homemade coordinator

[PostgresXaResourceIT](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresXaResourceIT.java) uses real pgJDBC PGXADataSource and PG17 with max_prepared_transactions=8 in its disposable container. Xid contains a format ID, global transaction ID and branch qualifier. Test one calls start, DML, end(TMSUCCESS), prepare, closes the original physical XA handle, observes uncommitted work still invisible, recovers the Xid using a fresh handle and commits with onePhase=false. Test two prepares two independent branches in the **same database** with the same global ID but different qualifiers, recovers both and explicitly rolls them back. Cleanup only resolves exact generated disposable Xids. These are participant tests, not JTA enlistment, a multi-resource coordinator, stable transaction log, crash/restart durability, distributed snapshot or real Oracle proof. The combined recovery scan flags are pgJDBC fixture behavior; production recovery must follow the actual driver/provider contract including scan lifecycle and resource identity. PostgreSQL driver has XA interleaving/suspend-resume limitations; do not assume a different driver's behavior.

PG17 requires max_prepared_transactions to be configured and monitors pg_prepared_xacts. Oracle uses OracleXADataSource/Oracle XA resources and its own recovery views/privileges (e.g. DBA_2PC_PENDING for applicable in-doubt transactions and DBA-approved XA recovery). Never resolve a production prepared branch independently of coordinator state. See Oracle driver docs and the manual planning exercise. No Oracle or JTA manager dependency added. The historical source's Narayana wrapper and isolation settings are a conceptual integration outline, not copy-paste validated configuration for our pinned stack.

## 6. Practical test gate and decision

Seven actual Spring PG17 methods ([code](../src/test/java/bg/hristomanov/education/transactionboundaries/PostgresSpringTransactionBoundaryIT.java)) and two XA PG17 methods ([code](../../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresXaResourceIT.java)); mandatory CI reports. Existing H2 propagation, real PG anomalies, lock and prepared-transaction evidence retained. Run:

~~~bash
mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresSpringTransactionBoundaryIT verify
mvn -pl database/transaction-labs -Ppostgres-integration -Dit.test=PostgresXaResourceIT verify
~~~

[Exercises](../EXERCISES-TRANSACTION-BOUNDARIES.md) · [NotebookLM](../NOTEBOOKLM-TRANSACTION-BOUNDARIES.md) · [Oracle19c manual](../VM-15-ORACLE-TRANSACTION-BOUNDARY-EXERCISES.md). CI pending. No new dependency or production configuration change. Use service-owned short RESOURCE_LOCAL work where possible, prove resource participation, choose isolation and retries for the actual invariant, and only adopt JTA with a real recoverable coordination requirement.

## Original sources (direct sections reviewed 2026-12-01)

- [The best way to use the Spring Transactional annotation (2022-01-19)](https://vladmihalcea.com/spring-transactional-annotation/)
- [Spring Transaction Best Practices (2022-06-22)](https://vladmihalcea.com/spring-transaction-best-practices/)
- [RESOURCE_LOCAL JPA Transaction Type (2024-10-14)](https://vladmihalcea.com/resource_local-jpa-transaction-type/)
- [JTA Transaction Type (2024-11-14)](https://vladmihalcea.com/jta-transaction-type/)
- [A beginner's guide to transaction isolation levels in enterprise Java (2014-12-23)](https://vladmihalcea.com/a-beginners-guide-to-transaction-isolation-levels-in-enterprise-java/)

Primary contracts: [Spring transaction propagation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html), [transaction annotations and rollback policy](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html), [JpaTransactionManager](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/JpaTransactionManager.html), [JtaTransactionManager](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/jta/JtaTransactionManager.html), [Jakarta Transactions 2.0](https://jakarta.ee/specifications/transactions/2.0/), [pgJDBC XA](https://jdbc.postgresql.org/documentation/publicapi/org/postgresql/xa/PGXAConnection.html), [PG17 isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [Oracle19c concurrency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html), [Oracle19c distributed transactions](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/distributed-transactions.html).

## AJ2 — Session.doWork / doReturningWork

[Original article](https://vladmihalcea.com/hibernate-session-dowork-doreturningwork/) explains access to the currently enlisted connection and reading JDBC isolation. Hibernate-specific doWork performs an action; doReturningWork returns a value. Both use a provider-owned connection; close statements/result sets, not the connection itself, and do not commit, rollback or set autocommit inside the callback. A network timeout is not the same as a JDBC statement timeout or an end-to-end deadline. If changing connection settings, account for pool reset and driver behavior; no timeout setting is changed by this test.

New shared contract reuses the versioned TaskRow: a pending managed title edit is invisible to direct JDBC before flush; after flush, JDBC sees the uncommitted title within the same transaction. An explicit guarded JDBC update changes status and increments version, but the managed entity remains stale until refresh. Both ORM and JDBC changes roll back together; a new session sees original title/status/version. This complements the existing Spring/JdbcTemplate participation lab and does not add another transaction manager. External DML must coordinate version, lifecycle/audit and cache invalidation; our fixture disables L2/query cache. Refresh may discard local edits. PG17/Oracle19c both support local JDBC transactions, but error handling and DDL commit semantics differ; repeat only in an authorized disposable Oracle schema. [Shared test](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [Session 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Session.html). Oracle manual-only, new test awaits CI.
