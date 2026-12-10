# AI-S46 — Owned JDI debugger and independent regressions

[BBA-11](../../11.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Standard JDK (21+; curriculum CI uses Temurin 25) and Python 3, Linux/macOS POSIX process groups. No Maven, third-party library, live IDE, paid model or external provider. Build a separate library JAR, compile a fixed target with and without debug metadata, compile a JDI client and run an independent named unittest suite.

```bash
cd ai/agentic-development/build-the-builder/lab/debugger
python3 run_lab.py
```

| Evidence family | Named checks |
| --- | ---: |
| Real stream local/scale inspection and ordinary regression | 2 |
| Real library JAR, direct/reflection/proxy stack and non-suspending method events | 3 |
| Thread-filtered one-shot dependent breakpoint | 1 |
| Deterministic two-thread race and ordinary fixed regression | 2 |
| Actual step-over | 1 |
| Missing symbols, event budget, deadline, session/operation denials and owned cleanup | 4 |
| Total | 13 |

[CatalogLibrary](library/CatalogLibrary.java) · [Target](fixture/Target.java) · [DebugLab](probe/DebugLab.java) · [Independent runner](run_lab.py). The runner asserts exact evidence and child output, actual missing-JAR negative control, and unchanged SHA-256 of source, library JAR and compiled classes around each test. It verifies all named cases, no skipped/expected failures, and prints AI_S46_NAMED_CONTRACTS_PASS only after success. No general arbitrary-source compiler, debugger service, attach endpoint, remote process inspection, arbitrary expression evaluation, state mutation or production permission.

Local proof: OpenJDK 21.0.12.1, 13/13 named tests, 0 failures/errors/skips, 2026-12-10. Java source and runner Git blob identities verified against uploaded content. Java 25 CI must confirm separately. Bytecode-local data is not a permanent source of truth; BigDecimal scale field is implementation-specific; absent debug information triggers explicit hold/stop. The fixed fixture can still be affected by scheduling, and does not assert universal race absence.

The Java client uses JDI default LaunchingConnector on the installed JDK (OpenJDK 25 socket transport defaults to loopback when no host is supplied). It launches only fixed local fixtures; no externally accessible debugger API added. The transport is not an authenticated sandbox. The outer runner uses fresh process groups and removes inherited Java option injection variables; this does not isolate arbitrary code, filesystem or environment. In a production system the host, source, JVM version and artifact identity must be independently approved and protected, and secrets must not be accessible. Never run this with arbitrary candidate code or production data.

Actual IntelliJ/agent skill and MCP router are manual version-specific exercises. No measured model speed, token savings, IDE conformance, virtual-thread debugging coverage, JFR/OTel replacement or DB runtime.
