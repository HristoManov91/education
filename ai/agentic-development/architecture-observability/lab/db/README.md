# PostgreSQL 17 — migration-derived snapshots

CI provisions a disposable service DB. From lab/db, set PGHOST, PGPORT, PGDATABASE, PGUSER and PGPASSWORD for a disposable database only, then `bash run.sh`. V1 and V2 are incremental SQL scripts, not a Flyway invocation; reuse existing VM25 for checksum, Flyway history and upgrade mechanics. Snapshot from information_schema, ordered by stable names. Output PlantUML tables and FK graph from normalized TSV. Scope only this schema; Oracle needs a separate metadata adapter, manual only. No destructive operation outside the isolated test DB.
