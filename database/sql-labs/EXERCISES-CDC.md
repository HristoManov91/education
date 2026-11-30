# VM-27 — CDC exercises

Read [CDC chapter](docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md), [runbook](docs/VM-27-CDC-OPERATIONS-RUNBOOK.md), [Oracle manual audit/outbox script](sql/oracle/vm116-cdc-audit.sql) and [PG tests](src/test/java/bg/hristomanov/education/sql/PostgresCdcIT.java). Disposable databases only.

| Task | Exit criterion |
| --- | --- |
| Select architecture | Explain Envers vs trigger vs security audit vs business CDC vs outbox; choose for protocol search sync and approval notification separately. |
| WAL | Run PG17 tests; predict rolled-back insert absent, committed insert/update/delete, same XID for business/outbox. Explain non-streaming test_decoding vs pgoutput/Debezium. |
| Replay | Read same temporary slot twice via peek, observe unchanged confirmed LSN; get consumes in isolated fixture; disconnect removes slot. Explain why this is not broker ACK. |
| Before images | Compare PK identity and FULL delete; explain Oracle supplemental logging and TOAST/LOB limits. |
| Late commit | Predict ID 2 then ID 1, explain why watermark=id or timestamp misses changes. |
| Sink | Explain duplicate v2, stale v1, delete v3, late v2, conflicting event ID, rollback between claim and effect. Distinguish full state from delta/gap. |
| Audit context | PG transaction-local label vs Oracle CLIENT_IDENTIFIER session label; two updates same TX and rollback. Why label is not authenticated user proof? |
| Oracle | Execute sandbox script, record expected 7 audit rows and atomic outbox; with approved DBA separately inspect bounded committed redo, no DB changes. |
| Incident | Slot stopped with growing WAL, Oracle missing archive, snapshot replay, DDL and failover; propose recovery that does not destroy history. |

PG execution: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). Oracle manual-only; if executed record actual DB/RU, driver/privileges, expected and observed results. Debezium/Kafka full connector integration not executed. No measured latency or throughput claim.
