# AE-SCALE-06 · Model routing, provider independence & data policy

Аудитория: platform/backend engineer; [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 24–29, 39–43 min. Лекторът описва миграция от Claude Code към OpenCode/OpenRouter и selection на providers по data protection. Не препоръчваме конкретен vendor, не възпроизвеждаме тогавашни plan/price/model rankings.

| Layer | Отговорност |
| --- | --- |
| Harness | Agent execution context, local tools, instruction loading |
| Model | Inference behavior, capabilities and limitations |
| Gateway/router | Approved endpoint eligibility, quote, admission, attribution |
| Tool/runtime boundary | Real permissions, auth, output validation |
| Policy owner | Data classification, security requirements, budget, eval acceptance |

```mermaid
flowchart TD
  A[Trusted task and classification] --> B[Approved endpoints and validated capability]
  B --> C[Region and retention policy]
  C --> D[Sort eligible quotes]
  D --> E[Atomic scope reservation]
  E --> F[Admit or deny]
```

Bad: „най-евтин модел“, fallback to any provider on failure; client/LLM declares public. Good: trusted classification and identity, endpoint allowlist, eval-backed capability, required residency/retention; then cost; reject if no eligible affordable model. [SC-07–09](SPECIFICATION.md). Our INTERNAL → EU + ZDR and RESTRICTED → deny rules are synthetic teaching constraints, not GDPR advice or evidence of provider compliance. Region, training/retention, subprocessors, access, contract, egress and monitoring are distinct. ZDR is not automatic lawful processing; use approved organizational accounts, do not send customer data via personal subscription. Never infer security/cost from model origin/open weights.

[ModelRoutingGateway](../lab/src/main/java/bg/hristomanov/education/ai/budget/ModelRoutingGateway.java) chooses cheapest eligible quote with stable tie-break, limits attempts per trusted task ID, waits for reconciliation. No network or provider fallback is implemented. [11 tests](../lab/src/test/java/bg/hristomanov/education/ai/budget/ModelRoutingGatewayTest.java) include price math, ineligible model rejection, task contract changes and retry limit. Catalog/eval and authorization are trusted synthetic inputs; no claim that real models meet quality. In production record routing policy/version, actual endpoint, request ID, tariff/usage evidence; re-check eligibility at dispatch, disable or constrain provider-side fallbacks; configure max tokens/tool calls, timeouts and external spend controls. Per-endpoint prices/terms change. A provider key's quota does not establish exact aggregate in-flight spend.

## Portability
Canonical docs and task spec + AGENTS.md/portable skills + thin harness adapters. OpenCode [instructions](https://opencode.ai/docs/instructions/) and [skills](https://opencode.ai/docs/skills/) document discovery/precedence; checked 2026-12-03, verify installed version. Migration checklist: instruction precedence, skill ID conflicts, tool auth, context limits, model capabilities, independent eval/acceptance, rollback. Не обещавай identical behavior. See [vendor mapping](../../agentic-development/VENDOR-MAPPING.md).

## Decision contract
Кога: multi-provider strategy or regulated workloads with cost tiers. Кога НЕ: single approved model works at bounded scale; no needless gateway. Gain: policy-aware cost choice, portability; cost: eval catalog, integration, billing and fallback complexity. По-просто: one approved endpoint with cap. Proof: offline admission tests, not live inference. Изход: policy/quality first, price second.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); [OpenRouter provider routing](https://openrouter.ai/docs/guides/routing/provider-selection), [OpenCode instructions](https://opencode.ai/docs/instructions/); [AI Security](../../security/README.md), [AI Evaluation](../../evaluation/README.md).

## AE-FLEET-06 — Cache-aware routing

[Expected cost vs worst-case budget reservation](../../agentic-development/fleet/06-CACHE-ECONOMICS.md): trusted normalized per-endpoint tariffs and cache hints, unchanged eligibility, reconciliation and retry limit.

## AA-06/07 — Runtime adaptive selection and Decision Models

[Bounded review loop](../../agentic-systems/06-ADAPTIVE-MODELS.md) and [Decision Router](../../agentic-systems/07-DECISION-MODELS.md): separate relevance, quality, policy eligibility and budget. Synthetic round costs, not a live gateway integration.

## AI-S38 — minimal local coding agent

[BBA-14](../../agentic-development/build-the-builder/14.md) adds local inference constraints, active vs total parameters and capability-aware routing; no real inference benchmark.

## AI-S42 — accountable autonomy extension

[AE-SCALE-08](08-RISK-TIERED-AUTONOMY.md) discusses provider availability and sovereignty; only reviewed eligible fallback, not an unrestricted route or a claim about a specific provider incident.

## AI-S48 — governed software factory

[AGW-10](../../agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) studies OpenJCockpit's local/cloud routing through LiteLLM and documented direct OpenAI routes. Routing remains a separately governed policy, not price-only choice. No actual provider benchmarking or contextual-bandit implementation.

### AI-S50 — Embedded enterprise execution

[AA-20](../../agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Approved routes and task-specific quality threshold before cost; deterministic parser first.
