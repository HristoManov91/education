# AA-21 — Acceptance contracts

Expected outcomes, independent from implementation; actual execution evidence is required. [HTTP named tests](HttpContracts.java), [PG named tests](postgres/PostgresContracts.java), [local fixture tests](reshapr-manual/test_fixture.py).

| ID | Contract | Evidence |
| --- | --- | --- |
| API-01 | Every reviewed capability has purpose, selection, dependencies, reversibility, blast radius, completion, errors; high risk redesign, unenforceable excluded | Classification and missing fields |
| API-02 | Discovery restricted to authorized roster; complete typed plan rejected before prefix dispatch for forbidden capability, wrong item, oversized plan | Read-plan tests |
| API-03 | Wrap returns both desired and effective runtime; 2xx not business completion | Actual status HTTP |
| API-04 | Root read before six independent leaves; exactly seven calls, no implicit effect | Complete diagnosis and root failure |
| API-05 | Missing/malformed/oversized/timeout evidence cannot yield healthy; confirmed issue can remain in partial | Negative HTTP cases |
| API-06 | Stale generation or conflicting facts cannot be complete/current | Drift/contradiction |
| API-07 | Exact scope/method/route checked before downstream calls | Unauthorized cases |
| API-08 | HTTP 202 with operation ID and QUEUED, no effect | Acceptance test |
| API-09 | Poll owner only; same intent replay one ID, different intent/key conflict; concurrent callers | Idempotency and scope |
| API-10 | Stale desired version before claim -> fail without effect | Claim fence |
| API-11 | Reported done is VERIFYING; independently observe exact effective version/applied revision before SUCCEEDED | Worker/observation cases |
| API-12 | UNKNOWN holds active seat; late exact effect can reconcile; known no-effect releases; no stale/foreign terminal worker action | Unknown/fence cases |
| API-13 | Golden prompts have independent observed operation/effect assertions; no live model-quality claim | Scripted trajectories |
| API-14 | Prepare/inspect captures exact tenant/resource/version/dependencies/backup/expiry digest; no effect | PG snapshot |
| API-15 | Unlink leaves data and unrelated relation intact, repeat no extra effect | PG unlink |
| API-16 | Independent approver, exact digest, actor/tenant and approval required | PG denial |
| API-17 | Execute rechecks version, roster, backup and expiry; even same roster after mutation stale | PG revalidation |
| API-18 | Execute changes exact synthetic data/dependencies, receipt and plan atomically; later constraint failure rolls everything back | PG effect/rollback |
| API-19 | Real competing DB sessions demonstrate lock relationship, attach-first stale, destroy-first denied, duplicate execute one receipt | PG blocking pids cases |
| API-20 | Reopen fresh store/connection and exact replay; changed stored plan bytes or wrong digest rejected | PG replay/tamper |
| API-21 | reShapr manual local fixture has exact two reads + forbidden canary, direct backend write denial | 4 Python tests; gateway runtime manual only |

26 Java + 13 PG + 4 local fixture = 43 named automated cases. No actual provider, external deployment/destruction, real backup verification, arbitrary code execution, durable async restart, production authentication, independent writer bypass resistance or Oracle/reShapr runtime guarantee.
