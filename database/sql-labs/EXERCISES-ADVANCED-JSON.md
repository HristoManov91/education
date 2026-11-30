# VM-22/23/04 — Advanced JSON exercises

[Chapter](docs/VM-22-23-ADVANCED-JSON.md) · [PG tests](src/test/java/bg/hristomanov/education/sql/PostgresJsonRelationalIT.java) · [Hibernate tests](../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresJsonMappingIT.java) · [Oracle19c manual lab](sql/oracle/vm116-advanced-json.sql).

| Task | Exit criterion |
| --- | --- |
| Choose storage | Separate normalized tenant/FK/status from flexible metadata; explain exact-byte requirements and duplicate key rejection before jsonb conversion. |
| Null/error contract | Predict SQL NULL vs missing vs JSON null vs empty string; explain Oracle VARCHAR2 behavior. Demonstrate explicit error and empty handling. |
| Relational projection | Unnest array with JSON_TABLE/ordinality; compare left join and COUNT(ord); explain when to normalize child rows. |
| Index choice | Compare jsonb_ops/path_ops and expression B-tree with Oracle JSON_VALUE index. Inspect eligible PG plans; use actual Oracle DBMS_XPLAN only in approved sandbox. No performance numbers from forced plan. |
| Domain constraint | Explain CHECK UNKNOWN, required type and range. Oracle numeric extraction can accept strings; define additional validation. |
| Migration | Read v1 and v2, preserve unknown keys, repeat bounded backfill; define rollout and rollback. |
| Update concurrency | Predict lost stale full replacement; compare DB-relative patch, numeric version and Oracle MERGEPATCH null deletion. Test two sessions on disposable data. |
| Hibernate | Compare record vs Map/String, typed bind, @DynamicUpdate shapes and version; flush/refresh after native update, no Oracle ORM claim. |

PG execution: mvn -pl database/sql-labs,persistence/hibernate-performance -Ppostgres-integration verify (Docker). Oracle: fresh disposable schema in SQL*Plus/SQLcl, approved CREATE TABLE/INDEX; script is manual-only. For patch row 2 both A/B read version 0, A updates with predicate version=0 and commits, B attempts stale version=0 and gets zero affected rows. Roll back/refresh according to business policy. For actual Oracle JDBC/Hibernate use a compatible driver and explicit CLOB/BLOB/VARCHAR2 mapping and test encoding, size, null and rollback. No performance benchmark.
