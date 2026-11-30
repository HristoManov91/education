# VM-32 — Multi-tenancy exercises

Run JDK 25; Docker for actual PG17:
```bash
mvn -pl persistence/hibernate-performance -Dtest=TenantAuditTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```
[Model](src/main/java/bg/hristomanov/education/tenantaudit/TenantDocuments.java) · [authorization boundary](src/main/java/bg/hristomanov/education/tenantaudit/TenantSessions.java) · [provider](src/main/java/bg/hristomanov/education/tenantaudit/TenantDataSources.java) · [H2/PG contract](src/test/java/bg/hristomanov/education/hperf/TenantAuditContract.java) · [PG-only](src/test/java/bg/hristomanov/education/hperf/PostgresTenantAuditIT.java).

| Exercise | Verify / decide |
| --- | --- |
| Design | choose shared/schema/database for 500 small tenants vs independently restored regulated tenant; include pool/migration/backup cost |
| Auth | request beta while authorized only alpha, missing/unknown tenant; no fallback |
| Discriminator | same business key in two tenants, find wrong ID returns no row; update/delete own only |
| Native SQL | demonstrate missing predicate on disposable fixtures, correct query with bound tenant; explain why bind safety alone isn't scope |
| FK | cross-tenant reference rejected by composite FK; choose indexes, explain uniqueness/error leakage |
| Routing | same local ID in two schemas/databases, verify actual destination and separate credentials requirement |
| Pool | one physical backend, JDBC setSchema reset vs SQL session-state leak; restore/discard |
| RLS | nonowner role, native read/write scopes, transaction-local context reset on commit/rollback; explain GUC trust limit |
| Oracle | [manual VPD and schema exercises](../../database/sql-labs/docs/VM-32-ORACLE-TENANT-EXERCISES.md), edition/grants/context lifecycle |

Extend with cache key tenant, async job propagation, admin cross-tenant flow, backup/restore and bulk mutation tests before production. No live Oracle validation or complete security assurance.
