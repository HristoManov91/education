CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE TABLE vs_hotel (
    id bigint PRIMARY KEY,
    tenant_id text NOT NULL,
    name text NOT NULL,
    description text NOT NULL,
    price_cents integer NOT NULL CHECK(price_cents >= 0),
    active boolean NOT NULL,
    location geography(Point,4326),
    content_hash text NOT NULL CHECK(content_hash ~ '^[0-9a-f]{64}$'),
    revision bigint NOT NULL CHECK(revision > 0),
    desired_model text NOT NULL,
    embedding vector(3),
    embedded_model text,
    embedded_hash text,
    embedded_revision bigint,
    embedded_at timestamptz,
    status text NOT NULL CHECK(status IN ('PENDING','READY')),
    CHECK ((status = 'PENDING' AND embedding IS NULL AND embedded_model IS NULL
                AND embedded_hash IS NULL AND embedded_revision IS NULL AND embedded_at IS NULL)
        OR (status = 'READY' AND embedding IS NOT NULL AND vector_norm(embedding)>0
                AND embedded_model IS NOT NULL AND embedded_hash IS NOT NULL AND embedded_revision IS NOT NULL
                AND embedded_model=desired_model AND embedded_hash=content_hash AND embedded_revision=revision
                AND embedded_at IS NOT NULL))
);
CREATE INDEX vs_hotel_scope ON vs_hotel(tenant_id,desired_model,active,price_cents);
CREATE INDEX vs_hotel_geog ON vs_hotel USING gist(location);
CREATE TABLE vs_ann (id integer PRIMARY KEY, tenant_id text NOT NULL, embedding vector(3) NOT NULL);
CREATE TABLE vs_orm (id bigint PRIMARY KEY, embedding vector(3) NOT NULL);
