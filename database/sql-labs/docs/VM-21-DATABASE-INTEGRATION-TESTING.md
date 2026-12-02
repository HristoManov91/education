# VM-21/25 — Database integration testing: engine, lifecycle, isolation and CI

> [Existing Testcontainers lesson](../../../spring/testing/testcontainers/README.md) · [Test-managed vs actual transaction boundaries](../../../persistence/hibernate-performance/docs/VM-21-TRANSACTION-BOUNDARY-TESTING.md) · [Flyway](VM-25-FLYWAY-MIGRATIONS.md). Extend existing modules, no new dependencies. [Six real PostgreSQL17 test contracts](../src/test/java/bg/hristomanov/education/sql/PostgresIntegrationIsolationIT.java), normal storage and opt-in tmpfs runs guarded in CI. [Oracle19c manual Java harness](../manual/oracle/OracleIntegrationBoundaryLab.java) uses an approved external JDBC driver and disposable schema; no Oracle runtime claim. [Database index](../../README.md).

## 1. Production case — green tests, broken Oracle report

A Spring Data repository returns expected rows in H2; the same code fails on Oracle 19c because a native query, nullable composite key, function, sequence, or DDL contract differs. Another test uses a rollback transaction and cannot detect a missing service transaction or commit-time error. CI is slow, so developers start skipping integration tests. A flaky CDC test assumes server cleanup happens synchronously after a JDBC close.

Choose the least expensive test that proves the relevant contract, not one engine or test type for everything.

| Level | Problem / use | Not sufficient for / cost |
| --- | --- | --- |
| Pure unit test | validation, calculations, state machine, cursor codec | actual SQL, isolation, generated query |
| Mocked repository in service test | orchestration / failure branch | database constraints, result cardinality, commit |
| H2 embedded/slice | quick mapping and portable repository smoke tests | vendor SQL/types/locking/DDL, target execution plan |
| Real target DB integration | dialect, JDBC binding, migration, constraints, commit, concurrency | production scale/network, HA, crash durability unless explicitly tested |
| System integration / QA | real application boundary, broker, network, versions/configuration | slower, shared environment risks; isolated synthetic data and separate SLO/benchmark |
| Recovery/load test | crash, restart, failover, representative workload and retention | not ordinary per-PR fixture; expensive, controlled environment |

A passing H2 Oracle compatibility mode test does not execute Oracle. The new fixture verifies actual engine metadata and demonstrates that H2 Oracle mode maps an empty string to NULL whereas PostgreSQL preserves an empty value. This proves only those two executed engines' behavior; see existing [Oracle types comparison](VM-20-SQL-TYPES-CONSTRAINTS.md#semantics) and manual harness for Oracle evidence.

## 2. Testcontainers lifecycle and Spring Boot

Repository versions: Java25, Spring Boot 4.1.1 and Testcontainers 2.x, as configured in module POMs. Reuse typed org.testcontainers.postgresql.PostgreSQLContainer, not older deprecated import examples. Testcontainers runs the requested engine in an isolated runtime and publishes mapped connection information; a listening port is not a guarantee of application schema readiness. Assert database engine and major version, apply required migrations, check required features. A major-version tag such as postgres:17-alpine is not an immutable digest; record actual minor version and image digest for reproducible failures, pin tested patch/digest when strict reproducibility matters.

~~~mermaid
flowchart TD
  A["One disposable container for compatible tests"] --> B["Wait for actual DB readiness"]
  B --> C["Owned schema/database or isolated keys"]
  C --> D["Migrate + seed"]
  D --> E["Execute actual transaction(s)"]
  E --> F["Observe from independent session"]
  F --> G["Close connections; clean owned fixture"]
  G --> H["Reuse process only if isolation verified"]
~~~

Lifecycle options:
- Instance @Container starts/stops per test method: stronger process isolation, greater startup cost.
- Static @Container with JUnit extension: generally one per test class, not automatically one per whole suite. Testcontainers JUnit extension's parallel execution support is limited; don't assume it is safe to share mutable fixtures across concurrent tests.
- Manually managed singleton container: one start for compatible classes in a JVM, explicit ownership/cleanup; don't combine a singleton with extension-managed per-class shutdown. A cached Spring ApplicationContext can otherwise point to a stopped container.
- Spring Boot @TestConfiguration bean with @ServiceConnection (or @ImportTestcontainers): container lifecycle follows cached Spring context. Prefer when dependent beans must be initialized/destroyed while container remains alive. @DynamicPropertySource is a useful fallback where service connection factories do not cover the resource; changing supplier values in subclasses can invalidate a previously cached context. Use context-owned lifecycle or an explicitly separate context where necessary.
- Cross-run reusable containers are experimental and documented as unsuitable for CI; stale schema/state, secrets and process cleanup become the developer's responsibility. Do not enable globally. Reusing an ordinary container within a single deterministic suite is a different technique.

Illustrative Spring configuration (test scope; no new Spring bean test in this batch):
~~~java
@TestConfiguration(proxyBeanMethods = false)
class DatabaseTestConfiguration {
    @Bean @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    }
}
~~~

Import into compatible tests with @Import. Existing [Spring Boot service connection test](../../../spring/testing/testcontainers/src/test/java/bg/hristomanov/education/containers/SpringBootServiceConnectionIntegrationTest.java) and [property fallback example](../../../spring/testing/testcontainers/src/test/java/bg/hristomanov/education/containers/DynamicPropertySourceFallbackIntegrationTest.java) are linked; the fallback's existing disabled status is not changed. The new tests use raw JDBC to isolate database semantics, not an actual new Spring context lifecycle test.

Spring TestContext cache keys depend on configuration, profiles, property sources, overrides and customizers; JVM forks do not share the cache. Reduce avoidable unique configurations, use common test configuration, inspect org.springframework.test.context.cache DEBUG statistics and measure startup cost. @DirtiesContext is for genuinely invalidated context, not ordinary DB row cleanup. Never use parallel execution merely to hide poor isolation; partition fixture ownership and budget Docker CPU, RAM, DB connections, brokers and ports.

## 3. Shared process does not mean shared test data

The new PostgresIntegrationIsolationIT starts one disposable PG17 process for six tests. Schema.create generates an identifier from a UUID, creates only an owned schema in that test container and uses Connection.setSchema. Close connections first, then DROP SCHEMA for the owned fixture in try-with-resources. Never accept a caller-supplied SQL identifier, use a broad cleanup against a shared database, or fall back to a localhost/production URL when Docker fails. Testcontainers URL is the only PG target in this class.

| Isolation choice | Choose when | Limitations |
| --- | --- | --- |
| Test transaction rollback | same thread/connection, simple repository query | worker commits, REQUIRES_NEW, external I/O, DDL and commit errors not rolled back |
| Scoped DML cleanup | owned IDs/tenant/job in dedicated schema | FK order, stale rows and sequence state; cleanup must cover every path |
| Schema per test/class | SQL names/types/migrations can be isolated cheaply | shared instance settings/roles, extensions and resources; search_path/session reset |
| Database/container per class | incompatible configuration (WAL, extensions, version, destructive tests) | startup/memory budget |
| Container per method | process-level isolation or explicit restart contract | high cost; reserve for necessary cases |

The schema fixture is not a security sandbox: the test account can read other schemas if permitted. Oracle schema is tied to a DB user; use a pre-provisioned disposable owner/schema or approved per-worker schemas with controlled privileges/quotas. ALTER SESSION SET CURRENT_SCHEMA does not change authenticated identity or grant privileges; do not casually switch a pooled connection. Oracle19c has DDL implicit commits; no portable equivalent to wrapping CREATE/DROP and fixture DML in one rollback transaction. Oracle GTT definitions persist in schema; row scope depends on ON COMMIT, unlike PostgreSQL CREATE TEMP TABLE ON COMMIT DROP. Use separate temporary/session contracts and cleanup.

Evidence: two schemas hold the same table/key with different values, independently queried and removed; one test connection rolls back while the other connection's committed write remains; PG temp table visible only in its session, ON COMMIT DROP removes it. No multi-tenant security or parallel suite proof.

## 4. Actual transaction tests and asynchronous cleanup

Spring test-managed @Transactional can hide missing service AOP boundary: a repository operation joins the outer test transaction. Flush is not commit. Test real service method outside test-managed transaction when validating production boundary; observe from another connection/fresh persistence context. TestTransaction can deliberately end a test-managed transaction for commit cases. REQUIRES_NEW, HTTP server thread, async executor, and preemptive timeout code may execute outside the outer rollback. Never assume a rollback test cleans their durable effects. Explicitly own and remove data; use nonpreemptive/appropriate bounded wait mechanisms.

For concurrency, use separate physical sessions, deterministic barriers/latches or observed lock dependencies, bounded timeouts, assertions of persisted state and exact error codes. Don't assert one specific elapsed time. The existing [transaction anomalies](../../transaction-labs/docs/VM-06-07-TRANSACTION-ANOMALIES.md), [bulk absent-key race](VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) and [CDC](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) tests are stronger engine-specific examples.

Real regression from PR #145: a temporary logical replication slot is tied to the server backend; JDBC close does not synchronously prove the backend has finished cleanup. The corrected [CDC test](../src/test/java/bg/hristomanov/education/sql/PostgresCdcIT.java) proves the temporary slot exists before disconnect, then polls its actual absence on an independent connection up to a bounded 5-second deadline. It does not merely sleep for a fixed time or delete the slot to make the assertion pass. A timeout still fails. Use this pattern for genuine eventually observable state; don't turn immediate transaction/constraint invariants into arbitrary retries.

Oracle19c ordinary statement failure often rolls back just that statement, while PostgreSQL explicit transaction can become aborted (25P02 until rollback/savepoint). Test the actual driver and transaction manager, fail at the correct boundary, re-read committed outcomes and classify exact constraint. Neither @Transactional nor H2 establishes Oracle commit semantics.

## 5. Migration testing: empty schema is not the whole problem

Use actual versioned migrations for repository integration rather than relying only on hbm2ddl create-drop. Schema validation is useful but does not check every constraint/index or historical migration. Test both a fresh install and upgrade from the previous production version with representative synthetic legacy rows (including nulls/duplicates/invalid values where meaningful). Verify actual schema, data/backfill, constraints and migration history. For repeated rollout, use the supported migration state, not blind Flyway repair.

The new Flyway fixture writes a V1 migration in a JUnit-owned temp folder, migrates, inserts existing data, adds V2 required status/default/check and migrates again. It verifies legacy values and V1/V2 history. A new V3 first adds a column and then violates an existing CHECK. On actual PG17 with transactional DDL, failure leaves the last good schema and data: no new column and no successful V3. It does not modify an already-applied migration. Existing [Flyway tests](../src/test/java/bg/hristomanov/education/sql/PostgresFlywayMigrationIT.java) cover repeat migrate and checksum mismatch separately. Oracle19c DDL commits implicitly; a failed migration can leave earlier DDL applied even though later step failed. Test actual Oracle baseline and forward repair, verify history and physical schema; no claim Oracle V3 rolls back like PostgreSQL.

## 6. Accelerate without destroying the test contract

Vlad's 2016 and 2017 posts used RAM disks/tmpfs and relaxed durability settings for particular historical suites. Their performance figures are not our benchmark. Do not turn off durability for tests whose purpose is crash recovery, WAL persistence, restart, CDC/replication durability, filesystem behavior or production-like performance. Some PostgreSQLContainer versions default to fsync=off for fast tests: inspect actual SHOW values rather than assume production defaults. Our new lab explicitly sets fsync=on, synchronous_commit=on, full_page_writes=on in both modes. On tmpfs the database still loses data when the mount disappears; those flags do **not** make memory-backed storage durable across stop/crash. Existing labs keep their own configuration.

Order optimization work by evidence:
1. Measure cold image pull, container init/readiness, Spring context creation, schema migration/seed, actual test work and cleanup separately.
2. Keep pure tests outside Docker; use slices/common context configuration where appropriate. Avoid per-method server restart and redundant schema rebuild when isolated data ownership suffices.
3. Reuse one compatible container inside a run; split incompatible state and isolation cases. Choose bounded parallelism only after proving fixture independence.
4. Test storage mode separately. For a small disposable Linux-container dataset, tmpfs can reduce storage overhead, but consumes RAM/cgroup budget and may cause OOM; Docker Desktop uses Linux VM resources. Never mount real database data into test containers or copy production data into a RAM disk.
5. Compare several controlled repeated cold/warm runs on same versions/runner/data/configuration; publish raw durations and variance, not a universal multiplier. Verify all assertions and report counts in each run.

The opt-in property education.pg.tmpfs=true mounts /testtmpfs with 256 MiB budget and sets PGDATA=/testtmpfs/pgdata on the PG17 image. Actual test checks SHOW data_directory, mount type from /proc/mounts and durability settings. With property absent the same test uses default container storage. No host paths, no changes to other classes, no weakening of constraints. These are small correctness runs; not large load measurements.

~~~bash
# full SQL integration suite, normal test storage
mvn -pl database/sql-labs -Ppostgres-integration verify
# same focused six contracts on normal storage
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresIntegrationIsolationIT verify
# separate disposable tmpfs run (Docker supports Linux tmpfs)
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresIntegrationIsolationIT -Deducation.pg.tmpfs=true verify
~~~

CI checks the six normal test reports, then runs the focused tmpfs suite and checks six non-skipped passing tests and the explicit property in the report. That is twelve executions of six distinct contracts, not twelve different tests. If the mount or Docker startup is unavailable, the selected integration job fails rather than silently testing H2. Do not enable reusable containers in CI. Store durations if benchmarking separately; this PR does not assert faster execution.

## 7. Oracle19c integration strategy

| Target | Evidence |
| --- | --- |
| PG17 actual Testcontainers | Six new contracts plus existing SQL/ORM/transaction suites |
| H2 Oracle compatibility mode | H2 behavior only, quick feedback |
| Oracle Database Free / XE containers | real Oracle engine of that edition/version, NOT proof of Oracle19c |
| Oracle19c licensed/approved image or isolated QA database | actual required dialect/RU/driver, migrations and grants; must be provisioned and run separately |

Testcontainers offers Oracle Free and Oracle XE modules; a 23.x Free image is not interchangeable with 19c. For production parity on 19c obtain an authorized image or approved separate test database and compatible JDBC driver, check actual major version, RU, CDB/PDB, NLS, time zone, edition, feature privileges and schema owner; don't assume a public registry image grants 19c licensing rights. Prefer least privilege and environment-secret injection. No automatic Oracle test-container pull or new driver added to this repository.

[Manual Oracle19c JDBC boundary harness](../manual/oracle/OracleIntegrationBoundaryLab.java) uses only standard java.sql in source, requires external approved ojdbc and explicit disposable schema opt-in (EDU_IT_ prefix and matching session/current schema; rejects non-19c). It creates generated owned table names, checks uncommitted/committed visibility from a second session, empty string, duplicate constraint with preceding pending DML, rollback, and deliberate DDL implicit commit; removes only its own created tables. Use an authorized disposable environment; the guards cannot prove a database is nonproduction, so administrator/operator approval remains required. Never run on shared/production schema. No Oracle execution or driver compilation claim.

Example from the manual/oracle directory, after provisioning and injecting required environment values through your approved secret manager (do not put passwords in shell history):
~~~bash
java --class-path /approved/path/ojdbc.jar OracleIntegrationBoundaryLab.java
~~~
See source for required EDU_ORACLE_* variables. Record exact driver/database version, results and failure; do not print secrets. Existing Oracle SQL/manual scripts linked from [DB index](../../README.md) form the remaining target contracts. A dedicated Oracle integration job is a future decision requiring authorized infrastructure and dependencies. For system integration, run production-like topology and workload in QA; one local container does not establish network/HA/performance characteristics.

## 8. Review and decision contract

| Problem | Choose | Trade-off / when not |
| --- | --- | --- |
| pure domain logic | unit | no database evidence |
| simple portable mapping | fast slice + actual target regression | H2 cannot replace real target |
| vendor-specific SQL/migrations | actual target DB | startup, configuration, CI budget |
| many compatible DB tests | one process, owned schemas/fixtures | instance-global state still shared |
| actual commit/concurrency | independent sessions and explicit cleanup | test rollback alone insufficient |
| slow startup | context reuse/measure | never reuse corrupted or stopped resources |
| storage-bound disposable correctness | optional tmpfs experiment | no crash durability/production benchmark |
| Oracle19c target | approved actual 19c integration | Free/XE newer version insufficient, cost/licensing |

[Exercises](../EXERCISES-DATABASE-INTEGRATION-TESTING.md) · [NotebookLM](../NOTEBOOKLM-DATABASE-INTEGRATION-TESTING.md). Tests: actual engine/settings/mount, schema isolation/cleanup, independent commit, temp table boundary, Flyway upgrade/failure, H2 mode negative comparison. PG17 runtime proof only after CI passes; Oracle manual, no full new Spring context or durability benchmark claim.

## Original and official sources (reviewed 2026-12-01)

- Vlad Mihalcea: [The best way to test the data access layer, 2024-01-11](https://vladmihalcea.com/test-data-access-layer/) — distinction between unit, DB integration and system integration. The article discloses Aiven funding; no endorsement or hosted-service dependency. [Testcontainers Database Integration Testing, 2022-08-16](https://vladmihalcea.com/testcontainers-database-integration-testing/) — existing VM-SRC-094, current lifecycle adaptation. [Faster DB integration tests, 2016-04-11](https://vladmihalcea.com/how-to-run-database-integration-tests-20-times-faster/) and [Docker/tmpfs, 2017-02-09](https://vladmihalcea.com/how-to-run-integration-tests-at-warp-speed-with-docker-and-tmpfs/) — historical storage experiments, not copied timings or disabled durability settings.
- [Spring Boot Testcontainers](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html), [Spring TestContext transactions](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html), [context caching](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/ctx-management/caching.html), [dynamic properties](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/ctx-management/dynamic-property-sources.html).
- [Testcontainers lifecycle guide](https://testcontainers.com/guides/testcontainers-container-lifecycle/), [reusable containers (experimental)](https://java.testcontainers.org/features/reuse/), [Oracle Free module](https://java.testcontainers.org/modules/databases/oraclefree/), [Docker tmpfs](https://docs.docker.com/engine/storage/tmpfs/).
- Existing version-specific [PG/Oracle transaction comparison](../../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md) and [Flyway migration lesson](VM-25-FLYWAY-MIGRATIONS.md) link the database docs and tested contracts. Use actual selected versions for deployment.

## Migration and mapping compatibility gate

[VM-25/30 Schema Lifecycle](../../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) connects actual Flyway history to live Hibernate mappings, an old/new compatibility window, required data constraints and PG nontransactional index failure residue. Reuses this chapter's existing transactional-failure evidence; Oracle19c manual-only.

## AJ3 — исторически integration strategies и DB2

[Hibernate integration testing strategies (2013-12-04)](https://vladmihalcea.com/hibernate-facts-integration-testing-strategies/) сравнява target-like DB, in-memory DB, Hibernate schema generation и контролирано разполагане на DDL. Примерът е JPA 2.0 XML/Bitronix JTA, а нашият Java25/Jakarta Persistence 3.2 стек не го възпроизвежда. В production предпочитаме versioned migrations и validation; create-drop може да е разумно в disposable mapping test, но не доказва upgrade от стара схема. [AJ1 schema lifecycle](../../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) и съществуващият [PostgresIntegrationIsolationIT](../src/test/java/bg/hristomanov/education/sql/PostgresIntegrationIsolationIT.java) вече проверяват тези различни договори. Не добавяме дублиран тест или legacy JTA dependency.

[DB2 Express-C container (2017-05-08)](https://vladmihalcea.com/how-to-install-db2-express-c-on-docker-and-set-up-the-jdbc-connection-properties/) е исторически пример за отделни DB engine и JDBC driver. Не копирай стария image, password, license acceptance или dialect setting като актуална инструкция. Ако проектът действително поддържа DB2, избери одобрена версия/image/лиценз/driver, провери host architecture и actual engine metadata, изпълни migration и commit/rollback contract. Не добавяме DB2 към текущата PG17/Oracle19c матрица без бизнес нужда; DB2 concept-only, Oracle manual-only, H2 не доказва Oracle или DB2. Няма ново измерване на ускорението.
