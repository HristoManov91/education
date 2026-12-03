# AE-SCALE-01 · Enterprise AI Adoption — Back Market case

Аудитория: Tech Lead/Principal, който планира rollout. [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 02–07, 38–44 min. Предпоставка: [AI decisions and hypotheses](../01-DECISION-HYPOTHESES.md).

## Казус и доказателства

Авторът описва доброволен пилот с Cursor и Claude Code от лятото на 2025 г., първоначално около 30 pioneers; по-късно self-service onboarding и потребители извън engineering. Case study е организационно наблюдение, не controlled trial. Не повтаряй неточно разпознатия headcount от SRT като факт; заглавието обозначава мащаба, не измерено число активни потребители.

| Collision | Симптом | Къде е ограничението |
| --- | --- | --- |
| Monster PR | Бързо генериран голям diff, green tests | Human review/acceptance |
| Cross-team refactor | Чужда услуга променена без owner agreement | Accountability, contribution boundaries |
| Spend explosion | Workspace cap и непредвидим invoice | Shared budget, authorization, reconciliation |
| People | Различно ниво на разбиране и участие | Adoption, manager literacy, community |

```mermaid
flowchart LR
  A[Agent capacity] --> B[More proposed changes]
  B --> C[Review and owner capacity]
  C --> D[Accepted outcomes]
  A --> E[Spend and risk]
  E --> F[Guardrails and learning]
  F --> C
```

Bad: купуваме лицензи за всички, изискваме брой PR-и, мерим токени. Good: voluntary pilot с одобрена platform policy, measurable outcome, feedback и stop/pivot/scale. Доброволен пилот не означава bypass на procurement, data protection или security; авторът разказва bottom-up инициатива, не препоръка за shadow IT.

## Decision contract
Кога: multiple teams, повтаряеми workloads, измерими quality gates. Кога НЕ: scale преди basic permissions/acceptance/spec. Gain: learning with limited blast radius; cost: mentoring, platform and review. По-просто: два доброволни use cases с approved tools. Evidence: case → [pilot worksheet](07-COMMUNITIES-METRICS.md), не доказано внедряване. Изход: оптимизирай целия delivery flow, не code generation.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); [Team Topologies](../06-TEAM-TOPOLOGIES.md), [Design Debt](../../../spring/architecture/strategic-ddd/design-debt/07-SOCIO-TECHNICAL-DEBT.md).
