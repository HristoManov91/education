# AGW-10 — Governed AI software factory: spec readiness, control plane and durable execution

P1 · **FLOW-SPEC-QUEUE** / **SEC-OPA-POLICY**. AI-S48 — [Ricky van Rijn, We created our own AI orchestrator and it became so much more!](https://www.youtube.com/watch?v=niBYuCuViGw). [Source study](factory-lab/SOURCES-AND-EVIDENCE.md) · [Executable lab](factory-lab/README.md) · [Contracts](factory-lab/SPECIFICATION.md).

## Start with the problem, not the platform

The team migrated an internal Node.js API to Java/Spring Boot with an existing OpenAPI contract. Initial agents had agreed roles but inconsistent local definitions. A Jira-to-spec transformation produced a 500+ line specification, omitted service reuse constraints and led to large changes and difficult reviews. These are reported experiences, not controlled causal measurements. The speaker reports 18 productive human hours for the migration; agent work continued outside those hours. There is no comparable baseline, full elapsed time or quality-adjusted cost benchmark.

Keep business knowledge in the project (requirements, glossary, existing services, acceptance and non-goals); version shared team skills, agent definitions, tool policy and quality criteria independently. Importing a story is not understanding its consequences. A model can propose a decomposition or ask questions; the team owns intended behavior and independent acceptance. When an unresolved assumption emerges, return that slice to discovery instead of inventing requirements. Ready work can continue independently. Reuse [SDD-03](../../agentic-development/spec-driven-development/03.md), [SDD-04](../../agentic-development/spec-driven-development/04.md), [SDD-08](../../agentic-development/spec-driven-development/08.md), [XP-10](../../agentic-development/extreme-programming/10.md), [AE-SCALE-03](../../decision-engineering/scale/03-REVIEW-CAPACITY.md). There is no universal safe line-count limit.

## Case study: OpenJCockpit

The public [OpenJCockpit](https://github.com/OpenJCockpit/OpenJCockpit) architecture now describes AI Control Service, management plane, separate Embabel execution plane, OPA, Keycloak, PostgreSQL, LiteLLM and a Git MCP service. Some of these are later repository features, not necessarily running on stage. [Source study](factory-lab/SOURCES-AND-EVIDENCE.md) separates the lecture, inspected documentation/source and our independent implementation. The management plane selects approved agent definitions, run scope, policy and workflow; the runtime executes with only its bound grant. Do not equate transport identity with resource authorization.

```mermaid
flowchart TD
 B[Business / product / engineering] --> D[Interview and small proposed specs]
 D --> R[Independent readiness and revision approval]
 R --> Q[Durable project queue]
 Q --> P[PEP asks OPA]
 P -->|allowed exact action| X[Scoped execution adapter]
 P -->|deny or unavailable| H[Hold and audit]
 X --> E[Independent exact-head evidence]
 E --> M[Integration eligibility]
 X -->|unknown outcome| C[Reconcile by read / stop]
 C --> Q
 M --> A[Human integration decision]
```

ControlTower's documented interview-first design constrains generated plans to 1–6 drafts and a dependency DAG, with approved spec publication before queue dispatch. Our fixture uses separately supplied reviewed questions/answers, acceptance IDs, dependency set, immutable spec digest and current base membership. Blank answers, unresolved assumptions, missing required service references and missing independent approval hold work. Neither a checklist nor two acceptance criteria prove semantic completeness. The fixtures do not implement interviews with an LLM, Jira, Embabel, LiteLLM or a real Git service.

## Durable queue

Reuse [AE-FLEET-02](../../agentic-development/fleet/02-TASK-DAG.md) for graph/scope scheduling and [AA-08](../08-DURABLE-WORKFLOWS.md) for durable local business effects. Add a separate project queue with real PostgreSQL 17 project-row lock and one held item per project. Claim only integrated approved specs whose dependencies are DONE; commit STARTING with an epoch and expiration before contacting a runtime. Expiry is evidence of elapsed time, not evidence that an effect did not happen. UNKNOWN/RECONCILE holds the project and its active slot. Never blindly resend a start whose outcome is unknown. A trusted reconciliation observation for the same project/item/epoch may establish the accepted run, or prove the old attempt cannot execute and had no effect. Absence of a status record or timeout is not that proof. Retry after independently verified no-effect increments epoch; late callbacks cannot mutate the new claim. Pause blocks new claims, not in-flight work. Other projects can continue. A known RUNNING or AWAITING_REVIEW item is still held; do not unlock on worker timeout.

No external call in the DB transaction. A committed claim is not delivery; a crash before send or after send is intentionally ambiguous. The receiver would need persistent idempotency keys, fencing and durable effect receipts for automated recovery. The fixture accepts trusted synthetic observations and has no real execution sender, external effect or automatic merge. Recovery here means reopening JDBC sessions against the same DB, not full platform crash or exactly-once delivery. [Database notes](factory-lab/DATABASES.md) distinguish PostgreSQL and Oracle19c; actual Oracle execution is manual only.

## OPA — independent policy decision point

OPA evaluates Rego over trusted PEP input; it is not the PEP, identity provider, sandbox or transaction coordinator. The upstream project documents OPA enablement, policy audit and approval requirements, but local development can disable OPA and its sample policy has a permissive fallback. It also documents role-only scope gaps; do not infer a production vulnerability or complete protection from one policy file.

Our local policy uses default deny, exact known operations and trusted project/actor/risk facts. Separate actions for spec approval, dispatch, a narrow read-only tool and integration eligibility. Four-eyes approval binds current spec/config revision, and integration eligibility requires reviewed low risk, both explicit opt-in flags, current exact candidate evidence and an independent reviewer. Unknown, incomplete, malformed or unavailable decision never becomes allow. Actual OPA 1.22.4 server and Rego unit tests plus Java HTTP client; fixed loopback endpoint, no redirects and bounded test timeouts. OPA REST success status alone is not permission: undefined documents may return HTTP 200 without result. The host checks a strict typed response, then performs only its own narrow operation. No policy service credentials in the model; production needs authenticated transport, protected policy distribution, operation-specific resource ACLs, freshness and fail-closed enforcement at effect time. Reuse [AS-09](../../security/09-MCP-SECURITY.md), [AS-10](../../security/10-SKILLS-SUPPLY-CHAIN.md), [ACT-06](../../agentic-development/agent-control-theory/06.md).

## Integration eligibility, not autonomous merging

A green CI summary is insufficient. Verify exact base/head, mandatory named check roster with no missing/duplicate/failed/skipped checks, current policy/spec/config, independent reviewer and no unresolved blocker. Unknown/high risk, changed head, unapproved scope or stale review stop the candidate. A safe candidate may be eligible for a separately authorized integration decision; it is not merged. [AE-SCALE-08](../../decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) remains canonical. The queue only releases dependants after trusted exact-head integration evidence, not after successful code generation. Real branch protection and atomic remote checks are outside the lab.

The speaker also discusses local/cloud model routing, possible autonomous low-risk tasks, the requirements/review bottleneck and contextual bandits in closing. [AE-SCALE-06](../../decision-engineering/scale/06-MODEL-ROUTING.md) owns bounded routing; do not send private context to a provider merely because it is cheaper. No measured model comparisons, contextual-bandit algorithm or real production improvement is demonstrated in our lab.

Practice: predict each policy and queue transition for a missing requirement, old config hash, two competing claimers, an expired start, an unknown remote outcome, a proved no-effect retry and a stale candidate. Run the independent named tests. Explain what was observed and what still requires real integration and human acceptance.
