# AI-S22 — Choose your own adventure in agentic design patterns

P1/P2 · [Guillaume Laforge — Choose your own adventure in agentic design patterns](https://www.youtube.com/watch?v=w2RTFWet_6c). Exact supplied SRT (1138 blocks, 00:00:01.964–00:51:46.755), reopened and inspected. Extension of AA-02/03/04/06, AE-04, skills and BBA, not a duplicate full course.

| ID | Chapter |
| --- | --- |
| ADP-01 | [Agentic Pattern Selection & Trade-offs](01.md) |
| ADP-02 | [Google ADK for Java — Sequential, Parallel & Loop](02.md) |
| ADP-03 | [Actual GOAP — LangChain4j & ADK](03.md) |
| ADP-04 | [Best-of-N, Parallel Batching & Cost-aware Evaluation](04.md) |
| ADP-05 | [Runtime Agent Skills & Progressive Disclosure](05.md) |
| ADP-06 | [Stateful Interactions & Coding Agent Architecture](06.md) |

## Evidence and executable labs

- [ADK Java](lab/adk/README.md) — actual SequentialAgent, ParallelAgent, LoopAgent, InMemoryRunner and GOAP PlannerAgent; deterministic custom BaseAgent leaves, no LLM API.
- [LangChain4j](lab/lc4j/README.md) — actual GoalOrientedPlanner, parallelMapperBuilder, classpath Skills and AI Service tool loop using scripted ChatModel.
- [Core policies](lab/core/README.md) — independent best-of-N hard validation, bidirectional judge and budget, local interaction lifecycle/checkpoint policy.

Compare synthetic quote paths: product→price/stock→quote vs prefilled price→stock→quote; verify exact value and skip unnecessary producer. No real provider model/image, no live Deep Research or Gemini Interactions call, no actual DB or cloud. ADK and LC4j isolated Maven modules to avoid cross-framework transitive clashes. Java25, LC4j core 1.22.0 and experimental modules 1.22.0-beta32, ADK 1.16.0. Run `cd lab && mvn -B verify && python3 verify_inventory.py`. [Contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Runtime claims require named CI results.

## LangChain4j advanced runtime extension

[LAR-01–11](../langchain4j-runtime/README.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.
