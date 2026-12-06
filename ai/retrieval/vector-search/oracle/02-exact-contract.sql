WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON
-- No vector index; plain FETCH FIRST is exact baseline in this schema.
DECLARE
 ids VARCHAR2(100);
BEGIN
 SELECT LISTAGG(id,',') WITHIN GROUP (ORDER BY distance,id) INTO ids
 FROM (
 SELECT id, VECTOR_DISTANCE(embedding,TO_VECTOR('[1,0,0]',3,FLOAT32),COSINE) AS distance
 FROM vs_hotel
 WHERE tenant_id='tenant-a' AND active=1 AND status='READY' AND desired_model='fixture-v1'
  AND embedding IS NOT NULL AND price_cents<=25000
  AND SDO_WITHIN_DISTANCE(location,MDSYS.SDO_GEOMETRY(2001,4326,MDSYS.SDO_POINT_TYPE(8,47,NULL),NULL,NULL),'distance=15 unit=KM')='TRUE'
 ORDER BY distance,id FETCH FIRST 3 ROWS ONLY
 );
 IF ids IS NULL OR ids<>'3,4,5' THEN RAISE_APPLICATION_ERROR(-20001,'Unexpected exact IDs: '||ids); END IF;
 DBMS_OUTPUT.PUT_LINE('VS_ORACLE_EXACT_PASS '||ids);
END;
/
-- Version-gated exact syntax if supported: FETCH EXACT FIRST 3 ROWS ONLY.
