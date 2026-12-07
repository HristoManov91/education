# Seven practical directions — no paid AI

Use Java 25 (sources Java 21), Maven and Python 3.12. All Maven modules have independent classpaths and no BOM mixing. No provider tokens, no Codex. First build downloads pinned dependencies from Maven Central. Actual BSL libraries used only in nonproduction exercises. See [source/license map](../SOURCES-AND-EVIDENCE.md).

| Lab | Actual evidence |
| --- | --- |
| 1 — Requirements & judges | [Real Judge/Jury 0.17](judge/README.md); synthetic independent facts and strict named roster; Python calibration |
| 2 — Lock ordering | [JVM trace and controlled bounded contention](judge/src/test/java/edu/act/LockOrderTest.java); not a database |
| 3 — AgentWorks runtime | [Workflow 0.14 H2](workflow/README.md), [Experiment 0.9 mock](experiment/README.md); Agent Client source-only |
| 4 — Journal and Markov | [Journal 1.9](journal/README.md) → normalized TSV → [Python](analysis/control.py) |
| 5 — Experiments | paired frozen roster and one-factor controls, synthetic costs |
| 6 — Benchmark & graduation | strict cap and regression policy, actual Experiment mock; Agent Bench source-only |
| 7 — Steward | [real two-Git-repo lab](steward/README.md) and human review |

```sh
cd ai/agentic-development/agent-control-theory/lab
for module in judge workflow journal experiment; do
  mvn -B --no-transfer-progress -f "$module/pom.xml" test || exit 1
done
python3 -m unittest discover -s analysis -v
python3 analysis/control.py --journal journal/target/act-evidence/events.tsv --out target/control-evidence.json
python3 -m unittest discover -s steward -v
```

CI runs independent Maven jobs and Python control job; Journal and analysis executed in one job to bind actual SDK output to downstream evidence. Inspect Surefire XML and normalized output, not merely successful build. [Review record](REVIEW-RECORD.md) is manual owner acceptance. No claims of original PetClinic, agent invocation, native workflow Verdict routing, real LLM calibration, hosted deployment or DB concurrency. Oracle/PostgreSQL actual locking remain in DB modules.
