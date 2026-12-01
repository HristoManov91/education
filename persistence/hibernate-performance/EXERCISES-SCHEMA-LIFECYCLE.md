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
