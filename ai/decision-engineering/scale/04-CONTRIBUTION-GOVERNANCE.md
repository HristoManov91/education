# AE-SCALE-04 · Cross-team contribution governance & platform guardrails

Аудитория: team/service owner, platform engineer; [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 15–20, 33–35, 40–42 min. Авторът променя част от cross-team историята: Team A refactors Team B legacy pricing service; code owner B носи on-call риска. Това е case illustration, не независимо verified incident.

## Не бъркай инструкции с enforcement
| Artifact | Роля |
| --- | --- |
| AGENTS.md / CLAUDE.md | Agent guidance; не authorization |
| SKILL.md | Reusable procedure; verify source and version |
| CONTRIBUTING.md | Contribution types, review expectation, prohibited changes |
| CODEOWNERS | Ownership routing; при валидно configured code-owner review участва в merge gate |
| Branch rulesets / protection | Enforce PR/reviews/status checks, restrict bypass |
| CI + deployment policy | Independent evidence, protected environment, runtime permission |

```mermaid
flowchart LR
  A[Contributing team] --> B[Owner-approved task contract]
  B --> C[Scoped PR and independent tests]
  C --> D[Required owner review and CI]
  D --> E[Authorized deployment]
  E --> F[Service owner on call]
```

## Sample contribution agreement (fictional)
Billing service owner: Team Billing. External teams may propose docs and isolated fixes with repro. Dependency upgrades require owner coordination; pricing/authorization/schema contract needs owner-approved spec, data/compatibility evidence and rollout plan. No direct production deploy, no privileged secrets to agent, no self-approval. Example CODEOWNERS pattern /billing/ @example-org/billing-team is illustrative, not installed. Verify effective ruleset, owner permissions, stale review dismissal/current head checks, bypass identities and deploy permissions. Do not silently restrict contributions solely based on unfamiliar language.

## Decision contract
Кога: many repositories, AI-assisted cross-team PRs, critical domains. Кога НЕ: avoid needless central approvals for low-risk contributions; keep least privilege. Gain: accountable ownership and clear contract; cost: reviewer capacity, onboarding and maintenance. По-просто: one explicit owner plus scoped PR policy. Proof: policy review exercise + existing [security boundary lab](../../security/README.md); real repository settings not modified or verified by this lesson. Изход: ability to change code ≠ authority to merge/deploy.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); [CODEOWNERS](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-code-owners); [rulesets](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/available-rules-for-rulesets); [agent instructions](../../agentic-development/INSTRUCTION-LAYERS.md); [design debt ownership](../../../spring/architecture/strategic-ddd/design-debt/05-EXTRINSIC-COUPLING.md).

## AI-S42 — accountable autonomy extension

[AE-SCALE-08](08-RISK-TIERED-AUTONOMY.md) provides trusted risk facts and tier-specific authority, exact-head provenance and independent human review. Actual repository rules remain separate.
