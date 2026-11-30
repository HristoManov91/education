# VM-05/18/21/26 exercises — JDBC statement caching and cursor ownership

Read [chapter](docs/VM-18-JDBC-STATEMENT-CACHING.md). Use only disposable data/authorized Oracle test sessions.

| Task | Exit criterion |
| --- | --- |
| Four layers | Draw Hibernate interpretation, Hikari lease, driver cache and server plan/cursor. Identify owner and lifetime of each. |
| Threshold | Run actual PG test and explain why first two executions remain unnamed at threshold 3 and why driver preparation is distinct from generic/custom plans. |
| Physical session | Explain same pg_backend_pid and named statement after logical close/reborrow; demonstrate independent session cannot see it. |
| No driver cache | Explain cross-handle warm-up reset but repeated same Java object still reaches threshold. |
| Typed binds | Show integer/bigint/typed NULL via pg_typeof. Use fixed structural mapping and reject unknown sort; parameterization is not authorization. |
| Migration | Predict cached wildcard 0A000 and failed TX 25P02, rollback, stable projection. Explain why Oracle implicit DDL commit/cursor invalidation is different. |
| Oracle cursor budget | Execute manual Java with approved external driver; compare off/on origin diagnostics, identical results. Read V$ stats; distinguish cached handles from live resource leaks. |
| Capacity | Calculate maximum leases across pods, rolling surge and batch jobs. Do not confuse PG max_connections with Oracle processes/sessions or OPEN_CURSORS. |
| Logging | Choose safe scoped SQL shape/trace monitoring; explain why prepare logs do not prove execution count or batching. |

PG evidence: mvn -pl database/transaction-labs -Ppostgres-integration verify (Docker). [Seven tests](src/test/java/bg/hristomanov/education/tx/PostgresStatementCachingIT.java). Oracle: [standalone Java](manual/oracle/OracleStatementCacheLab.java) and [read-only SQL](../sql-labs/sql/oracle/vm116-statement-cursors.sql); run in approved environment with correct privileges, record actual JDBC/DB versions and expected/observed results separately. To compare app session stats, collect via same physical connection or DBA observer using its exact SID/serial#/instance/container while connection is open; independent SQL client alone does not measure Java connection. Oracle examples are manual-only. No synthetic time measurements.
