# VM-02/07/10/11/25/28 — modeling and integrity exercises

[Chapter](docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) · [PG17 tests](src/test/java/bg/hristomanov/education/sql/PostgresDataIntegrityIT.java) · [Oracle19c manual lab](sql/oracle/vm116-modeling-integrity.sql). Disposable database only. Oracle expected results are not observed execution.

| Task | Exit criterion |
| --- | --- |
| Cardinality | Demonstrate why plain FK permits duplicate details, unique/shared PK reject duplicate, parent still can lack child. Explain @MapsId, separate lifecycle, natural key uniqueness. |
| Composite FK | Predict (999,NULL), (NULL,999), (NULL,NULL), (10,2). Compare MATCH FULL vs Oracle CHECK. |
| Ownership | Delete referenced user; distinguish owned cascade, optional author nulling and independent reference rejection. Rollback restores both. |
| SINGLE_TABLE | Weak CHECK allows NULL; explicit branch rejects NULL/other subtype/invalid discriminator. |
| JOINED | Composite typed FK blocks wrong subtype but permits base-only row. Design a total-participation invariant; don't assume FK alone proves it. |
| Deferral | Swap positions, validate immediately, then deliberately leave duplicate at deferred commit. Identify correct error boundary and why no deferrable ON CONFLICT arbiter. |
| Legacy migration | Check validation flag, new invalid write, failed validation, approved repair, final validation. Compare PG17 and Oracle19c states. |
| Index review | Explain PK versus FK index, composite leading key, INCLUDE/trailing/partial, reverse association lookup. Review actual metadata and plans, no assumed speedup. |

PG execution: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). Oracle19c script: fresh disposable schema in SQL*Plus/SQLcl, approved CREATE TABLE/INDEX, no DDL within business transaction. For a negative deferred-commit exercise after the script, start fresh TX with SET CONSTRAINTS vm116_di_uq_position DEFERRED, update id=1 to position=1 (already held by id=2), attempt COMMIT. Expect failed commit (ORA-02091 with underlying uniqueness violation); record actual error/version and rollback as needed, verify previously committed positions. Run deliberately failing exercise separately from WHENEVER SQLERROR assertions. Compare actual Oracle child-index metadata; no Oracle runtime evidence in repo. Existing ORM mapping tests in VM-10/11/28 remain separate.
