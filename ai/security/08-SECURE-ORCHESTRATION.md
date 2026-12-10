# AS-08 · Secure Agent Architecture & Orchestration (P1)

## Казус
Booking assistant reads policy, plans, proposes and performs operations. If one model has all data and all tools, a corrupted observation can change the goal and trigger cascading actions. More agents is not automatically safer; another agent message remains untrusted.

```mermaid
flowchart LR
  C["Untrusted documents"] --> Q["Quarantined extractor; no write tools"]
  Q --> P["Planner: typed data with provenance"]
  P --> G["Deterministic executor"]
  U["Authenticated user"] --> G
  G -->|"scope + policy + budget"| S["Domain service"]
  G -->|"reject or review"| H["Human / safe fallback"]
```

Separate read-only extractor, planner and privileged executor; planner receives minimized structured data not raw secrets. Keep identity, provenance, immutable task goal and capability delegation in trusted orchestrator; enforce recipient and message authentication between agents. Treat generated summaries as data, not a way to remove classification. Every tool call checks independent policy; terminate on budget, timeout, loop, cancellation or failed authorization. Avoid infinite retry, isolate state, require idempotency for external effects, use circuit breaker and stop/revoke switch. Audit policy outcome, trace ID, tool name, risk and effect without raw PII.

[BoundaryPolicies.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BoundaryPolicies.java) Budget reserves count before operation and rejects after deadline; join propagates more restrictive data label. This is not a real multi-agent loop, cancellation, token budget or network enforcement. In production include per-user quota, in-flight cancellation, wall-clock and token/cost budgets, max depth, tool-specific timeout, durable trace and compensations.

## Decision cards
Compartmentalization for agents mixing untrusted data and privileged effects; do not build multi-agent mesh for a deterministic workflow. Gain reduced blast radius; cost handoffs, observability and possible information loss. Alternative: one stateless model with fixed read-only tools or deterministic workflow. Budget required for iterative tool calls; simple bounded one-shot needs timeout rather than full scheduler. Gain predictable maximum operations; cost false cutoffs and admission logic.

## Evidence
[SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): budgetStopsRunawayAndDeadline, toxicFlowBlockedEvenWhenToolsIndividuallyApproved, pendingHasNoSideEffectAndCannotBeApprovedByOtherUser. [Fault tolerance](../../spring/reliability/fault-tolerance/README.md), [Agent planning](../agentic-development/PLANNING-AGENTS-ORCHESTRATION.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AA-02–10 — Runtime agentic application contracts

[Agentic systems](../agentic-systems/README.md) extends the runtime orchestration perspective with pure-workflow guards, independent decision routing, durable approval and tenant-scoped remote access fixtures. Existing security boundary remains mandatory.

## AI-S45 — secure extraction and fidelity

[AS-15](15-SECURE-EXTRACTION.md) provides the integrated read-only invoice extraction controller, independent source facts and bounded adapter calls. No configured tools or financial effect; existing durable workflow remains canonical.
