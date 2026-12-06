# Official pgvector release pin; PostGIS package version resolved from PGDG, logged in CI.
FROM pgvector/pgvector:0.8.7-pg17-bookworm
RUN apt-get update && apt-get install -y --no-install-recommends postgresql-17-postgis-3 postgresql-17-postgis-3-scripts && rm -rf /var/lib/apt/lists/*
