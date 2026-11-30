# Advanced ORM performance — exercises

Run from root with JDK 25; Docker for PostgreSQL:
```bash
mvn -pl persistence/hibernate-performance clean -Dtest=PerformanceAuditTest test
mvn -pl persistence/hibernate-performance clean -Ppostgres-integration verify
```
[Contracts](src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [EnhancedDocument](src/main/java/bg/hristomanov/education/ormaudit/EnhancedDocument.java) · [Models](src/main/java/bg/hristomanov/education/ormaudit/PerformanceExamples.java).

| Task | Evidence |
| --- | --- |
| Bytecode | Inspect javap of enhanced vs plain fixture. Compare initial SELECT and two independent lazy groups; assert actual values and dirty tracking/version. |
| Fetch strategy | Compare identical results under 6 baseline SELECTs, batch fewer, subselect 2, join 1. Add empty parent and measure actual rows/bytes, no timing claims without benchmark. |
| Read-only | Modify loaded entity and one loaded before default switch; explicit bulk works in ordinary transaction. Contrast DB-enforced read-only. |
| Plan cache | Bind two IDs; ORM hit and two SELECTs. Distinguish JDBC/server/result cache. |
| IN padding | Inspect 5/6/7 exact IDs and 8 bind markers; test different buckets/empty set separately; do not pad NOT IN with NULL. |
| Bulk version | Reproduce lost state and corrected version mismatch; explain fresh-TX retry. |
| Oracle | Use existing manual fixtures for versioned DML and transactions; test Oracle IN limits, actual Oracle cursor plans and same ORM contracts only in real disposable Oracle 19c environment. |

For every technique state production problem, when use/not, trade-off and simpler alternative. The seven contracts run on H2 and PG17; CI required. Oracle examples are manual-only. No claimed benchmark or personal learning credit.
