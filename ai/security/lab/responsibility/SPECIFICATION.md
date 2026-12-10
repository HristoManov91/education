# Independent contracts — AI-S49

| ID | Contract | Evidence |
| --- | --- | --- |
| SR-01 | exact required control roster; no missing, duplicate or extra control | ResponsibilityTest |
| SR-02 | assigned owner, distinct verifier, incident owner and unique evidence identity | ResponsibilityTest |
| SR-03 | every mandatory outcome PASS; unknown/failed/unexecuted never averaged | ResponsibilityTest |
| SR-04 | policy revision or incident invalidates old generation; explicit renewed admission | ResponsibilityTest |
| SR-05 | actual Git direct child of exact approved base; only ordinary allowed application/document edits | GitPolicyTest |
| SR-06 | actual protected config content, deletion, rename, new path, executable mode or link changes denied | GitPolicyTest |
| SR-07 | approved immutable context blobs, not candidate/dirty files; trusted scoped grants and revocation | GitPolicyTest |
| SR-08 | real loopback Java HTTP positive control and distinct reader/reviewer/manager capability | ModelBoundaryTest |
| SR-09 | strict known route/method/argument/digest/size; no arbitrary commands or paths | ModelBoundaryTest |
| SR-10 | exact trusted digest roster and bounded regular artifact bytes; missing/tampered/link/oversize denied | ModelBoundaryTest |
| SR-11 | reviewed exact artifact/epoch before activation, recheck at use; no effect on drift | ModelBoundaryTest |
| SR-12 | quarantine invalidates old state and epoch; reapproval required, counters reflect actual local effects | ModelBoundaryTest |

23 named cases (7 responsibility, 8 Git/context, 8 Java HTTP). One failure or skipped/missing case blocks the suite; independent expected roster in test_responsibility.py. Historical case studies and Ollama deployment checklist are source-study/manual. No real exploit, real model, actual production controls, OS sandbox, cryptographic reviewer authentication, real CI attestation, DB, distributed recovery or IAM. Existing independent browser, MCP, Docker, OPA and Git promotion proofs stay in their canonical labs.
