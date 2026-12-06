# AI-S24 — Skills & MCP Evaluation Engineering

P1/P2 · Java backend/platform. [Christian Tzolov & James Ward — Exquisite Evals for Skills & MCPs](https://www.youtube.com/watch?v=mebPFAKSpzw). Supplied English auto-generated SRT reopened 2026-12-06, 63,052 characters, 876 blocks, 00:00:03.274–00:32:13.960. [Original experiment](https://github.com/jamesward/exquisite_evals) and published results inspected. This extends AE-02/03/04/06/10, PST and Spring AI Harness, not a duplicate general EDD course.

| ID | Chapter |
| --- | --- |
| SME-01 | [Task–Arm–Judge Evaluation Matrix](01.md) |
| SME-02 | [Version-aware References & API Verification](02.md) |
| SME-03 | [Actual MCP & Skill Evaluation Harness](03.md) |
| SME-04 | [DecisionJudge vs LLM-as-a-Judge](04.md) |
| SME-05 | [Token Accounting, Budgets & Tool Efficiency](05.md) |
| SME-06 | [Regression & Bounded Hill Climbing](06.md) |
| SME-07 | [Transcript Replay & Spring AI Inspector](07.md) |

```mermaid
flowchart LR
  T[Frozen task reference] --> A[Five arms and paired trials]
  A --> R[Actual MCP and Skills receipts]
  A --> M[Model rounds and usage]
  T --> J[Independent code oracle]
  R --> J
  M --> J
  J --> G[Typed and chat judges]
  G --> P[Paired quality/cost gate]
  P --> H[Human review or rejection]
  R --> X[Transcript replay]
```

[Executable lab](lab/README.md) · [Original experiment case study](EXQUISITE-CASE-STUDY.md) · [Contracts](SPECIFICATION.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md) · [Inspector/live manual](INSPECTOR-AND-LIVE.md). Java25, Boot 4.2.0, Spring AI 2.1.0, MCP Java SDK 2.2.0, Decision Extensions 0.5.0, agent-utils 0.14.0, Maven artifact 3.9.9. No paid model calls, shell, actual remote docs search, cloud or database runtime. Actual MCP local subprocess; fixture artifacts compiled by JDK; source-guided Inspector only. Runtime evidence only from CI. No claim that a real model benefits from a particular arm.
