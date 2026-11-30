# VM-04/18/21 — exercises: actual execution plans

Read [Oracle/PG runbook](docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md). Oracle manual-only; PG17 CI separate. Use only disposable schemas and synthetic rows. Record measured evidence and engine/version, never assume a plan or benchmark.

| Task | Success criterion |
| --- | --- |
| Estimated vs actual | Explain why EXPLAIN is not evidence of the child used by the app. Collect actual row sources for RETRY and DONE. Record SQL_ID/child, full-fetch status and stats availability. |
| Cardinality | Compute estimated vs actual total when E-Rows=1, Starts=100, A-Rows=1000. Explain PG rows=10 loops=100. Starts=0 is not a division case. |
| Histograms | In [Oracle lab](sql/oracle/vm116-execution-diagnostics.sql), compare stats before/after histogram. Explain skew and why improvement/child creation is not guaranteed. Compare [PG](sql/postgresql/vm116-execution-diagnostics.sql). |
| Bind sharing | Repeat same bound query with rare/common values. Separate SQL_ID, child, hash, executions and ACS flags. Explain why bind capture/peeked binds are not execution history. |
| Date boundary | Prove equality of half-open day range and TRUNC/date_trunc for fixture, and show inclusive BETWEEN adds next midnight. Discuss function-based index and DST. |
| Spring diagnosis | Draw request trace across Hikari acquisition, SQL execution, fetch and mapping. Decide what to capture, how to reset pool state, and what cannot be inferred from V$SQL average. |
| Permissions | Identify necessary narrow diagnostic grants; explain why packs/license, redaction, instance/container and shared LAST matter. No global setting changes. |

Checkpoint: propose a single change with before/after representative workload, correctness checks, write impact and rollback. If no real Oracle is available, mark tasks expected/manual rather than passed. PG test command from root: mvn -pl database/sql-labs -Ppostgres-integration verify.
