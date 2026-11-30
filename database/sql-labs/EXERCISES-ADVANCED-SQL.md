# SQL source audit — exercises

Run `mvn -pl database/sql-labs -Ppostgres-integration verify` (Java 25, Docker). [Test class](src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java).

| Exercise | Expected evidence |
| --- | --- |
| LATERAL vs window | Add tied timestamp and parent with no children; both left queries match exact expected rows. |
| Required vs allowed | Add extra tag C and empty parent; predict four result sets before executing. |
| Index decision | Select access method for JSON, equality, spatial range and time-history; inspect actual plan, size and buffers on larger synthetic data. |
| HOT | Change indexed vs nonindexed values in distinct transactions on fresh physical connections; check the zero baseline and compare backend-local HOT counters; do not assume speedup. |
| Plan cache | Vary bind skew; compare counters + explain and document what was actually measured. |
| Advisory locks | Use two sessions, try same/different keys, commit/rollback; prove non-cooperating writer not blocked; do not run against production. |
| Partitioning | Create March partition and test boundary insertion; compare pruning on/off; explain composite key. |

For each: problem, naive approach, why it fails, good solution, when not to use, costs, simpler alternative and negative test. Oracle variants are manual-only. No personal learning credit until actual exercise/diagnostic.

## Oracle 19c comparison exercise (manual-only)

Read [VM-20 advanced comparison](docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md). Predict Oracle OUTER APPLY and function-based uniqueness outcomes; inspect DBMS_LOCK release_on_commit and ALLOCATE_UNIQUE commit behavior; contrast plan reuse and local/global partition index. In a disposable Oracle 19c schema run [manual script](sql/oracle/vm116-advanced-sql.sql), then appropriate separately scoped two-session/partition experiments. Record actual results or leave manual-only; no Oracle access assumed.
