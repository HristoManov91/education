# VM-25/30 — Exercises: schema evolution and validation

[Chapter](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) · [Real PG17 tests](src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) · [Oracle19c manual](VM-25-ORACLE-MIGRATION-EXERCISES.md).

1. Explain migration history vs actual DDL vs mapping vs business invariant. Predict the result of manually dropping a mapped column, changing its type and dropping an unmapped CHECK.
2. Run the V1→V2→V3 test. Identify exactly when old and new mappings can read/write; why does the default matter? Why cannot an app rollback to V1 be assumed after V3?
3. Design a safe rolling rename of a populated column with concurrent writers; include dual representation, backfill/reconciliation, retirement gate and rollback.
4. Explain baselineOnMigrate=false on a non-empty unmanaged schema. Which identity and existing schema checks precede an explicit baseline?
5. Run the Spring startup test. Explain how initialization dependency differs from @Order, and why the test is not a Boot Flyway auto-configuration test. Where should DDL credentials be held?
6. Run concurrent unique-index failure in the disposable PG test. Explain the two SQLSTATEs, invalid index residue and why flyway validate remains green. Design a real Flyway per-script nontransactional configuration and recovery test.
7. For Oracle, run the manual exercise only in an authorized test schema. Explain why even a failing syntactically valid DDL can commit prior work, and why blind repair is unsafe.
8. Define the schema contract test matrix for PG17 and Oracle19c, including actual driver metadata, constraints, sequence/type compatibility, least privilege and lock budgets. Identify what Hibernate validation does not establish.

Record actual evidence and version. Do not infer zero downtime or startup acceleration from the tiny fixture.

## AJ1 — Bootstrap and metadata

1. Build the existing migrated PG17 document unit using Jakarta Persistence 3.2 PersistenceConfiguration. Identify which class is managed and why the old incompatible model must not be scanned; test commit, rollback and factory closure.
2. Compare the Hibernate mapping metadata's status column with DatabaseMetaData before and after the disposable schema drift. Explain why mapping metadata and Flyway history are not live-schema proof.
3. Translate the original JPA 2.2 XML and Hibernate 5 builder examples into current 3.2 configuration; choose Spring-managed versus standalone lifecycle, RESOURCE_LOCAL versus JTA.
4. Predict the effects of create, create-only, drop-and-create, create-drop and validate in the correct setting namespace. Export/review DDL in an isolated fixture; do not run destructive DDL against a shared schema.
5. For Oracle19c manually verify service/owner, exact driver/JDK compatibility and database metadata case/privileges before running the pre-created schema validation exercise.

[VM-30](docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) · [VM-25/30](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md). Nine PG tests targeted; two new methods await CI. No Oracle runtime.
