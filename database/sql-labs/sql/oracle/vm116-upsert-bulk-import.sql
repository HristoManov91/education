-- Oracle 19c MANUAL-ONLY. Fresh disposable schema; DDL implicitly commits.
-- No global settings, direct path, NOLOGGING, grants or production data.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_bulk_state(tenant_id NUMBER(10) NOT NULL,ref VARCHAR2(80) NOT NULL,
 revision NUMBER(19,0) NOT NULL,amount NUMBER(10) NOT NULL CHECK(amount>=0),
 PRIMARY KEY(tenant_id,ref));
CREATE TABLE vm116_bulk_stage(line_no NUMBER(10) PRIMARY KEY,ref VARCHAR2(80) NOT NULL,
 revision NUMBER(19,0) NOT NULL CHECK(revision>0),amount NUMBER(10) NOT NULL CHECK(amount>=0));
CREATE TABLE vm116_bulk_owner(tenant_id NUMBER(10) PRIMARY KEY);
CREATE TABLE vm116_bulk_race(id NUMBER(10) PRIMARY KEY,value NUMBER(10) NOT NULL);
CREATE TABLE vm116_bulk_forall(id NUMBER(10) PRIMARY KEY,amount NUMBER(10) NOT NULL CHECK(amount>=0));
INSERT ALL INTO vm116_bulk_state VALUES(50,'A',3,30)
 INTO vm116_bulk_state VALUES(50,'B',1,10)
 INTO vm116_bulk_state VALUES(60,'A',9,90) SELECT 1 FROM dual;
INSERT ALL INTO vm116_bulk_stage VALUES(1,'A',2,20)
 INTO vm116_bulk_stage VALUES(2,'B',2,20)
 INTO vm116_bulk_stage VALUES(3,'B',3,30)
 INTO vm116_bulk_stage VALUES(4,'B',3,30)
 INTO vm116_bulk_stage VALUES(5,'C',1,5) SELECT 1 FROM dual;
INSERT INTO vm116_bulk_owner VALUES(50);
COMMIT;

-- A single bounded teaching chunk. Production staging must isolate job/tenant.
-- Owner lock protocol must be obeyed by all writers of target state for this precheck.
DECLARE n NUMBER; owner_id NUMBER; changed NUMBER;
 PROCEDURE apply_stage(affected OUT NUMBER) IS
 BEGIN
  SELECT tenant_id INTO owner_id FROM vm116_bulk_owner WHERE tenant_id=50 FOR UPDATE;
  SELECT COUNT(*) INTO n FROM (SELECT ref,revision FROM vm116_bulk_stage
    GROUP BY ref,revision HAVING COUNT(DISTINCT amount)>1);
  IF n<>0 THEN RAISE_APPLICATION_ERROR(-20901,'Conflicting input revision'); END IF;
  SELECT COUNT(*) INTO n FROM vm116_bulk_stage s JOIN vm116_bulk_state t
    ON t.tenant_id=50 AND t.ref=s.ref AND t.revision=s.revision WHERE t.amount<>s.amount;
  IF n<>0 THEN RAISE_APPLICATION_ERROR(-20902,'Target revision conflict'); END IF;
  MERGE INTO vm116_bulk_state t USING (
    SELECT 50 tenant_id,ref,revision,amount FROM (
      SELECT ref,revision,amount,ROW_NUMBER() OVER(PARTITION BY ref ORDER BY revision DESC,line_no DESC) rn
      FROM vm116_bulk_stage
    ) WHERE rn=1
  ) s ON(t.tenant_id=s.tenant_id AND t.ref=s.ref)
  WHEN MATCHED THEN UPDATE SET t.revision=s.revision,t.amount=s.amount
    WHERE t.revision<s.revision
  WHEN NOT MATCHED THEN INSERT(tenant_id,ref,revision,amount)
    VALUES(s.tenant_id,s.ref,s.revision,s.amount);
  affected:=SQL%ROWCOUNT;
 END;
BEGIN
 apply_stage(changed);
 IF changed<>2 THEN RAISE_APPLICATION_ERROR(-20903,'Expected two changed rows'); END IF;
 apply_stage(changed);
 IF changed<>0 THEN RAISE_APPLICATION_ERROR(-20904,'Expected replay no changes'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_bulk_state WHERE
 (tenant_id=50 AND ref='A' AND revision=3 AND amount=30) OR
 (tenant_id=50 AND ref='B' AND revision=3 AND amount=30) OR
 (tenant_id=50 AND ref='C' AND revision=1 AND amount=5) OR
 (tenant_id=60 AND ref='A' AND revision=9 AND amount=90);
 IF n<>4 THEN RAISE_APPLICATION_ERROR(-20905,'Unexpected target state'); END IF;
END;
/
COMMIT;

-- Negative control for duplicate input at the same revision. Explicitly reject before MERGE.
INSERT INTO vm116_bulk_stage VALUES(6,'B',3,31);
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM (SELECT ref,revision FROM vm116_bulk_stage
 GROUP BY ref,revision HAVING COUNT(DISTINCT amount)>1);
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20906,'Duplicate validation mismatch'); END IF;
END;
/
ROLLBACK;

-- Oracle 19c PL/SQL array DML: SAVE EXCEPTIONS continues other iterations.
-- A caught ORA-24381 is not a successful all-or-nothing import.
DECLARE
 ids SYS.ODCINUMBERLIST:=SYS.ODCINUMBERLIST(1,1,2);
 amounts SYS.ODCINUMBERLIST:=SYS.ODCINUMBERLIST(10,11,20);
 dml_errors EXCEPTION;
 PRAGMA EXCEPTION_INIT(dml_errors,-24381);
 n NUMBER;
BEGIN
 BEGIN
  FORALL i IN 1..ids.COUNT SAVE EXCEPTIONS
   INSERT INTO vm116_bulk_forall VALUES(ids(i),amounts(i));
  RAISE_APPLICATION_ERROR(-20907,'Expected bulk exception');
 EXCEPTION WHEN dml_errors THEN
  IF SQL%BULK_EXCEPTIONS.COUNT<>1 OR SQL%BULK_EXCEPTIONS(1).ERROR_INDEX<>2
   OR SQL%BULK_EXCEPTIONS(1).ERROR_CODE<>1 THEN
   RAISE_APPLICATION_ERROR(-20908,'Unexpected bulk error metadata');
  END IF;
 END;
 SELECT COUNT(*) INTO n FROM vm116_bulk_forall;
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20909,'Expected two pending successful inserts'); END IF;
END;
/
ROLLBACK;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_bulk_forall;
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20910,'Whole batch rollback mismatch'); END IF;
END;
/

PROMPT Expected assertions only. Oracle not executed here.
PROMPT Follow two-session exercises for competing MERGE into absent unique key.
-- Stage and target are ordinary teaching tables; clean up only in disposable schema.
