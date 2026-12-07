# Independent contracts — VDB

| ID | Required evidence |
| --- | --- |
| VDB-E01 | Exact L1/L2/dot/cosine distances match hand-calculated cases; zero norm/dimension/nonfinite rejected where applicable. |
| VDB-E02 | ID-based insert/update/delete/select, duplicate embeddings preserved, defensive copies, exact bounded topK and stable tie. |
| VDB-E03 | Actual canonical SIMD kernel consumed by Java store; scalar/SIMD tolerance and exact ranks on separated cases. |
| VDB-E04 | Actual trained Word2Vec vectors, OOV, independent cosine ranking and reported analogy; exact hand-authored arithmetic control. |
| VDB-E05 | Exact KD-tree matches independent full scan, including ties; LSH bounded bucket union and measured recall/empty miss. |
| VDB-E06 | Toy multilayer graph returns unique explored candidates, budget enforced, full exploration parity; recall reported, not HNSW reproduction. |
| VDB-E07 | Reuse existing real pgvector/PostGIS/Java CI; Oracle manual, no DB substitute. |
| VDB-E08 | Actual ES 8.19.26, fixed mapping, exact and kNN API, independent IDs and correct score transforms within absolute 1e-5 on explicit client-normalized vectors; original-vector oracle, scaled/near-unit query controls, separate raw precision observation; no claim graph traversal for tiny fixture. |
| VDB-E09 | Actual ES authorized scope filter, known nearest FAQ, abstain with no sufficient similarity, wrong dimension rejected with dimension error, no partial/timed-out search, verified metadata; deterministic rendering only. |
| VDB-E10 | Actual CPU pretrained model weights and feature extraction, finite unit 576-d vectors, same image repeat, transformed query; no face processing. |
| VDB-E11 | Actual Weaviate 1.41.0 supplied vectors, exact independent cosine distance/recall and tenant filtering, self match, threshold abstention. |
| VDB-E12 | Versioned model and preprocessing, source evidence, explicit manual CLIP/Oracle and human capstone; no production benchmark. |

CI authority for all actual execution. All data synthetic; no provider credentials, paid inference, production writes, identity inference or automatic release.
