# Sources and evidence

Primary: [Balkrishna Rawool — Making Sense of Vector Databases](https://www.youtube.com/watch?v=knE4uy7IYXY), exact user-supplied English auto-generated SRT reopened 2026-12-07, 87,464 chars, 1,218 cues, 00:00:01.964–47:45.057. Read thematic ranges and actual demo passages. Normalize transcription errors (JEP 537, pgvector, Weaviate, Nomic Embed Text, GPT-OSS, Word2Vec). Original code URL only shown visually at end; exact demo repo unconfirmed; no original code/slide execution. [Earlier slides](https://speakerdeck.com/balkrishnarawool/making-sense-of-vector-databases) are an earlier version, not the lecture transcript.

| Range | Evidence |
| --- | --- |
| 00:01–11:59 | vector definition, embeddings, DB CRUD, Java Vector API, simple HashMap |
| 11:59–21:40 | grayscale 0–9 and RGB, L1/L2/dot/cosine, normalization |
| ~22:00–28:11 | Word2Vec Google 300 dimensions, limited vocab and analogy (queen second) |
| 28:11–31:00 | tree/hash/graph and HNSW |
| 31:00–35:40 | 10 math Wikipedia pages, Nomic, PG/HNSW |
| 35:40–40:46 | Epic Comic Co FAQ, Elasticsearch/RAG, GPT-OSS |
| 40:46–43:40 | Frugal Search, Weaviate img2vec, landmark images |
| 43:40–47:45 | lookalike demo and caveat, closing summary |

Verified follow-up sources (2026-12-07): [OpenJDK JEP 537](https://openjdk.org/jeps/537), [existing canonical SIMD lab](../../../java/jvm/vector-api/README.md); [HNSW paper abstract](https://arxiv.org/abs/1603.09320), [Gensim Word2Vec API](https://radimrehurek.com/gensim/models/word2vec.html), [pgvector 0.8.7](https://github.com/pgvector/pgvector/tree/v0.8.7), [Oracle 26ai vector index guidelines](https://docs.oracle.com/en/database/oracle/oracle-database/26/vecse/guidelines-using-vector-indexes.html), [Elastic 8.19 kNN](https://www.elastic.co/guide/en/elasticsearch/reference/8.19/knn-search.html), [dense_vector](https://www.elastic.co/guide/en/elasticsearch/reference/8.19/dense-vector.html), [release list](https://www.elastic.co/downloads/past-releases?product=elasticsearch) (8.19.26 released Nov 23 2026), [Weaviate v1.41.0 release](https://github.com/weaviate/weaviate/releases/tag/v1.41.0), [Docker](https://docs.weaviate.io/deploy/installation-guides/docker-installation), [GraphQL nearVector](https://docs.weaviate.io/weaviate/api/graphql/search-operators) (deprecated, cloud shutdown schedule in docs; self-hosted selected for lab), [Torchvision MobileNetV3-small weights](https://docs.pytorch.org/vision/master/models/generated/torchvision.models.mobilenet_v3_small.html), [PyTorch matching CPU versions](https://pytorch.org/get-started/previous-versions/), [CLIP paper abstract](https://arxiv.org/abs/2103.00020). Primary lecture and checked follow-up facts distinct from our code. Other algorithm families are background/conceptual; toy graph not HNSW.

Engineering extension: fixed Java25, same existing SIMD artifact, authored synthetic colors/FAQ/geometric images, actual Gensim training, pinned local PyTorch/torchvision weights and vector stores in CI, exact independent oracles. Models are local and downloaded from documented source; record actual version and weight hash. No original training corpus, model/real semantic quality, live LLM, CLIP execution, face processing, Oracle runtime, full database benchmark or production security claim. Container tags not immutable digests; only disposable loopback instances with security disabled; verify production versions/licenses/permissions separately.
