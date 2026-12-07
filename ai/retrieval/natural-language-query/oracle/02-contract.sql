WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON
-- Fresh disposable schema; fixture only. No commit.
DECLARE
 ids VARCHAR2(200);
 v_tenant VARCHAR2(40):='tenant-a'; v_owner VARCHAR2(40):='alice';
BEGIN
 INSERT INTO nlq_customer VALUES(1,'tenant-a','alice','Berlin','Alpha% Labs',10000,DATE '2026-07-01');
 INSERT INTO nlq_customer VALUES(2,'tenant-a','alice','Munich','Beta_ Studio',20000,DATE '2026-09-30');
 INSERT INTO nlq_customer VALUES(3,'tenant-a','alice','Berlin','AlphaX Labs',15000,DATE '2026-10-01');
 INSERT INTO nlq_customer VALUES(4,'tenant-a','alice','Hamburg','Omega',5000,DATE '2026-12-06');
 INSERT INTO nlq_customer VALUES(5,'tenant-a','alice',NULL,'Null City',30000,NULL);
 INSERT INTO nlq_customer VALUES(6,'tenant-a','bob','Berlin','Restricted',15000,DATE '2026-09-01');
 INSERT INTO nlq_customer VALUES(7,'tenant-b','alice','Berlin','Foreign',15000,DATE '2026-09-01');
 INSERT INTO nlq_customer VALUES(8,'tenant-a','alice','Munich','Gamma!',10000,DATE '2026-12-01');
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY id) INTO ids FROM nlq_customer
 WHERE tenant_id=v_tenant AND owner_id=v_owner
 AND ((LOWER(city)='berlin' AND revenue_cents>=15000) OR LOWER(city)='hamburg');
 IF ids IS NULL OR ids<>'3,4' THEN RAISE_APPLICATION_ERROR(-20001,'scope/OR mismatch'); END IF;
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY id) INTO ids FROM nlq_customer
 WHERE tenant_id=v_tenant AND owner_id=v_owner AND city IS NOT NULL AND LOWER(city) NOT IN ('berlin','munich');
 IF ids IS NULL OR ids<>'4' THEN RAISE_APPLICATION_ERROR(-20002,'NULL/NOT IN mismatch'); END IF;
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY id) INTO ids FROM nlq_customer
 WHERE tenant_id=v_tenant AND owner_id=v_owner AND last_order>=DATE '2026-07-01' AND last_order<DATE '2026-10-01';
 IF ids IS NULL OR ids<>'1,2' THEN RAISE_APPLICATION_ERROR(-20003,'date range mismatch'); END IF;
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY id) INTO ids FROM nlq_customer
 WHERE tenant_id=v_tenant AND owner_id=v_owner AND LOWER(company) LIKE '%!%%' ESCAPE '!';
 IF ids IS NULL OR ids<>'1' THEN RAISE_APPLICATION_ERROR(-20004,'LIKE escape mismatch'); END IF;
 DBMS_OUTPUT.PUT_LINE('NLQ_ORACLE_MANUAL_CONTRACT_PASS');
 ROLLBACK;
END;
/
