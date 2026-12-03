# AE-GATE-01 · Agent-safe Java and guardrail maturity

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 04–15, 34–35, 41–47 min. Предпоставка: [Java review contract](../MODERN-JAVA-REVIEW-CONTRACT.md).

## Why deterministic checks first?
H1: agents do not know a codebase as humans do (context and project-specific intent differ). H2: recurring correctness, consistency, maintainability and cost symptoms at scale. H3: Java ecosystem provides guardrails that reduce those symptoms. Author reports H1 supported, H2 partly supported, H3 insufficient evidence. Not a cross-language experiment. Do not infer the best language or treat model failure rates as timeless. Tooling, prompts and models evolve.

| Ten reasons in the lecture | Canonical lesson / proof boundary |
| --- | --- |
| Type system and compiler | [Compiler and static analysis](04-COMPILER-STATIC-ANALYSIS.md); compiler rejects absent APIs, not wrong valid code |
| Testing ecosystem | [Named inventory](03-TEST-INVENTORY.md), [independent acceptance](02-STRICT-DATES.md) |
| Backward compatibility | [Compatibility contract](05-DEPENDENCY-API-COMPATIBILITY.md); old source still compiling is not approval |
| Static analysis | [Static analyzers](04-COMPILER-STATIC-ANALYSIS.md), [architecture tests](../../../spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md) |
| Build/dependencies | [Maven policy](05-DEPENDENCY-API-COMPATIBILITY.md) |
| Formatting/style | [Reviewability](06-FORMATTING-DUPLICATION.md) |
| Virtual threads/structured concurrency | [Loom](../../../java/concurrency/project-loom/README.md); argued, not tested in talk |
| Observability | [Empirical evidence](08-EXPERIMENTS-EVIDENCE.md), [JFR](../../../java/jvm/jfr-troubleshooting/README.md) |
| JVM tuning | [JFR](../../../java/jvm/jfr-troubleshooting/README.md); treatment-only measurement, no cross-arm comparison |
| Deployment options | environment contract, typed tools; argued, not tested in talk |

## Guardrail maturity ladder (author)
| Level | What is proven | Example evidence |
| --- | --- | --- |
| Installed | configured | pinned POM goal |
| Executed | actually ran | fresh report, correct commit and scope |
| Detecting | catches known defect | expected failing negative fixture |
| Preventing | blocks relevant bad change from flowing further | enforced CI/review policy and observed prevented defect |
| Improving | improves outcome | comparable measured quality/cost/lead-time with uncertainty |

```mermaid
flowchart TD
  A[Install] --> B[Execute]
  B --> C[Detect known defect]
  C --> D[Prevent bad change reaching next stage]
  D --> E[Measure outcome improvement]
```

Bad: "SpotBugs is in POM, so code is safe". Good: independent fixtures, inspect scope and report, fail closed, protected gate, compare outcomes. A tool can detect injected faults without changing real agent output. Our [canonical contract](SPECIFICATION.md) and [runner](analyzer-lab/verify_gates.py) target detecting, not a proven higher-level AI impact.

## Decision contract
Кога: repeated AI-generated changes, risk of drift and green-but-wrong code. Кога НЕ: installing a dozen tools with no defect hypothesis or maintenance capacity. Gain: earlier deterministic feedback; cost: tuning, runtime, false positives. Alternative: start with compiler + one independent contract test + review; add gates for measured gaps. Proof: lab and named inventory, no empirical claim of improvement. Изход: green means a specific executed contract passed, nothing more.

[Оригинални слайдове](https://speakerdeck.com/edburns/10-boring-reasons-why-java-is-the-best-ecosystem-for-agentic-development); [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI).
