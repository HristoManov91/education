-- Oracle 19c / SQL*Plus or SQLcl. MANUAL ONLY, not executed.
-- Fresh disposable schema. DDL commits. No production data.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE SEQUENCE vm116_order_seq START WITH 1 INCREMENT BY 1 CACHE 20 NOORDER;
CREATE TABLE vm116_order(id NUMBER PRIMARY KEY, created_at TIMESTAMP NOT NULL);
DECLARE first_id NUMBER; later_id NUMBER;
BEGIN
  SELECT vm116_order_seq.NEXTVAL INTO first_id FROM dual;
  INSERT INTO vm116_order VALUES(first_id,TIMESTAMP '2026-01-01 10:00:00');
  ROLLBACK;
  SELECT vm116_order_seq.NEXTVAL INTO later_id FROM dual;
  IF later_id<=first_id THEN RAISE_APPLICATION_ERROR(-20301,'Sequence unexpectedly reused value'); END IF;
  INSERT INTO vm116_order VALUES(later_id,TIMESTAMP '2026-01-01 10:00:00');
  COMMIT;
END;
/
INSERT INTO vm116_order VALUES(vm116_order_seq.NEXTVAL,TIMESTAMP '2026-01-01 10:00:00');
INSERT INTO vm116_order VALUES(vm116_order_seq.NEXTVAL,TIMESTAMP '2026-01-02 10:00:00');
COMMIT;
-- Stable top-N ordering, compare with legacy ROWNUM applied outside ordered query.
SELECT id,created_at FROM vm116_order ORDER BY created_at DESC,id DESC FETCH FIRST 2 ROWS ONLY;
SELECT id,created_at FROM (SELECT id,created_at FROM vm116_order ORDER BY created_at DESC,id DESC)
WHERE ROWNUM<=2 ORDER BY created_at DESC,id DESC;

CREATE OR REPLACE PROCEDURE vm116_find_orders(
    p_min_id IN NUMBER, p_rows OUT SYS_REFCURSOR) AS
BEGIN
  OPEN p_rows FOR SELECT id FROM vm116_order WHERE id>=p_min_id ORDER BY id;
END;
/
-- SQL*Plus/SQLcl output; the same procedure can be called via CallableStatement.
VARIABLE results REFCURSOR
EXEC vm116_find_orders(1,:results)
PRINT results
ROLLBACK;
PROMPT Review actual results and record driver/database version if testing Java separately.
