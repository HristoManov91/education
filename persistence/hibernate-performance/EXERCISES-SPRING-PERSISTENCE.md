# Spring & Spring Data performance — exercises

Run from root with JDK25, Docker for PG:
```bash
mvn -pl persistence/hibernate-performance -Dtest=SpringPersistenceAuditTest,OperationMemoTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```

[Shared contract](src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java), [PG extension](src/test/java/bg/hristomanov/education/hperf/PostgresSpringPersistenceAuditIT.java), [models](src/main/java/bg/hristomanov/education/springaudit/).

| Exercise | Evidence |
| --- | --- |
| Lazy acquisition | compare no-SQL eager transaction vs proxy; actual pool leases; explain startup metadata and explicit enforcement |
| Autocommit | verify returned connection manual-commit; compare promise false/true and DML rollback; never enable a false provider promise |
| Routing | primary commit vs stale reader, REQUIRED and REQUIRES_NEW; design consistency/lag/fencing policy |
| Read-only | distinguish ORM hint, routing and actual DB DML rejection; PG 25006, Oracle manual comparison |
| Repository | persist same instance, merge returns managed copy; prove duplicate constraint; explain why narrow API is not security boundary |
| Exists | matching and missing category, capture bounded ID-only SQL; uniqueness/race counterexample |
| WindowIterator | stable descending time/id, 7 tied rows, 3 SELECTs; explain cursor and context lifecycle |
| Memo | scope isolation, null/failure, invalidation; why not DB isolation |
| Transaction test | observe committed and rolled-back rows via independent connection and cleanup |

Use official PG17 and Oracle19c comparisons inside chapters. Real Oracle not executed; use prior manual scripts and actual driver when available. Record exact observed results after CI; no speedup, real replica or personal learning claim.
