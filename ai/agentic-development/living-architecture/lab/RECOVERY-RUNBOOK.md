# DSF-02 recovery drill — no AI, no production

Scope: disposable synthetic PostgreSQL and HTTP runner only. Evidence expected: server version, query comparisons, logs and observed statuses from recovery.py. A real production runbook must be adapted and approved.

1. Identify alert, service, affected request ID, symptom and last known good release. Save redacted evidence before changing data.
2. Connect using the restricted diagnostic identity. In the lab check `SELECT current_user`, membership count and duplicate/NULL counts. No production write or secrets in diagnostics.
3. Follow request ID from HTTP 500 to logged `BIND_BUDGET` and observed cardinality 1001. Identify which path expands a list; do not assume database ORA-01795. Confirm small group still works.
4. In isolated environment compare membership via bound IN, EXISTS and distinct JOIN, including empty and duplicate/NULL cases. Inspect plans and row counts. Confirm raw JOIN multiplicity differs.
5. Choose the independently reviewed relational path or approved application rollback. No data deletion as a workaround; check identity, data invariants and error rate. In real deployment follow separate change approval and least-privilege deploy role.
6. Verify recovered request, same sorted IDs, stable row counts, denied mutation and logs. Preserve result and unknowns. Restore/rollback if health or invariants fail.
7. Explain incident and recovery yourself: what failed, why test missed it, what prevents recurrence, how to detect growth next time. Use [review record](REVIEW-RECORD.md).

Manual diagnostic examples in **lab**: `SELECT count(*) FROM dsf.membership WHERE group_id=2;` and `SELECT count(DISTINCT order_id) FROM dsf.membership WHERE group_id=2;`. The fixture uses duplicates and NULL, so total rows differ from non-null distinct membership. SQLSTATE 42501 negative control is checked by code, not a recommendation to attempt writes in production. In actual prod start with approved read-only access and existing logs, not these fixture commands.
