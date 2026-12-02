# Audit lifecycle exercises

Run JDK25, Docker for PG:
```bash
mvn -pl persistence/hibernate-performance -Dtest=AuditLifecycleTest,SpringAuditingFieldsTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```

[Model](src/main/java/bg/hristomanov/education/auditlab/AuditExamples.java) · [scope](src/main/java/bg/hristomanov/education/auditlab/AuditScope.java) · [shared contract](src/test/java/bg/hristomanov/education/hperf/AuditLifecycleContract.java) · [Spring test](src/test/java/bg/hristomanov/education/hperf/SpringAuditingFieldsTest.java).

Predict creator/modifier on insert, edit and no-op. Explain why PostUpdate is not commit. Compare ADD/MOD/DEL, shared revision and REVEND. Demonstrate bulk/native bypass and stale managed state. Design trusted actor handling, missing actor and async cleanup. Compare Spring Auditing, current Hibernate generator and Envers. Use [Oracle manual SQL](../../database/sql-labs/sql/oracle/vm116-audit-lifecycle.sql) in disposable schema; verify actual rollback and committed history, session user vs application actor. No Oracle execution claimed. Explain when to use/not, trade-offs and alternatives.

AJ3: предвиди броя entity versions и audit revisions при два flush в една транзакция, между две ревизии на документа създай ревизия на друга entity, прочети документа as-of тази ревизия. Провери физически REV/REVEND/title и обясни защо validity strategy не е append-only и защо не е journal на всички домейн действия. Не приемай revision number за commit sequence или за performance benchmark.
