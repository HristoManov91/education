# VM-21 — Exercises: safe diagnostics and local integration

[Chapter](07-SAFE-DIAGNOSTICS-AND-LOCAL-INTEGRATION.md) · [Actuator tests](../../spring/security/bootiful-security/src/test/java/bg/hristomanov/education/actuatorcontracts/ActuatorExposureTest.java) · [MDC PG17 tests](../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/observabilitycontracts/PostgresTransactionMdcIT.java).

1. Explain the difference between Actuator access, exposure, and authorization. Predict anonymous, viewer, operator and unrelated-route responses. Why is exposing everything then relying on sanitization not enough?
2. Run the five MVC tests. Explain why the read-only cap is tested via discovered operations as well as a POST with CSRF. What is NOT proved about real deployment, TLS, JMX or network exposure?
3. Design an allowlisted snapshot for a persistence warning summary with bounded cardinality, stale/unavailable semantics and no raw payload. How would you measure actual SQL or pool behavior independently?
4. Run the four PG17 MDC tests. Predict no XID after a plain read, assigned XID after DML, and distinct inner REQUIRES_NEW XID. Explain why sampling after business SQL and restoring previous owned keys matters.
5. Explain why MDCCloseable is not general nested restoration. Design a worker context bridge that propagates trace ID but never a DB XID, transaction or EntityManager. Distinguish application operation ID, backend/session and commit outcome.
6. In an approved disposable Oracle19c schema, inspect the local transaction ID via a supported PL/SQL/JDBC call before and after intended DML, then rollback and restore metadata. Compare PG17 semantics, including no-allocation and session scope. Do not assume Oracle execution from PG evidence.
7. Design a local mock callback test and, only if justified, an approved restricted sandbox tunnel. Specify signatures, replay/dedup, rate/body limits, route allowlist and teardown. No live public tunnel is needed for this exercise.
8. Explain why the existing narrow repository and managed dirty-checking examples already address the restricted JpaRepository article, without copying removed Hibernate APIs.

Record actual results, not claimed optimization or personal learning completion.
