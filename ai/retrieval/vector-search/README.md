# AI-S23 — Production Vector Search & Grounded Retrieval

P1 · Java backend / database engineering. [Alina Yurenko — Expanding Vector Search Beyond Similarity](https://www.youtube.com/watch?v=EnHPYkSAaCo). Supplied auto-generated English SRT 820 blocks, 00:00:03.274–00:31:01.040, reopened and inspected 2026-12-06. Original [Swiss Travel Advisor](https://github.com/alina-yur/swiss-travel-advisor) source inspected separately. Oracle spatial + exact semantic search is lecture material; PostgreSQL, ANN experiments, lifecycle safety, framework proof and cross-dialect comparison are our extensions.

| ID | Chapter |
| --- | --- |
| VS-01 | [Embeddings, Similarity & Distance Metrics](01.md) |
| VS-02 | [Embedding Design, Versioning & Lifecycle](02.md) |
| VS-03 | [Oracle AI Vector Search](03.md) |
| VS-04 | [PostgreSQL pgvector](04.md) |
| VS-05 | [Spatial Search — Oracle Spatial & PostGIS](05.md) |
| VS-06 | [Constrained Search, HNSW, IVF & Recall](06.md) |
| VS-07 | [Java Integration — JDBC, Hibernate, Spring AI & LangChain4j](07.md) |
| VS-08 | [Grounded Tool Calling & Retrieval Security](08.md) |
| VS-09 | [Phoenix, OpenInference & Retrieval Evaluation](09.md) |
| VS-10 | [GraalVM Deployment & Production Readiness](10.md) |

```mermaid
flowchart LR
  Q[Confirmed intent + trusted tenant] --> E[Versioned embedding]
  Q --> F[Price availability radius ACL]
  E --> R[Exact or bounded ANN retrieval]
  F --> R
  R --> V[Verified evidence IDs + authoritative projection]
  V --> A[Grounded answer / abstain]
  C[Content / model change] --> B[Revisioned backfill CAS]
  B --> R
  R --> T[Redacted retrieval telemetry]
```

## Six practical directions

| Lab | Evidence |
| --- | --- |
| 1 — PostgreSQL | Actual PG17, pgvector 0.8.7, PostGIS, exact/ANN queries, real HNSW/IVFFlat plans |
| 2 — Oracle | [SQL*Plus/SQLcl opt-in](oracle/README.md), same fixture, 23ai/26ai version distinctions; no Oracle runtime claim |
| 3 — Lifecycle | Hash/model/revision, concurrent conditional publication on real PG |
| 4 — Java | JDBC, actual Hibernate Vector HQL and Spring Boot context + Spring AI/LC4j scripted tool loops |
| 5 — Evaluation | Actual OpenTelemetry SDK, real local Phoenix OTLP/REST evidence in CI, exact recall and violations |
| 6 — Deployment | [Manual JVM/native experiment](EXPERIMENTS.md), existing GraalVM material reused |

[Executable lab](lab/README.md) · [Independent contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md). Java25, Boot 4.1.1, Hibernate Boot-managed 7.4.x.Final, Spring AI 2.0.3, LC4j 1.22.0; isolated lab, no paid inference, real provider credentials, Oracle cloud, or external catalog. All vectors are synthetic; no measured embedding quality, production latency, native performance or real user booking. Runtime only from successful CI.

## Natural language query extension

[NLQ-01–09](../natural-language-query/README.md) — actual Spring AI extraction into bounded typed DSL, explicit reviewed filters and real PostgreSQL Specification/QueryDSL parity. This material remains canonical for its own contracts. No live model or Oracle runtime.

## Vector database internals extension

[VDB-01–11](../vector-internals/README.md) — exact Java store consumes canonical SIMD, KD/LSH/toy graph with recall, local Word2Vec and real Elasticsearch/Weaviate with image features. Existing PG/Oracle/production and SIMD benchmarking contracts remain canonical.
