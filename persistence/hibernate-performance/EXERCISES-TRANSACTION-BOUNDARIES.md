# VM-05/06/15 — Exercises: transaction boundaries and XA

[Chapter](docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) · [Spring PG tests](src/test/java/bg/hristomanov/education/transactionboundaries/PostgresSpringTransactionBoundaryIT.java) · [XA PG tests](../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresXaResourceIT.java) · [Oracle manual](VM-15-ORACLE-TRANSACTION-BOUNDARY-EXERCISES.md).

1. Explain why same JDBC URL is insufficient for transaction participation. Run JPA/JDBC same backend/XID, success and rollback tests; identify why flush is required.
2. Predict rows after the raw second local commit followed by outer failure. Why does @Transactional not undo it?
3. Compare NEVER, MANDATORY, NOT_SUPPORTED, SUPPORTS and REQUIRES_NEW; run suspended lease test. Which operation actually returns the outer lease?
4. Predict checked exception under historical default vs ALL_EXCEPTIONS and explicit noRollbackFor. What does an exception at API level tell you about committed state?
5. Run outer READ COMMITTED + inner REQUIRED SERIALIZABLE under default and strict validation. Verify actual isolation and pool reset. Explain stale authorization vs lost update and choose a concurrency invariant policy.
6. Run the XA branch tests. Explain Xid components, prepare vs commit, recover on fresh handle and the distinction between branch recovery and coordinator recovery. What is missing to claim real multi-resource JTA?
7. Design DB + messaging consistency using local outbox vs XA; explain durable decision, retries/idempotency and unknown outcome. Never resolve an unknown prepared branch by age.
8. Compare PG17 and Oracle19c isolation, error behavior, driver capabilities and XA recovery. Run the Oracle manual exercises only in a dedicated approved schema.

Record actual versions and results; no performance or personal learning inference from CI.
