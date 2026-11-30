-- Oracle 19c, manual-only, NOT executed. Run ONCE in fresh disposable schema.
-- Requires table quota, CREATE TABLE/PROCEDURE; DDL implicitly commits.
-- Never run the intentional commit negative control in production.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_rt_invoice(id NUMBER(19,0) PRIMARY KEY,
 tenant_id NUMBER(19,0) NOT NULL,amount NUMBER(12,2) NOT NULL CHECK(amount>=0));
INSERT ALL INTO vm116_rt_invoice VALUES(1,10,5) INTO vm116_rt_invoice VALUES(2,10,10)
 INTO vm116_rt_invoice VALUES(3,20,100) INTO vm116_rt_invoice VALUES(4,30,7)
 SELECT 1 FROM dual;
CREATE TABLE vm116_rt_commit_marker(id NUMBER(10) PRIMARY KEY);
COMMIT;

CREATE OR REPLACE PACKAGE vm116_rt_pkg AUTHID CURRENT_USER AS
 FUNCTION count_rows(p_tenant IN NUMBER) RETURN NUMBER;
 PROCEDURE summary(p_tenant IN NUMBER,p_total IN OUT NUMBER,p_count OUT NUMBER);
 PROCEDURE open_rows(p_tenant IN NUMBER,p_rows OUT SYS_REFCURSOR);
 PROCEDURE adjust(p_tenant IN NUMBER,p_id IN NUMBER,p_delta IN NUMBER);
 -- Intentional state demonstration only, not a recommended stateful service API.
 PROCEDURE reset_state;
 FUNCTION next_call RETURN NUMBER;
END vm116_rt_pkg;
/
CREATE OR REPLACE PACKAGE BODY vm116_rt_pkg AS
 g_calls NUMBER:=0;
 FUNCTION count_rows(p_tenant IN NUMBER) RETURN NUMBER IS n NUMBER;
 BEGIN
  SELECT COUNT(*) INTO n FROM vm116_rt_invoice WHERE tenant_id=p_tenant;
  RETURN n;
 END;
 PROCEDURE summary(p_tenant IN NUMBER,p_total IN OUT NUMBER,p_count OUT NUMBER) IS n NUMBER;
 BEGIN
  SELECT NVL(SUM(amount),0),COUNT(*) INTO n,p_count FROM vm116_rt_invoice WHERE tenant_id=p_tenant;
  p_total:=p_total+n;
 END;
 PROCEDURE open_rows(p_tenant IN NUMBER,p_rows OUT SYS_REFCURSOR) IS
 BEGIN
  OPEN p_rows FOR SELECT id,amount FROM vm116_rt_invoice WHERE tenant_id=p_tenant ORDER BY id;
 END;
 PROCEDURE adjust(p_tenant IN NUMBER,p_id IN NUMBER,p_delta IN NUMBER) IS
 BEGIN
  UPDATE vm116_rt_invoice SET amount=amount+p_delta WHERE tenant_id=p_tenant AND id=p_id;
  IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20901,'Missing invoice'); END IF;
 END;
 PROCEDURE reset_state IS BEGIN g_calls:=0; END;
 FUNCTION next_call RETURN NUMBER IS BEGIN g_calls:=g_calls+1; RETURN g_calls; END;
END vm116_rt_pkg;
/

-- Separately named unsafe routine: ordinary COMMIT commits caller work too.
CREATE OR REPLACE PROCEDURE vm116_rt_unsafe_commit(p_id IN NUMBER) AUTHID CURRENT_USER AS
BEGIN
 INSERT INTO vm116_rt_commit_marker VALUES(p_id);
 COMMIT;
END;
/

DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM user_errors
 WHERE name IN ('VM116_RT_PKG','VM116_RT_UNSAFE_COMMIT') AND attribute='ERROR';
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20902,'Routine compilation failed; inspect USER_ERRORS'); END IF;
END;
/

PROMPT Function, IN OUT and OUT, and cursor assertions.
DECLARE
 n NUMBER; total NUMBER:=2.5; row_id NUMBER; amt NUMBER; rows_seen NUMBER:=0;
 cur SYS_REFCURSOR;
BEGIN
 SELECT vm116_rt_pkg.count_rows(10) INTO n FROM dual;
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20903,'Count mismatch'); END IF;
 vm116_rt_pkg.summary(10,total,n);
 IF total<>17.5 OR n<>2 THEN RAISE_APPLICATION_ERROR(-20904,'Summary mismatch'); END IF;
 total:=2.5; vm116_rt_pkg.summary(999,total,n);
 IF total<>2.5 OR n<>0 THEN RAISE_APPLICATION_ERROR(-20905,'Empty summary mismatch'); END IF;
 vm116_rt_pkg.open_rows(10,cur);
 LOOP
  FETCH cur INTO row_id,amt;
  EXIT WHEN cur%NOTFOUND;
  rows_seen:=rows_seen+1;
  IF row_id<>rows_seen OR amt<>rows_seen*5 THEN
   RAISE_APPLICATION_ERROR(-20906,'Cursor row mismatch');
  END IF;
 END LOOP;
 CLOSE cur;
 IF rows_seen<>2 THEN RAISE_APPLICATION_ERROR(-20907,'Cursor count mismatch'); END IF;
EXCEPTION WHEN OTHERS THEN
 IF cur%ISOPEN THEN CLOSE cur; END IF;
 RAISE;
END;
/

PROMPT Transaction-neutral package procedure participates in caller rollback.
DECLARE n NUMBER;
BEGIN
 vm116_rt_pkg.adjust(30,4,2);
 SELECT amount INTO n FROM vm116_rt_invoice WHERE id=4;
 IF n<>9 THEN RAISE_APPLICATION_ERROR(-20908,'Pending adjustment mismatch'); END IF;
END;
/
ROLLBACK;
DECLARE n NUMBER;
BEGIN
 SELECT amount INTO n FROM vm116_rt_invoice WHERE id=4;
 IF n<>7 THEN RAISE_APPLICATION_ERROR(-20909,'Rollback mismatch'); END IF;
END;
/

PROMPT Package variable state is session state, not transaction state.
DECLARE n NUMBER;
BEGIN
 vm116_rt_pkg.reset_state; n:=vm116_rt_pkg.next_call;
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20910,'State init mismatch'); END IF;
END;
/
ROLLBACK;
DECLARE n NUMBER;
BEGIN
 n:=vm116_rt_pkg.next_call;
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20911,'Package state mismatch'); END IF;
 vm116_rt_pkg.reset_state;
END;
/
ROLLBACK;

PROMPT Negative control: COMMIT inside ordinary PL/SQL procedure also commits preceding caller DML.
INSERT INTO vm116_rt_commit_marker VALUES(10);
EXEC vm116_rt_unsafe_commit(20)
ROLLBACK;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_rt_commit_marker WHERE id IN (10,20);
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20912,'Expected committed caller work'); END IF;
END;
/
SELECT * FROM vm116_rt_commit_marker ORDER BY id;
PROMPT Expected rows 10 and 20 despite caller rollback. Oracle results not yet observed.
-- After inspection in disposable schema: DROP PACKAGE vm116_rt_pkg;
-- DROP PROCEDURE vm116_rt_unsafe_commit; DROP TABLE vm116_rt_invoice; DROP TABLE vm116_rt_commit_marker;
