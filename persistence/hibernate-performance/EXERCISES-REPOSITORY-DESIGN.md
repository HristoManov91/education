# VM-16 — Exercises: repository design and composition

[Chapter](docs/VM-16-REPOSITORY-DESIGN.md) · [Shared test contract](src/test/java/bg/hristomanov/education/hperf/RepositoryDesignContract.java) · [Oracle19c manual](VM-16-ORACLE-REPOSITORY-EXERCISES.md).

1. Explain which operations the explicit base exposes and why standard save/findAll may still be appropriate for a bounded use case. Predict managed/detached identity after persist vs merge.
2. Run the tests on H2 and PG17. Trace discovery of DocumentQueriesImpl and the configured repository base. Why not override the base class for one specialized query?
3. Compute the five-row fixture results for the unsafe derived OR and the grouped JPQL. Add a private local negative case with a second OR branch; keep tenant scope in every branch, then prove correct IDs.
4. Predict literal Containing("%_") vs Like("%_%"). Explain why prepared parameters are necessary but not sufficient for literal matching and authorization.
5. Call the fragment with limits 1 and 101. Explain stable keyset order, projected columns, lack of managed entities, and why stats are not a benchmark.
6. Explain what happens when publish throws after flush. Compare service REQUIRED transaction with two separately committed repository calls; consider proxy self-invocation and readOnly.
7. For Oracle compare empty strings, row-limit SQL, numeric types and statement-failure semantics. Run manual SQL only in a disposable schema and record actual evidence.
8. Compare Jakarta Data + Hibernate StatelessSession with Spring Data JPA for a bulk reader and for a stateful aggregate update; design the missing lifecycle/rollback test before adoption.

Self-check: tenant 10 search returns 1,2,4, not 3; literal wildcard search returns 1; keyset pages return 1,4, then empty; rollback preserves OPEN and no receipt. Alias of a repository type does not establish a transaction or tenant boundary. Test review is not evidence that the lesson is personally learned.
