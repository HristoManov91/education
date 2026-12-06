# AI-S18 — Probabilistic Security & Bias Testing

P1/P2 · [Iryna Dohndorf — Beyond assertEquals](https://www.youtube.com/watch?v=MmSvjJhZl3A), supplied auto-generated SRT 00:00:03–36:29. Java backend: statistical behavior checks supplement, never replace, deterministic authorization and business constraints.

| ID | Глава |
| --- | --- |
| PST-01 | [Deterministic vs Probabilistic Testing](01.md) |
| PST-02 | [Confidence intervals, sample size & dependence](02.md) |
| PST-03 | [PUnit — Java statistical contracts](03.md) |
| PST-04 | [Tiberius — Java security testing](04.md) |
| PST-05 | [Scan–Fixture–Validate](05.md) |
| PST-06 | [Adversarial probes & buff mutations](06.md) |
| PST-07 | [Guardrail effectiveness & confusion matrix](07.md) |
| PST-08 | [Probabilistic security contracts](08.md) |
| PST-09 | [Multi-turn & indirect injection testing](09.md) |
| PST-10 | [Bias & fairness evaluation](10.md) |
| PST-11 | [Model fingerprinting & leakage](11.md) |
| PST-12 | [CI/CD & continuous security evaluation](12.md) |

## Practical tracks

| Lab | Code and evidence |
| --- | --- |
| 1 — Statistics + PUnit | [exact risk bounds](lab/core/src/main/java/bg/hristomanov/education/pst/RiskBounds.java) · [actual PUnit](lab/punit/README.md) |
| 2 — Guardrail replay | [Tiberius 1.0.0](lab/tiberius/README.md) · [confusion matrix](lab/core/src/main/java/bg/hristomanov/education/pst/Confusion.java) |
| 3 — Secure application | [sales boundary](lab/core/src/main/java/bg/hristomanov/education/pst/SalesBoundary.java) · [negative tests](lab/core/src/test/java/bg/hristomanov/education/pst/SalesBoundaryTest.java) · [real framework adapters](lab/adapters/README.md) |
| 4 — Bias | [paired synthetic cases](lab/core/src/test/java/bg/hristomanov/education/pst/PairedBiasTest.java) |
| 5 — Continuous evaluation | [fixed experiment gate](lab/core/src/main/java/bg/hristomanov/education/pst/SecurityExperiment.java) · [opt-in runbook](LIVE-RUNBOOK.md) |

Java 25 isolated Maven modules: `cd lab && mvn -B verify`. No provider calls, keys, or network except dependency resolution. Four separate Maven module classpaths avoid mixing old and new PUnit. Actual external libraries exercised in tests; no original demo execution, no real LLM scan or real bias/fingerprinting evaluation. CI is runtime evidence. [Canonical specification](SPECIFICATION.md) · [source map](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md).

## Skills and MCP evaluation extension

[SME-01–07](../skills-mcp/README.md) — controlled task/arm matrix, actual local SDK and Skills, version-aware reference checks, strict DecisionJudge outcomes and paired regression gate. Reuses this lesson's canonical principles; scripted inference only, Inspector manual.
