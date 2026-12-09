# AI-S39 — Cognitive ownership labs

[XP-09](../../09.md) · [XP-10](../../10.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [NotebookLM](NOTEBOOKLM.md) · [Templates](templates/README.md) · [Skill](skill/SKILL.md).

Two complementary pieces of evidence:
- Java 8-compatible test source, isolated Maven/JUnit 5.11.4, actual JDK 8 and 25 matrix. Controlled futures, no sleep-dependent scheduling. False finding and real negative controls; strict domain vs explicit legacy normalization. No original Scala execution or inference.
- Python 3/Git lab with an independent Python oracle and fixed synthetic repository. Three actual commits after a frozen baseline. Real per-phase test execution, exact Git parents, changed paths and blob-bound walkthrough anchors, review inbox state and stale-head rejection. A weak green candidate is independently rejected and never treated as accepted. The workflow reuses existing XP actual Git/revert methodology; no production action or duplicated full Git/Maven runner. Manual ownership exercise separate.

```bash
mvn -B -ntp -f ai/agentic-development/extreme-programming/lab/ownership/java/pom.xml clean test
cd ai/agentic-development/extreme-programming/lab/ownership
python3 -m unittest -v test_ownership.py
python3 run_ownership.py --out target/ownership-evidence
```

Dedicated CI requires the exact named JUnit roster on each JDK and Python tests plus actual Git lab report. All files created only in disposable repositories. No paid inference, Codex, database, external project mutation or automatic approval. Local fixture receipt is not a production security boundary or human competence test.
