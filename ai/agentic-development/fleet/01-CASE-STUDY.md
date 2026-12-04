# AE-FLEET-01 · BootUI case study and the six ingredients

Аудитория: backend developer assessing an AI delivery process. [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 01–09, 27–31; [Оригинални слайдове](https://www.julien-dubois.com/conferences/building-with-ai-agents/index-en.html).

v1.0: author reports 223 merged PRs in 11 calendar days, ~83k tracked lines, ~81 Java test classes + ~35 e2e specs and ~$2k token cost. ~80–110 human hours and 6.5–8.5 months without AI are estimates, not measured counterfactual. Project metrics are not equivalent to delivered value/absence of defects. Repetitive ~40 panels, strong Java/Spring docs, prior experience and initial greenfield scope helped; later Quarkus/BootUI V2 changes aren't v1 evidence.

| Ingredient | Our canonical material |
| --- | --- |
| Right model for task | [routing](../../decision-engineering/scale/06-MODEL-ROUTING.md), [cache economics](06-CACHE-ECONOMICS.md) |
| Project instructions and detailed specification | [setup guide](../PROJECT-SETUP-GUIDE.md), [spec-first](../../../docs/documentation-engineering/02-SPECIFICATION-FIRST.md) |
| Test harness and feedback loops | [quality gates](../quality-gates/README.md) |
| Equip agents (skills, LSP, merge tools) | [LSP](05-JAVA-LSP.md), [release skill](07-RELEASE-SKILLS.md) |
| Parallel fleet | [task DAG](02-TASK-DAG.md), [worktrees](03-WORKTREE-ISOLATION.md) |
| Daily delivery loop | [delivery](08-DELIVERY-LOOP.md) |

Bad: vague "build the app", many PRs, no independent oracle. Good: approved technical invariants, feature contract/what done means, tests before changes, limited scope, local feedback then CI, human judgment. Agent merge can propose a conflict resolution, not waive review. A harness improves repeatability but no guarantee of better results than any particular model.

## Decision contract
Кога: repeated coherent tasks with strong acceptance evidence. Кога НЕ: 20 PR/day target or concurrent work with unresolved business rules. Benefit: reusable harness and parallel delivery; cost: review, CI, resource usage and retries. Simpler: one agent + spec/test/owner. Proof: author case plus offline labs; no cross-team productivity claim. Exercise: plan two independent panels and a shared contract change, define acceptance and reviewer capacity first.
