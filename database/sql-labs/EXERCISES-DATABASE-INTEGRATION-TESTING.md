# VM-21/25 — Database integration testing exercises

Read [chapter](docs/VM-21-DATABASE-INTEGRATION-TESTING.md), [PG tests](src/test/java/bg/hristomanov/education/sql/PostgresIntegrationIsolationIT.java), [Spring Testcontainers](../../spring/testing/testcontainers/README.md) and [Oracle19c manual Java](manual/oracle/OracleIntegrationBoundaryLab.java).

| Exercise | Exit criterion |
| --- | --- |
| Evidence levels | Identify which unit, H2, real target and system tests establish query/commit/latency/HA contracts. |
| Lifecycle | Explain static class container vs context bean vs singleton, stale cached context and why cross-run reuse is not CI isolation. |
| Data ownership | Same row key in two owned schemas; independent committed row survives rollback; cleanup after connection close. |
| Temporary table | Explain session-local table and ON COMMIT DROP, Oracle GTT differences. |
| Migrations | V1 existing rows → V2 required status → failing V3; assert history and actual schema/data. Explain Oracle DDL implicit commit. |
| Flaky CDC | Read corrected temporary-slot test. Why independent bounded observation rather than fixed sleep or disabling assertion? |
| tmpfs | Run both focused modes; check actual mount/settings and six test reports. Compare several measured runs only if needed. No durability claim. |
| Oracle | Use approved actual Oracle19c disposable schema/driver, not H2 mode or newer Free as 19c proof. Record manual evidence separately. |

Commands from repository root:
~~~bash
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresIntegrationIsolationIT verify
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresIntegrationIsolationIT -Deducation.pg.tmpfs=true verify
~~~

Oracle manual source contains explicit environment/ownership guards and instructions. Do not supply shared/production credentials or run unapproved DDL. Existing [Oracle transactions](../../database/transaction-labs/ORACLE-TRANSACTION-EXERCISES.md) are linked from the chapter; record actual version, expected/observed results, no performance claim without measurements.
