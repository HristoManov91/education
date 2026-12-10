# AI-S19 — Build the Builder: ACP, Koog & IDE Intelligence

P1/P2 · [Vadim Briliantov — Build the Builder](https://www.youtube.com/watch?v=y4F1XBtQeDw). Supplied auto-generated SRT 00:00:10.719–00:49:40.839, all 1030 blocks inspected. Aim: typed coding workflow, real protocol wire and independently checked outcomes. Original stage demo incomplete; no recreation of exposed secrets.

| ID | Chapter |
| --- | --- |
| BBA-01 | [Custom Coding Agent Architecture](01.md) |
| BBA-02 | [Koog — Java and Kotlin fundamentals](02.md) |
| BBA-03 | [Type-safe graph workflows](03.md) |
| BBA-04 | [Workspace tools & security boundaries](04.md) |
| BBA-05 | [ACP protocol and session lifecycle](05.md) |
| BBA-06 | [ACP Java & Kotlin SDK](06.md) |
| BBA-07 | [Protocol compatibility & TCK](07.md) |
| BBA-08 | [Multi-agent orchestration over ACP](08.md) |
| BBA-09 | [Subagents & session isolation](09.md) |
| BBA-10 | [IDE intelligence & semantic refactoring](10.md) |
| BBA-11 | [Agent skills & runtime debugging](11.md) |
| BBA-12 | [Enterprise coding agent governance](12.md) |
| BBA-13 | [Minimal Coding Agent Runtime](13.md) |
| BBA-14 | [Local Models & Resilient Agent Loops](14.md) |
| BBA-15 | [Just-in-time skills and Agent Plugins lifecycle](15.md) |
| BBA-16 | [Agent sidecars and session-bound developer UI](16.md) |

## Lab tracks

| Lab | Evidence |
| --- | --- |
| 1 — Koog typed workflow | [Koog 1.3.0 graph with scripted executor and bounded repair](lab/koog/README.md) |
| 2 — ACP Client/Agent | [actual Java SDK 0.83.0 STDIO subprocess](lab/acp/README.md), capabilities/session/update/permission/cancel |
| 3 — Multi-agent | [two local processes + independent typed verifier](lab/acp/src/main/java/bg/hristomanov/education/bba/BuilderWorkflow.java) |
| 4 — Protocol compatibility | [independent Python wire suite](lab/acp/wire_test.py), [official experimental TCK runbook](TCK-RUNBOOK.md) |
| 5 — IDE intelligence | [manual refactoring/debugger](IDE-RUNBOOK.md), [actual owned JDI debugger](lab/debugger/README.md), reuse existing javac navigation |

Java 25 separate reactor, no provider calls: `cd lab && mvn -B verify`. Run independent wire suite from lab/acp after `mvn -B dependency:build-classpath -Dmdep.outputFile=target/classpath.txt`: `python3 -m unittest -v wire_test.py`. CI checks named JUnit inventory and wire tests. No real IDE or external agents, no production sandbox or certification. [Contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md).

[ADP-06](../../agentic-systems/design-patterns-extension/06.md) compares monolithic tool loop with specialized agent hierarchy and separates remote interaction state from local checkpoint. Reuses this ACP/Koog lab.

## Agent Control Theory extension

[ACT-01–12](../agent-control-theory/README.md) — exact mandatory jury, least intelligence, version-pinned independent SDKs, persisted trajectory diagnostics, paired experiments and steward scope. Existing evaluation, architecture and release contracts remain canonical.

## AI-S38 — one-tool coding agent

[Minimal Java runtime](lab/minimal-agent/README.md) extends BBA-01/04/10 with actual local streaming wire and bounded fixed Bash recipes. No arbitrary host shell, no live inference by default. Local model serving and guardrails in [BBA-14](14.md); existing ACP/Koog labs and sandbox owner remain unchanged.

## AI-S43 — extension lifecycle

[BBA-15/16](15.md) · [Independent catalog/plugin/sidecar lab](lab/extensions/README.md). Actual local HTTP/file integrity, official Agent Plugins 1.0.0 schemas, bounded plan validation, real local child lifecycle and Chromium panel; no live vendor agent or model. Existing ACP, MCP Apps/Skills, fleet and security labs remain canonical.

## AI-S46 — actual debugger-first runtime evidence

[BBA-11](11.md) substantially extended; [owned JDI lab](lab/debugger/README.md) runs 13 named real-JVM and independent no-debug regression scenarios. JDK21 local proof, JDK25 CI; no new module or chapter, no third-party dependency, no paid inference, real IDE or external attach. Existing JFR, tracing, concurrency and security controls remain canonical.
