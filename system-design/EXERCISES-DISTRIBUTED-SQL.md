# Distributed SQL — Exercises & diagnostics

[Урок](08-DISTRIBUTED-SQL.md) · [Manual lab](DISTRIBUTED-SQL-LAB.md) · [Java model](capacity-lab/src/test/java/bg/hristomanov/education/systemdesign/QuorumPlacementTest.java) · [PG 2PC](../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresPreparedTransactionsIT.java).

1. RF3, RF4 and RF5: calculate majority and tolerated voter failures. Two nodes with 3 DB instances each do not form six independent failure domains. Show why.
2. Cluster has nine nodes and only three unavailable; tablet A members {1,2,3}, nodes 1 and 2 down. Tablet B has quorum. Can a transaction using both complete? What if only transaction-status tablet lost majority? Explain why majority is necessary, not sufficient.
3. Three zones, A has two voters, B one. Losing A vs one voter per zone. Design placement and a real availability test.
4. Why is PG synchronous ANY ack not Raft election? Why is RAC not shared-nothing sharding? Compare DG protection modes when synchronous standby unavailable.
5. Run both automated labs. Explain why prepared writes survive original connection closure, why a SELECT may still see old balance, and why a blocked update times out. In the two-participant test what does intermediate sum=170 prove, and what does it not prove?
6. Two transactions update different columns but an invariant links them. Compare Snapshot, Serializable and READ COMMITTED; why is @DynamicUpdate not a correctness strategy? Which real DB settings do you need to verify?
7. Spring service gets timeout during COMMIT, new connection succeeds. Draw a safe retry flow with stable operation ID, fingerprint and authoritative read. Add a negative test for same ID with different payload.
8. Audit history has many entities per tenant, one hot tenant and occasional global audit exports. Choose hash/range keys and ordering/retention policies; describe scatter/gather, collisions and commit order.
9. In the manual three-node YB lab run one-node and majority-loss tests. Record actual data placement and unknown outcomes. If not executed, label not executed. Compare Oracle manual observations only if proper RAC/Data Guard/DB link environment exists.
10. Write an ADR for the reporting application: measured bottleneck, SLA/consistency, regional placement, simpler alternative, cost, migration/rollback and proof.

Self-check: RF3=2, RF4=3, RF5=3. Fixed membership tolerates 1,1,2 failures respectively. A transaction requiring a missing quorum cannot make the corresponding quorum-dependent progress. A separate observer can see intermediate participant visibility even with a common global commit decision; no distributed read protocol here. Unknown commit is not known rollback. Read-your-writes is not serializability. No module is marked personally learned without answers/evidence.
