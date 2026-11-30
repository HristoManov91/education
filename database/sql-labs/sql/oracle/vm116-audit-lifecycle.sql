-- Oracle 19c, manual-only, not executed. Fresh disposable schema.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
CREATE TABLE vm116_audit_doc(id NUMBER PRIMARY KEY,title VARCHAR2(100) NOT NULL);
CREATE TABLE vm116_audit_history(id NUMBER NOT NULL,old_title VARCHAR2(100),
 new_title VARCHAR2(100),actor VARCHAR2(128) NOT NULL,changed_at TIMESTAMP WITH TIME ZONE NOT NULL);
CREATE OR REPLACE TRIGGER vm116_audit_doc_tr
AFTER UPDATE ON vm116_audit_doc FOR EACH ROW
BEGIN
 INSERT INTO vm116_audit_history VALUES(:NEW.id,:OLD.title,:NEW.title,
 SYS_CONTEXT('USERENV','SESSION_USER'),SYSTIMESTAMP);
END;
/
INSERT INTO vm116_audit_doc VALUES(1,'initial');
COMMIT;
UPDATE vm116_audit_doc SET title='rolled back' WHERE id=1;
ROLLBACK;
DECLARE n NUMBER; v VARCHAR2(100);
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_audit_history;
 SELECT title INTO v FROM vm116_audit_doc WHERE id=1;
 IF n<>0 OR v<>'initial' THEN RAISE_APPLICATION_ERROR(-20901,'Rollback mismatch'); END IF;
END;
/
UPDATE vm116_audit_doc SET title='committed' WHERE id=1;
COMMIT;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_audit_history WHERE id=1 AND old_title='initial' AND new_title='committed'
 AND actor=SYS_CONTEXT('USERENV','SESSION_USER');
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20902,'Audit mismatch'); END IF;
END;
/
PROMPT Observe database session identity, not authenticated application actor.
SELECT * FROM vm116_audit_history;
ROLLBACK;
