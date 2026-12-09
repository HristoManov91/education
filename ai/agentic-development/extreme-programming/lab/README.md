# XP labs — no paid AI

Use JDK25, Maven, Python3 and Git. Java source targets 21. From this directory:

```sh
mvn -B --no-transfer-progress -f java/pom.xml test
python3 -m unittest -v test_metrics.py
python3 run_xp.py --out target/xp-evidence
```

| Direction | Evidence |
| --- | --- |
| Behavior-first | Actual Maven/JUnit false-green, RED, GREEN, REFACTOR |
| Evolutionary design | Java direct/registry/real pickup tests |
| Code churn | Actual Git history and explicit narrow file-touch metric |
| Semantic integration | Independent green branches, real clean merge, exact red assertion, corrected green |
| Knowledge transfer | Synthetic capability calculation and manual teach-back worksheet |
| Small releases | Local release and actual Git revert, manual feedback/approval |

Runner builds fresh disposable Git repos and Java projects from independent fixture templates, parses named Surefire XML assertions; infrastructure failure never counts as RED. Outputs logs, XML copies, report and exact commit IDs; no production writes, model, provider tokens or real deployment. Maven downloads pinned dependencies; all code is synthetic. [Knowledge transfer](KNOWLEDGE-TRANSFER.md) and [release review](RELEASE-REVIEW.md) are manual.

[AI-S39 ownership extension](ownership/README.md): actual JDK 8/25 future contracts, scoped Git checkpoints, independent weak/strong oracle and exact-head walkthrough/replay. Existing XP labs remain unchanged.
