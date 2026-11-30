# Second SQL block — exercises
Java 25, Docker, `mvn -pl database/sql-labs -Ppostgres-integration verify`. [Actual tests](src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java).

| Exercise | Evidence |
| --- | --- |
| Join algorithms | Predict multiplicity of duplicates and NULLs; inspect three controlled plans and equal ordered results. |
| ANY/ALL | Predict UNKNOWN and empty-set cases before running. |
| Percentile/Pivot | Explain interpolation vs observed median; keep missing value distinct from 0, protect full key. |
| FK | Compare catalog before/after index; verify invalid child still rejected. |
| Write skew | Run same interleaving under RR vs SSI; count committed transactions and remaining active rows. Explain whole-TX retry. |
| Row locks | Strong vs weak parent lock; FK INSERT and conflicting writer. |
| Batch | Compare row count, server statement count, duplicate rollback; don't use elapsed CI time as benchmark. |
| Audit | Show rolled-back change absent from final audit; explain attempted/committed distinction. |
| Diagnostics | In own disposable environment collect sanitized actual plans; describe configuration scope, restore changes, report limitations. |

Last task is a manual runbook, not asserted CI evidence. No Oracle or replica claims from a single PG17 container.

## Oracle 19c comparison exercise (manual-only)

Read [VM-20 advanced comparison](docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md). Predict Oracle percentile/PIVOT and trigger rollback results, compare SERIALIZABLE and ORA-08177 vs PG SSI, explain ORA-04091 and unindexed FK risk, contrast Oracle JDBC batch and Data Guard. Run [manual script](sql/oracle/vm116-advanced-sql.sql) and separate two-session experiment only in authorized disposable Oracle 19c schema. Record evidence or keep manual-only; not included in PG CI.
