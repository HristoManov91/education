# AI Engineering — дългосрочна база знания

> Отделно направление в Education: **създаваме, проверяваме и поддържаме знания**, а не колекция от промптове и продуктови анонси. Фокус: Java/Spring backend и архитектура; концепциите са независими от доставчик.

## Започни от тематичната учебна карта

[AI Curriculum](curriculum/README.md) · [Concept Index](curriculum/CONCEPT-INDEX.md) · [Learning Roadmap](curriculum/LEARNING-ROADMAP.md) · [Module Inventory](curriculum/MODULE-INVENTORY.md). Избирай концепция и нейния основен материал, не поредния AI-S източник. Съществуващите модули по-долу са запазени като практически и специализирани разширения.

## Учебна карта — налични модули

| Област | Статус на материалите | Начало |
| --- | --- | --- |
| AI-assisted / agentic development (P1) | Налична | [Instructions, skills, planning, tools, orchestration](agentic-development/README.md) · [Parallel agents and delivery AE-FLEET-01–09](agentic-development/fleet/README.md) |
| AI-era software engineering (P1/P2) | Налична | [Decisions, refactoring, archaeology, organization, ROI](decision-engineering/README.md) · [Enterprise adoption, review, FinOps & routing (AE-SCALE-01–07)](decision-engineering/scale/README.md) |
| AI-assisted code testing (P1) | Налична | [AI-generated tests, mutation, architecture checks](../spring/testing/ai-assisted-testing/README.md) |
| Probabilistic security & bias testing (P1/P2) | Initial labs | [PST-01–12](evaluation/probabilistic-security/README.md) |
| Natural language query engineering (P1) | Actual Spring AI extraction, typed filters, PG Specification/QueryDSL | [NLQ-01–09](retrieval/natural-language-query/README.md) |
| Vector search & grounded retrieval (P1) | Actual PG vector/spatial and Java labs; Oracle manual | [VS-01–10](retrieval/vector-search/README.md) |
| Vector database internals (P1) | Exact Java/SIMD, KD/LSH/toy graph, local Word2Vec and image model, actual ES/Weaviate | [VDB-01–11](retrieval/vector-internals/README.md) |
| Skills and MCP evaluation (P1/P2) | Actual local SDK, Skills and DecisionJudge lab | [SME-01–07](evaluation/skills-mcp/README.md) |
| AI application evaluation (P1) | Наличен начален curriculum | [Eval-driven development (AE-01–12)](evaluation/README.md), [offline lab](evaluation/lab/README.md), [opt-in live](evaluation/live/README.md) |
| Architecture observability (P1/P2) | Initial lab and source map | [AOG-01–12](agentic-development/architecture-observability/README.md) |
| ACP & Koog coding agents (P1/P2) | Initial labs | [BBA-01–12](agentic-development/build-the-builder/README.md) |
| Coding-agent outer harness (P1) | Independent ordered Java sensors, bounded repair and component-consumption proof | [CAH-01–08](agentic-development/coding-harness/README.md) |
| Living architecture & dark software factories (P1) | Real Groma scan, exact Git diff, independent PG incident recovery | [DSF-01–08](agentic-development/living-architecture/README.md) |
| Agent Control Theory (P1) | Real isolated Judge/Workflow/Journal/Experiment SDKs, empirical trajectories and steward scope | [ACT-01–12](agentic-development/agent-control-theory/README.md) |
| Extreme Programming in the AI era (P1) | Actual RED/GREEN/refactor, semantic merge, Git churn and human ownership | [XP-01–08](agentic-development/extreme-programming/README.md) |
| Regulated AI engineering & production harness (P1/P2) | Actual workflow, rewrite, context, Compose and scorecard | [RHE-01–09](agentic-development/regulated-harness/README.md) |
| Spec-driven development & AI Unified Process (P1) | Actual spec traceability, API/PG/jOOQ and lifecycle labs | [SDD-01–12](agentic-development/spec-driven-development/README.md) |
| AI-assisted Java review (P1) | Налична | [Modern Java 25 review contract](agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md) · [Agent-safe Java quality gates AE-GATE-01–08](agentic-development/quality-gates/README.md) |
| Agent engineering fundamentals (P1) | Entry course | [AFP-01–08 — first principles](agentic-systems/first-principles/README.md) |
| AI application engineering (P1/P2) | Начален agentic curriculum; live integration остава | [Enterprise agentic systems (AA-01–21)](agentic-systems/README.md) · [Spring AI harness (SA-HARNESS-00–14)](agentic-systems/spring-harness/README.md) · [Governed workflows (AGW-01–09)](agentic-systems/governed-workflows/README.md) · [Clean AI architecture (ACA-01–08)](agentic-systems/clean-architecture/README.md) · [Semantic caching](../spring/ai/semantic-caching/README.md), [secured MCP](../spring/security/bootiful-security/OAUTH2-BFF-MCP.md) |
| Agentic patterns runtime extension (P1/P2) | Actual SDK labs | [ADP-01–06](agentic-systems/design-patterns-extension/README.md) |
| LangChain4j advanced agentic runtime (P1/P2) | Actual runtime, planners, file recovery and monitor | [LAR-01–11](agentic-systems/langchain4j-runtime/README.md) |
| Production agent infrastructure (P1/P2) | [AIG labs](agentic-systems/production-infrastructure/README.md) | [AIG-01–12](agentic-systems/production-infrastructure/README.md) |
| AI security, data and governance (P1/P2) | Начален curriculum; production integration остава | [AI Security (AS-01–13)](security/README.md) · [Secure agent sandboxes (AS-SBX-01–07)](security/sandbox/README.md), [offline lab](security/lab/README.md), [Threat modeling](../spring/security/threat-modeling/README.md), [AI governance](decision-engineering/07-AI-FINOPS-GOVERNANCE.md) |
| LLM fundamentals, structured outputs, RAG (full architecture beyond VS-01–10), deep model evaluation and production agent integrations (P1/P2) | Backlog, не е готов курс | Добавяме по доказани източници и практически нужди, не по hype |

**Статус на материала ≠ усвоено знание.** Личната диагностика остава в [learning](../docs/learning/README.md).

## Две различни инженерни перспективи

- AI **за разработване на софтуер**: агенти, тестове, диагностика, decision making, миграции, организация.
- AI **като част от продукта**: inference API, retrieval, structured output, tool calling, eval, security, reliability, cost. Не бъркаме добър coding agent с надеждна runtime AI система.

## Как пазим знанията

[Правила за приемане и обновяване](KNOWLEDGE-MAINTENANCE.md) · [Регистър на източниците](SOURCE-REGISTER.md).

Една концепция има едно основно място. Новата лекция допълва съществуващата глава с evidence и пример; отделен модул само при нов проблем. Запазваме техническите източници, контекста и ограниченията; версиите и цените са датирани, не вечни истини. Съществуващите Spring/Java лаборатории остават на сегашните си пътища и ги свързваме оттук.

## Оригинални източници

- [AI-assisted development — източници](agentic-development/README.md#оригинални-източници).
- [Decision engineering — карта на доказателствата](decision-engineering/SOURCES-AND-EVIDENCE.md).
- [AI Evaluation — карта на източниците](evaluation/SOURCES-AND-EVIDENCE.md).

- [AI Security — source map](security/SOURCES-AND-EVIDENCE.md).

Modern MCP: [AA-12–16](agentic-systems/12-MCP-MODERN.md) extend existing agentic-system topics; [AS-14](security/14-MCP-CIMD.md) adds CIMD. No separate duplicate MCP module.

[Product evaluation — AI-S35](evaluation/12-PRODUCT-QUALITY-RUBRICS.md) extends the existing AI Evaluation module, including [actual text metrics](evaluation/11-TEXT-SIMILARITY-METRICS.md).

[Dependency-first modernization — AI-S36](decision-engineering/08-AI-MIGRATION-ENGINEERING.md) extends AI-DE-03/04 with the shared-library sidetrack, version-pinned Java 8/21 migration and bounded legacy tooling.

AI-S38: [BBA-13/14](agentic-development/build-the-builder/13.md) — minimal coding-agent loop, local models, fixed Bash recipes and independent termination/acceptance.

AI-S39: [XP-09/10](agentic-development/extreme-programming/09.md) — engineering depth, cognitive ownership, phased delivery and guided review.

AI-S40: [AIG-13/14](agentic-systems/production-infrastructure/13.md) — workload identity federation and keyless Java credential lifecycle.

AI-S41: [AS-SBX-08/09](security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) — hostile agent taxonomy and residual Git/browser/network boundaries.

AI-S42: [AE-SCALE-08](decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) — risk-tiered autonomy, engineering accountability, provenance and measured delivery.

AI-S43: [BBA-15/16](agentic-development/build-the-builder/15.md) — JIT skill/plugin lifecycle, dynamic subagent admission and session-bound developer sidecars.

AI-S44: [AOG-13/14](agentic-development/architecture-observability/13.md) — deterministic architecture checks, legacy ratcheting and architectural mutation testing.

AI-S45: [AS-15](security/15-SECURE-EXTRACTION.md) and [AE-13](evaluation/13-CONSENSUS-STABILITY-MIRROR.md) — secure extraction, deterministic validation, whole-record quorum, stability and independent mirror verification.

AI-S46: [BBA-11](agentic-development/build-the-builder/11.md) — actual owned JDI debugger, source/runtime evidence, bounded lifecycle and independent regression.

AI-S47: [AS-09](security/09-MCP-SECURITY.md) and [AS-10](security/10-SKILLS-SUPPLY-CHAIN.md) — actual modern MCP toxic-flow admission, complete bounded inert skill inventory and curated scan/approval lifecycle.

AI-S48: [AGW-10](agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — governed software factory, spec readiness, actual OPA and durable PostgreSQL project queue with exact integration evidence.

AI-S49: [AS-01](security/01-THREAT-MODELING.md) — shared responsibility, verified historical security cases, exact agent configuration integrity, scoped context and inert local model service admission.

### AI-S50 — Embedded enterprise AI

[AA-20](agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — application-owned workflow, exact execution scope, immutable artifacts, deterministic-first routing and atomic RPM/TPM/concurrency admission; isolated Nucleo 0.1.1 smoke tests.

### AI-S51 — Agent-ready API contracts

[AA-21](agentic-systems/21-AGENT-READY-API.md) — wrap/reshape/redesign per capability, semantic API contracts, intent diagnostics, exact impact plan and dependency locks, observed async completion; reShapr 1.1.0 manual gateway exercise.
