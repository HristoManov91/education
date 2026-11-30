-- Oracle 19c / SQL*Plus or SQLcl. MANUAL ONLY, not executed.
-- Fresh disposable schema; no application data. DDL implicitly commits.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_tx_demo(id NUMBER PRIMARY KEY, quantity NUMBER NOT NULL CHECK(quantity>=0));
INSERT INTO vm116_tx_demo VALUES(1,10);
COMMIT;

-- Failed ordinary DML statement is rolled back; previous successful work remains.
DECLARE
  q NUMBER;
BEGIN
  UPDATE vm116_tx_demo SET quantity=11 WHERE id=1;
  BEGIN
    INSERT INTO vm116_tx_demo VALUES(1,99);
    RAISE_APPLICATION_ERROR(-20101,'Expected duplicate key error');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN
    DBMS_OUTPUT.PUT_LINE('Expected ORA-00001');
  END;
  SELECT quantity INTO q FROM vm116_tx_demo WHERE id=1;
  IF q<>11 THEN RAISE_APPLICATION_ERROR(-20102,'Earlier update disappeared'); END IF;
END;
/
ROLLBACK;
DECLARE q NUMBER;
BEGIN
  SELECT quantity INTO q FROM vm116_tx_demo WHERE id=1;
  IF q<>10 THEN RAISE_APPLICATION_ERROR(-20103,'Whole rollback failed'); END IF;
END;
/

UPDATE vm116_tx_demo SET quantity=12 WHERE id=1;
SAVEPOINT optional_work;
UPDATE vm116_tx_demo SET quantity=13 WHERE id=1;
ROLLBACK TO optional_work;
DECLARE q NUMBER;
BEGIN
  SELECT quantity INTO q FROM vm116_tx_demo WHERE id=1;
  IF q<>12 THEN RAISE_APPLICATION_ERROR(-20104,'Savepoint mismatch'); END IF;
END;
/
ROLLBACK;

-- DDL commits earlier DML even if the caller subsequently rolls back.
UPDATE vm116_tx_demo SET quantity=14 WHERE id=1;
CREATE TABLE vm116_tx_ddl_marker(id NUMBER);
ROLLBACK;
DECLARE q NUMBER;
BEGIN
  SELECT quantity INTO q FROM vm116_tx_demo WHERE id=1;
  IF q<>14 THEN RAISE_APPLICATION_ERROR(-20105,'Expected implicit DDL commit'); END IF;
END;
/

-- Valid syntax but duplicate object: implicit pre-DDL commit still occurs.
UPDATE vm116_tx_demo SET quantity=15 WHERE id=1;
BEGIN
  BEGIN
    EXECUTE IMMEDIATE 'CREATE TABLE vm116_tx_ddl_marker(id NUMBER)';
    RAISE_APPLICATION_ERROR(-20106,'Expected ORA-00955');
  EXCEPTION WHEN OTHERS THEN
    IF SQLCODE<>-955 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;
DECLARE q NUMBER;
BEGIN
  SELECT quantity INTO q FROM vm116_tx_demo WHERE id=1;
  IF q<>15 THEN RAISE_APPLICATION_ERROR(-20107,'Expected pre-DDL commit'); END IF;
END;
/
UPDATE vm116_tx_demo SET quantity=10 WHERE id=1;
COMMIT;

PROMPT Manual assertions completed if no SQL error. Record Oracle version and output.
-- Fixtures intentionally remain for inspection; dispose of the isolated schema.
