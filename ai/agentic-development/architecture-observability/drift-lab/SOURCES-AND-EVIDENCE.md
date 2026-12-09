# AI-S44 — sources and evidence

[Stopping AI Generated Architectural Drift: Deterministic Guardrails for Agentic Coding — Sasha Podlesniuk](https://www.youtube.com/watch?v=K3kD89Y1YCk); [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/5507/stopping-ai-generated-architectural-drift-deterministic-guardrails-for-agentic-coding). Exact supplied auto-generated SRT reopened 2026-12-09: 34,167 characters/bytes, 493 cues, 00:00:01.964–23:55.799. Caption errors include Claude/AGENTS.md, ArchUnit, Error Prone, aggregate root, Checkstyle, tech lead and INSHUR. Approximate ranges.

| Time | Conference observation | Placement |
| --- | --- | --- |
| 00:32–01:47 | Injected Clock vs Instant.now; drift anecdotes | AOG-13 |
| 01:47–03:21 | Executable, deterministic, quick/cheap, debuggable; test rules | AOG-13 |
| 03:23–04:25 | Source, compiled relationships, compiler method bodies | AOG-13 |
| 04:28–09:31 | Mixed service/Mediator architecture, agent demo; test snippets | AOG-13/14 |
| 09:31–11:44 | Three integration criteria and observed repair demo | AOG-14; test selection |
| 11:47–14:44 | Architectural mutations, prior-run survivor (repository in controller) | AOG-14 |
| 14:45–16:53 | Private handler method / aggregate decision heuristic; configurable severity | AOG-13 |
| 16:54–18:18 | Comment reason check | AOG-13 |
| 18:22–20:19 | Real drift, false positives, build cost, warnings and frozen rules | AOG-13 |
| 20:30–23:55 | Protect rules/baselines, distribute versioned library, team feedback | AOG-13/14 |

Independent sources inspected: [ArchUnit user guide, freezing](https://www.archunit.org/userguide/html/000_Index.html#_freezing_arch_rules), [FreezingArchRule 1.5.1 API](https://javadoc.io/static/com.tngtech.archunit/archunit/1.5.1/com/tngtech/archunit/library/freeze/FreezingArchRule.html), [TextFileBasedViolationStore 1.5.1](https://javadoc.io/static/com.tngtech.archunit/archunit/1.5.1/com/tngtech/archunit/library/freeze/TextFileBasedViolationStore.html), [CompilationTestHelper](https://errorprone.info/api/latest/com/google/errorprone/CompilationTestHelper.html), [Error Prone plugins](https://errorprone.info/docs/plugins), [Writing Checkstyle checks](https://checkstyle.org/writing-checks.html). Existing project pins: ArchUnit 1.5.1, Error Prone 2.45.0, JDK25, Checkstyle 9.3 in existing analyzer fixture. The older Checkstyle is selected for small supported Java syntax fixtures, not a Java25 parser compatibility claim.

Original demo source unavailable. No original agent calls, complete demo reproduction, production measurements, general mutation score or empirical improvement. Actual compiling fixture, rules, mutation roster, frozen-store workflow, reason marker, compiler checks and JAR consumer are independent educational adaptations. Runtime evidence requires CI; the local assistant environment has Java21 and no Maven, not the target Java25/Maven runtime.
