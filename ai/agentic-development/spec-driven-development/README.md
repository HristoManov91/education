# AI-S26 — Spec-Driven Development & AI Unified Process

P1 · Java backend / architecture / coding-agent governance. [Simon Martinelli — From Developer to Builder](https://www.youtube.com/watch?v=z8lal-Yt_04). Exact supplied auto-generated SRT reopened 2026-12-07: 245610 characters, 3394 blocks, 00:00:01.964–02:36:31.280. Course on durable business specifications and executable traceability, not runtime LLM agents. Extends DOC-02, AI archaeology and AE-GATE instead of reimplementing analyzers, generic mutation or agent skills evaluation.

| ID | Chapter |
| --- | --- |
| SDD-01 | [Spec-first, Spec-anchored & Spec-as-source](01.md) |
| SDD-02 | [AI Unified Process & Iterative Delivery](02.md) |
| SDD-03 | [Requirements Engineering & Glossary](03.md) |
| SDD-04 | [System Use Cases & Design by Contract](04.md) |
| SDD-05 | [Domain Model & Business Process Modeling](05.md) |
| SDD-06 | [Architecture Harness & Stack-specific Skills](06.md) |
| SDD-07 | [Executable Traceability Sensors](07.md) |
| SDD-08 | [Specification Coverage & Status Gates](08.md) |
| SDD-09 | [Use Case Testing & Independent Acceptance](09.md) |
| SDD-10 | [Database-first — jOOQ vs Hibernate](10.md) |
| SDD-11 | [Brownfield Reverse Engineering & Modernization](11.md) |
| SDD-12 | [SDD Methods, Governance & Integrated Capstone](12.md) |

```mermaid
flowchart LR
  V[Vision and approved requirements] --> U[System use cases and rules]
  U --> P[Process paths and journeys]
  U --> A[Architecture and schema]
  A --> C[Java implementation]
  U --> T[Independent UC tests]
  P --> J[Real API journeys]
  C --> E[Executed CI evidence]
  T --> E
  J --> E
  E --> G[Coverage and Tested recommendation]
  G --> H[Separate business acceptance]
```

Six practical directions: [spec repository](lab/spec/README.md), executable sensors, real Spring Boot/PG/Flyway/jOOQ and Hibernate parity, independent acceptance/mutation, brownfield and governed SDD. [Executable lab](lab/README.md) · [Canonical contracts](SPECIFICATION.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Methods](METHODS.md) · [NotebookLM](NOTEBOOKLM.md). Java25, Boot 4.2.0, jOOQ 3.21.10, dev.sivalabs codegen 1.0.0, PostgreSQL17, ArchUnit 1.5.1; Hibernate Boot-managed. No paid inference, agent installation, real user booking, UI/browser test or original application execution. Oracle manual-only; statuses remain Approved and test evidence recommends Tested, not human acceptance. Runtime claims only from CI.

## Regulated engineering harness extension

[RHE-01–09](../regulated-harness/README.md) — approved versioned research and Git candidate, actual local documentation sync, OpenRewrite, RTK context, outside-in event contract/Compose and evidence-aware scorecard. Existing canonical gates remain independent. No live bank or provider, no automatic production release.

## Coding-agent outer harness extension

[CAH-01–08](../coding-harness/README.md) — independently ordered compile/focused/full gates, exact JUnit evidence, bounded repair and separate-JAR component audit plus no-op ablation. Existing analyzer, governance, architecture and mutation material remains canonical. No model or original benchmark execution.

## Agent Control Theory extension

[ACT-01–12](../agent-control-theory/README.md) — exact mandatory jury, least intelligence, version-pinned independent SDKs, persisted trajectory diagnostics, paired experiments and steward scope. Existing evaluation, architecture and release contracts remain canonical.
