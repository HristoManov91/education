# AE-GATE-01–08 · Agent-safe Java engineering

P1 · Java backend engineer, senior reviewer, tech lead. [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), [Оригинални слайдове](https://speakerdeck.com/edburns/10-boring-reasons-why-java-is-the-best-ecosystem-for-agentic-development). Прегледан предоставеният английски auto-generated SRT до 49:48 (2026-12-03). Не публикуваме транскрипта; не сме репликирали оригиналния CargoTracker AI experiment. Източникът е регистриран като AI-S10.

## Входен казус

Всички проверки са green, но date parser приема година с две или пет цифри. Компилатор, static analysis, tests и formatting не разбират автоматично бизнес изискването. Лекцията изследва как layered deterministic checks подпомагат вероятностния agent/reviewer, а не доказва, че Java превъзхожда всички други езици.

| ID | Учебен материал | Evidence |
| --- | --- | --- |
| [AE-GATE-01](01-GUARDRAIL-MATURITY.md) | 10 reasons, maturity ladder и граници | 04–15, 34–35, 41–47 min; review worksheet |
| [AE-GATE-02](02-STRICT-DATES.md) | Canonical date contract vs legacy parser | 00–03, 41–42 min; 10 Java/JUnit tests |
| [AE-GATE-03](03-TEST-INVENTORY.md) | Exact named test evidence, anti-tampering | 16–19, 44–45 min; Python + real Surefire/Failsafe |
| [AE-GATE-04](04-COMPILER-STATIC-ANALYSIS.md) | javac, Error Prone, NullAway, SpotBugs, PMD | 13–22 min; isolated analyzer controls |
| [AE-GATE-05](05-DEPENDENCY-API-COMPATIBILITY.md) | Maven policy, compatibility | 18–24 min; existing SEC lab + Java linkage |
| [AE-GATE-06](06-FORMATTING-DUPLICATION.md) | Spotless, Checkstyle, CPD, ratcheting | 09–10, 24–26, 47 min; isolated negative controls |
| [AE-GATE-07](07-GUARD-THE-GUARDRAILS.md) | Protected policy, scope drift, negative controls | 16–22, 33–35, 44–47 min; baseline checks |
| [AE-GATE-08](08-EXPERIMENTS-EVIDENCE.md) | Shepherd Task, Oracle spec, empirical evidence | 26–49 min; experiment design worksheet |

[Canonical specification](SPECIFICATION.md) · [NotebookLM + active recall](NOTEBOOKLM.md) · [Existing Java review contract](../MODERN-JAVA-REVIEW-CONTRACT.md).

## Quick start

From repository root, JDK 25 and Maven, Python 3.11+:

```bash
mvn -pl ai/agentic-development/quality-gates/lab clean test
python3 -m unittest discover -s ai/agentic-development/quality-gates/evidence -p 'test_*.py'
python3 ai/agentic-development/quality-gates/analyzer-lab/verify_gates.py
```

[Date code](lab/src/main/java/bg/hristomanov/education/aigate/StrictDeadline.java) → [JUnit](lab/src/test/java/bg/hristomanov/education/aigate/DeadlineContractTest.java). [Named inventory](evidence/verify_test_inventory.py) → [unit manifest](evidence/inventory-unit.json) (48 names including 38 existing cases) and [PG Failsafe manifest](evidence/inventory-postgres.json) (5 existing cases). [Analyzer POM](analyzer-lab/pom.xml) → [positive and negative proof runner](analyzer-lab/verify_gates.py). Dedicated [CI](../../../.github/workflows/agent-safe-java.yml). Normal Maven reactor includes only the small date module; the isolated analyzer fixture is deliberately not in it. Analyzer run uses Maven downloads; no model, paid API, credentials, Docker or database needed by new analyzer/date code. New report gate also checks a pre-existing real PG test suite in its own CI.

## Existing canonical materials (do not duplicate)
- [Agent-safe Java](../MODERN-JAVA-REVIEW-CONTRACT.md), [specification-first](../../../docs/documentation-engineering/02-SPECIFICATION-FIRST.md), [test quality/mutation](../../../spring/testing/ai-assisted-testing/03-AI-GUARDRAILS.md), [ArchUnit/Taikai](../../../spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md).
- [Maven supply chain](../../../java/build/reproducible-maven/SEC-04-MAVEN-SUPPLY-CHAIN.md), [CI trust](../../../spring/security/SEC-03-DEVSECOPS.md), [ownership](../../decision-engineering/scale/04-CONTRIBUTION-GOVERNANCE.md).
- [Loom](../../../java/concurrency/project-loom/README.md), [JFR](../../../java/jvm/jfr-troubleshooting/README.md), [eval-driven development](../../evaluation/README.md), [budget admission](../../decision-engineering/scale/05-BUDGET-ENFORCEMENT.md).

Status is verified by PR CI, not a claim that agents become more correct. No global analyzer rollout, no production security/compatibility certification, no provider benchmark. Oracle/PG date persistence comparison is conceptual; no new DB date lab. Java source/bytecode compatibility demonstration is narrow, not a japicmp/Revapi run.

## Spec-driven delivery extension

[SDD-01–12](../spec-driven-development/README.md) — durable requirements/UC, executable traceability, actual API/PG and jOOQ generated schema, Hibernate parity, independent acceptance and brownfield governance. Existing material remains canonical for its own contracts. No automatic acceptance or live models.

## Regulated engineering harness extension

[RHE-01–09](../regulated-harness/README.md) — approved versioned research and Git candidate, actual local documentation sync, OpenRewrite, RTK context, outside-in event contract/Compose and evidence-aware scorecard. Existing canonical gates remain independent. No live bank or provider, no automatic production release.

## Coding-agent outer harness extension

[CAH-01–08](../coding-harness/README.md) — independently ordered compile/focused/full gates, exact JUnit evidence, bounded repair and separate-JAR component audit plus no-op ablation. Existing analyzer, governance, architecture and mutation material remains canonical. No model or original benchmark execution.
