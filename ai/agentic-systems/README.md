# AA-01–21 · Enterprise agentic application architecture

P1 · Java backend/platform engineer. [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8). Предоставен английски auto-generated SRT, 00:00:01–51:35, прегледан 2026-12-04. Учим **AI в продукта**, не coding-agent management; [AE-FLEET](../agentic-development/fleet/README.md) остава отделна тема. Няма универсална progression от AI service до autonomous supervisor.

## Start here — first principles

[AFP-01–08](first-principles/README.md) is the introductory progressive meal-agent lab: requirements, explicit confirmation, both loops, evidence, selection/approval, preferences and acceptance metrics. It precedes advanced AA patterns without replacing them.

## Учебен ред

| ID | Глава | Доказателство |
| --- | --- | --- |
| [AA-01](01-AI-SERVICES.md) | AI Services & LangChain4j foundations | real scripted ChatClient/AI service |
| [AA-02](02-WORKFLOW-PATTERNS.md) | Sequence, parallel, conditional, loop | pure engine + real LangChain4j sequence |
| [AA-03](03-PLANNER-SUPERVISOR.md) | Supervisor, Planner SPI | actual Planner + deterministic validation |
| [AA-04](04-GOAP-P2P-BLACKBOARD.md) | GOAP, P2P, Blackboard | uniform-cost plan, ready-wave, conflicts |
| [AA-05](05-VOTING-DEBATE-BDI.md) | Voting, Debate, BDI | score and deliberation tests |
| [AA-06](06-ADAPTIVE-MODELS.md) | Adaptive model selection | bounded cost and quality policies |
| [AA-07](07-DECISION-MODELS.md) | Decision Models and multi-intent router | actual DecisionRouterPlanner + threshold fixtures |
| [AA-08](08-DURABLE-WORKFLOWS.md) | Durable HITL, transaction and resume | 6 real Spring Boot/PG17 tests |
| [AA-09](09-RELIABILITY-OBSERVABILITY.md) | Guardrails, retries, telemetry | bounded deterministic read and existing labs |
| [AA-10](10-MCP-A2A.md) | Protocol versions, remote agents | normalized access tests; protocol exercise manual |
| [AA-11](11-INTEGRATED-LABS.md) | LangChain4j, Spring AI, Quarkus | actual adapters, isolated Quarkus CDI |
| [AA-12](12-MCP-MODERN.md) | Modern MCP, version/cache/replicas | actual SDK and Spring migration tests |
| [AA-13](13-MCP-MRTR.md) | MRTR | actual SDK state and elicitation tests |
| [AA-14](14-MCP-APPS.md) | UI resources and Apps boundary | SDK resource + local Chromium fixture |
| [AA-15](15-MCP-TASKS.md) | Deferred Tasks | limited wire fixture and real PG |
| [AA-16](16-MCP-SKILLS.md) | Skills transport and JAR delivery | limited wire + local Maven packaging/extraction |
| [AA-17](17-LEGACY-GRAPHQL-FACADE.md) | Legacy API facade and demand control | Spring GraphQL REST/SOAP fixture |
| [AA-18](18-CURATED-GRAPHQL-MCP.md) | Reviewed GraphQL MCP tools | GATool legacy MCP and PG effect fixture |
| [AA-19](19-DYNAMIC-API-SCHEMA-DISCOVERY.md) | Dynamic schema discovery | bounded AST and lexical fixture |
| [AA-20](20-EMBEDDED-AI-EXECUTION.md) | Embedded enterprise AI | exact scope, immutable artifacts, quota admission, Java 25 lab and Nucleo smoke |
| [AA-21](21-AGENT-READY-API.md) | Agent-ready API semantic contracts | actual HTTP, PostgreSQL impact locks and manual reShapr exercise |

[Pattern catalog](PATTERN-CATALOG.md) · [Canonical contracts](SPECIFICATION.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md).

## Start here: executable labs

| Component | Source → proof |
| --- | --- |
| Pure workflow engine | [WorkflowEngine](lab/src/main/java/bg/hristomanov/education/agentic/WorkflowEngine.java) → [12 tests](lab/src/test/java/bg/hristomanov/education/agentic/WorkflowEngineTest.java) |
| Decision routing/quality | [DecisionPolicies](lab/src/main/java/bg/hristomanov/education/agentic/DecisionPolicies.java) → [8 tests](lab/src/test/java/bg/hristomanov/education/agentic/DecisionPoliciesTest.java) |
| Debate/BDI | [Deliberation](lab/src/main/java/bg/hristomanov/education/agentic/Deliberation.java) → [4 tests](lab/src/test/java/bg/hristomanov/education/agentic/DeliberationTest.java) |
| Remote boundary/retry | [RemoteBoundary](lab/src/main/java/bg/hristomanov/education/agentic/RemoteBoundary.java) → [4 tests](lab/src/test/java/bg/hristomanov/education/agentic/RemoteBoundaryTest.java) |
| Actual framework APIs | [5 tests](lab/src/test/java/bg/hristomanov/education/agentic/FrameworkAdaptersTest.java) |
| Durable business state | [ApprovalWorkflow](lab/src/main/java/bg/hristomanov/education/agentic/ApprovalWorkflow.java) → [6 PG integration tests](lab/src/test/java/bg/hristomanov/education/agentic/PostgresApprovalWorkflowIT.java) |
| Quarkus runtime | [CDI service](quarkus-lab/src/main/java/bg/hristomanov/education/quarkusagentic/QuoteService.java) → [2 tests](quarkus-lab/src/test/java/bg/hristomanov/education/quarkusagentic/QuoteServiceTest.java) |

```bash
mvn -pl ai/agentic-systems/lab clean test
mvn -pl ai/agentic-systems/lab -Ppostgres-integration clean verify
mvn -f ai/agentic-systems/quarkus-lab/pom.xml clean verify
```

Java 25; Spring Boot 4.1.1 / Spring AI 2.0.3 (patched from 2.0.1); LangChain4j core 1.22.0, experimental agentic/agentic-patterns 1.22.0-beta32; isolated Quarkus 3.40.1.2 LTS. No provider starter, secrets, paid models, Codex or inference network calls. Maven downloads and local Testcontainers PostgreSQL are required for relevant tests. 33 default JUnit tests, 6 PG integration tests, 2 isolated Quarkus tests (41 methods). [CI](../../.github/workflows/agentic-applications.yml). Status only from actual CI.

Our domain is synthetic quote/approval, not original car-rental/trip planner. No real Quarkus Flow, Kafka event delivery, persisted LangChain4j scope, live A2A/MCP SDK, native image, token invoice, or Oracle runtime test. BDI/debate, GOAP, P2P and supervisor guard are small application-side models, not assertions about every LangChain4j pattern. The original workshop requires model access; read relevant steps, do not run it automatically.

## Spring AI internals extension

[SA-HARNESS-00–14](spring-harness/README.md) extends these patterns with actual Spring AI 2.1 APIs, Session JDBC/PG17, community utilities and experimental typed graphs. Existing AA-08 service and schema are reused by the confirmation integration test. [Dependency/security audit](spring-harness/00-DEPENDENCY-SECURITY.md).

## Governed workflows: from exploration to compiled procedures

[AGW-01–09](governed-workflows/README.md) adds context graphs, versioned memory and trajectory validation, actual Neo4j/Cypher and graph-to-Java compilation, reviewed release digests and live capability rechecks. Prefer deterministic execution for a known, verified business path; keep dynamic planning for unknown problems under the same authorization boundary.

## Clean Architecture in the AI Era

[ACA-01–08](clean-architecture/README.md) applies existing hexagonal architecture to actual Spring AI/LangChain4j multimodal adapters, independent behavior contracts, PostgreSQL publication boundaries and protected test/migration history. Core has no production framework dependency; a separate Maven reactor and actual ArchUnit/javac negative controls enforce the teaching architecture.

## Production agent infrastructure

[AIG-01–12](production-infrastructure/README.md) extends application-side agents with actual local kind/Calico/gateway enforcement and independent signed delegation, lifecycle and telemetry labs. No duplication of AA-08 durable state.

## Actual ADK and LangChain4j pattern extension

[ADP-01–06](design-patterns-extension/README.md) adds real Google ADK hierarchy/GOAP, LC4j actual GOAP/parallel mapper and Skills, independent best-of-N and local interaction lifecycle. Existing AA pure-engine material remains canonical for its own contracts.

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/README.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.

## AI-S34 — modern MCP extension

[Modern MCP lab](lab/modern-mcp/README.md) supplements AA-10 without changing AA-01–11 runtime pins or baseline evidence. Actual 2.2.0 SDK and Spring AI 2.1.0 are isolated. CIMD is [AS-14](../security/14-MCP-CIMD.md). Tasks/Skills are limited wire fixtures, Apps a local UI boundary; no full conformance claim.

## AI-S37 — legacy API wrapping

[Isolated legacy MCP facade lab](lab/legacy-mcp/README.md) extends AA-10/12 with a Spring GraphQL facade, GATool curated reads and dynamic admission concepts; reuses authorization and evaluation owners. No rewrite required, original systems not replayed.

## AI-S51 — Agent-ready APIs

[AA-21](21-AGENT-READY-API.md) · [Labs](lab/agent-ready-api/README.md): 26 Java HTTP/semantic cases, 13 PostgreSQL JDBC cases, four local OpenAPI/HTTP fixture cases. Real reShapr gateway remains manual; no global dependency upgrades.

## AI-S52 — практическо изграждане на защитен MCP server

[Secure server tutorial](lab/modern-mcp/SECURE-SERVER.md): extension към AA-12 и AS-05/09, с реален Spring wire тест и независими domain contracts. Без дублираща numbered chapter или Maven модул.
