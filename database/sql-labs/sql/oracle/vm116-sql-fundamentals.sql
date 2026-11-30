-- Oracle 19c / SQL*Plus or SQLcl, MANUAL ONLY, not executed.
-- Fresh disposable schema; objects intentionally left for inspection.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

DECLARE n NUMBER;
BEGIN
  SELECT CASE WHEN CAST('' AS VARCHAR2(10)) IS NULL THEN 1 ELSE 0 END INTO n FROM dual;
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20201,'Expected empty string to be NULL'); END IF;
END;
/

CREATE TABLE vm116_key_demo(tenant NUMBER, external_id VARCHAR2(30),
  CONSTRAINT vm116_composite_uk UNIQUE(tenant,external_id));
INSERT INTO vm116_key_demo VALUES(NULL,NULL);
INSERT INTO vm116_key_demo VALUES(NULL,NULL);
INSERT INTO vm116_key_demo VALUES(1,NULL);
BEGIN
  BEGIN
    INSERT INTO vm116_key_demo VALUES(1,NULL);
    RAISE_APPLICATION_ERROR(-20202,'Expected duplicate partly-null key');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
END;
/
COMMIT;

CREATE TABLE vm116_defer_parent(id NUMBER PRIMARY KEY);
CREATE TABLE vm116_defer_child(id NUMBER PRIMARY KEY,parent_id NUMBER NOT NULL,
  CONSTRAINT vm116_defer_fk FOREIGN KEY(parent_id) REFERENCES vm116_defer_parent(id)
    DEFERRABLE INITIALLY IMMEDIATE);
SET CONSTRAINTS vm116_defer_fk DEFERRED;
INSERT INTO vm116_defer_child VALUES(1,9);
INSERT INTO vm116_defer_parent VALUES(9);
SET CONSTRAINTS vm116_defer_fk IMMEDIATE;
COMMIT;
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_defer_child c
  JOIN vm116_defer_parent p ON p.id=c.parent_id;
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20203,'Deferred FK mismatch'); END IF;
END;
/
-- Negative immediate FK; catch the exact expected error and no hidden commit.
BEGIN
  BEGIN
    INSERT INTO vm116_defer_child VALUES(2,999);
    RAISE_APPLICATION_ERROR(-20204,'Expected FK violation');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2291 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;

CREATE TABLE vm116_type_demo(id NUMBER PRIMARY KEY, day_value DATE,
  payload CLOB NOT NULL CHECK(payload IS JSON),
  flag NUMBER(1) NOT NULL CHECK(flag IN (0,1)));
INSERT INTO vm116_type_demo VALUES(1,TO_DATE('2026-01-15 13:45:00','YYYY-MM-DD HH24:MI:SS'),
  '{"risk":"HIGH","optional":null}',1);
COMMIT;
DECLARE n NUMBER; risk_value VARCHAR2(20);
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_type_demo
  WHERE day_value >= DATE '2026-01-15' AND day_value < DATE '2026-01-16'
    AND day_value <> DATE '2026-01-15';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20205,'Expected date with time'); END IF;
  SELECT JSON_VALUE(payload,'$.risk' RETURNING VARCHAR2(20) ERROR ON ERROR)
  INTO risk_value FROM vm116_type_demo WHERE id=1;
  IF risk_value IS NULL OR risk_value<>'HIGH' THEN RAISE_APPLICATION_ERROR(-20206,'JSON mismatch'); END IF;
  SELECT COUNT(*) INTO n FROM vm116_type_demo
  WHERE JSON_EXISTS(payload,'$.optional') AND NOT JSON_EXISTS(payload,'$.absent');
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20207,'Missing vs JSON null mismatch'); END IF;
END;
/
BEGIN
  BEGIN
    INSERT INTO vm116_type_demo VALUES(2,DATE '2026-01-15','not-json',1);
    RAISE_APPLICATION_ERROR(-20208,'Expected invalid JSON rejection');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2290 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;

PROMPT Manual assertions completed if no SQL error. Record Oracle 19c version and output.
