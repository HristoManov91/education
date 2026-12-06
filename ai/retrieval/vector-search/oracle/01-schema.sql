WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON
-- Fresh disposable schema only. No DROP against an existing schema.
CREATE TABLE vs_hotel (
 id NUMBER(19) PRIMARY KEY, tenant_id VARCHAR2(40) NOT NULL, name VARCHAR2(100) NOT NULL,
 price_cents NUMBER(10) NOT NULL CHECK (price_cents >= 0), active NUMBER(1) NOT NULL CHECK(active IN (0,1)),
 location MDSYS.SDO_GEOMETRY, desired_model VARCHAR2(40) NOT NULL, revision NUMBER(19) DEFAULT 1 NOT NULL,
 content_hash VARCHAR2(64) NOT NULL, status VARCHAR2(10) NOT NULL CHECK(status IN ('READY','PENDING')),
 embedding VECTOR(3,FLOAT32), embedded_revision NUMBER(19), embedded_model VARCHAR2(40), embedded_hash VARCHAR2(64),
 CHECK ((status='PENDING' AND embedded_revision IS NULL AND embedded_model IS NULL AND embedded_hash IS NULL)
    OR (status='READY' AND embedded_revision IS NOT NULL AND embedded_model IS NOT NULL AND embedded_hash IS NOT NULL
        AND embedded_revision=revision AND embedded_model=desired_model AND embedded_hash=content_hash))
);
INSERT INTO user_sdo_geom_metadata(table_name,column_name,diminfo,srid)
 VALUES('VS_HOTEL','LOCATION',MDSYS.SDO_DIM_ARRAY(MDSYS.SDO_DIM_ELEMENT('Longitude',-180,180,0.05),MDSYS.SDO_DIM_ELEMENT('Latitude',-90,90,0.05)),4326);
CREATE INDEX vs_hotel_location ON vs_hotel(location) INDEXTYPE IS MDSYS.SPATIAL_INDEX_V2;
CREATE OR REPLACE PROCEDURE vs_seed(p_id NUMBER,p_tenant VARCHAR2,p_price NUMBER,p_active NUMBER,p_lon NUMBER,p_lat NUMBER,p_model VARCHAR2,p_vector VARCHAR2) AS
BEGIN
 INSERT INTO vs_hotel(id,tenant_id,name,price_cents,active,location,desired_model,revision,content_hash,status,embedding,embedded_revision,embedded_model,embedded_hash)
 VALUES(p_id,p_tenant,'Hotel '||p_id,p_price,p_active,MDSYS.SDO_GEOMETRY(2001,4326,MDSYS.SDO_POINT_TYPE(p_lon,p_lat,NULL),NULL,NULL),
 p_model,1,RPAD('a',64,'a'),CASE WHEN p_vector IS NULL THEN 'PENDING' ELSE 'READY' END,
 TO_VECTOR(p_vector,3,FLOAT32),CASE WHEN p_vector IS NOT NULL THEN 1 END,CASE WHEN p_vector IS NOT NULL THEN p_model END,
 CASE WHEN p_vector IS NOT NULL THEN RPAD('a',64,'a') END);
END;
/
BEGIN
 vs_seed(1,'tenant-a',45000,1,8.01,47,'fixture-v1','[1,0,0]');
 vs_seed(2,'tenant-a',22000,1,8,47.4,'fixture-v1','[1,0.1,0]');
 vs_seed(3,'tenant-a',23000,1,8,47.05,'fixture-v1','[1,0.3,0]');
 vs_seed(4,'tenant-a',19000,1,8,47.1,'fixture-v1','[1,0.5,0]');
 vs_seed(5,'tenant-a',24000,1,8,47.02,'fixture-v1','[1,0.7,0]');
 vs_seed(6,'tenant-b',100,1,8,47,'fixture-v1','[1,0,0]');
 vs_seed(7,'tenant-a',100,0,8,47,'fixture-v1','[1,0,0]');
 vs_seed(8,'tenant-a',100,1,8,47,'fixture-v2','[1,0,0]');
 vs_seed(9,'tenant-a',100,1,8,47,'fixture-v1',NULL);
 COMMIT;
END;
/
