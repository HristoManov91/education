WHENEVER SQLERROR EXIT SQL.SQLCODE
CREATE TABLE nlq_customer (
 id NUMBER(19,0) PRIMARY KEY,
 tenant_id VARCHAR2(40) NOT NULL,
 owner_id VARCHAR2(40) NOT NULL,
 city VARCHAR2(80),
 company VARCHAR2(120) NOT NULL,
 revenue_cents NUMBER(19,0) NOT NULL CHECK(revenue_cents BETWEEN 0 AND 999999999999),
 last_order DATE CHECK(last_order=TRUNC(last_order))
);
CREATE INDEX nlq_scope_id ON nlq_customer(tenant_id,owner_id,id);
