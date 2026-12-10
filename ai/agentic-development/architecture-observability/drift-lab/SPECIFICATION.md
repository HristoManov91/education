# Independent contracts — AI-S44

| ID | Contract | Evidence |
| --- | --- | --- |
| DRIFT-01 | Pinned rule JAR used by separate Maven consumer, not source copying | PackagingTest |
| DRIFT-02 | Clean fixture compiles and selected positive architecture rules pass | ArchitectureMutationTest |
| DRIFT-03 | Name-only and Mediator-presence-only rules admit known structural survivors | ArchitectureMutationTest |
| DRIFT-04 | Stronger explicit boundary detects relabel, direct/indirect persistence, inversion | ArchitectureMutationTest |
| DRIFT-05 | Allowed rename passes; missing Mediator fails; uncompilable variant is invalid not killed | ArchitectureMutationTest |
| DRIFT-06 | Full integration marker scope vs ordinary unit test structural policy | ArchitectureMutationTest |
| DRIFT-07 | Actual frozen-store bootstrap/known/new/shrink/reintroduced behavior | FrozenBaselineTest |
| DRIFT-08 | Read-only/no-bootstrap and shrink-only independent baseline policy | FrozenBaselineTest |
| DRIFT-09 | Resolved-symbol direct system time check; positive Clock and unrelated type controls | CompilerRulesTest |
| DRIFT-10 | Narrow aggregate warning, allowed external dependency and nonmatching shapes | CompilerRulesTest |
| DRIFT-11 | Actual Checkstyle custom comment AST check, exact diagnostics and allowed strings | CommentRuleTest |
| DRIFT-12 | Protected policy/CI external authority, manual exception review | existing AE-GATE-07 / AOG-12 |

No real database or provider, no automatic agent repair or approval, no universal architecture guarantee. All new rules use explicitly scoped trusted fixtures. A compilation failure, missing classes or unrelated tool error is not successful mutation evidence.
