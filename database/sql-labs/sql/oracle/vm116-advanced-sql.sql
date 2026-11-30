-- VM-20 extension / #116. Oracle Database 19c, SQL*Plus/SQLcl.
-- MANUAL ONLY, not executed in CI or validated on Oracle.
-- Run once in a fresh disposable schema. Do not use production/shared schema.
-- DDL commits implicitly; do not run inside any business transaction.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_parent(id NUMBER PRIMARY KEY);
CREATE TABLE vm116_event(id NUMBER PRIMARY KEY, parent_id NUMBER NOT NULL REFERENCES vm116_parent(id), occurred NUMBER NOT NULL);
CREATE INDEX vm116_event_idx ON vm116_event(parent_id,occurred DESC,id DESC);
INSERT INTO vm116_parent VALUES(1);
INSERT INTO vm116_parent VALUES(2);
INSERT INTO vm116_parent VALUES(3);
INSERT INTO vm116_event VALUES(11,1,100);
INSERT INTO vm116_event VALUES(12,1,100);
INSERT INTO vm116_event VALUES(13,1,90);
INSERT INTO vm116_event VALUES(21,2,80);
COMMIT;

-- Expected (1,12), (1,11), (2,21), (3,NULL); CROSS APPLY drops 3.
SELECT p.id AS parent_id,e.id AS event_id
FROM vm116_parent p OUTER APPLY (
    SELECT id,occurred FROM vm116_event WHERE parent_id=p.id
    ORDER BY occurred DESC,id DESC FETCH FIRST 2 ROWS ONLY
) e
ORDER BY p.id,e.occurred DESC NULLS LAST,e.id DESC NULLS LAST;

-- Verify window parity for above fixture via symmetric MINUS.
DECLARE
  mismatches NUMBER;
BEGIN
  WITH lateral_rows AS (
    SELECT p.id AS parent_id,e.id AS event_id FROM vm116_parent p
    OUTER APPLY (SELECT id,occurred FROM vm116_event WHERE parent_id=p.id
      ORDER BY occurred DESC,id DESC FETCH FIRST 2 ROWS ONLY) e
  ), window_rows AS (
    SELECT p.id AS parent_id,e.id AS event_id FROM vm116_parent p
    LEFT JOIN (SELECT id,parent_id,ROW_NUMBER() OVER(PARTITION BY parent_id
      ORDER BY occurred DESC,id DESC) rn FROM vm116_event) e
      ON p.id=e.parent_id AND e.rn<=2
  )
  SELECT (SELECT COUNT(*) FROM (SELECT * FROM lateral_rows MINUS SELECT * FROM window_rows))
       + (SELECT COUNT(*) FROM (SELECT * FROM window_rows MINUS SELECT * FROM lateral_rows))
  INTO mismatches FROM dual;
  IF mismatches<>0 THEN RAISE_APPLICATION_ERROR(-20001,'LATERAL/window mismatch'); END IF;
END;
/

-- Oracle SQL19c uses CASE rather than direct projection of Boolean predicates.
-- Expected true=1; unknown=NULL; ALL over empty set=1.
SELECT CASE WHEN 5 > ANY (SELECT 3 FROM dual UNION ALL SELECT 7 FROM dual) THEN 1 ELSE 0 END AS any_true,
       CASE WHEN 5 = ANY (SELECT 7 FROM dual UNION ALL SELECT CAST(NULL AS NUMBER) FROM dual) THEN 1
            WHEN NOT(5 = ANY (SELECT 7 FROM dual UNION ALL SELECT CAST(NULL AS NUMBER) FROM dual)) THEN 0
            ELSE NULL END AS any_unknown,
       CASE WHEN 5 > ALL (SELECT 1 FROM dual WHERE 1=0) THEN 1 ELSE 0 END AS all_empty
FROM dual;

DECLARE
  c NUMBER; d NUMBER; p NUMBER;
BEGIN
  SELECT PERCENTILE_CONT(0.5) WITHIN GROUP(ORDER BY ms),
         PERCENTILE_DISC(0.5) WITHIN GROUP(ORDER BY ms),
         PERCENTILE_CONT(0.75) WITHIN GROUP(ORDER BY ms)
  INTO c,d,p
  FROM (SELECT 10 ms FROM dual UNION ALL SELECT 20 FROM dual UNION ALL
        SELECT 30 FROM dual UNION ALL SELECT 40 FROM dual UNION ALL SELECT CAST(NULL AS NUMBER) FROM dual);
  IF c IS NULL OR d IS NULL OR p IS NULL OR c<>25 OR d<>20 OR p<>32.5 THEN
    RAISE_APPLICATION_ERROR(-20002,'Unexpected percentile values; check exact mode');
  END IF;
END;
/

CREATE TABLE vm116_metric(service VARCHAR2(10), metric VARCHAR2(10), amount NUMBER,
    PRIMARY KEY(service,metric));
INSERT INTO vm116_metric VALUES('A','ok',12);
INSERT INTO vm116_metric VALUES('A','failed',2);
INSERT INTO vm116_metric VALUES('B','ok',7);
COMMIT;
-- Expected A,12,2 and B,7,NULL.
SELECT service,ok,failed FROM (SELECT service,metric,amount FROM vm116_metric)
PIVOT(MAX(amount) FOR metric IN ('ok' AS ok,'failed' AS failed)) ORDER BY service;

CREATE TABLE vm116_account(id NUMBER PRIMARY KEY, email VARCHAR2(200) NOT NULL,
    active NUMBER NOT NULL CHECK(active IN (0,1)));
CREATE UNIQUE INDEX vm116_active_email ON vm116_account
    (CASE WHEN active=1 THEN LOWER(email) ELSE NULL END);
INSERT INTO vm116_account VALUES(1,'Alice@example.test',1);
INSERT INTO vm116_account VALUES(2,'ALICE@example.test',0);
INSERT INTO vm116_account VALUES(3,'ALICE@example.test',0);
COMMIT;
-- Inactive duplicates allowed; active duplicate must violate unique index.
BEGIN
  BEGIN
    INSERT INTO vm116_account VALUES(4,'alice@example.test',1);
    RAISE_APPLICATION_ERROR(-20003,'Expected duplicate active email rejection');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
END;
/
ROLLBACK;

CREATE TABLE vm116_audit_item(id NUMBER PRIMARY KEY, amount NUMBER NOT NULL);
CREATE TABLE vm116_audit_log(seq NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  operation VARCHAR2(10), before_value NUMBER, after_value NUMBER);
CREATE OR REPLACE TRIGGER vm116_capture
AFTER INSERT OR UPDATE OR DELETE ON vm116_audit_item FOR EACH ROW
BEGIN
  IF INSERTING THEN
    INSERT INTO vm116_audit_log(operation,before_value,after_value) VALUES('INSERT',NULL,:NEW.amount);
  ELSIF UPDATING THEN
    INSERT INTO vm116_audit_log(operation,before_value,after_value) VALUES('UPDATE',:OLD.amount,:NEW.amount);
  ELSE
    INSERT INTO vm116_audit_log(operation,before_value,after_value) VALUES('DELETE',:OLD.amount,NULL);
  END IF;
END;
/
INSERT INTO vm116_audit_item VALUES(1,10);
UPDATE vm116_audit_item SET amount=20 WHERE id=1;
COMMIT;
UPDATE vm116_audit_item SET amount=30 WHERE id=1;
ROLLBACK;
DELETE FROM vm116_audit_item WHERE id=1;
COMMIT;
DECLARE
  n NUMBER; bad NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_audit_log;
  SELECT COUNT(*) INTO bad FROM vm116_audit_log WHERE before_value=30 OR after_value=30;
  IF n<>3 OR bad<>0 THEN RAISE_APPLICATION_ERROR(-20004,'Audit rollback mismatch'); END IF;
END;
/
-- Expected INSERT NULL/10, UPDATE 10/20, DELETE 20/NULL; identity gaps permitted.
SELECT operation,before_value,after_value FROM vm116_audit_log ORDER BY seq;

PROMPT Manual assertions completed if no SQL error. Review displayed result sets and record version.
-- Leave fixtures for review. Drop only these test objects or dispose of test schema after review.
