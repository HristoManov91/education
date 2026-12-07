# AI-S29 — Coding Agent Harness: Independent Sensors, Bounded Repair & Architectural Acceptance

P1 · Java backend / architecture / coding-agent engineering. [JI Darwish — Harness Engineering: Building the System Around Your AI Coding Agent](https://www.youtube.com/watch?v=6N6qFqn1_Uo). Exact supplied auto-generated SRT reopened 2026-12-07: 77,059 characters, 1,060 cues, 00:00:03.274–39:53.480. [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/4087/harness-engineering-building-the-system-around-your-ai-coding-agent). Extends AE-GATE, RHE, SDD and AOG; not a new general agent or duplicated analyzer course.

| ID | Chapter |
| --- | --- |
| CAH-01 | [Inner vs Outer Harness Architecture](01.md) |
| CAH-02 | [Computational & Inferential Guides and Sensors](02.md) |
| CAH-03 | [Independent Sensor Bank & Verification Pipeline](03.md) |
| CAH-04 | [BDD, TDD & Business Invariants](04.md) |
| CAH-05 | [Bounded Repair & Fresh Context](05.md) |
| CAH-06 | [Building to the Test & Component Ablation](06.md) |
| CAH-07 | [Architectural Enforcement & Protected Evidence](07.md) |
| CAH-08 | [Vendor-neutral Harness — Integrated Capstone](08.md) |

```mermaid
flowchart TD
  G[Approved guide and contract] --> C[Candidate proposal]
  C --> A[Protected path admission]
  A --> J[Real compile]
  J -->|pass| F[Collect lint + behavior + architecture independently]
  F -->|all pass| T[Full named JUnit suite]
  T -->|pass| B[Component audit + controlled no-op ablation]
  B -->|both pass| H[Ready for human review]
  J -->|fail| R[Bounded repair decision]
  F -->|any fail| R
  T -->|fail| R
  B -->|fail| R
  R -->|budget remains| N[Fresh context: spec, property, diagnostic, reproducible command]
  N --> C
  R -->|exhausted or sensor error| X[Stop]
  A -->|scope rejected| X
```

[Executable lab](lab/README.md) · [Independent contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Java25, JUnit Platform 1.11.4/Jupiter 5.11.4, ArchUnit 1.5.1. Separate library/demo JARs, deterministic Python sensor orchestrator, actual bytecode audit and runtime no-op ablation. Eight workflow cases; 11 named full-suite probes, three ablation probes reused from full suite, one separate weak oracle. CI must demonstrate execution; no merge until green and owner approval.

No paid AI, Codex, actual vendor agent, benchmark replication, browser/UI, Spring/DB runtime, Oracle runtime, durable budget, hostile-code sandbox or automatic release. Actual synthetic fixture state is sequential and local; PostgreSQL/Oracle production differences linked to existing labs. Green means a candidate is eligible for independent human review, not accepted or deployed.

## Living architecture and human operational ownership

[DSF-01–08](../living-architecture/README.md) — real scanner and curated Markdown, exact Git source-to-map review, duplicate logic findings and synthetic PG incident recovery. Existing architecture, protected evidence and approval contracts remain canonical.

## Agent Control Theory extension

[ACT-01–12](../agent-control-theory/README.md) — exact mandatory jury, least intelligence, version-pinned independent SDKs, persisted trajectory diagnostics, paired experiments and steward scope. Existing evaluation, architecture and release contracts remain canonical.

## Extreme Programming in the AI era

[XP-01–08](../extreme-programming/README.md) — independent RED/GREEN/refactor, evolutionary design, narrow Git churn, human knowledge transfer, actual semantic merge conflict and small reversible release. Existing testing, architecture and governance labs remain canonical.
