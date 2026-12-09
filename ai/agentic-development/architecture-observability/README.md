# AI-S17 — Architecture Observability & Guardrails

P1/P2 · Victor Rentea — [Architecture Observability and Guardrails](https://www.youtube.com/watch?v=BOcNjR2lBus). Прегледан предоставен SRT 00:00:03–51:58. Цел: видима и проверима архитектура, без платени AI заявки. Не дублираме ArchUnit, N+1, OpenTelemetry agent и protected-baseline лабораториите.

| ID | Глава |
| --- | --- |
| AOG-01 | [Evidence-driven Human Review](01.md) |
| AOG-02 | [Adversarial Review & Risk Scoring](02.md) |
| AOG-03 | [OpenAPI & AsyncAPI Compatibility](03.md) |
| AOG-04 | [Living Architecture Documentation](04.md) |
| AOG-05 | [Database Schema & Domain Model Drift](05.md) |
| AOG-06 | [Executable C4, PlantUML & Draw.io](06.md) |
| AOG-07 | [Runtime Tracing to Sequence Diagrams](07.md) |
| AOG-08 | [Runtime Fitness & N+1](08.md) |
| AOG-09 | [Requirement-to-Test Traceability](09.md) |
| AOG-10 | [Code City & Architecture Metrics](10.md) |
| AOG-11 | [Playwright Replay & Fixtures](11.md) |
| AOG-12 | [Protected Guardrails & CI](12.md) |
| AOG-13 | [Deterministic architecture guardrails & legacy ratcheting](13.md) |
| AOG-14 | [Architectural mutation testing](14.md) |

## Практически лаборатории

| Lab | Evidence |
| --- | --- |
| Runtime architecture + trace performance | [Java SDK tests](lab/otel/README.md), [normalized evidence gate + actual integration-test span export and PlantUML generation](lab/evidence.py) |
| API compatibility | [real oasdiff runner](lab/api_check.py) and synthetic OpenAPI fixtures; AsyncAPI concept only |
| Living database architecture | [real PostgreSQL schema snapshots + Flyway/Testcontainers upgrade](lab/db/README.md); Oracle manual only |
| Human review report | [CLI](lab/evidence.py), [synthetic evidence bundle](lab/fixtures/evidence.json), [negative controls](lab/test_evidence.py), [real Git-object report](lab/git_report.py), [draw.io topology checker](lab/diagram_check.py) |
| UI replay | [manual Playwright exercise](lab/PLAYWRIGHT.md), not browser CI |

From module directory: `cd lab && python3 -m unittest -v`; `python3 evidence.py fixtures/evidence.json fixtures/policy.json`. Dedicated CI also invokes real pinned oasdiff, PostgreSQL and Java SDK tests. See [canonical specification](SPECIFICATION.md), [source map](SOURCES-AND-EVIDENCE.md) and [recall](NOTEBOOKLM.md). CI is authoritative for runtime pass. No production telemetry, external AI, actual author demo, Grafana deployment or enterprise approval automation.

For a real Git comparison, use `python3 lab/git_report.py REPO BASE HEAD DECLARED_HEAD POLICY_PATH` after the reviewed policy exists in BASE; bootstrap separately. `POLICY_PATH` is a repository-relative path. [Git tests](lab/test_git_report.py) use disposable repositories; [draw.io tests](lab/test_diagram.py) check structural drift without moving human layout. The report does not publish to GitHub or prove semantic acceptance; external ownership enforcement remains mandatory.

## Coding-agent outer harness extension

[CAH-01–08](../coding-harness/README.md) — independently ordered compile/focused/full gates, exact JUnit evidence, bounded repair and separate-JAR component audit plus no-op ablation. Existing analyzer, governance, architecture and mutation material remains canonical. No model or original benchmark execution.

## Living architecture and human operational ownership

[DSF-01–08](../living-architecture/README.md) — real scanner and curated Markdown, exact Git source-to-map review, duplicate logic findings and synthetic PG incident recovery. Existing architecture, protected evidence and approval contracts remain canonical.

## AI-S44 — deterministic architecture drift

[AOG-13/14](13.md) · [Drift lab](drift-lab/README.md): actual compiled structural mutants, weak-rule survivors, actual ArchUnit frozen store and reviewed shrink-only policy, custom Error Prone and Checkstyle checks, separate versioned rule JAR consumer. JDK25, 24 named JUnit contracts, isolated Maven invocations; CI authoritative. Existing behavioral, integration and protected-policy labs remain canonical. No live agent, provider or DB.
