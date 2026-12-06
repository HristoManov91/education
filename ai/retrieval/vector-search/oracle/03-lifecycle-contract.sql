WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON
-- Single-session stale and duplicate CAS negative controls; two-session race manual.
DECLARE n NUMBER;
BEGIN
 UPDATE vs_hotel SET revision=revision+1,content_hash=RPAD('b',64,'b'),
 desired_model='fixture-v2',status='PENDING',embedding=NULL,embedded_revision=NULL,embedded_model=NULL,embedded_hash=NULL
 WHERE tenant_id='tenant-a' AND id=9;
 UPDATE vs_hotel SET embedding=TO_VECTOR('[1,0,0]',3,FLOAT32),status='READY',embedded_revision=revision,
 embedded_model=desired_model,embedded_hash=content_hash
 WHERE tenant_id='tenant-a' AND id=9 AND revision=1 AND desired_model='fixture-v1' AND content_hash=RPAD('a',64,'a') AND status='PENDING';
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20002,'stale publication'); END IF;
 UPDATE vs_hotel SET embedding=TO_VECTOR('[1,0,0]',3,FLOAT32),status='READY',embedded_revision=revision,
 embedded_model=desired_model,embedded_hash=content_hash
 WHERE tenant_id='tenant-a' AND id=9 AND revision=2 AND desired_model='fixture-v2' AND content_hash=RPAD('b',64,'b') AND status='PENDING';
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20003,'fresh publication'); END IF;
 UPDATE vs_hotel SET status='READY' WHERE tenant_id='tenant-a' AND id=9 AND revision=2 AND status='PENDING';
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20004,'duplicate publication'); END IF;
 DBMS_OUTPUT.PUT_LINE('VS_ORACLE_CAS_PASS');
 ROLLBACK;
END;
/
