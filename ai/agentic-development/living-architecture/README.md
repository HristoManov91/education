# AI-S30 — Dark Software Factories & Living Architecture

P1 · Java backend / architecture / production ownership. [Alex Gavrilescu — In the loop, not in the dark: Staying in control in the era of dark software factories](https://www.youtube.com/watch?v=jhvT8hVYSvQ). Exact supplied auto-generated SRT reopened 2026-12-07: 68,332 characters, 966 cues, 00:00:04.000–00:44:52.136. Lecture demo and case study are author-reported, not our production evidence. Extends AOG, RHE and CAH rather than repeating C4, architecture fitness or CI guardrails.

| ID | Chapter |
| --- | --- |
| DSF-01 | [Dark Software Factories & Human Ownership](01.md) |
| DSF-02 | [Production Incidents & AI-independent Recovery](02.md) |
| DSF-03 | [Architectural Drift & Incremental Delivery](03.md) |
| DSF-04 | [Deterministic Scanners & Semantic Curation](04.md) |
| DSF-05 | [Groma.md, C4 & Open Knowledge Format](05.md) |
| DSF-06 | [Architecture Diffs, Git History & PR Review](06.md) |
| DSF-07 | [Backlog.md & Multi-agent Architecture Visibility](07.md) |
| DSF-08 | [Integrated Architecture Control Workflow](08.md) |

```mermaid
flowchart TD
  I[Intent and reviewed boundaries] --> C[Small candidate commit]
  C --> S[Deterministic scan and coverage]
  S --> M[Curated map tied to same commit]
  M --> D[Git source and architecture delta]
  C --> T[Independent behavior and architecture tests]
  D --> H[Human explains impact and recovery]
  T --> H
  S -->|missing or failed scanner| X[Stop and investigate]
  H -->|unexplained risk| X
  H -->|owner approval| R[Eligible for release review]
```

[Practical labs](lab/README.md) · [Executable contracts](SPECIFICATION.md) · [Source evidence](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Real Groma release binary v0.8.0 and Java scanner 0.2.3, isolated Maven/Spring source fixture, real Git snapshots and offline-independent report, actual PostgreSQL 17 membership queries, synthetic local HTTP incident and restricted role. No paid AI, Codex, actual Keycloak scan, original hackathon reconstruction, browser automation, production credentials or external release. Oracle comparison manual only. Backlog integration and interactive browser exercise manual. CI evidence is authoritative; acceptance and production adoption require human review.

## Agent Control Theory extension

[ACT-01–12](../agent-control-theory/README.md) — exact mandatory jury, least intelligence, version-pinned independent SDKs, persisted trajectory diagnostics, paired experiments and steward scope. Existing evaluation, architecture and release contracts remain canonical.

## Extreme Programming in the AI era

[XP-01–08](../extreme-programming/README.md) — independent RED/GREEN/refactor, evolutionary design, narrow Git churn, human knowledge transfer, actual semantic merge conflict and small reversible release. Existing testing, architecture and governance labs remain canonical.
