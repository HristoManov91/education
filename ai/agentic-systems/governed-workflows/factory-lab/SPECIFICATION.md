# Independent contracts — AI-S48

| ID | Contract | Evidence |
| --- | --- | --- |
| SF-01 | independently required questions and existing services; unresolved assumptions and incomplete criteria hold | ReadinessTest |
| SF-02 | bounded plan, exact independent review roster and dependency DAG | ReadinessTest |
| SF-03 | actual UTF-8 team/spec fingerprints, integrated spec, base, independent reviewer and trusted risk | ReadinessTest |
| SF-04 | actual Rego default-deny, project scope, exact operation, four-eyes and integration opt-ins | factory_test.rego |
| SF-05 | actual OPA HTTP typed allow/deny and policy revision | PolicyClientTest |
| SF-06 | undefined/malformed/stale/error/timeout/redirect responses fail closed | PolicyClientTest |
| SF-07 | PostgreSQL project row lock, SKIP LOCKED, competing claims and independent project progress | PostgresQueueTest |
| SF-08 | dependency DONE and one held item; unique partial index | PostgresQueueTest |
| SF-09 | committed STARTING survives reopen; lease expiry and ambiguous effects hold | PostgresQueueTest |
| SF-10 | exact epoch, trusted reconciliation, no-effect retry and bounded attempts | PostgresQueueTest |
| SF-11 | pause versus in-flight work, spec/config drift and transaction rollback of journal/claim | PostgresQueueTest |
| SF-12 | management-only scoped runtime grant and recheck; deny other actors/revoked/stale grants | FactoryIntegrationTest |
| SF-13 | exact current base/head/spec/config, independent reviewer and mandatory named evidence; risk-tiered eligibility | FactoryIntegrationTest |
| SF-14 | only observed exact integration releases dependencies; no Git merge operation | FactoryIntegrationTest |
| SF-15 | explicit PostgreSQL/Oracle version-specific SQL and two-connection verification plan | DATABASES.md (Oracle manual only) |

39 named executable cases: 8 readiness, 6 policy client, 11 PostgreSQL queue, 5 integrated factory, 9 Rego. The independent [inventory](verify_inventory.py) rejects missing, extra, duplicate, skipped or failed tests. The real OPA process and real PostgreSQL17 are mandatory, not silently mocked or skipped. Independent source, identity, integration and no-effect observations are synthetic trusted inputs; no external provider, authorization server, real remote execution, Git write, process crash test or Oracle runtime.
