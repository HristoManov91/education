# AE-SCALE-07 · Communities of practice & productivity measurement

Аудитория: Tech Lead, engineering manager, platform team. [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 30–38, 40–44 min.

## Case
Авторът описва decentralized SMEs: екипът избира peer, не задължително senior, weekly discussion (около 1–2 часа), skills/MCP, beta testing, small PRs, feedback. Principal без people-management authority влияе чрез общност; managers участват в workshop за non-coding use cases (Jira, spreadsheets, Figma). Условията, които работят в тази организация, не са универсална забрана за централен champion, обучение или външна помощ.

Според показания от автора September OpenRouter отчет за 229 технически users, около 23–24% от класифицираната активност е code generation. Denominator/method accuracy не са независимо проверени; не преобразувай процента в дял на работното време или productivity gain. Други задачи: specs, commits, diagnosis. Privacy: activity classifier може да обработва prompt; само aggregate usage with approved retention, минимизация и consent/legal basis според policy. Не приемай твърдение, че prompt не се записва, като verified guarantee.

## Pilot worksheet
| Hypothesis | Baseline / intervention | Evidence / stop |
| --- | --- | --- |
| Review improves with smaller changes | comparable PR scope; owner-approved decomposition | median/p95 review wait, rework, escaped defects |
| Agent helps complex diagnosis | reproducible comparable incidents, verified fix | time to resolve + recurrence, not tokens |
| Model routing reduces cost per accepted task | same spec/quality gate, compare spend incl. retries | cost/accepted, quality/security, no unauthorized route |
| SMEs reduce onboarding friction | two willing teams, owner-selected SME, time-boxed sessions | onboarding time, support load, qualitative feedback |

Use DORA service-level metrics (deployment frequency, change lead time, failed deployment recovery time, change fail rate, deployment rework rate); add outcome, review/rework, safety and cost. Не използвай individual AI adoption/LOC/tokens as ranking. Before/after alone confounded by workload, team changes and releases. Keep a rejected-work ledger and compare like-for-like. Cost per accepted task includes failed attempts/review; zero accepted means undefined, see [AI-DE-07](../07-AI-FINOPS-GOVERNANCE.md).

## Decision contract
Кога: repeated learning problems across teams. Кога НЕ: mandate same skills/models for all workloads or measure attendance as value. Gain: peer diffusion, local knowledge, feedback; cost: SME time, ownership and coordination. По-просто: opt-in workshop + example library. Evidence: pilot design only, no measured results. Изход: organizational learning and safe delivery, not generated code.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); [DORA metrics](https://dora.dev/guides/dora-metrics/), [FinOps unit economics](https://www.finops.org/framework/capabilities/unit-economics/), [Team Topologies](../06-TEAM-TOPOLOGIES.md).
