# AI-S32 — Extreme Programming & Sustainable AI Engineering

P1 · Java backend and AI-assisted delivery. [Nacho Cougil — Is AI killing XP practices? Or are we letting it?](https://www.youtube.com/watch?v=wrV4f83UMWI). Exact supplied auto-generated SRT inspected: 99,707 characters, 1,441 cues, 00:00:03.274–49:14.794. Seven selected practices, not a complete XP curriculum. Focus: AI amplifies existing engineering habits; do not treat the speaker's thesis as measured universal causation.

| ID | Chapter |
| --- | --- |
| XP-01 | [XP and AI as an engineering multiplier](01.md) |
| XP-02 | [TDD, behavior-first and specification](02.md) |
| XP-03 | [Continuous refactoring and code churn](03.md) |
| XP-04 | [Simple design and YAGNI](04.md) |
| XP-05 | [Human-AI pairing and knowledge transfer](05.md) |
| XP-06 | [Collective ownership and bus factor](06.md) |
| XP-07 | [Continuous integration and semantic merge conflicts](07.md) |
| XP-08 | [Small releases and readiness audit](08.md) |
| XP-09 | [Engineering depth and cognitive ownership](09.md) |
| XP-10 | [Phased delivery and guided review](10.md) |

```mermaid
flowchart LR
 I[Approved small business outcome] --> R[Independent failing test]
 R --> G[Minimal green implementation]
 G --> F[Behavior-preserving refactor]
 F --> H[Human pair / shared understanding]
 H --> C[Integrate exact combined candidate]
 C --> S[Small reversible release]
 S --> E[Observed feedback]
 E --> I
```

[Six practical directions](lab/README.md) · [Contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Java 25 runner, Java 21 source, JUnit 5.11.4; actual Maven/JUnit and Git history in disposable repositories. Knowledge-transfer and release acceptance are human exercises; CI cannot prove human learning or production adoption. No paid AI, Codex, production credentials, real release, original incident reproduction or database runtime. Reuse existing PIT/ArchUnit, SDD, CAH and ACT labs rather than duplicating them.

## AI-S39 — Owning the code you did not type

[XP-09/10](09.md) extend the existing XP ownership/delivery material with Java 8/25 asynchronous review counterexamples, explicit domain defaults, exact-revision Git phase and walkthrough lab. [Ownership lab](lab/ownership/README.md) · [Sources](lab/ownership/SOURCES-AND-EVIDENCE.md) · [Templates and skill](lab/ownership/templates/README.md). No model inference or proof of human cognition.
