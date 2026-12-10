# AE-SCALE-03 · Review capacity, small PRs & independent verification

Аудитория: developer/reviewer/lead; [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 07–15 min. Надгражда [flow experiment](../06-TEAM-TOPOLOGIES.md).

Лекторът описва junior, създал голям PR за минути; същевременно senior трябва да прочете промяната, да провери semantics и ownership. Голям PR може да получи повърхностно approval, докато малък change се дискутира подробно (Parkinson's law of triviality като аналогия). Няма доказателство, че всеки голям PR е лош или всеки малък PR е добър.

## Работена сметка — synthetic capacity
10 comparable PR/day × 45 min = 450 min review demand; 240 min available = 187.5% load; backlog +210 min/day при неизменни inputs. При 5 PR/day × 45 = 225 min demand, 15 min slack. Това е workload balance, не stochastic queue prediction: variation, priorities, parallel reviewers, interruptions и rework могат да създават опашки и под 100% average load.

| Мери | Не използвай самостоятелно |
| --- | --- |
| Time to first useful review, queue wait, rework, accepted outcome | Generated LOC, PR count, approvals/hour |
| Deployment lead time и quality/instability по service | Personal rankings по tokens |
| Risk/change surface, independent evidence | Arbitrary fixed LOC gate |

## Bad → good
Bad: giant PR с mechanical refactor, business rule, dependency update и migration; tests pass → LGTM. Good: separate behavior-preserving refactor, independently reviewed policy change, tests in corresponding PR, compatible migration; всяка порция buildable и understandable. Google [small CLs](https://google.github.io/eng-practices/review/developer/small-cls.html) препоръчва self-contained changes, не универсален threshold. Risk-based owner review включва security/data change, rollback, migration и acceptance proof. Human accountability остава; AI review е допълнителен сигнал, не автоматичен approval.

## Exercise and decision contract
Раздели примерния PR на coherent changes; запиши queue age, review time, rework и escaped defects преди/след. Кога: review е bottleneck или diff е трудно обясним; кога НЕ: не режи неделим transaction change на счупени междинни commits. Gain: reviewability и reversible change; cost: coordination/stack dependencies. По-просто: author walkthrough и един добре ограничен PR. Proof: worksheet + [independent acceptance](../../../docs/documentation-engineering/02-SPECIFICATION-FIRST.md). Не твърдим, че сметката е измерване от Back Market.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); Google small CLs; [DORA metrics](https://dora.dev/guides/dora-metrics/).

## Extreme Programming in the AI era

[XP-01–08](../../agentic-development/extreme-programming/README.md) — independent RED/GREEN/refactor, evolutionary design, narrow Git churn, human knowledge transfer, actual semantic merge conflict and small reversible release. Existing testing, architecture and governance labs remain canonical.

## AI-S39 — cognitive ownership extension

[XP-10](../../agentic-development/extreme-programming/10.md): Looks Green To Me is not understanding; inspect coherent phases and unresolved questions.

## AI-S42 — accountable autonomy extension

[AE-SCALE-07](07-COMMUNITIES-METRICS.md) and [accountability lab](accountability-lab/README.md) add executable synthetic WIP/backlog conservation, review time and rework accounting, not stochastic queue forecasts.

## AI-S48 — governed software factory

[AGW-10](../../agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) examines OpenJCockpit's reported oversized spec/PR problem, readiness bottleneck and small dependency-aware specs. The speaker's 18 productive human hours for a migration is not a controlled throughput benchmark.
