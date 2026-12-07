# AI-S27 — Natural Language Query Engineering

P1 · Java backend / persistence / AI security. [Sebastian Kuehnau — From User Prompt to JPA Query](https://www.youtube.com/watch?v=-2vEfnB2mRw). Actual supplied English auto-generated SRT reopened 2026-12-07: 61539 characters, 859 cues, 00:00:03.274–00:39:06.800. [Original project](https://github.com/SebastianKuehnau/vaadin-grid-ai-filter) current README/POM/canonical queries/benchmark config and ADR inspected. Lecture hybrid (contextual tool plus output) differs from current hybrid (condition list as tool arg). Reuse canonical Specification/QueryDSL, Spring AI Harness, AFP, AS and SME, not duplicate general courses.

| ID | Chapter |
| --- | --- |
| NLQ-01 | [Natural Language Search Architecture](01.md) |
| NLQ-02 | [Flat & Extended Tool Calling](02.md) |
| NLQ-03 | [Structured Output & Hybrid Filtering](03.md) |
| NLQ-04 | [Typed Filter DSL, Operators & Boolean Logic](04.md) |
| NLQ-05 | [Deterministic Date & Locale Resolution](05.md) |
| NLQ-06 | [JPA Specification & QueryDSL Compilation](06.md) |
| NLQ-07 | [PostgreSQL & Oracle Query Semantics](07.md) |
| NLQ-08 | [Security, Authorization & Query Budgets](08.md) |
| NLQ-09 | [Evaluation, Local Models & Production Readiness](09.md) |

```mermaid
flowchart LR
  U[User text] --> M[Proposal-only Spring AI]
  C[Trusted clock and allowed schema] --> M
  M --> D[Strict typed bounded DSL]
  D --> H[Revision-bound explicit review]
  H --> A[Mandatory tenant and owner]
  A --> J[JPA Specification]
  A --> Q[QueryDSL]
  J --> P[Read-only PostgreSQL]
  Q --> P
  P --> R[Bounded ID page]
  D -->|invalid / empty / stale| X[Reject without DB]
```

[Executable lab](lab/README.md) · [Contracts](SPECIFICATION.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md) · [Manual experiments](EXPERIMENTS.md). Java25, Boot4.2.0, Spring AI2.1.0, QueryDSL5.1.0 Jakarta, Hibernate Boot-managed, actual PostgreSQL17 + Flyway. Four actual extraction arms (scaled 3/9/0/1 tool args), 10×4 matrix with independent oracle, strict DSL, date/time, two actual DB compilers, security and evaluation. No real model, paid requests, Vaadin, actual Ollama, native provider proof, Oracle runtime, raw generated SQL or DML. Runtime evidence only from CI. In-memory local approval fixture, not actual auth or production release.
