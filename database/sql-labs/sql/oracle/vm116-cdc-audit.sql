-- Oracle19c MANUAL-ONLY. Fresh disposable schema. DDL implicitly commits.
-- Does NOT change database logging mode, supplemental logging, archive retention,
-- grants, connector offsets or production settings. See VM-27 runbook for DBA-only mining.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_cdc_item(id NUMBER(10) PRIMARY KEY, value NUMBER(10) NOT NULL);
CREATE TABLE vm116_cdc_audit(
 audit_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 item_id NUMBER(10) NOT NULL, operation VARCHAR2(10) NOT NULL,
 old_value NUMBER(10), new_value NUMBER(10),
 db_actor VARCHAR2(128) NOT NULL, claimed_actor VARCHAR2(64),
 observed_at TIMESTAMP WITH TIME ZONE NOT NULL);
CREATE TABLE vm116_cdc_order(id NUMBER(10) PRIMARY KEY, status VARCHAR2(20) NOT NULL);
CREATE TABLE vm116_cdc_outbox(event_id VARCHAR2(64) PRIMARY KEY,
 aggregate_id NUMBER(10) NOT NULL, payload CLOB NOT NULL CHECK(payload IS JSON));

CREATE OR REPLACE TRIGGER vm116_cdc_audit_trg
 AFTER INSERT OR UPDATE OR DELETE ON vm116_cdc_item FOR EACH ROW
DECLARE op VARCHAR2(10);
BEGIN
 IF INSERTING THEN op:='INSERT';
 ELSIF UPDATING THEN op:='UPDATE';
 ELSE op:='DELETE'; END IF;
 INSERT INTO vm116_cdc_audit(item_id,operation,old_value,new_value,db_actor,claimed_actor,observed_at)
 VALUES(COALESCE(:NEW.id,:OLD.id),op,:OLD.value,:NEW.value,
 SYS_CONTEXT('USERENV','SESSION_USER'),SYS_CONTEXT('USERENV','CLIENT_IDENTIFIER'),SYSTIMESTAMP);
END;
/
SHOW ERRORS TRIGGER vm116_cdc_audit_trg

-- CLIENT_IDENTIFIER is a session label supplied by the app, not authenticated user proof.
-- Clear in success AND failure paths before a pooled physical connection is reused.
BEGIN DBMS_SESSION.SET_IDENTIFIER('alice'); END;
/
INSERT ALL INTO vm116_cdc_item VALUES(1,10) INTO vm116_cdc_item VALUES(2,20) SELECT 1 FROM dual;
UPDATE vm116_cdc_item SET value=value+1;
UPDATE vm116_cdc_item SET value=value+1;
COMMIT;
-- In contrast to PostgreSQL SET LOCAL, COMMIT/ROLLBACK does not clear Oracle client identifier.
DECLARE v VARCHAR2(64);
BEGIN
 v:=SYS_CONTEXT('USERENV','CLIENT_IDENTIFIER');
 IF v IS NULL OR v<>'alice' THEN RAISE_APPLICATION_ERROR(-20901,'Session label unexpectedly reset'); END IF;
 DBMS_SESSION.CLEAR_IDENTIFIER;
END;
/
DELETE FROM vm116_cdc_item WHERE id=2;
COMMIT;
BEGIN DBMS_SESSION.SET_IDENTIFIER('rolled_back_actor'); END;
/
UPDATE vm116_cdc_item SET value=99 WHERE id=1;
ROLLBACK;
BEGIN DBMS_SESSION.CLEAR_IDENTIFIER; END;
/

INSERT INTO vm116_cdc_order VALUES(1,'APPROVED');
INSERT INTO vm116_cdc_outbox VALUES('event-1',1,'{"type":"OrderApproved","version":1}');
COMMIT;
INSERT INTO vm116_cdc_order VALUES(2,'APPROVED');
INSERT INTO vm116_cdc_outbox VALUES('event-rollback',2,'{"type":"OrderApproved","version":1}');
ROLLBACK;

DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_cdc_audit;
 IF n<>7 THEN RAISE_APPLICATION_ERROR(-20902,'Audit count'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_audit WHERE claimed_actor='alice';
 IF n<>6 THEN RAISE_APPLICATION_ERROR(-20903,'Actor count'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_audit WHERE operation='DELETE'
 AND claimed_actor IS NULL AND old_value=22 AND new_value IS NULL;
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20904,'Delete image / actor cleanup'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_audit WHERE claimed_actor='rolled_back_actor' OR new_value=99;
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20905,'Rolled back audit survived'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_item WHERE id=1 AND value=12;
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20906,'Item state'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_order WHERE id=1 AND status='APPROVED';
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20907,'Committed order'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_outbox WHERE event_id='event-1' AND aggregate_id=1;
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20908,'Committed event'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_order WHERE id=2;
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20909,'Rolled back order'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_cdc_outbox WHERE event_id='event-rollback';
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20910,'Rolled back event'); END IF;
END;
/
ROLLBACK;
PROMPT Expected audit and outbox assertions only; Oracle not executed here.
PROMPT For mining, record a fresh approved SCN range and repeat synthetic DML.
PROMPT Do not automatically delete the audit/outbox tables or alter the database.
