# Eight practical directions — local, no paid AI

| Lab | Evidence |
| --- | --- |
| 1 — VectorDB | Java exact ID-based CRUD and heap |
| 2 — Vector Math | Hand-calculated metrics, RGB, SIMD consumer |
| 3 — Word Embeddings | Actual Gensim training and exact analogy control |
| 4 — Index Internals | Python exact KD-tree, LSH and educational graph + independent recall |
| 5 — DB Parity | Reuse existing [VS actual PG lab](../../vector-search/lab/README.md) and [Oracle manual](../../vector-search/oracle/README.md) |
| 6 — Elasticsearch | Real 8.19.26 container, exact/knn and synthetic grounded FAQ |
| 7 — Weaviate | Real 1.41.0 container, actual image vectors and nearVector |
| 8 — Multimodal | Actual pretrained local MobileNet image features; CLIP text/image manual only |

From repository root, JDK25: `mvn -B --no-transfer-progress -f java/jvm/vector-api/pom.xml install` then `mvn -B --no-transfer-progress -f ai/retrieval/vector-internals/lab/java/pom.xml test`. This compiles and consumes the canonical SIMD artifact. From this lab directory, Python3.11:

```sh
python3 -m unittest -v test_algorithms.py
python3 algorithms.py --out target/algorithms.json
python3 -m pip install numpy==1.26.4 scipy==1.12.0 gensim==4.3.3
PYTHONHASHSEED=0 python3 word_embeddings.py --out target/word2vec.json
```

Container setup: [start local stores](STORES.md). CI runs separate jobs and captures named test results, reports, image/model version/hash. No production service or keys. Container API disabled authentication strictly on disposable localhost. Actual pretrained weights require one download (trusted documented URL; hash prefix verified by Torchvision, full SHA256 recorded). Inference is CPU local, not provider API. No CLIP/Nomic/GPT-OSS, face or original dataset execution. Exact oracles measure numeric retrieval, not general semantic quality or latency.
