# AI Learning Roadmap

Generated from [catalog.json](catalog.json). Existing = наличен материал, не усвоени знания. Partial = известна непълнота. Следвай prerequisites; gaps не забраняват изучаване на наличните глави.

| Track | Направление | Статус | Prerequisites |
| --- | --- | --- | --- |
| [T01](LEARNING-ROADMAP.md#t01) | AI & LLM Fundamentals | partial | — |
| [T02](LEARNING-ROADMAP.md#t02) | Prompt & Context Engineering | existing | T01 |
| [T03](LEARNING-ROADMAP.md#t03) | Embeddings & Vector Databases | existing | T01 |
| [T04](LEARNING-ROADMAP.md#t04) | RAG & Knowledge Retrieval | partial | T02, T03 |
| [T05](LEARNING-ROADMAP.md#t05) | Tool Calling, Skills, MCP, ACP & A2A | existing | T02 |
| [T06](LEARNING-ROADMAP.md#t06) | AI Agents & Design Patterns | existing | T01, T05 |
| [T07](LEARNING-ROADMAP.md#t07) | Agent Orchestration & Workflows | existing | T06 |
| [T08](LEARNING-ROADMAP.md#t08) | Spring AI | existing | T02, T05, T07 |
| [T09](LEARNING-ROADMAP.md#t09) | LangChain4j | existing | T05, T07 |
| [T10](LEARNING-ROADMAP.md#t10) | AI-assisted Software Development | existing | T02, T05 |
| [T11](LEARNING-ROADMAP.md#t11) | Spec-Driven Development | existing | T10 |
| [T12](LEARNING-ROADMAP.md#t12) | Harness Engineering | existing | T10, T11 |
| [T13](LEARNING-ROADMAP.md#t13) | Testing & Eval-Driven Development | existing | T01 |
| [T14](LEARNING-ROADMAP.md#t14) | Agent Control Theory & Optimization | existing | T07, T12, T13 |
| [T15](LEARNING-ROADMAP.md#t15) | AI Architecture & System Design | existing | T07, T11, T12 |
| [T16](LEARNING-ROADMAP.md#t16) | Security & Governance | existing | T05, T07 |
| [T17](LEARNING-ROADMAP.md#t17) | Observability & Production Infrastructure | existing | T15, T16 |
| [T18](LEARNING-ROADMAP.md#t18) | Performance & Cost Optimization | existing | T13 |
| [T19](LEARNING-ROADMAP.md#t19) | Engineering Practices & Team Organization | existing | T10, T13 |

## T01

**AI & LLM Fundamentals** — Capability continuum and local serving introduction; systematic tokenization, attention, inference and sampling remain incomplete.

Начало: [LLM-CAPABILITIES](CONCEPT-INDEX.md#llm-capabilities) · [LLM-FOUNDATIONS](CONCEPT-INDEX.md#llm-foundations) · [LLM-LOCAL-SERVING](CONCEPT-INDEX.md#llm-local-serving).

Основни модули:
- Използвай основните глави в Concept Index.

## T02

**Prompt & Context Engineering** — Instruction hierarchy, context locality, sessions and memory.

Начало: [CONTEXT-INSTRUCTIONS](CONCEPT-INDEX.md#context-instructions) · [CONTEXT-MEMORY](CONCEPT-INDEX.md#context-memory) · [CONTEXT-QUALITY](CONCEPT-INDEX.md#context-quality) · [PROMPT-CONTEXT](CONCEPT-INDEX.md#prompt-context) · [CONTEXT-ARTIFACT-HANDOFF](CONCEPT-INDEX.md#context-artifact-handoff).

Основни модули:
- Използвай основните глави в Concept Index.

## T03

**Embeddings & Vector Databases** — Math, model compatibility, exact/ANN search and actual engines.

Начало: [VECTOR-MATH](CONCEPT-INDEX.md#vector-math) · [EMBEDDING-LIFECYCLE](CONCEPT-INDEX.md#embedding-lifecycle) · [VECTOR-EXACT](CONCEPT-INDEX.md#vector-exact) · [VECTOR-ANN](CONCEPT-INDEX.md#vector-ann) · [VECTOR-INDEX-FAMILIES](CONCEPT-INDEX.md#vector-index-families) · [VECTOR-FILTERED-ANN](CONCEPT-INDEX.md#vector-filtered-ann) · [VECTOR-ENGINES](CONCEPT-INDEX.md#vector-engines) · [VECTOR-MODELS](CONCEPT-INDEX.md#vector-models).

Основни модули:
- [retrieval/vector-internals](../../ai/retrieval/vector-internals/README.md)
- [retrieval/vector-search](../../ai/retrieval/vector-search/README.md)

## T04

**RAG & Knowledge Retrieval** — Grounded retrieval, hybrid rank fusion, NLQ; end-to-end ingestion/chunking course missing.

Начало: [RAG-PIPELINE](CONCEPT-INDEX.md#rag-pipeline) · [RAG-INGESTION](CONCEPT-INDEX.md#rag-ingestion) · [RAG-FUSION](CONCEPT-INDEX.md#rag-fusion) · [RAG-GRAPH](CONCEPT-INDEX.md#rag-graph) · [NLQ-FILTER](CONCEPT-INDEX.md#nlq-filter).

Основни модули:
- [retrieval/natural-language-query](../../ai/retrieval/natural-language-query/README.md)

## T05

**Tool Calling, Skills, MCP, ACP & A2A** — Capabilities, protocols, permissions and lifecycle.

Начало: [TOOLS-LOOP](CONCEPT-INDEX.md#tools-loop) · [TOOLS-STRUCTURED](CONCEPT-INDEX.md#tools-structured) · [TOOLS-SKILLS](CONCEPT-INDEX.md#tools-skills) · [TOOLS-PROTOCOLS](CONCEPT-INDEX.md#tools-protocols) · [TOOLS-ACP](CONCEPT-INDEX.md#tools-acp) · [TOOLS-MRTR](CONCEPT-INDEX.md#tools-mrtr) · [TOOLS-MCP-APPS](CONCEPT-INDEX.md#tools-mcp-apps) · [GRAPHQL-CURATED-TOOLS](CONCEPT-INDEX.md#graphql-curated-tools) · [GRAPHQL-SCHEMA-DISCOVERY](CONCEPT-INDEX.md#graphql-schema-discovery) · [TOOLS-JIT-PLUGINS](CONCEPT-INDEX.md#tools-jit-plugins) · [TOOLS-SESSION-SIDECARS](CONCEPT-INDEX.md#tools-session-sidecars) · [TOOLS-RUNTIME-DEBUGGER](CONCEPT-INDEX.md#tools-runtime-debugger).

Основни модули:
- [agentic-development/build-the-builder](../../ai/agentic-development/build-the-builder/README.md)

## T06

**AI Agents & Design Patterns** — Agent choice, planning, GOAP, debate, BDI.

Начало: [AGENT-CHOICE](CONCEPT-INDEX.md#agent-choice) · [AGENT-PLANNER](CONCEPT-INDEX.md#agent-planner) · [AGENT-GOAP](CONCEPT-INDEX.md#agent-goap) · [AGENT-DEBATE](CONCEPT-INDEX.md#agent-debate) · [AGENT-DECISION](CONCEPT-INDEX.md#agent-decision).

Основни модули:
- [agentic-systems](../../ai/agentic-systems/README.md)
- [agentic-systems/design-patterns-extension](../../ai/agentic-systems/design-patterns-extension/README.md)
- [agentic-systems/first-principles](../../ai/agentic-systems/first-principles/README.md)

## T07

**Agent Orchestration & Workflows** — Known paths, state, parallelism and durable execution.

Начало: [FLOW-PATTERNS](CONCEPT-INDEX.md#flow-patterns) · [FLOW-DURABLE](CONCEPT-INDEX.md#flow-durable) · [FLOW-COMPILED](CONCEPT-INDEX.md#flow-compiled) · [FLOW-FLEET](CONCEPT-INDEX.md#flow-fleet) · [TOOLS-MCP-TASKS](CONCEPT-INDEX.md#tools-mcp-tasks) · [FLOW-SPEC-QUEUE](CONCEPT-INDEX.md#flow-spec-queue) · [FLOW-EMBEDDED-AI](CONCEPT-INDEX.md#flow-embedded-ai) · [FLOW-INTENT-DIAGNOSTICS](CONCEPT-INDEX.md#flow-intent-diagnostics) · [FLOW-OBSERVED-COMPLETION](CONCEPT-INDEX.md#flow-observed-completion).

Основни модули:
- [agentic-systems/governed-workflows](../../ai/agentic-systems/governed-workflows/README.md)

## T08

**Spring AI** — Version-specific ChatClient, advisors, tools and sessions.

Начало: [SA-RUNTIME](CONCEPT-INDEX.md#sa-runtime) · [SA-EVALUATOR](CONCEPT-INDEX.md#sa-evaluator).

Основни модули:
- [agentic-systems/spring-harness](../../ai/agentic-systems/spring-harness/README.md)

## T09

**LangChain4j** — Typed AI services, agentic scope and runtime patterns.

Начало: [LC4J-RUNTIME](CONCEPT-INDEX.md#lc4j-runtime) · [LC4J-MONITOR](CONCEPT-INDEX.md#lc4j-monitor).

Основни модули:
- [agentic-systems/langchain4j-runtime](../../ai/agentic-systems/langchain4j-runtime/README.md)

## T10

**AI-assisted Software Development** — Project setup, coding agents, handoff, fleet and IDE.

Начало: [DEV-PROJECT](CONCEPT-INDEX.md#dev-project) · [DEV-HANDOFF](CONCEPT-INDEX.md#dev-handoff) · [DEV-REFACTOR](CONCEPT-INDEX.md#dev-refactor) · [DEV-REVIEW](CONCEPT-INDEX.md#dev-review) · [DEV-MIGRATION-PORTFOLIO](CONCEPT-INDEX.md#dev-migration-portfolio) · [DEV-MINIMAL-AGENT](CONCEPT-INDEX.md#dev-minimal-agent).

Основни модули:
- [agentic-development](../../ai/agentic-development/README.md)
- [agentic-development/fleet](../../ai/agentic-development/fleet/README.md)

## T11

**Spec-Driven Development** — Intent, requirements, traceability and acceptance.

Начало: [SPEC-INTENT](CONCEPT-INDEX.md#spec-intent) · [SPEC-REQUIREMENTS](CONCEPT-INDEX.md#spec-requirements) · [SPEC-TRACE](CONCEPT-INDEX.md#spec-trace).

Основни модули:
- [agentic-development/spec-driven-development](../../ai/agentic-development/spec-driven-development/README.md)

## T12

**Harness Engineering** — Independent sensors, bounded repair and protected evidence.

Начало: [HARNESS-CORE](CONCEPT-INDEX.md#harness-core) · [HARNESS-SENSORS](CONCEPT-INDEX.md#harness-sensors) · [HARNESS-PROTECT](CONCEPT-INDEX.md#harness-protect) · [HARNESS-REPAIR](CONCEPT-INDEX.md#harness-repair).

Основни модули:
- [agentic-development/coding-harness](../../ai/agentic-development/coding-harness/README.md)
- [agentic-development/quality-gates](../../ai/agentic-development/quality-gates/README.md)
- [agentic-development/regulated-harness](../../ai/agentic-development/regulated-harness/README.md)

## T13

**Testing & Eval-Driven Development** — Independent tests, dataset, judge, statistical and continuous evaluation.

Начало: [TEST-TDD](CONCEPT-INDEX.md#test-tdd) · [TEST-LAYERS](CONCEPT-INDEX.md#test-layers) · [EVAL-DATASETS](CONCEPT-INDEX.md#eval-datasets) · [EVAL-JUDGE](CONCEPT-INDEX.md#eval-judge) · [EVAL-RETRIEVAL](CONCEPT-INDEX.md#eval-retrieval) · [EVAL-TRAJECTORY](CONCEPT-INDEX.md#eval-trajectory) · [EVAL-STATISTICS](CONCEPT-INDEX.md#eval-statistics) · [EVAL-RELEASE](CONCEPT-INDEX.md#eval-release) · [EVAL-SKILLS](CONCEPT-INDEX.md#eval-skills) · [EVAL-TEXT-METRICS](CONCEPT-INDEX.md#eval-text-metrics) · [EVAL-PRODUCT-RUBRIC](CONCEPT-INDEX.md#eval-product-rubric) · [EVAL-CONSENSUS-FIDELITY](CONCEPT-INDEX.md#eval-consensus-fidelity).

Основни модули:
- [evaluation](../../ai/evaluation/README.md)
- [evaluation/probabilistic-security](../../ai/evaluation/probabilistic-security/README.md)
- [evaluation/skills-mcp](../../ai/evaluation/skills-mcp/README.md)

## T14

**Agent Control Theory & Optimization** — Feedback, verdict, journal, interventions and graduation.

Начало: [CONTROL-LOOP](CONCEPT-INDEX.md#control-loop) · [CONTROL-JURY](CONCEPT-INDEX.md#control-jury) · [CONTROL-JOURNAL](CONCEPT-INDEX.md#control-journal) · [CONTROL-GRADUATION](CONCEPT-INDEX.md#control-graduation).

Основни модули:
- [agentic-development/agent-control-theory](../../ai/agentic-development/agent-control-theory/README.md)

## T15

**AI Architecture & System Design** — Ports, modular boundaries, living architecture, drift.

Начало: [ARCH-CLEAN](CONCEPT-INDEX.md#arch-clean) · [ARCH-LIVING](CONCEPT-INDEX.md#arch-living) · [ARCH-CONTRACT](CONCEPT-INDEX.md#arch-contract) · [ARCH-DECISION](CONCEPT-INDEX.md#arch-decision) · [LEGACY-API-FACADE](CONCEPT-INDEX.md#legacy-api-facade) · [ARCH-RATCHET](CONCEPT-INDEX.md#arch-ratchet) · [ARCH-MUTATION](CONCEPT-INDEX.md#arch-mutation) · [ARCH-SEMANTIC-API](CONCEPT-INDEX.md#arch-semantic-api).

Основни модули:
- [agentic-development/architecture-observability](../../ai/agentic-development/architecture-observability/README.md)
- [agentic-development/living-architecture](../../ai/agentic-development/living-architecture/README.md)
- [agentic-systems/clean-architecture](../../ai/agentic-systems/clean-architecture/README.md)

## T16

**Security & Governance** — Trust, authorization, injection, isolation and protected promotion.

Начало: [SEC-THREATS](CONCEPT-INDEX.md#sec-threats) · [SEC-AUTH](CONCEPT-INDEX.md#sec-auth) · [SEC-CONSENT](CONCEPT-INDEX.md#sec-consent) · [SEC-MCP](CONCEPT-INDEX.md#sec-mcp) · [SEC-ISOLATION](CONCEPT-INDEX.md#sec-isolation) · [SEC-TESTING](CONCEPT-INDEX.md#sec-testing) · [SEC-GOVERNANCE](CONCEPT-INDEX.md#sec-governance) · [SEC-CIMD](CONCEPT-INDEX.md#sec-cimd) · [SEC-WORKLOAD-FEDERATION](CONCEPT-INDEX.md#sec-workload-federation) · [SEC-CREDENTIAL-LIFECYCLE](CONCEPT-INDEX.md#sec-credential-lifecycle) · [SEC-SANDBOX-TAXONOMY](CONCEPT-INDEX.md#sec-sandbox-taxonomy) · [SEC-RESIDUAL-PROMOTION](CONCEPT-INDEX.md#sec-residual-promotion) · [SEC-EXTRACTION](CONCEPT-INDEX.md#sec-extraction) · [SEC-SCAN-ADMISSION](CONCEPT-INDEX.md#sec-scan-admission) · [SEC-OPA-POLICY](CONCEPT-INDEX.md#sec-opa-policy) · [SEC-SHARED-RESPONSIBILITY](CONCEPT-INDEX.md#sec-shared-responsibility) · [SEC-EXECUTION-SCOPE](CONCEPT-INDEX.md#sec-execution-scope) · [SEC-IMPACT-PLAN](CONCEPT-INDEX.md#sec-impact-plan).

Основни модули:
- [security](../../ai/security/README.md)
- [security/sandbox](../../ai/security/sandbox/README.md)

## T17

**Observability & Production Infrastructure** — Telemetry, operational recovery, deployment and gateways.

Начало: [OBS-TRACING](CONCEPT-INDEX.md#obs-tracing) · [OBS-INFRA](CONCEPT-INDEX.md#obs-infra) · [OBS-RECOVERY](CONCEPT-INDEX.md#obs-recovery).

Основни модули:
- [agentic-systems/production-infrastructure](../../ai/agentic-systems/production-infrastructure/README.md)

## T18

**Performance & Cost Optimization** — Profiling, cost accounting, routing, caching.

Начало: [PERF-SIMD](CONCEPT-INDEX.md#perf-simd) · [PERF-COST](CONCEPT-INDEX.md#perf-cost) · [PERF-ROUTING](CONCEPT-INDEX.md#perf-routing) · [PERF-CACHE](CONCEPT-INDEX.md#perf-cache) · [PERF-TOKEN-ADMISSION](CONCEPT-INDEX.md#perf-token-admission).

Основни модули:
- Използвай основните глави в Concept Index.

## T19

**Engineering Practices & Team Organization** — XP, ownership, reviews, flow, adoption.

Начало: [TEAM-XP](CONCEPT-INDEX.md#team-xp) · [TEAM-OWNERSHIP](CONCEPT-INDEX.md#team-ownership) · [TEAM-FLOW](CONCEPT-INDEX.md#team-flow) · [TEAM-ADOPTION](CONCEPT-INDEX.md#team-adoption) · [TEAM-COGNITIVE-OWNERSHIP](CONCEPT-INDEX.md#team-cognitive-ownership) · [TEAM-PHASED-REVIEW](CONCEPT-INDEX.md#team-phased-review) · [TEAM-RISK-AUTONOMY](CONCEPT-INDEX.md#team-risk-autonomy).

Основни модули:
- [agentic-development/extreme-programming](../../ai/agentic-development/extreme-programming/README.md)
- [decision-engineering](../../ai/decision-engineering/README.md)
- [decision-engineering/scale](../../ai/decision-engineering/scale/README.md)
