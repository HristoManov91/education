# VM-25/30 — Flyway, schema validation and compatible deployments

> Java 25 · Spring Boot 4.1.1 / Hibernate 7.4 · actual PostgreSQL 17 migration + ORM integration tests (seven intended methods, CI pending). Oracle19c manual-only. Reuse the repository's existing BOM-managed Flyway dependencies at test scope in the Hibernate lab; no production dependency or new module. The new isolated tests use real Flyway and explicit Spring initialization, not Boot Flyway auto-configuration.

[VM-25 Flyway basics](../../../database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md) · [integration-test upgrade path](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) · [VM-30 upgrade portability](VM-30-HIBERNATE-UPGRADE-PORTABILITY.md).

## 1. Production case — two application versions, one database

A Spring service must add a required document status and retire an obsolete note column. Blue/green or rolling deployment means old and new processes can access the same schema during the overlap. Running every pending migration before deploying a new process is not automatically safe: dropping a column still used by an old process breaks it. A green migration history also does not prove that the ORM mapping or business constraints match the live database.

~~~mermaid
flowchart TD
 A["Reviewed versioned migrations"] --> B["Migration job: expected DB + owner/schema"]
 B --> C["Flyway history verification and pending migrations"]
 C --> D["Live-schema metadata / invariant checks"]
 D --> E["Hibernate mapping validation"]
 E --> F["Old/new app compatibility and read/write tests"]
 F --> G["Controlled rollout + observation"]
 G --> H["Contract only after old writers/readers retire"]
~~~

Keep history, structural compatibility and business correctness as separate gates. The synthetic fixture has two model versions for the same table in separate persistence units, not a simultaneous multi-node rollout.

## 2. Flyway owns evolution; Hibernate verifies mappings

Versioned V migrations are applied according to version/history; once deployed, keep them immutable. Repeatable R migrations can be useful for replaceable views/routines with checksum-based reapplication; design them for their dependency order and replay semantics, not for unreviewed destructive changes or business data imports. Configure explicit dialect-specific locations and test the actual target. Baseline acknowledges an existing starting version; it does not reconstruct or verify that historical DDL actually ran. The historical Flyway article enables baselineOnMigrate; our lab deliberately disables it. A non-empty unmanaged schema must trigger an explicit review of target identity, existing objects/data and approved baseline, not an automatic bypass.

| Gate | Checks | Does not establish |
| --- | --- | --- |
| Flyway validate | Applied/resolved migration identity, checksum and history consistency | Live object definitions or business rows match intent |
| Hibernate validate | Supported, mapped database structures against provider metadata | Complete schema diff, all constraints/defaults/triggers, data correctness |
| Metadata and invariant checks | Specific live constraints, indexes, grants, defaults and row invariants | Every application workflow succeeds |
| Real integration tests | Selected read/write/rollback and old/new compatibility | Zero downtime, performance or every production data distribution |

Use one schema evolution mechanism. For Boot 4, use the appropriate starter/module and vendor support per BOM and edition. Example application configuration (illustrative, not activated by this lab):

~~~properties
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration/{vendor}
spring.flyway.baseline-on-migrate=false
spring.flyway.clean-disabled=true
spring.jpa.hibernate.ddl-auto=validate
~~~

For an external migration job instead, disable app-owned migration explicitly, verify schema readiness before starting the application, and use a runtime principal without schema-changing permissions where feasible. Migration and application credentials can differ; verify that both resolve the same intended database/schema/objects. In Boot, database initializers and dependent EntityManagerFactory are ordered by its initialization infrastructure. In an explicitly configured Spring context use a genuine dependency on the migration initializer, not an arbitrary ordering annotation or a race between threads. Do not mix Hibernate update/create-drop, schema.sql and Flyway as parallel owners. Test overrides must not accidentally reach production.

## 3. Expand → compatibility window → contract

| Stage | Old model | New model | Required action |
| --- | --- | --- | --- |
| V1 | Supported | Missing status column | Old app only |
| V2 | Supported | Supported | Expand, deploy new version; retain old column and default |
| V3 | Missing legacy_note | Supported | Contract only after retirement and approved data retention |

- [V1 create](../src/test/resources/vm25/schema-lifecycle/V1__create_document.sql): id, title, nullable legacy_note.
- [V2 expand](../src/test/resources/vm25/schema-lifecycle/V2__expand_with_status.sql): status NOT NULL DEFAULT OPEN and a named CHECK. Old writers omit the new column; the database default gives the intended status. Both mappings validate and can read/write the same database. Existing rows get the default. This is safe only because OPEN is the approved semantic default and old code does not need to understand new status transitions.
- [V3 contract](../src/test/resources/vm25/schema-lifecycle/V3__contract_legacy_note.sql): drop the obsolete column only after old readers/writers, jobs, reports, clients and rollback candidates are retired. Preserve required historical data before dropping. App rollback to V1 after V3 is not guaranteed possible.

The test applies migrations to explicit targets and uses separate actual Hibernate SessionFactories to exercise old and new persistence units during V2. It also checks that the new mapping fails on V1 and the old mapping fails on V3; committed rows survive, rerunning migration at V3 has no work. This small additive example is NOT a generic column rename recipe. For a live rename/type change, expand with a second representation, define synchronization/dual-write and compatibility policy for all writers, backfill in resumable bounded chunks, verify parity, switch readers/writers, then remove the legacy representation in a later release. Avoid one giant transaction; plan capacity, replication lag, conflicts and restartable checkpoints. See [bulk import and resumability](../../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md).

V2 and V3 are included together only in a lab folder with explicit target versions. Do not ship destructive contract migrations into a real auto-migrate release before its retirement gate is met. A rolling deployment needs measured lock/retry/availability evidence; the fixture proves compatibility of chosen mappings and rows, not continuous availability.

## 4. What Hibernate validation does (and does not do)

Hibernate's validate action checks mappings without intentionally changing the application schema. It catches missing mapped tables/columns and incompatible supported types; sequence and other validation details depend on provider/dialect/version. Since Hibernate 7.3 there are also configurable index and unique-key validation options (SchemaToolingSettings.INDEX_VALIDATION and UNIQUE_KEY_VALIDATION). Do not copy older blanket statements that indexes and unique keys can never be validated. Check exact settings and mapped metadata. Do not assume complete coverage of physical indexes, FK/CHECK constraints, nullable/default semantics, precision, expression/partial indexes, trigger behavior, grants, synonyms or data invariants. Test what matters explicitly.

Jakarta Persistence 3.2 exposes EntityManagerFactory.getSchemaManager().validate(); validation scope is provider-dependent. Hibernate also exposes its schema manager convenience API. The 2023 source suggests one dedicated schema-validation test rather than repeating validation at every test-context bootstrap. This remains a useful optimization for identical mapping/migration/dialect contexts, but keep a real migration + validation gate per supported schema/DB/ORM combination and production deployment controls. Never disable the only validation check to save startup time; measure before changing policy. No author timing or startup speed claim is reproduced. Use the public API rather than copying the article's historical internal SPI timing code.

The new negative tests deliberately introduce out-of-band drift in a disposable schema:
- Drop a mapped column: Flyway history still validates, Hibernate rejects the missing column, and validate does not recreate it.
- Change a mapped VARCHAR to INTEGER: Hibernate rejects the type mismatch; metadata proves the physical type remains INTEGER.
- Drop a business CHECK not declared by the entity mapping: Flyway and Hibernate validations pass, but an invalid status is now insertable. Before dropping it the same insert receives SQLSTATE 23514. This is evidence of a concrete unmapped invariant gap, not a claim that Hibernate never validates constraints.
- Initialize a non-empty unmanaged schema: baselineOnMigrate=false prevents silent adoption, and pre-existing unrelated data stays unchanged.
- Start a real AnnotationConfigApplicationContext: the explicit migration bean is initialized before the validating EntityManagerFactory. Programmatic JPA schema validation also runs. This is explicit configuration, not a new Boot Flyway starter/auto-configuration test.

In production combine actual migration history, catalog checks, schema drift tooling (edition/features may vary), business invariant queries, permissions review and realistic integration tests.

## 5. Transactional DDL and nontransactional exceptions

PostgreSQL supports transactional DDL for many commands; Flyway normally executes each transactional migration separately. Previous successful migrations are not automatically undone when a later one fails. Grouping pending scripts is a separate option and is not suitable indiscriminately for mixed transactional/nontransactional work. Our existing [PG integration-test upgrade path](../../../database/sql-labs/docs/VM-21-DATABASE-INTEGRATION-TESTING.md) tests a failed transactional migration.

PG CREATE INDEX CONCURRENTLY cannot run inside a transaction block. It uses multiple phases and may leave an invalid physical index after a uniqueness failure; an invalid unique index may still have effects on writes depending on the failure phase. Concurrent does not mean lock-free or zero overhead. Observe lock waits, write latency, disk/CPU/IO, pg_stat_progress_create_index and pg_index.indisvalid/indisready. Do not use IF NOT EXISTS to silently accept an invalid/wrong-definition index. The seventh new test uses direct JDBC (not Flyway execution) to observe transaction-block rejection (25001), duplicate failure (23505), invalid index residue and a valid rebuild after controlled cleanup in its own disposable schema. Flyway history remains green for the out-of-band attempt.

For a real Flyway migration containing CREATE INDEX CONCURRENTLY, isolate the operation in a separate versioned script, review per-script executeInTransaction=false and Flyway PostgreSQL transactional.lock=false (session advisory lock instead). Check exact Flyway version/configuration and rehearse; this chapter has no executed nontransactional Flyway test. Do not disable transactions globally or assume every index build must be concurrent.

Oracle issues an implicit commit before syntactically valid DDL (even if execution fails) and after successful DDL. A script containing DML, successful DDL, then failed DDL can leave both data and schema changes committed. Flyway cannot make this atomic simply by enabling transactions. Inspect actual dictionary state and history; do not blindly repeat an already partially applied script. See the [Oracle manual](../VM-25-ORACLE-MIGRATION-EXERCISES.md).

## 6. PostgreSQL 17 ↔ Oracle 19c

| Concern | PostgreSQL17 | Oracle19c |
| --- | --- | --- |
| Schema identity | Database + schema/search_path | Service/PDB + schema/owner/current_schema |
| Transactional DDL | Many statements rollback; exceptions | Implicit commits around DDL |
| Add status | VARCHAR(16) NOT NULL DEFAULT | VARCHAR2(16) NOT NULL DEFAULT; empty string treated as NULL |
| Boolean / numeric | Native SQL boolean, bigint | No SQL boolean column in 19c; NUMBER/CHAR with explicit policy and constraints |
| Constraint rollout | CHECK/FK NOT VALID then VALIDATE; not all constraint types | ENABLE NOVALIDATE then ENABLE VALIDATE; inspect status and validated flag |
| Online index work | CREATE INDEX CONCURRENTLY, special transaction mode | CREATE INDEX ... ONLINE where supported; edition/feature and locking checks |
| Catalog checks | information_schema, pg_catalog, pg_constraint/pg_index | USER_/ALL_ views, USER_CONSTRAINTS/USER_INDEXES; verify actual owner and privileges |

Even additive ALTER TABLE operations can acquire locks. PG adding a nonvolatile default can avoid a full rewrite in supported cases, not avoid every lock; Oracle fast-add behavior depends on table and feature restrictions. Validate lock/maintenance budgets, storage, replication/undo/redo and privileges before rollout. Do not copy PG SQL types, syntax, SQLSTATE handling, online-index or rollback assumptions into Oracle migrations.

## 7. Failure recovery runbook

1. Stop competing migration jobs and unsafe rollout. Record database/service/schema, version and exact artifact.
2. Review migration output/history and actual objects/definitions/data. Classify transactional rollback vs partial DDL, and any old/new app compatibility.
3. For checksum mismatch, prefer restoring the exact applied artifact and a reviewed new migration. For failed nontransactional operations, design the precise repair/forward-fix and verify physical changes first. Flyway repair changes history metadata, not leftover user objects. It can realign checksums or mark missing migrations deleted; use the original reviewed locations and explicit DBA approval. No blanket repair or clean in production.
4. Rehearse on representative disposable clone, reconcile data, repeat validate + mapping and invariant tests, then controlled recovery. Backup/restore requires its own verified RPO/RTO. App rollback is different from schema/data rollback.

## 8. Evidence and original sources

[Seven real PostgreSQL17 contracts](../src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) use isolated generated schemas in a disposable Testcontainers instance and actual Flyway SQL migrations. CI report guard requires all seven. Run:
~~~bash
mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresSchemaLifecycleIT verify
~~~
[Oracle manual exercises](../VM-25-ORACLE-MIGRATION-EXERCISES.md) · [Exercises](../EXERCISES-SCHEMA-LIFECYCLE.md) · [NotebookLM](../NOTEBOOKLM-SCHEMA-LIFECYCLE.md). Existing checksum and transactional migration failure tests stay separate. No real Oracle, concurrent deployment, Flyway nontransactional execution, full drift-tool, timing or production availability evidence.

Original Vlad Mihalcea sources, selected sections directly inspected 2026-12-01:
- [Flyway Database Schema Migrations (2020-06-30)](https://vladmihalcea.com/flyway-database-schema-migrations/).
- [The best way to validate the DDL schema with Spring and Hibernate (2023-06-07)](https://vladmihalcea.com/validate-ddl-schema-spring-hibernate/).

Primary references: [Boot database initialization](https://docs.spring.io/spring-boot/how-to/data-initialization.html), [Flyway validate](https://documentation.red-gate.com/flyway/reference/commands/validate), [history](https://documentation.red-gate.com/flyway/flyway-concepts/migrations/flyway-schema-history-table), [repair](https://documentation.red-gate.com/fd/repair-277578892.html), [baseline-on-migrate](https://documentation.red-gate.com/flyway/reference/configuration/flyway-namespace/flyway-baseline-on-migrate-setting), [migration transaction handling](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html), [script configuration](https://documentation.red-gate.com/flyway/reference/script-configuration), [PG transactional lock setting](https://documentation.red-gate.com/flyway/reference/configuration/flyway-namespace/flyway-postgresql-namespace/flyway-postgresql-transactional-lock-setting), [Jakarta Persistence 3.2 SchemaManager](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/schemamanager), [Hibernate 7.4 schema settings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/SchemaToolingSettings.html), [PG17 CREATE INDEX](https://www.postgresql.org/docs/17/sql-createindex.html), [Oracle19c COMMIT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/COMMIT.html). Historical examples independently adapted to the pinned module versions.


## Physical naming, explicit identifiers и legacy schema

При migration от Java camelCase към SQL snake_case проблемът не е само визуален. ImplicitNamingStrategy (правила за логическо име, когато не е указано) и PhysicalNamingStrategy (преобразуване на логическото име към физическо) са различни етапи. Explicit @Column(name="legacyCode") също може да бъде преобразувана от physical strategy. Quoting е отделен contract. Не сменяй глобално naming strategy върху работеща схема, без inventory на mappings, views, SQL, migrations и validation.

| Версия / контекст | Препоръка |
| --- | --- |
| Hibernate 5+ | PhysicalNamingStrategy е наличен; исторически custom strategy (2018/2021) е полезен за special rules |
| Hibernate 7.0+ | PhysicalNamingStrategySnakeCaseImpl; старият CamelCaseToUnderscoresNamingStrategy е deprecated for removal since 7 |
| Hibernate 7.4 / Boot 4.1.1 BOM | Изрична strategy в isolated Configuration; не променяме Boot defaults или production properties |
| PG17 | Unquoted identifiers се fold-ват до lowercase |
| Oracle19c | Unquoted identifiers се fold-ват до uppercase; quoted "ExactCode" остава case-sensitive |
 
~~~java
configuration.setProperty("hibernate.physical_naming_strategy",
        PhysicalNamingStrategySnakeCaseImpl.class.getName());
~~~

[Existing MappingAuditContract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) snakeCaseStrategyTransformsLogicalNamesButPreservesQuotedIdentifier създава отделна factory с NamingProbe, записва ред и прочита display_name, legacy_code и exact quoted "ExactCode" от audit_naming_probe с JDBC. Тества implicit и explicit логически имена и quoted name preservation. Няма global setting, Hypersistence dependency или Spring Boot auto-config proof. H2/PG17 CI pending; [Oracle manual](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) показва expected identifier behavior само при изпълнение. Explicit native SQL не се rewrite-ва автоматично по Java naming rules. За legacy mixed names предпочитай explicit mappings и standard physical strategy или narrowly scoped naming implementation; validation gate е задължителен.

[2018 article](https://vladmihalcea.com/map-camel-case-properties-snake-case-column-names-hibernate/) · [2021 article](https://vladmihalcea.com/hibernate-physical-naming-strategy/) · [Hibernate 7.4 PhysicalNamingStrategySnakeCaseImpl](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/boot/model/naming/PhysicalNamingStrategySnakeCaseImpl.html) · [deprecated alias](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/boot/model/naming/CamelCaseToUnderscoresNamingStrategy.html). 

Две related исторически статии — без дублирана лаборатория:
- [Wrong column type encountered (2017)](https://vladmihalcea.com/how-to-fix-wrong-column-type-encountered-schema-validation-errors-with-jpa-and-hibernate/) — legacy NUMERIC(19,0) vs Long/BIGINT. columnDefinition влияе на schema/DDL expectations; не е универсално решение на driver bind/extract или overflow. Избери реален съвместим DB type, explicit mapping, constraints и runtime round-trip; използвай вече наличните mismatch и Flyway validation tests по-горе. Oracle NUMBER(19,0) допуска стойности извън Java Long range, затова провери и domain constraint.
- [External XML mapping (2016)](https://vladmihalcea.com/how-to-use-external-xml-mappings-files-outside-of-jar-with-jpa-and-hibernate/) — JPA 2.1 historical classpath resources vs provider-specific file URL. JPA 3.2 използва Jakarta XML namespaces; не приемай, че произволни външни URLs или hot reload са portable. Използвай version-controlled trusted mapping, startup bootstrap и schema gate. Няма runtime external XML test или network fetch; не допускай user-controlled mapping sources.

## AJ1 — Schema-generation setting semantics and JPA 3.2 validation

[Historical hbm2ddl article](https://vladmihalcea.com/hibernate-hbm2ddl-auto-schema/) compares Hibernate-native schema actions with older JPA settings. In JPA 3.2, validate is also a standard database.action value. Do not confuse the two meanings of create.

| Intent | Hibernate hbm2ddl.auto | Jakarta Persistence 3.2 database.action |
| --- | --- | --- |
| No automatic action | none | none |
| Create only | create-only | create |
| Drop then create at startup | create | drop-and-create |
| Drop mapped objects | drop | drop |
| Drop/create then drop at factory close | create-drop | No equivalent standard setting |
| Validate mappings | validate | validate (new standard in 3.2) |
| Attempt schema update | update | No equivalent standard setting |

The scripts.action property is separate (none/create/drop/drop-and-create); writing a DDL file is not applying it. Review exported DDL with actual vendor naming, sequences, indexes, constraints and lifecycle before versioning migrations. Configure one deliberate schema owner; avoid competing Hibernate and standard action settings. Use isolated synthetic schemas for destructive create/drop tests. For production use reviewed Flyway migrations (or another single migration owner), then mapping validation and independent invariant checks. A successful validate is not evidence of full schema equivalence or successful deployment of every writer.

The two new [PG17 integration tests](../src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) add standalone JPA 3.2 PersistenceConfiguration with standard database.action=validate and commit/rollback without schema deletion at factory close, and independent Hibernate boot metadata versus JDBC metadata after intentional physical column drift. Existing seven schema lifecycle methods are retained; nine methods are now required by CI. The XML example, alternate bootstrap modes, DDL generation variants, JDBC driver configuration and Oracle19c remain decision/manual notes. [VM-30 bootstrap and metadata](VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) · [JPA 3.2 schema generation §8.2/9.4](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) · [Hibernate SchemaToolingSettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/SchemaToolingSettings.html). Oracle manual-only.
