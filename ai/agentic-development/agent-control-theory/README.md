# AI-S31 — Agent Control Theory: The System Runs the Model

P1 · Java backend / AI engineering / evaluation / controlled delivery. [Mark Pollack — Introducing Agent Control Theory](https://www.youtube.com/watch?v=KwQ76IvU59M). Exact supplied auto-generated SRT reopened 2026-12-07: 84,614 characters, 1,184 cues, 00:00:03.274–51:33.000. Primary framework is the author's control-loop analogy, not a proof of closed-loop mathematical stability. Builds on EDD, SDD, CAH, DSF and Spring harness instead of repeating their labs.

| ID | Chapter |
| --- | --- |
| ACT-01 | [Agent Control Theory & Feedback Systems](01.md) |
| ACT-02 | [EARS, RFC 2119 & Executable Intent](02.md) |
| ACT-03 | [Agent Judge, Jury, Verdict & Evidence](03.md) |
| ACT-04 | [Judge Calibration & Evidence Collection](04.md) |
| ACT-05 | [Principle of Least Intelligence](05.md) |
| ACT-06 | [Agent Workflow & Deterministic Orchestration](06.md) |
| ACT-07 | [Agent Client & Vendor Portability](07.md) |
| ACT-08 | [Agent Journal & Execution Ledger](08.md) |
| ACT-09 | [Markov Chains & Trajectory Analysis](09.md) |
| ACT-10 | [Controlled Experiments & Cost Optimization](10.md) |
| ACT-11 | [Agent Bench & Graduation Criteria](11.md) |
| ACT-12 | [Steward Repositories & Integrated Control Loop](12.md) |

```mermaid
flowchart TD
  R[Human intent and frozen requirement roster] --> E[Controlled execution: typed steps plus agent adapter]
  E --> J[Captured journal and actual artifacts]
  J --> V[Independent criterion judges and evidence]
  R --> V
  J --> A[Trajectory diagnostics]
  V --> C[Controller: diagnose and choose one intervention]
  A --> C
  C -->|new controlled variant| E
  C -->|frozen held-out gate and budget| G[Eligible for human release review]
  C -->|budget exhausted or incomplete evidence| S[Stop or escalate]
```

[Seven lab directions](lab/README.md) · [Executable contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Java 25 runner (Java 21 source); independently pinned released Agent Judge 0.17.0, Workflow 0.14.0, Journal 1.9.0, Experiment 0.9.0. Real library tests in isolated Maven modules, local lock ordering and contention controls, Journal persisted/reloaded tool events, Python trajectory/paired experiment gate and two-repository Git binding. Agent Client 0.90.0, Agent Bench 1.0.0 and upstream PetClinic replay are source-study/manual only; local mock invocation uses real Experiment AgentInvoker API, not actual provider CLI. BSL 1.1 terms are version-specific; education/nonproduction only. No paid inference, Codex, external agent, original benchmark replication, production deployment, real DB or automatic acceptance. CI authoritative for execution.

## Extreme Programming in the AI era

[XP-01–08](../extreme-programming/README.md) — independent RED/GREEN/refactor, evolutionary design, narrow Git churn, human knowledge transfer, actual semantic merge conflict and small reversible release. Existing testing, architecture and governance labs remain canonical.
