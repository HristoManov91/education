# AI-S25 — LangChain4j Advanced Agentic Runtime

P1/P2 · [Loïc Magnette — From AI to Agent: A Field Guide to Agentic Patterns in LangChain4j](https://www.youtube.com/watch?v=IXcQYp51PLM). Exact supplied auto-generated SRT reopened 2026-12-07: 231,913 characters, 3,255 cues, 00:00:03.274–02:23:50.560. This is a runnable extension of AA-02/03/04/05/06/08 and ADP-03/04, not a third general agentic course. Prior sequence, GOAP, mapper, decision router and Skills remain canonical.

| ID | Chapter |
| --- | --- |
| LAR-01 | [Typed AgenticScope & Declarative API](01.md) |
| LAR-02 | [Actual Parallel, Conditional & Loop Workflows](02.md) |
| LAR-03 | [Async Agents, Optional Agents & Error Recovery](03.md) |
| LAR-04 | [Non-AI Agents & Dynamic Model Selection](04.md) |
| LAR-05 | [Actual Supervisor & Bounded Delegation](05.md) |
| LAR-06 | [Actual Peer-to-Peer & Blackboard](06.md) |
| LAR-07 | [Actual Voting & Debate](07.md) |
| LAR-08 | [Actual BDI & Priority Management](08.md) |
| LAR-09 | [Human-in-the-loop & Scope Recoverability](09.md) |
| LAR-10 | [AgentListener, AgentMonitor & HTML Reports](10.md) |
| LAR-11 | [Pattern Composition & Production Trade-offs](11.md) |

```mermaid
flowchart LR
  P[Trusted product P1] --> A[Price agent]
  P --> B[Stock agent]
  A --> C[Independent validated join]
  B --> C
  C --> R[Bounded review or risk route]
  R --> H[Revision-bound human decision]
  H --> Q[Verified proposal or abstain]
  C --> T[Actual AgentMonitor trace]
```

Six lab directions in one isolated Java25 Maven module: workflow runtime, advanced planners, recovery/limits, human approval file checkpoint, AgentMonitor HTML, integrated capstone. Not production deployment. Actual LangChain4j 1.22.0 with experimental agentic/agentic-patterns 1.22.0-beta32. No live model, no paid inference, no provider key, no real order/payment. The source project is an earlier Star Wars sample (README and POM differ); lecture uses a puppy-themed live demo. We do not execute either. Persistence is local isolated file store, not PG/Oracle runtime; actual AA-08 PG and Oracle manual distinctions reused.

[Lab](lab/README.md) · [Canonical contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Runtime claims require named CI and artifact evidence.
