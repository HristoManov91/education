# SA-HARNESS-00–14 · Spring AI internals, context engineering & agent harness

P1 · Java backend/platform engineer. Christian Tzolov — [Agent Loops, Decoded: Fundamentals to Agentic Patterns in Spring AI](https://www.youtube.com/watch?v=Q91obeWeWNQ). Devoxx, 09.10.2026. Прегледан английски auto-generated SRT, до 02:41:59. Допълнително GA/experimental APIs проверени на 04.12.2026. Продължение на [AA-01–11](../README.md): учим как harness работи в Java, не повтаряме цялата taxonomy на agentic patterns.

## Учебен ред

| ID | Глава | Доказателство |
| --- | --- | --- |
| [00](00-DEPENDENCY-SECURITY.md) | Dependency audit, security patches | resolved version gate, existing offline tests |
| [01](01-CHATCLIENT-CONTEXT.md) | ChatClient & structured output | actual schema validation + independent domain oracle |
| [02](02-RECURSIVE-ADVISORS.md) | Advisor order/copy/recursion | actual trace, nested call counts |
| [03](03-SESSION-COMPACTION-RECALL.md) | Session API, compaction, recall | in-memory and actual JDBC/PG17 |
| [04](04-MODULAR-RAG.md) | Modular RAG | actual DecisionDocumentFilter/Reranker |
| [05](05-TOOL-LOOP-LIMITS.md) | Tool calling internals | actual advisor, manager, bounded tool calls |
| [06](06-PROGRESSIVE-TOOL-DISCOVERY.md) | Progressive tool disclosure | actual advisor + Regex/Decision indices |
| [07](07-EVALUATOR-OPTIMIZER.md) | Evaluation loop | custom bounded advisor + actual DecisionModel |
| [08](08-OBSERVABILITY-ARGUMENT-AUGMENTATION.md) | Explainability/observability | actual augmented callbacks and trace |
| [09](09-RUNTIME-SKILLS.md) | Runtime skills, SkillsJars | actual SkillsTool; JAR packaging manual |
| [10](10-TODO-ASK-USER.md) | TodoWrite, AskUserQuestion | actual community tool APIs |
| [11](11-SUBAGENTS.md) | Scoped child context | actual nested ChatClients; TaskTool source study |
| [12](12-LONGTERM-MEMORY.md) | Long-term memory & AutoDream | actual local AutoMemoryTools; consolidation manual |
| [13](13-DURABLE-CONFIRMATION.md) | Tool confirmation/resume | actual manager + persisted reply + existing AA-08 |
| [14](14-PROTOCOLS-AGENT-PREVIEW.md) | Protocols, experimental Agent | actual pinned preview agent/typed graph; transport manual |

[Canonical contracts](SPECIFICATION.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [NotebookLM prompt](NOTEBOOKLM.md).

## Start here: executable evidence

| Suite | Count | Scope |
| --- | ---: | --- |
| [AdvisorLoopTest](lab/src/test/java/bg/hristomanov/education/harness/AdvisorLoopTest.java) | 5 | advisor chain, schema/retry/refusal |
| [SessionContractTest](lab/src/test/java/bg/hristomanov/education/harness/SessionContractTest.java) | 3 | compaction, scoped recall, CAS |
| [RagDecisionTest](lab/src/test/java/bg/hristomanov/education/harness/RagDecisionTest.java) | 4 | filter/rerank, fail-open/closed, refusal |
| [ToolLoopTest](lab/src/test/java/bg/hristomanov/education/harness/ToolLoopTest.java) | 7 | manager, tool loop/limits, confirmation |
| [ToolDiscoveryTest](lab/src/test/java/bg/hristomanov/education/harness/ToolDiscoveryTest.java) | 3 | progressive actual tool disclosure |
| [EvaluationAndDelegationTest](lab/src/test/java/bg/hristomanov/education/harness/EvaluationAndDelegationTest.java) | 5 | augmentation, bounded judge, child isolation |
| [PostgresSessionIT](lab/src/test/java/bg/hristomanov/education/harness/PostgresSessionIT.java) | 5 | persisted sessions, concurrent append, real domain resume |
| [CommunityToolsTest](community-lab/src/test/java/bg/hristomanov/education/harness/community/CommunityToolsTest.java) | 6 | SkillsTool, TodoWrite, AskUserQuestion, local memory |
| [AgentPreviewTest](preview-lab/src/test/java/bg/hristomanov/education/harness/preview/AgentPreviewTest.java) | 2 | actual preview Agent API, graph |
| **Total** | **40** | independent named evidence; pass status only from CI |

Core and extensions are isolated from the root reactor. JDK 25; core Boot 4.2.0/Spring AI 2.1.0; community Agent Utils 0.14.0; experimental Spring AI Agent 0.8.0. Existing Spring AI 2.0.1 dependencies are patched to 2.0.3, retaining old Boot line.

```bash
# From the repository root; first build the existing AA-08 domain artifact.
mvn -B --no-transfer-progress -f ai/agentic-systems/lab/pom.xml clean install -DskipTests
mvn -B --no-transfer-progress -f ai/agentic-systems/spring-harness/lab/pom.xml clean test
# Real PostgreSQL Testcontainers (Docker required)
mvn -B --no-transfer-progress -f ai/agentic-systems/spring-harness/lab/pom.xml -Ppostgres-integration clean verify
mvn -B --no-transfer-progress -f ai/agentic-systems/spring-harness/community-lab/pom.xml clean test
mvn -B --no-transfer-progress -f ai/agentic-systems/spring-harness/preview-lab/pom.xml clean test
```

The local snapshot is installed from this checkout; its transitive dependencies are excluded from harness. Maven may download dependencies; Docker pulls a PostgreSQL image. No external inference, keys, Codex, external skills or provider calls. Opt-in live evaluation module is only compiled in [CI](../../../.github/workflows/spring-ai-harness.yml). Named evidence in [core](lab/inventory-unit.json), [PG](lab/inventory-postgres.json), [community](community-lab/inventory.json), [preview](preview-lab/inventory.json).

**What is not executed:** original demo repo unavailable, real LLM accuracy/performance, vector database integration, Oracle session dialect, SkillsJars packaged activation, actual TaskTool backend, AutoDream scheduled consolidation, MCP/A2A/ACP live transport, preview durable checkpoints. These are source-guided/manual study or architectural boundaries, not claims of passing integration tests.

## Skills and MCP evaluation extension

[SME-01–07](../../evaluation/skills-mcp/README.md) — controlled task/arm matrix, actual local SDK and Skills, version-aware reference checks, strict DecisionJudge outcomes and paired regression gate. Reuses this lesson's canonical principles; scripted inference only, Inspector manual.

## Agent Control Theory extension

[ACT-01–12](../../agentic-development/agent-control-theory/README.md) — exact mandatory jury, least intelligence, version-pinned independent SDKs, persisted trajectory diagnostics, paired experiments and steward scope. Existing evaluation, architecture and release contracts remain canonical.

## Modern MCP GA migration

[AA-12](../12-MCP-MODERN.md) and its isolated lab exercise Spring AI 2.1.0 MODERN vs legacy STATELESS and SDK 2.2.0; [AA-16](../16-MCP-SKILLS.md) adds local SkillsJars packaging. Earlier SA-HARNESS evidence totals and constraints remain scoped to those labs.
