# VM-13/04/21 — Exercises: nested SQL and transaction identity

[Chapter](docs/VM-13-NESTED-SQL-AND-IDENTITY.md) · [PG tests](src/test/java/bg/hristomanov/education/sql/PostgresNestedReadAndIdentityIT.java) · [Oracle19c manual](sql/oracle/vm116-nested-sql-identity.sql).

1. Explain why two comments (2 votes and 0 votes) and three tags give nine LEFT JOIN rows. What changes if we use INNER JOIN? Why does DISTINCT label lose data?
2. Run the tests; page one parent, check all child IDs and nested votes, then page the empty parent. Remove a tenant predicate in a private local copy and explain the counterexample. How do you bound an exceptionally large child collection?
3. Compare nested aggregation with root query + two bounded batch queries. Explain consistent statement snapshot vs multi-statement READ COMMITTED, DB work, network and JVM memory. Measure real workload before recommending.
4. Run PG XID examples; why does forced allocation change read-only work? Why is an allocated XID not evidence of commit? Design separate trace ID and idempotency key.
5. Explain PG CLUSTER versus Oracle IOT and SQL Server clustered index. Inspect metadata and explicit ORDER BY; don't use tiny fixture latency as benchmark.
6. A SQL Server VARCHAR filter with Unicode bind scans: what must be verified before disabling Unicode? What is the correct PG/Oracle diagnostic approach? Include Cyrillic roundtrip.
7. Explain why an aggregate trigger can fail under snapshot isolation and why sync replication ACK does not guarantee every follower read observes the write.
8. Oracle manual: verify JSON arrays, null member, tenant boundary, IOT metadata and rollback identity. Record real results separately; no Oracle CI claim.

Self-check: nine rows = (2+1)*3; empty collection is [], nullable label remains a member, full tenant key matters, root limit is not child cap. PG REPEATABLE READ prevents phantoms but not every serialization anomaly. A physical connection and a transaction are different identities. Oracle19c Boolean parameter belongs in PL/SQL. Do not mark knowledge learned until answering and executing applicable exercises.
