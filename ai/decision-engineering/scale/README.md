# AE-SCALE-01–08 · Enterprise AI Adoption & Agentic Engineering

P1/P2 · Senior backend engineer, Tech Lead, Principal. Допълнение към [Decision Engineering](../README.md) и [Agentic Development](../../agentic-development/README.md), а не нов vendor курс. [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU): прочетен предоставеният английски auto-generated SRT от 00:00 до 44:30 (2026-12-03); не публикуваме транскрипта. Имена, числа и продуктови условия могат да са неточно разпознати. Case study е разказ на автора, не независим одит.

| ID | Учебен материал | Evidence |
| --- | --- | --- |
| [AE-SCALE-01](01-ENTERPRISE-ADOPTION.md) | Back Market: четири collisions | 02–07, 38–44 min; adoption workshop |
| [AE-SCALE-02](02-FAILURE-PATTERNS.md) | Vague wish, context bloat, green test echo chamber, doom loop | 10–15, 40–42 min; scenario exercise |
| [AE-SCALE-03](03-REVIEW-CAPACITY.md) | Small PR, independent review, flow | 07–15 min; worked queue example |
| [AE-SCALE-04](04-CONTRIBUTION-GOVERNANCE.md) | Cross-team contributions, ownership, enforced guardrails | 15–20, 33–35 min; policy exercise |
| [AE-SCALE-05](05-BUDGET-ENFORCEMENT.md) | AI FinOps, atomic reservation, reconciliation | 20–30 min; Java/JUnit |
| [AE-SCALE-06](06-MODEL-ROUTING.md) | Endpoint policy, vendor portability, retry budget | 24–29, 39–43 min; Java/JUnit |
| [AE-SCALE-07](07-COMMUNITIES-METRICS.md) | Community of practice, manager adoption, outcome metrics | 30–38, 40–44 min; pilot design |
| [AE-SCALE-08](08-RISK-TIERED-AUTONOMY.md) | Risk-tiered autonomy and engineering accountability | AI-S42; Python/Git admission and metrics lab |

[Канонична спецификация](SPECIFICATION.md) → [TokenPrice](../lab/src/main/java/bg/hristomanov/education/ai/budget/TokenPrice.java) → [BudgetLedger](../lab/src/main/java/bg/hristomanov/education/ai/budget/BudgetLedger.java) → [ModelRoutingGateway](../lab/src/main/java/bg/hristomanov/education/ai/budget/ModelRoutingGateway.java) → [12 ledger tests](../lab/src/test/java/bg/hristomanov/education/ai/budget/BudgetLedgerTest.java) + [11 cost/routing tests](../lab/src/test/java/bg/hristomanov/education/ai/budget/ModelRoutingGatewayTest.java). [NotebookLM и active recall](NOTEBOOKLM.md).

```bash
mvn -pl ai/decision-engineering/lab test
```

Java 25 / JUnit, existing Maven reactor, no LLM, HTTP, paid tokens, Docker or database. Синтетични тарифи, една бюджетна епоха и един process. Не е billing platform, provider integration, GDPR certification, действително AI качество или измерен organizational rollout. Test status се потвърждава от CI. Workshop chapters не се представят като изпълними тестове. PostgreSQL/Oracle persistence design е концептуално допълнение в AE-SCALE-05, без DB runtime claim.

## Източници
- [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), SRT; [AI source register](../../SOURCE-REGISTER.md).
- [Google small CLs](https://google.github.io/eng-practices/review/developer/small-cls.html), [GitHub CODEOWNERS](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-code-owners), [rulesets](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/available-rules-for-rulesets).
- [OpenCode instructions](https://opencode.ai/docs/instructions/), [skills](https://opencode.ai/docs/skills/), [OpenRouter routing](https://openrouter.ai/docs/guides/routing/provider-selection), [FinOps Unit Economics](https://www.finops.org/framework/capabilities/unit-economics/), [DORA](https://dora.dev/guides/dora-metrics/). Проверени на 2026-12-03. Vendor конфигурациите трябва да се потвърдят отново при внедряване.

## Regulated engineering harness extension

[RHE-01–09](../../agentic-development/regulated-harness/README.md) — approved versioned research and Git candidate, actual local documentation sync, OpenRewrite, RTK context, outside-in event contract/Compose and evidence-aware scorecard. Existing canonical gates remain independent. No live bank or provider, no automatic production release.

## AI-S42 — accountable autonomy and measured delivery

[AE-SCALE-08](08-RISK-TIERED-AUTONOMY.md) · [AE-SCALE-07 metrics extension](07-COMMUNITIES-METRICS.md) · [Accountability lab](accountability-lab/README.md). Existing review, budget, routing and harness labs remain canonical. No real provider or organizational productivity experiment.
