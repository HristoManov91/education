# VM-13/16/17/18 — Exercises: advanced Spring Data queries

[Chapter](docs/VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md) · [Shared test contract](src/test/java/bg/hristomanov/education/querycontracts/AdvancedSpringQueryContract.java) · [Oracle19c manual](VM-17-18-ORACLE-QUERY-EXERCISES.md).

1. Given the six-row fixture, predict tenant 10 AND (OPEN OR needle); then remove optional filters. Why must the tenant predicate never become unrestricted? What should an empty allowed-ID set mean?
2. Run Specification fluent Slice (size 2). Explain why hasNext is true and compare SQL count, columns and root cardinality with an equivalent Page.
3. Predict QBE results with primitive priority=0, then ignored priority. Explain why matchingAny leaks id 4 and why a separate authorization scope is necessary. Write a safe grouped Specification.
4. Compare dynamic closed interface, dynamic record and explicit JPQL constructor. Inspect the actual SELECT and entity-load statistics; why does returning a DTO not necessarily prove the payload was omitted?
5. Explain why direct Stream repository invocation fails without a surrounding transaction. Run early termination and sink failure tests; observe the pool before/after. Why is client-side limit not SQL LIMIT?
6. Design a safe export with slow remote upload: stream vs keyset chunks, transaction/connection ownership, high-water mark, retries and snapshot consistency.
7. For PostgreSQL and Oracle compare fetch-size prerequisites, undo/vacuum horizon and LOB behavior. Run Oracle manual procedure only on an approved test schema.
8. Explain why a record used for read does not constitute a complete write aggregate. Run versioned rename, stale command and foreign tenant negative cases; identify missing concurrent conflict evidence.

Do not infer latency, heap or round-trip improvement from row counts or the test fixture. Personal learning status requires actual exercises/answers.
