# VM-10/14/27 — Exercises: association lifecycle and deletion

[Chapter](docs/VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) · [Shared tests](src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java) · [Oracle19c manual](VM-10-ORACLE-DELETE-EXERCISES.md).

1. Explain which side writes the FK and why a managed inverse collection can remain stale. Predict the SQL and state for helper add versus reference-only insertion.
2. Contrast orphanRemoval, CascadeType.REMOVE, derived Spring Data delete and declared bulk DELETE. Predict which rows and callbacks are touched.
3. For Root ← Child ← Vote, determine delete order and what happens if a FK blocks the root deletion.
4. Run event deletion and rollback after flush. Explain why POST_DELETE cannot authorize sending email or deleting a file.
5. Predict the version predicate result when A has stale child version and B commits an update. Why must the vote delete also roll back?
6. Compare database cascade and ORM removal for stale managed objects, L2 cache and auditing. Choose a mechanism for a retention job vs an interactive aggregate deletion.
7. Run the stateless insertMultiple contract; compare stateful sequence batching, IDENTITY and stateless explicit multiple operations. Identify evidence still needed before claiming faster MySQL inserts.
8. Explain PostgreSQL FK failure vs Oracle ORA-02292 and statement rollback. Run the manual exercise only in a disposable Oracle schema.

Record observed results, not claimed speedup. Personal learning status requires actual exercises/answers.
