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

## AI-S42 — perceived speed, real delivery and study design

The lecture (08:11–10:05, 26:40–31:52, 44:50–45:45) contrasts fast code generation with useful verified outcomes. METR's 2025 randomized study (16 experienced OSS developers, 246 familiar-repository tasks) measured 19% longer task completion with the Feb–June 2025 tools, despite 24% expected and 20% perceived reductions. The auto-generated captions misstate this as 90%; use the primary result. [Paper](https://arxiv.org/abs/2507.09089) · [Study](https://metr.org/blog/2025-07-10-early-2025-ai-experienced-os-dev-study/). The [Feb 24 2026 follow-up](https://metr.org/blog/2026-02-24-uplift-update/) highlights selection, lower compensation and concurrent-agent measurement problems: it is weak evidence of the magnitude of later productivity improvement. Neither study is a claim about all developers/tools today.

[He et al., MSR 2026](https://doi.org/10.1145/3793302.3793349) used a matched-project difference-in-differences design for Cursor adoption. The study reports a large but transient increase in project-level velocity, and persistent increases in static warnings and complexity; those proxies are not accepted user value. Distinguish actual outcomes, quality, selection and confounding. An early burst of code can create later review and maintenance work. Speaker's 5–15% organizational uplift estimate and vendor claims are observations, not independently established bounds.

### Executable worked example

[Metrics lab](accountability-lab/README.md) uses a frozen roster of matched synthetic tasks, explicit outcomes, attempt labor and cost, plus daily review arrivals/completions. Track implementation, review and rework separately, elapsed versus person-time separately, and include failed/abandoned attempts. Use equal units and comparable tasks, not PR/LOC count as productivity. Report accepted fraction and quality violations alongside cost per accepted task (undefined for zero accepted); don't drop difficult cases. WIP/backlog accounting uses conservation and observed capacity, not an M/M/1 prediction. Example scenario: quicker implementation but additional review/rework and failed attempts makes accepted output or cost worse. No real organizational effect estimated.

Use [pilot worksheet](accountability-lab/PILOT.md) with preregistered task population, comparable allocation, exclusion rules, safety and quality stop criteria. Measure before, during and after; use actual deployment events for the five DORA metrics, not ticket completion times. Human comprehension and safe operation need separately observed evidence; do not instrument private prompts or rank staff by tokens.
