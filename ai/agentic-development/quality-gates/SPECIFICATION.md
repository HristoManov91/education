# AE-GATE — canonical learning contracts

Синтетични fixtures, вдъхновени от [Ed Burns](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), не CargoTracker production contract. Oracle specification означава референтен договор, не Oracle DB.

| ID | Expected behavior |
| --- | --- |
| GATE-D01 | Date-only text: точно 10 ASCII chars MM/dd/yyyy, month/day точно 2 digits, year точно 4; не trim-ваме, no suffix/prefix, null rejected. |
| GATE-D02 | Реална proleptic Gregorian календарна дата, 0001–9999; leap rules; LocalDate, без timezone. Всички invalid inputs → IllegalArgumentException. |
| GATE-D03 | Canonical format round-trip за supported LocalDate; null/out-of-range rejected. |
| GATE-I01 | Report inventory посочва explicit repository-relative Surefire/Failsafe XML и class/test names. Missing report/suite/method, duplicate ID, skipped/failure/error/flaky rerun, zero cases или несъответстващи counters → fail. |
| GATE-I02 | Additional successful named tests са позволени само при allowAdditional=true; duplicate/replacement на required ID не минава. Manifest не е oracle за assertion quality, provenance или authorization. |
| GATE-A01 | Clean isolated Maven fixture passes compiler, Error Prone/NullAway, Enforcer, SpotBugs, PMD, CPD, Checkstyle, Spotless. Separate negative variants must fail for the intended diagnostic/report, not unrelated infrastructure errors. |
| GATE-A02 | Binary compatibility proof: old client must run with compatible replacement, fail with incompatible removal; recompiling against removed API must fail. No claim of full API analysis. |
| GATE-E01 | Installed/executed/detecting/preventing/improving са различни нива. Negative controls prove detecting for specific faults; no live AI evaluation or measured improvement. |

## Независими примери
- 02/03/2024 → LocalDate(2024,2,3); 02/29/2000 valid; 02/29/1900 invalid; 02/03/24 и 02/03/20245 invalid even when legacy parse accepts. 0000 invalid by contract, not by LocalDate limitation.
- Required A,B: actual A,C at count 2 → fail; A,B,C with allowAdditional=true → pass; A,B where B skipped → fail; XML counter tests=2 but one testcase → fail.
- Compiler warning, null return, discarded exception, NPE, swallowed catch, duplicate block, wildcard import, bad formatting and skip-property flag: each variant has its own diagnostic oracle in [analyzer runner](analyzer-lab/verify_gates.py).

[Java implementation](lab/src/main/java/bg/hristomanov/education/aigate/StrictDeadline.java) · [10 JUnit tests](lab/src/test/java/bg/hristomanov/education/aigate/DeadlineContractTest.java) · [Inventory verifier](evidence/verify_test_inventory.py).
