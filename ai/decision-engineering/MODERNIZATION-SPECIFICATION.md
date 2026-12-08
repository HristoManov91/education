# AI-S36 evidence contracts

| ID | Contract | Evidence / negative control |
| --- | --- | --- |
| MIG-01 | Actual JDK8/Boot 2.7.18 and JDK21/Boot 3.5.16; pinned resolved Hibernate/JPA/driver | version logs, actual Maven tree JSON; refuse mismatch |
| MIG-02 | Internal graph consumer → shared from resolved artifacts; exact module roster; dependency-first waves | graph inventory, missing node/cycle and early consumer tests |
| MIG-03 | Dry run leaves sources untouched; scoped OpenRewrite only changes four approved source files; explicit four POM changes | patch, source hashes and exact change roster; frozen tests |
| MIG-04 | Publish versioned shared before consumers; both era artifacts remain | local Maven install and artifact hashes; javac incompatible EntityManager negative |
| MIG-05 | Java SE javax namespaces preserved | reflection test; blanket replacement compilation negative |
| MIG-06 | Independent HTTP and persisted-row parity, seven fixed cases; invalid amount, rollback and missing ID | three named tests per old/modern/reverted reactor, actual PG17 and independent JDBC |
| MIG-07 | Recipe re-apply and clean dryRun no delta; Git revert restores source/tests | audit log, Git bundle, snapshot comparison |
| MIG-08 | New runtime writes, reverted old runtime reads exact row in same compatible fixture schema | two explicit named CoexistenceProbe executions; no destructive DDL |
| MIG-09 | Literal CALL/COPY/direct EXEC PGM with exact source evidence | scanner tests, missing program/copybook and dynamic call are unknown |
| MIG-10 | Real GnuCOBOL and Java produce six independent expected decisions | compiler/runtime report, bounded fixed-width values |
| MIG-11 | Count-only weak parser can be green but independent content/rename/changed-content/malformed oracle rejects | deliberate weak and real CSV parser tests |

No hidden test skip accepted. The portfolio runner checks named Surefire evidence on each clean era suite and explicit probes; run_legacy.py checks all six rows. Python graph/scanner/parser suite has eight named tests. CI artifacts carry logs, resolved versions, patch, test reports, normalized parity, Git history and hashes. The local synthetic approval step is an engineering simulation, not production release authorization. No actual live AI, external SAS/COBOL estate, EAP, Oracle, deployment or irreversible data rollback.
