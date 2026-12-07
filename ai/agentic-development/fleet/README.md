# AE-FLEET-01–09 · Multi-agent engineering and delivery orchestration

P1/P2 · Senior Java engineer, Tech Lead. [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg); [Оригинални слайдове](https://www.julien-dubois.com/conferences/building-with-ai-agents/index-en.html). Прегледан английски auto-generated SRT (~50:25, 2026-12-04). BootUI v1.0 case study и по-късни demo features са различни snapshots. Не възпроизвеждаме авторовата продуктивност. Примери и правила по-долу са наша адаптация.

| Глава | Тема | Източников диапазон / evidence |
| --- | --- | --- |
| [AE-FLEET-01](01-CASE-STUDY.md) | BootUI case, six ingredients | 01–09, 27–31; worksheet |
| [AE-FLEET-02](02-TASK-DAG.md) | Task graph, leases, WIP and integration | 22:40–24:35; 12 JUnit |
| [AE-FLEET-03](03-WORKTREE-ISOLATION.md) | Git worktree, Maven/ports/DB resources | 15–16, 22, 46–47; real temporary Git/Maven proof |
| [AE-FLEET-04](04-RUBBER-DUCKING.md) | Independent critics and synthesis | 10:53–12, 14, 43; 5 JUnit |
| [AE-FLEET-05](05-JAVA-LSP.md) | LSP navigation and semantic proof | 20:15–22:40; 3 compiler API tests, manual LSP |
| [AE-FLEET-06](06-CACHE-ECONOMICS.md) | Cache-aware token cost/routing | 09:40–12:50, 36:20–44:40; 8 JUnit |
| [AE-FLEET-07](07-RELEASE-SKILLS.md) | From routine to skill, immutable releases | 17:43–20:15, 33, 47–49; Git tag controls |
| [AE-FLEET-08](08-DELIVERY-LOOP.md) | Long running tasks, bounded recovery and review | 24:37–27, 31–36, 45–49; workflow worksheet |
| [AE-FLEET-09](09-BOOTUI-DIAGNOSTICS.md) | Local diagnostics via HTTP/MCP/CLI | 01–03, 49:30–50; isolated BootUI lab |

[Канонични договори](SPECIFICATION.md) · [NotebookLM и active recall](NOTEBOOKLM.md) · [Source map](SOURCES-AND-EVIDENCE.md).
[TaskFleet](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/fleet/TaskFleet.java), [ReviewSynthesis](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/fleet/ReviewSynthesis.java), [CacheTokenPrice](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/budget/CacheTokenPrice.java), [existing ModelRoutingGateway](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/budget/ModelRoutingGateway.java). 28 нови JUnit метода в existing decision-engineering lab + 5 HTTP/MCP BootUI tests. [Named inventory](../quality-gates/evidence/inventory-unit.json). [Git/Maven proof](git-lab/verify_worktrees.py), [release proof](release-lab/verify_release.py). [BootUI isolated POM](bootui-lab/pom.xml), [dedicated CI](../../../.github/workflows/agent-fleet.yml).

```bash
mvn -pl ai/decision-engineering/lab test
python3 ai/agentic-development/fleet/git-lab/verify_worktrees.py
python3 ai/agentic-development/fleet/release-lab/verify_release.py
mvn -f ai/agentic-development/fleet/bootui-lab/pom.xml test
```

Java 25. Core lab няма AI calls, Codex, credentials, Docker/DB. Maven dependency downloads and local HTTP integration are not LLM usage. BootUI stays outside root Maven reactor with historical pinned published 1.14.0 / Boot 4.1.0 (upstream baseline), not a latest-version claim. No real multi-agent process, LSP server, production release, provider bill or organizational measurement. PostgreSQL/Oracle resource isolation and persistent coordinator are design-only, no new DB tests.

## Regulated engineering harness extension

[RHE-01–09](../regulated-harness/README.md) — approved versioned research and Git candidate, actual local documentation sync, OpenRewrite, RTK context, outside-in event contract/Compose and evidence-aware scorecard. Existing canonical gates remain independent. No live bank or provider, no automatic production release.
