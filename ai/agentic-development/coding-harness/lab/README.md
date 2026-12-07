# CAH executable outer-harness lab

JDK25 (Temurin in CI), Maven for acquiring pinned test dependencies, Python3. No LLM, Codex, Docker, credentials or provider APIs. Run from this directory:

```bash
mvn -B --no-transfer-progress dependency:copy-dependencies -DincludeScope=test -DoutputDirectory="$PWD/target/dependencies"
python3 run_harness.py
```

A fresh run needs an empty target/evidence directory; archive previous evidence and remove only that generated directory before rerunning. The orchestrator uses separate disposable working directories and saves raw logs, exact named TSV receipts and JSON summaries in target/evidence. It does not modify the source fixture. CI workflow is [coding-agent-harness.yml](../../../../.github/workflows/coding-agent-harness.yml). Actual JDK compile (library and demo separately), JAR, JUnit Platform Launcher/Jupiter (1.11.4/5.11.4), ArchUnit 1.5.1 and javap. Maven does not build the candidate or use the global reactor. The style sensor only checks trailing whitespace/tabs. The weak test is intentionally excluded from acceptance inventory. All input variants are trusted, deterministic, pre-authored. No actual model call or hostile-code sandbox.

| Case | Expected pipeline outcome |
| --- | --- |
| compile-stop | Syntax fails; six later gates skipped. |
| repair-all | Three independent focused failures captured; one repair rechecks and passes all gates. |
| repair-regression | Behavior repaired; architecture regresses; one repair exhausted; third proposed good candidate unused. |
| full-gate | Focus passes; direct library unknown-book contract fails; acceptance skipped. |
| dead-library | Full suite passes; call-site audit and ablation fail. |
| decorative-calls | Full suite and audit pass; no-op library has no effect; ablation fails. |
| accepted-shape | All gates pass; ready for review, not accepted. |
| protected-test | Proposal tries to replace trusted test; rejected before candidate files written. |

Separate weak-oracle experiment: real JUnit test with no assertions passes faulty overwrite implementation; strong BDD test fails. Three path/content negative controls. Full acceptance inventory: 3 behavior + 1 architecture + 4 standalone library + 3 ablation-baseline probes = 11 named tests. Three ablation probes run again against no-op jar; expected two failures and successful artifact loading mean PASS for the **ablation sensor**, not green mutant tests. Wrong failure type or missing test is not evidence. Inspect summary.json, each attempt workflow.json, raw logs and per-stage TSV receipts.

[Approved guide](GUIDE.md) · [Contracts](../SPECIFICATION.md) · [Candidate fixture](fixture/library/edu/cah/library/domain/LoanService.java) · [Demo](fixture/demo/edu/cah/demo/LibraryEndpoint.java) · [Variants](variants.py) · [Bank](sensor_bank.py) · [Runner](run_harness.py).

Manual extensions: actual vendor coding-agent adapter, separate trust domain, persistent repair state, full Maven/Spring integration suite, DB/transaction/parallel concurrency checks, browser and live judge. Reuse prior SDD/RHE/AE-GATE evidence rather than claiming those are run here.
