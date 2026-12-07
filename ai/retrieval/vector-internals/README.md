# AI-S33 — Vector Database Internals & Similarity Search

P1 · Java backend / algorithms / retrieval engineering. [Balkrishna Rawool — Making Sense of Vector Databases](https://www.youtube.com/watch?v=knE4uy7IYXY). Exact supplied auto-generated SRT reopened 2026-12-07: 87,464 characters, 1,218 cues, 00:00:01.964–47:45.057. Source proceeds from simple grayscale/RGB, in-memory Java vector DB, Word2Vec, Wikipedia/pgvector/HNSW, comic-shop Elasticsearch RAG, to Weaviate img2vec. We extend [VS-01–10](../vector-search/README.md), not recreate production lifecycle/security/PG spatial/Hibernate/observability or the canonical Java SIMD benchmark.

| ID | Chapter |
| --- | --- |
| VDB-01 | [Vector Mathematics & Distance Metrics](01.md) |
| VDB-02 | [Java In-memory Vector Database](02.md) |
| VDB-03 | [SIMD & Efficient Top-K Search](03.md) |
| VDB-04 | [Embedding Models & Vector Arithmetic](04.md) |
| VDB-05 | [KD-Tree, R-Tree, Annoy & LSH](05.md) |
| VDB-06 | [HNSW Internals & Approximate Search](06.md) |
| VDB-07 | [PostgreSQL vs Oracle Vector Search](07.md) |
| VDB-08 | [Elasticsearch Vector Search & RAG](08.md) |
| VDB-09 | [Weaviate & Image Embeddings](09.md) |
| VDB-10 | [Multimodal Search & CLIP](10.md) |
| VDB-11 | [Vector Database Selection & Integrated Capstone](11.md) |

```mermaid
flowchart LR
 D[Source content and stable ID] --> E[Versioned embedding and preprocessing]
 E --> S[Vector store / index]
 Q[Authorized query] --> QE[Same compatible embedding space]
 QE --> X[Exact or approximate candidates]
 S --> X
 X --> R[Independent exact oracle / optional rerank]
 R --> C[Grounded retrieved records or abstain]
```

[Eight practical directions](lab/README.md) · [Executable contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Java25 with canonical Vector API dependency; Python3.11 algorithms and Gensim Word2Vec 4.3.3; real Elasticsearch 8.19.26 and self-hosted Weaviate 1.41.0, local CPU MobileNetV3-small pretrained image features (torch 2.7.1 / torchvision 0.22.1). Reuse actual pgvector 0.8.7/PG17 tests; Oracle manual. No paid inference, Codex, face recognition, original Google News/Wikipedia dataset, Nomic/GPT-OSS execution, actual CLIP model, production performance or security certification. CI is authoritative for runtime evidence.
