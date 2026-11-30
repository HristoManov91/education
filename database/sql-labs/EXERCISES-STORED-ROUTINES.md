# VM-23 exercises — routines and transaction/resource ownership

Read [VM-23](docs/VM-23-STORED-ROUTINES-JDBC.md). Oracle manual-only; PG17 CI evidence separately. Use fresh disposable schemas only.

| Task | Exit criterion |
| --- | --- |
| Function vs procedure | Call scalar, table-returning and IN/OUT/INOUT contracts; explain PG CALL result row versus Oracle OUT registration. |
| JDBC escape mode | Predict failure when pgJDBC select mode invokes a procedure; explain callIfNoReturn and why it is not an Oracle setting. |
| Cursor lifecycle | Compare PG materialized getObject, bounded named FETCH and Oracle SYS_REFCURSOR. Show cursor closes at PG commit; don't promise fetchSize on PG refcursor. |
| Transaction | Predict Oracle negative-control COMMIT: earlier caller insert survives rollback. Compare PG explicit CALL failure and top-level success. |
| Hibernate | Dirty entity before JDBC call, flush, procedure write, stale managed state, refresh, rollback. Explain version and separate L2 invalidation. |
| Cache checkpoint | Draw late commit with older timestamp and newer watermark. Explain why timestamp/id is not guaranteed commit order and why DB rollback cannot undo Redis writes. Choose outbox/CDC/TTL and justify. |
| Security/migration | Compare AUTHID vs SECURITY INVOKER/DEFINER, EXECUTE grants, input authorization and pool state. Outline compatible migration and rollback. |

Oracle: execute [SQL*Plus/SQLcl lab](sql/oracle/vm116-stored-routines.sql) in a fresh schema; inspect expected assertions. Use two physical sessions to verify package state is isolated per session, and same pooled physical session retains state unless reset. For Java examples use an actual approved Oracle driver, explicit transaction, close ResultSet + statement, and record driver/version and outcomes. No Oracle run here. PG: mvn -pl database/sql-labs,persistence/hibernate-performance -Ppostgres-integration verify. No measured latency/throughput claim.
