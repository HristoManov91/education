CREATE TABLE nlq_customer (
 id bigint PRIMARY KEY,
 tenant_id varchar(40) NOT NULL,
 owner_id varchar(40) NOT NULL,
 city varchar(80) CHECK(city IS NULL OR length(trim(city))>0),
 company varchar(120) NOT NULL CHECK(length(trim(company))>0),
 revenue_cents bigint NOT NULL CHECK(revenue_cents BETWEEN 0 AND 999999999999),
 last_order date
);
CREATE INDEX nlq_scope_id ON nlq_customer(tenant_id,owner_id,id);
