# Disposable local stores

Use a fresh dedicated container, never a production server or shared index. Security disabled only for this isolated lab with synthetic data; bind host ports to loopback. CI uses the same scripts, fixed image tags (not immutable digests), and records actual version. Docker host must meet Elasticsearch vm.max_map_count requirements.

```sh
docker run --rm -d --name vdb-es -p 127.0.0.1:19200:9200 \
  -e discovery.type=single-node -e xpack.security.enabled=false \
  -e 'ES_JAVA_OPTS=-Xms512m -Xmx512m' docker.elastic.co/elasticsearch/elasticsearch:8.19.26
python3 elastic.py --out target/elastic.json
docker stop vdb-es

docker run --rm -d --name vdb-weaviate -p 127.0.0.1:18080:8080 \
  -e AUTHENTICATION_ANONYMOUS_ACCESS_ENABLED=true \
  -e DISABLE_TELEMETRY=true -e DEFAULT_VECTORIZER_MODULE=none \
  -e PERSISTENCE_DATA_PATH=/var/lib/weaviate -e CLUSTER_HOSTNAME=vdb-node \
  cr.weaviate.io/semitechnologies/weaviate:1.41.0 --host 0.0.0.0 --port 8080 --scheme http
python3 -m pip install torch==2.7.1 torchvision==0.22.1 --index-url https://download.pytorch.org/whl/cpu
python3 -m pip install Pillow==11.3.0
python3 weaviate_images.py --out target/image-evidence
docker stop vdb-weaviate
```

Scripts wait for readiness with timeout, require expected version, create unique fixture namespace and refuse failures. No arbitrary endpoint arguments. Never expose these ports publicly. Actual vector search is checked against independent oracle; neither query path alone proves ANN graph traversal. Local model may download weights; no external inference. For production enable auth/TLS, enforce ACLs, verify supported versions and licenses, size memory, monitor recall and index lifecycle. Oracle and CLIP manual only.
