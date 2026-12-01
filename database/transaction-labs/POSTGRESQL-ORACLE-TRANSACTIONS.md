# Transactions, isolation, locking & JDBC — PostgreSQL 17 ↔ Oracle 19c

> Вход: [Database index](../README.md) · [общ урок VM-06](docs/VM-06-MVCC-ISOLATION.md) · [VM-07 locking](docs/VM-07-LOCKING.md) · [VM-15 Spring transactions](../../persistence/repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md). Първо общият инвариант, после DB-specific semantics. PostgreSQL има runnable доказателства, Oracle 19c examples/manual checks не са изпълнени.

## 1. Какво е една транзакция?

Transfer debit + credit трябва да commit-нат заедно или и двете да бъдат отменени. SQL statement, физическа JDBC connection, DB transaction, Spring proxy scope, persistence context, flush и commit са различни понятия. Неуспешен SQL statement не означава непременно, че engine е отменил всички предходни операции.

```mermaid
flowchart TD
  U["Service call through Spring proxy"] --> T["Transaction manager"]
  T --> C["Physical JDBC connection (leased as needed)"]
  C --> D["DB transaction"]
  D --> F["SQL / ORM flush"]
  F --> R{"Business outcome"}
  R -->|"success"| M["Commit"]
  R -->|"failure"| B["Rollback / rollback-only"]
  M --> P["Release resources"]
  B --> P
```

И в двете бази ACID, commit, rollback, savepoint и unique/FK constraints са основата. DDL, error recovery и isolation имат различен contract. Използвай `setAutoCommit(false)` за explicit JDBC unit; завършвай с commit или rollback, не разчитай на close/tool exit/pool behavior. Spring управлява това при правилния transaction manager; не прави manual commit върху Spring-managed connection.

<a id="isolation"></a>

## 2. Isolation и MVCC: какво вижда SELECT

| Въпрос | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Default | READ COMMITTED, нов snapshot за statement | READ COMMITTED, statement-level read consistency |
| READ UNCOMMITTED | третира се като READ COMMITTED | няма отделно ниво |
| REPEATABLE READ | transaction snapshot от първата подходяща statement; write skew е възможен | няма отделно ниво с това име |
| SERIALIZABLE | transaction snapshot + SSI; dangerous dependencies могат да доведат до 40001 | transaction-consistent view; conflict on changed data може да доведе до ORA-08177; не е PG SSI |
| READ ONLY | explicit transaction mode; isolation се избира отделно | SET TRANSACTION READ ONLY дава transaction-consistent view и ограничава DML |
| Storage на версии | MVCC heap tuple versions; vacuum horizon | undo и consistent read спрямо SCN; риск ORA-01555 при недостиг на история |
| Ordinary SELECT | обичайно не блокира DML writer и не е row lock | обичайно не блокира DML writer и използва undo |

### Два SELECT в една транзакция

A reads value 10 → B updates to 12 and commits → A reads again. Under READ COMMITTED A may see 12 on both engines. PG RR / Oracle SERIALIZABLE or READ ONLY give stable view under relevant conditions (не обещаваме, че собствените writes са невидими). EntityManager identity map може да скрие DB behavior; използвай JDBC/clear/refresh когато проверяваш snapshot. Oracle SET TRANSACTION трябва да е първата statement в транзакцията; не използвай PostgreSQL JDBC TRANSACTION_REPEATABLE_READ като Oracle equivalent.

### Write skew: различни редове, един инвариант

При two on-call users each TX reads 2, then deactivates its own row. PostgreSQL RR допуска и двете промени; SSI при SERIALIZABLE може да отхвърли една транзакция с 40001. Oracle SERIALIZABLE не предлага PostgreSQL SSI guarantee; различни rows могат да нарушат predicate invariant, не очаквай механично ORA-08177. Не разчитай и на snapshot trigger. Portable решение: one invariant owner row, atomic conditional update + dependent change in same TX, all writers cooperate, или declarative constraint. See [write skew tests](../sql-labs/docs/VM-06-WRITE-SKEW-TRIGGERS.md), [Oracle two-session scenario](../sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#isolation).

Decision: default READ COMMITTED за кратки operations с explicit constraints; transaction snapshot за consistent reports, ако ресурсните ограничения позволяват; PG SSI при complex predicates с whole-TX retry. За Oracle snapshot не е замяна на business locking. Цената е undo/old-version retention, aborts, contention и retries; алтернативи bounded report, atomic SQL, lock shared owner.

<a id="failure"></a>

## 3. Statement failure, rollback и savepoints

| Случай | PostgreSQL 17 (explicit TX) | Oracle 19c (ordinary DML) |
| --- | --- | --- |
| Duplicate unique key | SQLSTATE 23505; TX става aborted | ORA-00001; обичайно failed statement се отменя, предишни успешни statements остават uncommitted |
| Next ordinary SQL after error | 25P02 until rollback or rollback to prior savepoint | често може да продължи; не означава, че business transaction трябва да commit-не |
| Deadlock | 40P01, victim transaction failed | ORA-00060, Oracle отменя statement на victim; earlier work и locks може да останат |
| Serialization | 40001 | ORA-08177 |
| NOWAIT lock | 55P03 | ORA-00054 (context matters), WAIT timeout може ORA-30006 |
| Savepoint | ROLLBACK TO SAVEPOINT can recover | ROLLBACK TO savepoint; COMMIT/DDL removes savepoints |
| DDL | много DDL са transactional; exceptions e.g. CREATE INDEX CONCURRENTLY | implicit commit before syntactically valid DDL (even failed execution), and after successful DDL |

```mermaid
sequenceDiagram
  participant A as Application
  participant PG as PostgreSQL explicit TX
  participant O as Oracle ordinary DML TX
  A->>PG: INSERT A succeeds
  A->>O: INSERT A succeeds
  A->>PG: INSERT duplicate
  PG-->>A: 23505, failed TX
  A->>O: INSERT duplicate
  O-->>A: ORA-00001, statement rolled back
  A->>PG: SELECT
  PG-->>A: 25P02
  A->>O: SELECT
  O-->>A: may still see uncommitted A
  A->>PG: ROLLBACK
  A->>O: ROLLBACK
```

**Application rule:** за failed business operation rollback whole unit on either DB, even if Oracle permits next SQL. Don't catch and continue just because driver allows it. Not every exception is a recoverable statement error (connection loss, in-doubt commit, deferred constraint failure etc. require distinct handling). PG savepoint can be useful for intentionally isolated optional work; Oracle also has savepoints, but not a new independent TX. ORM flush failure may make persistence context unusable, and transaction manager/provider can mark rollback-only on both; clear/discard appropriately, not simply savepoint SQL and continue with stale managed state. On commit failure close/rollback if possible; if outcome ambiguous, reconcile by stable idempotency key before retry. Never log PII/credentials.

Error classification use SQLException.getSQLState(), getErrorCode(), chained exceptions, driver version and expected violated constraint. Spring DataIntegrityViolationException ≠ always duplicate business key. Oracle vendor codes are positive in JDBC, not strings with ORA prefix. Only retry documented transient categories with bounded backoff and fresh transaction; never retry FK/check/input violations blindly. Confirm on real driver. [Oracle statement atomicity](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/transactions.html), [COMMIT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/COMMIT.html), [PG rollback/savepoints](https://www.postgresql.org/docs/17/tutorial-transactions.html), [PG codes](https://www.postgresql.org/docs/17/errcodes-appendix.html).

<a id="locking"></a>

## 4. Row locks, optimistic concurrency and queue workers

| Technique | Shared decision | Dialect-specific |
| --- | --- | --- |
| Atomic UPDATE ... WHERE quantity>0 | assert affected row=1, no read-then-write race | both |
| Optimistic @Version | stale expected version → update count=0 | generated SQL/errors are driver/provider-dependent |
| Pessimistic SELECT FOR UPDATE | short critical section on actual rows | Oracle FOR UPDATE NOWAIT/WAIT n/SKIP LOCKED; PG NOWAIT/SKIP LOCKED, additional lock strengths |
| FK and lock compatibility | indexed referencing keys where workload needs | Oracle TX/TM and unindexed FK contention; PG KEY SHARE vs NO KEY UPDATE |
| Advisory/user lock | only cooperative protocol, maintain DB constraints | pg_advisory_xact_lock vs DBMS_LOCK REQUEST / release_on_commit |
| Deadlock prevention | consistent acquisition order, bounded transactions, no network waiting | victim behavior and diagnostics differ (section 3) |

Oracle SELECT FOR UPDATE has no PG NO KEY UPDATE syntax. Oracle 19c row_limiting_clause cannot combine with FOR UPDATE: use tested cursor-based bounded claim (batch fetch + lock/mark + commit, account for driver prefetch/locks) or atomic conditional claim; do not mechanically translate PG LIMIT. SKIP LOCKED does not promise fairness or exactly-once. Oracle FK indexing does not follow PG lock matrix; test actual parent delete/key update and child DML. No direct equivalent for every lock; see [VM-07 FK locking](../sql-labs/docs/VM-07-FOREIGN-KEY-LOCKING.md), [advisory locks](../sql-labs/docs/VM-07-POSTGRESQL-ADVISORY-LOCKS.md). Oracle v$session/v$lock vs pg_stat_activity/pg_locks, privileges and minimal safe diagnostics.

<a id="spring"></a>

## 5. Spring @Transactional, propagation, isolation and readOnly

[VM-15](../../persistence/repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md) covers proxy behavior, REQUIRED, REQUIRES_NEW, NESTED and checked exception rules. Those are framework concepts, not Oracle transaction modes.

- REQUIRED: one shared logical transaction, inner failure may mark rollback-only; outer catch cannot promise commit (UnexpectedRollbackException). Even Oracle's statement rollback does not override Spring rollback-only.
- REQUIRES_NEW: independent physical transaction (normally another connection while outer one is suspended). Don't use it simply to hide failures; locks held by outer TX can block inner work, pool exhaustion with concurrent outer TXs. Oracle autonomous PL/SQL transaction is a separate DB construct, not an alias for REQUIRES_NEW.
- NESTED: JDBC savepoint on same connection if supported and correctly configured. JpaTransactionManager generally does not provide nested JPA entity semantics; savepoint rollback doesn't rewind the persistence context. Don't assume rollback of ORM state.
- Isolation: `@Transactional(isolation=Isolation.REPEATABLE_READ)` is not portable to Oracle 19c. Default follows datasource/manager; if participating in existing TX, inner settings normally do not replace outer isolation (consider validateExistingTransaction).
- `readOnly=true`: framework hint, Hibernate flush/read-only optimizations and JDBC hint are not automatically enforced database DML prohibition or replica routing. For explicit DB read-only use transaction-manager support configured/tested against actual database; PG and Oracle SET TRANSACTION READ ONLY differ in snapshot semantics; Oracle SET TRANSACTION must be first. Separate primary/replica datasources and actual lag/stickiness policy.
- Self-invocation bypasses proxy mode, on both databases. Rollback rules configured explicitly for checked exceptions where needed. After failed flush, retry outside failed transaction via distinct proxied boundary.

Example for critical command: non-transactional orchestration → proxied `@Transactional` method reads and updates with version/constraint → exits only on confirmed commit → orchestrator classifies error → bounded retry in new transaction, or reconcile ambiguous commit. Both engines have same service contract, not same exception/SQL details.

Decision: use REQUIRED for one local business unit; REQUIRES_NEW only if independent persistence is intentionally desired; NESTED only for clearly JDBC-savepoint scoped work with managed-state awareness; avoid transaction across HTTP calls. Costs pool leases, concurrency, partial effects and rollback complexity. [Spring propagation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html), [Spring rollback rules](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html).

<a id="resources"></a>

## 6. JDBC connections, sessions, pool and server resources

| Concern | PostgreSQL | Oracle |
| --- | --- | --- |
| Session budget | max_connections, backend work_mem and process overhead | SESSIONS/PROCESSES limits, dedicated/shared server architecture, SGA/PGA and cursors |
| Cursor and statement cache | pgJDBC prepareThreshold / per-connection cache | Oracle implicit/explicit statement caching per physical connection; OPEN_CURSORS relevant |
| Read consistency pressure | long TX holds old snapshot, vacuum horizon | undo retention and long cursor read, ORA-01555 |
| Connection state | isolation, schema/search_path, timezone, SET | isolation, current_schema, NLS, module/action, PL/SQL package state |
| Health/diagnostics | pg_stat_activity, locks | V$SESSION, V$TRANSACTION, V$RESOURCE_LIMIT where allowed |

Hikari pool close returns a lease; it does not normally destroy the physical session. Hikari resets certain standard JDBC state but not arbitrary SQL session changes, application context or package state. Avoid changing these on borrowed connection or explicitly restore, evict on unreliable cleanup. Do not retain open ResultSet/LOB/connection beyond owning scope. Pool size across instances plus scheduled jobs must respect measured DB budget; Oracle sessions are not 1:1 with processes in all server modes. Use actual metrics, avoid rules like pool=100 for all deployments. Lazy acquisition delays actual checkout but still may occur for transaction setup depending on provider/config. `provider_disables_autocommit` is an explicit contract with datasource (must really be disabled), never enable blindly. [VM-05](docs/VM-05-JDBC-POOL.md), [VM-26](VM-26-POOL-BACKPRESSURE.md), [JDBC details](../../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#jdbc), [Oracle JDBC coding tips](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/JDBC-coding-tips.html).

<a id="manual"></a>

## 7. Practice and evidence

**PostgreSQL automated:** [PostgresTransactionLabIT](src/test/java/bg/hristomanov/education/tx/PostgresTransactionLabIT.java), [write skew and FK](../sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java), [Hikari](src/test/java/bg/hristomanov/education/tx/PoolAdmissionGateTest.java), [Spring propagation H2](../../persistence/repository-unit-of-work/src/test/java/bg/hristomanov/education/uow/VladSpringTransactionsTest.java). Run appropriate existing `-Ppostgres-integration` profile, H2 only for framework semantics.

**Oracle manual-only:** [transaction script](../sql-labs/sql/oracle/vm116-transactions.sql) demonstrates statement failure vs business rollback, savepoints and DDL commit boundary in a disposable schema. [SQL*Plus/SQLcl two-session instructions](ORACLE-TRANSACTION-EXERCISES.md) for read consistency, conflicting locks, deadlock, serialization and upsert. Never run on production/shared schema. Record engine/driver, session setup, observed values/errors and commit/rollback behavior. No Oracle CI.

## Official sources

[Oracle 19c transactions](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/transactions.html), [concurrency and consistency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html), [SET TRANSACTION](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SET-TRANSACTION.html), [COMMIT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/COMMIT.html), [PG17 isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [PG explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [PG serialization failure handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html). Version baseline verified from official references, runtime on Oracle remains unverified.

## Практическо надграждане — Spring Persistence

[Physical connection checkout and routing](../../persistence/hibernate-performance/docs/VM-26-SPRING-READ-WRITE-ROUTING.md) — актуален Spring Data/JDBC contract, H2/PG test contracts and Oracle19c comparison where applicable.

## JPA ниво — lock modes и aggregate versioning

[JPA lock mode → действително SQL поведение в PostgreSQL/Oracle](../../persistence/hibernate-performance/docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [ALL/DIRTY и retry error policy](../../persistence/hibernate-performance/docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) · [Oracle manual aggregate locking](ORACLE-JPA-LOCKING-EXERCISES.md). Общи JPA принципи, PostgreSQL 17 / Oracle 19c различия, practically verifiable H2/PG contracts; Oracle SQL е manual-only.

## Multi-tenant session and transaction state

Tenant context е отделен от isolation. PostgreSQL transaction-local setting и Oracle session context имат различен lifecycle; Oracle CURRENT_SCHEMA не дава допълнителни права. [VM-32 — Multi-tenancy](../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.

## Practical extension: atomic invariant and error recovery

[VM-06/07](docs/VM-06-07-TRANSACTION-ANOMALIES.md) · [PG17 tests](src/test/java/bg/hristomanov/education/tx/PostgresTransactionAnomaliesIT.java) · [Oracle19c two-session manual exercises](EXERCISES-TRANSACTION-ANOMALIES.md). Explicit business conditional DML, snapshots, ordinary failed statements and savepoint boundaries, timestamp precision. Oracle manual-only.

## Stored routine transaction ownership

[VM-23 routine contracts](../sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md#4-transactions-who-owns-commit): PG17 explicit CALL rejects COMMIT, ordinary Oracle19c PL/SQL may commit caller work. PG real tests and Oracle manual negative control. No Oracle runtime evidence.

## Driver statement cache and physical session resources

[VM-18](docs/VM-18-JDBC-STATEMENT-CACHING.md) — per-physical pgJDBC and Oracle JDBC caching, server plan/cursor distinctions, typed binds, compatible DDL and connection budgets. PG17 tests, Oracle19c manual-only.

## Pagination under concurrent writes and consistent report counts

[Advanced pagination](../sql-labs/docs/VM-13-ADVANCED-PAGINATION.md) demonstrates real PG17 insert/delete offset drift, mutable-key seek limitations, and content/count mismatch at READ COMMITTED vs stable REPEATABLE READ; Oracle19c READ ONLY / SERIALIZABLE comparison and manual two-session schedules.

## JSON updates and aggregate concurrency

[Advanced JSON](../sql-labs/docs/VM-22-23-ADVANCED-JSON.md) compares stale whole-document replacement, PG17 jsonb_set and Oracle19c JSON_MERGEPATCH (null deletion), numeric version CAS and managed-state refresh/rollback. JSON keys in one row do not have independent row locks; Oracle manual-only.

## Bulk import failure and MERGE concurrency

[VM-24 advanced bulk import](../sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) verifies PG17 actual unique lock wait with ON CONFLICT success versus MERGE 23505, COPY conversion versus constraint error, atomic target/receipt rollback. Oracle19c manual MERGE race and FORALL SAVE EXCEPTIONS (partial pending work), explicit rollback; no Oracle runtime evidence.

## Actual test-boundary and cleanup contracts

[VM-21/25 integration testing](../sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) adds separate-session commit/rollback, schema/temp table lifecycle and PG17 upgrade/failure tests, plus Oracle19c manual JDBC visibility/statement-error/DDL-commit harness. H2 modes, tmpfs and container/context reuse are explicitly scoped.

## Advanced Spring transaction boundaries and XA

[VM-05/06/15](../../persistence/hibernate-performance/docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) links actual same-resource JPA/JDBC participation, local transaction boundaries, isolation validation and two pgJDBC XA participant contracts; [Oracle19c manual](../../persistence/hibernate-performance/VM-15-ORACLE-TRANSACTION-BOUNDARY-EXERCISES.md) distinguishes actual session identity, supported isolation levels and XA recovery planning. No real Oracle or JTA coordinator execution.
