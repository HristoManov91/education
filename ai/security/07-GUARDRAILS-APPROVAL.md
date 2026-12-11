# AS-07 · Guardrails & Human-in-the-loop (P1)

## Казус
Агент предлага отмяна на собствена резервация. Необходим е отделен акт на потребителя. Друг LLM може да оцени intent/content, но не може да даде consent от името на човека.

```mermaid
stateDiagram-v2
  [*] --> Pending: authorized proposal
  Pending --> Cancelled: authenticated approval + recheck
  Pending --> Denied: expired / changed / revoked
  Pending --> Pending: foreign caller rejected
  Cancelled --> [*]
  Denied --> [*]
```

[BookingGateway.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BookingGateway.java): requestCancellation проверява scope, tenant, owner, 24-hour business rule; връща UUID bound to actor, booking, version, expiry. Separate authenticated UI displays actual immutable operation, target and consequences, then calls approveAndCancel (not an agent tool). На commit: identity, expiration, scope, version и business time rechecked; same-owner grant consumed once; lock protects check+effect. Production: CSRF protection, secure UI, DB transaction/optimistic lock, durable approval, retry/idempotency and audit, optional step-up for high risk. Не използвай generic yes от model/chat transcript; не позволявай hidden approval UI.

Guardrails: input, retrieved content, tool calls, output. Semantic classifier полезен за uncertain text; третирай го като податлив на injection, калибрирай на domain corpus, измервай FP/FN; deterministic ACL never overridable. On timeout fail closed for write/secret; fail narrow on optional content; low-risk read-only may abstain. Human review за ambiguity/high impact, не за всеки token.

## Decision cards
- Guardrail model: когато semantic judgement matters; не за business truth или authorization. Gain coverage, cost model latency, drift and false decisions. Alternative: deterministic constraints, less data, no tool.
- Explicit approval: за irreversible/high-value/user-expected consent; не за every benign read (approval fatigue). Gain user intent, cost interaction/expiration; alternative restrict tool to propose only or direct form. Recheck at commit protects TOCTOU, cost transactional state.
- Step-up authentication: за special high-impact operations; не като universal cure for poisoned context. Cost user friction.

## Evidence
[SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): pending no effect, foreign user denial, replay, expiry, revoked scope and business-time boundary. Synchronized in-memory implementation is single-process only. [Idempotency](../../spring/reliability/idempotency/README.md), [Spring Security lab](../../spring/security/bootiful-security/README.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

[ACA-06](../agentic-systems/clean-architecture/06-GUARDRAILS-TRANSACTIONS.md) locates technical and domain guardrails at their respective architecture boundaries and tests a separate preview/publication flow against actual PostgreSQL. Publication represents an independently reviewed value; durable consent remains the existing approval architecture.

## Shared approval contract and runtime extensions

Authorization ([AS-05](05-TOOL-AUTHORIZATION.md)) answers whether the actor may perform an effect; approval answers whether this exact operation has independently obtained the required consent. Bind the decision to exact immutable payload, actor, target, tenant, revision, expiration and applicable policy version. Recheck authorization and business constraints when resuming/committing, not just at proposal time. A model-generated yes, a framework pause/resume API and a valid serialized callback are not authenticated consent. [AA-08](../agentic-systems/08-DURABLE-WORKFLOWS.md) owns the durable transactional effect contract, [SA-HARNESS-13](../agentic-systems/spring-harness/13-DURABLE-CONFIRMATION.md) the Spring AI tool-manager integration, and [LAR-09](../agentic-systems/langchain4j-runtime/09.md) the distinct serialized scope lifecycle.

## AI-S45 — secure extraction and fidelity

[AS-15](15-SECURE-EXTRACTION.md) adds Bouncer routing with exact labels, bounded correction and typed verdicts. A security refusal is terminal; ACCEPTED extraction is not user consent, payment authority or source authenticity.

## AI-S51 — Agent-ready API contracts

[AA-21](../agentic-systems/21-AGENT-READY-API.md) — Destruction binds approval to exact resource version, dependency roster, backup evidence, expiry and separate reviewer. Parent-row locking and transactional revalidation close the participating-writer TOCTOU gap.
