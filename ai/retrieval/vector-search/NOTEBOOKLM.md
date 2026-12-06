# NotebookLM — vector retrieval active recall

Read 10 chapters, specification, sources and tests. Explain in Bulgarian with Java backend examples. Distinguish the lecture, our extensions, actual runtime and manual exercises.

1. Explain cosine distance, L2, inner product and normalized equivalence. Why isn't distance probability?
2. Which fields go into embeddings, which into business filters? Why version dimension/model/hash?
3. Draw exact filtered Top K vs post-filter global Top K; compute fixture results.
4. Explain PG vector operator and index opclass, Oracle VECTOR_DISTANCE, exact vs approx and 19c limitations.
5. Why geography meters, lon/lat and SRID matter? Geodesic radius vs driving distance.
6. How HNSW and IVF differ; why filtered ANN may underfill; what iterative scans change.
7. Design exact baseline and explain plan experiment; calculate Recall@K and precision on labeled set.
8. Two concurrent workers and a content edit: write CAS predicates and explain no stale overwrite.
9. Model A→B→A migration and side-by-side rollout; avoid provider call under DB lock.
10. JDBC bind, Hibernate Vector mapping/HQL and Micronaut derived queries. Which dialect differences remain?
11. Tool input trust boundary, tenant isolation, independent evidence verification and abstention.
12. Why tool listing or model-generated IDs are not execution proof; no hallucinated results.
13. Trace parentage and retrieved IDs/scores in Phoenix; avoid content/credentials/vectors in telemetry.
14. Distinguish ANN recall, relevance, groundedness and correctness.
15. JVM vs Native Image fair experiment, separate DB/telemetry resources; identify limits.
16. Design release checklist with Oracle/PG versions, indexing, retry, ACL, retention, cost and rollback.
