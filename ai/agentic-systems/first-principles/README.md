# AI-S20 — Building AI Agents from First Principles

P1 · [Adib Saikali — Building AI Agents from First Principles](https://www.youtube.com/watch?v=SC5nO6iadsU). Suggested entry point before AA/SA-HARNESS/AGW/BBA. Actual supplied auto-generated SRT ends at 02:29:50.200; original workshop module READMEs and POM inspected. A synthetic meal workflow, no real restaurants, bookings or provider requests.

| ID | Chapter |
| --- | --- |
| AFP-01 | [Application Capability Continuum & Agent Fundamentals](01.md) |
| AFP-02 | [Structured Intent Extraction & Alignment](02.md) |
| AFP-03 | [Requirements State Machine & Confirmation](03.md) |
| AFP-04 | [Tool Calling & Application-controlled Loops](04.md) |
| AFP-05 | [Deterministic, Hybrid & LLM Constraint Checking](05.md) |
| AFP-06 | [Evaluated Planning & Decision Support](06.md) |
| AFP-07 | [Advisors, User Preferences & Memory Isolation](07.md) |
| AFP-08 | [Acceptance Rate, Observability & Production Readiness](08.md) |

## One progressive lab — Jarvis principles, independent implementation

```mermaid
flowchart LR
  U[User message] --> E[Typed patch]
  E --> S[Draft revision and explicit confirmation]
  S --> P[Bounded planning / read-only tools]
  P --> V{Independent checks}
  V -->|retry within budget| P
  V -->|verified| L[Shortlist]
  V -->|exhausted / stale| X[No result]
  L --> D[Read-only comparison / explicit selection]
  D --> A[Separate trusted approval]
  A --> B[Local capacity and replay guard]
  M[Scoped preferences] --> P
```

[MealWorkflow](lab/src/main/java/bg/hristomanov/education/afp/MealWorkflow.java) owns state, revisions, availability, selection and local effect. [ConstraintChecks](lab/src/main/java/bg/hristomanov/education/afp/ConstraintChecks.java) owns evidence. [SpringMealAgent](lab/src/main/java/bg/hristomanov/education/afp/SpringMealAgent.java) uses actual structured extraction, tool-calling and advisor APIs. [PreferenceStore](lab/src/main/java/bg/hristomanov/education/afp/PreferenceStore.java) and [AcceptanceMetrics](lab/src/main/java/bg/hristomanov/education/afp/AcceptanceMetrics.java) separate user memory and product feedback.

Java25 / Spring Boot 4.2.0 dependency management / Spring AI 2.1.0; original POM uses Boot 4.1.1 + Spring AI 2.0.1. Run `mvn -B -f lab/pom.xml clean verify` and `python3 lab/verify_inventory.py`. No provider starter, network except dependencies, credentials, actual booking, MCP server, UI or database. The application service uses in-memory state, not durable idempotency; see [AA-08](../08-DURABLE-WORKFLOWS.md) for actual PostgreSQL transaction/restart tests and Oracle conceptual differences in existing database material. [Contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). CI is runtime evidence, not evidence of personal mastery.

Selection revisions also invalidate previously issued approval after A→B→A reselection; tool execution exceptions abort the current read-only attempt. See independent negative controls in the lab.
