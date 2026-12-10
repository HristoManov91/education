# AI-S48 — source and evidence map

[We created our own AI orchestrator and it became so much more! — Ricky van Rijn](https://www.youtube.com/watch?v=niBYuCuViGw). Exact supplied auto-generated SRT reopened 2026-12-10: 67,281 UTF-8 bytes/characters, 930 cues, 00:00:09.259–51:28.628. Caption errors include Jira, spec-driven, agentic, Embabel and pull request. Approximate ranges.

| Time | Conference observation | Placement |
| --- | --- | --- |
| 00:09–06:57 | Assistive to agentic phases, internal Node→Java migration, existing API contract | AGW-10, migration materials |
| 06:57–10:56 | Jira MCP, spec templates and business comprehension | SDD-03/04/08 |
| 10:56–16:20 | Oversized specs, assumptions, duplicate service, review burden, inconsistent local agents | AGW-10, XP, review capacity |
| 16:20–24:40 | Shared definitions, orchestrator/workflow design, gates and governance | AGW-10, AGW-08, ACT-06 |
| 24:40–35:16 | Workspace isolation, smaller specs, local/cloud models | AGW-10, routing and security |
| 35:16–39:47 | Trust, dependency changes and proposed opt-in auto-merge | AGW-10, risk autonomy |
| 39:47–45:30 | Return unclear requirements to backlog, PO joins analysis and review | AGW-10, SDD, XP |
| 45:30–51:28 | 18 productive human hours, ControlTower idea, collaboration, bandit mention | AGW-10 |

## Later public repository snapshot (inspected 2026-12-10)

[OpenJCockpit](https://github.com/OpenJCockpit/OpenJCockpit), Apache-2.0. [POM](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/pom.xml) blob 7c43a7caec87154004ba3657986692ca0a8ca364: Java25, Boot 4.2.0, Spring AI 2.1.0, Embabel 1.5.4, MCP SDK 2.2.0. [Architecture](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/docs/readme/concepts/architecture.md) blob 883d4004dacb5313a21db575626fe823beaa12ea describes management/execution split and still mentions Boot4.1/PG16; do not treat all docs as identical deployment versions. [Runtime](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/docs/readme/concepts/agent-runtime.md) blob 809d8f99a04510563708d9aa3f33d38e01d32e88: synchronous execution, per-instance in-memory registry, read after unknown result, cancellation between agents. [ControlTower](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/docs/readme/workflows/controltower.md) blob 38e8eb29d4f8b12d84209a39eaca840b3081b034: interview, 1–6 drafts, DAG, independent spec approval/publication before dispatch. [Spec queue](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/docs/readme/workflows/spec-queue.md) blob 137d3a64ea957eaae6dc043b8af50d741e929d88 and [transitions source](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/services/ai-control-service/src/main/java/nl/metafactory/aicontrol/specqueue/runner/SpecQueueRunnerTransitions.java) blob 92ba49be904cfaf8afbcffdf5b32645108f5fced: transactional claims, explicit unknown starts, halt, optional project/item auto-merge, no automatic retry after ambiguous effect. [Policy docs](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/docs/readme/governance/policy-enforcement.md), [workflow Rego](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/infrastructure/opa/policies/workflow_decision.rego) blob 80474ecf250c2752da7238dabb60cdc98d1afc8c, [discovery Rego](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/infrastructure/opa/policies/discovery_decision.rego) blob 8a9f81cac2f9da2b8682401838afcef002c1b637. Sample policy is not the entire security system; development OPA may be disabled, default allow fallback, four-eyes off by default, production config lock/fail closed documented.

[Known limitations](https://github.com/OpenJCockpit/OpenJCockpit/blob/main/docs/readme/operations/known-limitations.md) blob e80047e2832fca9ca069e07aef885ceee619d800: single replicas, project-scoping gaps, incomplete run recovery, older SSE, direct OpenAI paths and key requirement, default workflows do not produce PR artifact for auto-merge. The upstream repo was inspected, not started. No original deployment or performance claim. Do not reuse its development credentials or launch configuration.

## Independent official references

- [OPA REST Data API](https://www.openpolicyagent.org/docs/rest-api) (undefined decision can be HTTP 200 without result), [Rego policy language](https://www.openpolicyagent.org/docs/policy-language), [policy testing](https://www.openpolicyagent.org/docs/policy-testing).
- [PostgreSQL 17 SELECT](https://www.postgresql.org/docs/17/sql-select.html), [explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [Oracle 19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html), [Oracle 19c transaction control](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/transaction-processing-and-control.html).

Our independently authored spec/readiness, queue, OPA rules, client and synthetic integration evidence are not upstream code. OPA version 1.22.4 follows the inspected project policy documentation; actual PostgreSQL17 and OPA execution must be confirmed by CI. No real LLM, GitHub operation, Jira, Keycloak, Oracle runtime, full software-factory deployment, measured speedup or contextual bandit implementation.
