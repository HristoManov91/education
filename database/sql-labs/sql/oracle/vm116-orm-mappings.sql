-- VM-10/14/19/22/27, Oracle Database 19c, SQL*Plus/SQLcl.
-- MANUAL ONLY: not executed against Oracle. Fresh disposable schema.
-- DDL commits implicitly. Do not execute inside an application transaction.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

-- Shared PK/FK: independent parent, maximum one settings child.
CREATE TABLE vm116_orm_account(id NUMBER(19) PRIMARY KEY);
CREATE TABLE vm116_orm_settings(account_id NUMBER(19) PRIMARY KEY
    REFERENCES vm116_orm_account(id), language_code VARCHAR2(10 CHAR) NOT NULL);
INSERT INTO vm116_orm_account VALUES(101);
INSERT INTO vm116_orm_account VALUES(102);
INSERT INTO vm116_orm_settings VALUES(101,'bg');
COMMIT;
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_orm_account a
    LEFT JOIN vm116_orm_settings s ON s.account_id=a.id WHERE s.account_id IS NULL;
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20401,'Expected one parent without child'); END IF;
  BEGIN
    INSERT INTO vm116_orm_settings VALUES(101,'en');
    RAISE_APPLICATION_ERROR(-20402,'Expected duplicate child rejection');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
  BEGIN
    INSERT INTO vm116_orm_settings VALUES(999,'en');
    RAISE_APPLICATION_ERROR(-20403,'Expected missing parent rejection');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2291 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;

CREATE TABLE vm116_orm_team(id NUMBER(19) PRIMARY KEY);
CREATE TABLE vm116_orm_member(id NUMBER(19) PRIMARY KEY);
CREATE TABLE vm116_orm_membership(
    team_id NUMBER(19) REFERENCES vm116_orm_team(id),
    member_id NUMBER(19) REFERENCES vm116_orm_member(id),
    role_name VARCHAR2(20 CHAR) NOT NULL,
    PRIMARY KEY(team_id,member_id));
INSERT INTO vm116_orm_team VALUES(201);
INSERT INTO vm116_orm_member VALUES(202);
INSERT INTO vm116_orm_membership VALUES(201,202,'viewer');
UPDATE vm116_orm_membership SET role_name='editor' WHERE team_id=201 AND member_id=202;
COMMIT;
BEGIN
  BEGIN
    INSERT INTO vm116_orm_membership VALUES(201,202,'other');
    RAISE_APPLICATION_ERROR(-20404,'Expected duplicate pair rejection');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
END;
/
DELETE FROM vm116_orm_membership WHERE team_id=201 AND member_id=202;
COMMIT;
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_orm_team t CROSS JOIN vm116_orm_member m
  WHERE t.id=201 AND m.id=202;
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20405,'Link deletion must not delete parents'); END IF;
END;
/

-- Business key constraint: NOT NULL and UNIQUE remain separate from any ORM cache.
CREATE TABLE vm116_orm_catalog(id NUMBER(19) PRIMARY KEY,
  sku VARCHAR2(80 CHAR) NOT NULL UNIQUE);
INSERT INTO vm116_orm_catalog VALUES(1,'SKU-1');
COMMIT;
BEGIN
  BEGIN
    INSERT INTO vm116_orm_catalog VALUES(2,'SKU-1');
    RAISE_APPLICATION_ERROR(-20406,'Expected duplicate business key rejection');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
  BEGIN
    INSERT INTO vm116_orm_catalog VALUES(3,'');
    RAISE_APPLICATION_ERROR(-20407,'Expected empty string / NOT NULL rejection');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-1400 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;

-- Explicit DML only: illustrates the version contract, not Hibernate SQL generation.
CREATE TABLE vm116_orm_profile(id NUMBER(19) PRIMARY KEY, title VARCHAR2(100 CHAR) NOT NULL,
  large_payload VARCHAR2(2000 CHAR) NOT NULL, version_no NUMBER(19) NOT NULL);
INSERT INTO vm116_orm_profile VALUES(301,'old','untouched payload',0);
COMMIT;
DECLARE p VARCHAR2(2000); v NUMBER;
BEGIN
  UPDATE vm116_orm_profile SET title='winner',version_no=version_no+1
  WHERE id=301 AND version_no=0;
  IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20408,'Expected first update'); END IF;
  UPDATE vm116_orm_profile SET title='stale',version_no=version_no+1
  WHERE id=301 AND version_no=0;
  IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20409,'Stale update changed row'); END IF;
  SELECT large_payload,version_no INTO p,v FROM vm116_orm_profile WHERE id=301;
  IF p<>'untouched payload' OR v<>1 THEN
    RAISE_APPLICATION_ERROR(-20410,'Unexpected persisted state'); END IF;
END;
/
COMMIT;

-- Soft delete with unconditional UNIQUE: cannot reuse a retired code.
CREATE TABLE vm116_orm_asset(id NUMBER(19) PRIMARY KEY,
  asset_code VARCHAR2(80 CHAR) NOT NULL UNIQUE,
  deleted_flag NUMBER(1) DEFAULT 0 NOT NULL CHECK(deleted_flag IN (0,1)));
INSERT INTO vm116_orm_asset(id,asset_code) VALUES(401,'ASSET-401');
UPDATE vm116_orm_asset SET deleted_flag=1 WHERE id=401 AND deleted_flag=0;
COMMIT;
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_orm_asset WHERE id=401;
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20411,'Expected physical row'); END IF;
  SELECT COUNT(*) INTO n FROM vm116_orm_asset WHERE id=401 AND deleted_flag=0;
  IF n<>0 THEN RAISE_APPLICATION_ERROR(-20412,'Expected inactive row'); END IF;
  BEGIN
    INSERT INTO vm116_orm_asset(id,asset_code) VALUES(402,'ASSET-401');
    RAISE_APPLICATION_ERROR(-20413,'Unconditional UNIQUE must reject reuse');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
END;
/
ROLLBACK;

-- Separate alternative schema if domain explicitly allows active-only uniqueness.
CREATE TABLE vm116_orm_active_asset(id NUMBER(19) PRIMARY KEY,
  asset_code VARCHAR2(80 CHAR) NOT NULL,
  deleted_flag NUMBER(1) DEFAULT 0 NOT NULL CHECK(deleted_flag IN (0,1)));
CREATE UNIQUE INDEX vm116_orm_live_code ON vm116_orm_active_asset(
  CASE WHEN deleted_flag=0 THEN asset_code ELSE NULL END);
INSERT INTO vm116_orm_active_asset VALUES(1,'REUSE',1);
INSERT INTO vm116_orm_active_asset VALUES(2,'REUSE',0);
COMMIT;
BEGIN
  BEGIN
    INSERT INTO vm116_orm_active_asset VALUES(3,'REUSE',0);
    RAISE_APPLICATION_ERROR(-20414,'Expected duplicate active code rejection');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
  BEGIN
    UPDATE vm116_orm_active_asset SET deleted_flag=0 WHERE id=1;
    RAISE_APPLICATION_ERROR(-20415,'Expected conflicting restore rejection');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
END;
/
ROLLBACK;

-- Database default, arithmetic and view; ORM hydration is NOT tested here.
CREATE TABLE vm116_orm_price_line(id NUMBER(19) PRIMARY KEY, quantity NUMBER(10) NOT NULL,
  unit_price NUMBER(12,2) NOT NULL, db_state VARCHAR2(20 CHAR) DEFAULT 'NEW' NOT NULL);
CREATE VIEW vm116_orm_line_view AS SELECT id,quantity*unit_price AS total
  FROM vm116_orm_price_line;
INSERT INTO vm116_orm_price_line(id,quantity,unit_price) VALUES(501,2,3.00);
COMMIT;
DECLARE t NUMBER; s VARCHAR2(20);
BEGIN
  SELECT quantity*unit_price,db_state INTO t,s FROM vm116_orm_price_line WHERE id=501;
  IF t<>6 OR s<>'NEW' THEN RAISE_APPLICATION_ERROR(-20416,'Default/arithmetic mismatch'); END IF;
  UPDATE vm116_orm_price_line SET quantity=4 WHERE id=501;
  SELECT total INTO t FROM vm116_orm_line_view WHERE id=501;
  IF t<>12 THEN RAISE_APPLICATION_ERROR(-20417,'View result mismatch'); END IF;
END;
/
ROLLBACK;

PROMPT Manual assertions completed if no SQL error. Record Oracle version and output.
-- Leave fixtures for inspection. Dispose of the isolated schema after review.

-- AG2a: candidate-key association and deterministic derived latest event (manual only).
CREATE TABLE vm116_registry_item (
  id NUMBER(19) PRIMARY KEY,
  business_code VARCHAR2(24 CHAR) NOT NULL UNIQUE,
  description VARCHAR2(100 CHAR) NOT NULL
);
CREATE TABLE vm116_registry_ref (
  id NUMBER(19) PRIMARY KEY,
  registry_code VARCHAR2(24 CHAR) NOT NULL REFERENCES vm116_registry_item(business_code)
);
INSERT INTO vm116_registry_item VALUES(701,'REG-701','original');
INSERT INTO vm116_registry_ref VALUES(711,'REG-701');
COMMIT;
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_registry_ref r JOIN vm116_registry_item i
    ON i.business_code=r.registry_code WHERE r.id=711 AND i.id=701;
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20418,'Candidate key join mismatch'); END IF;
  BEGIN
    INSERT INTO vm116_registry_item VALUES(702,'REG-701','duplicate');
    RAISE_APPLICATION_ERROR(-20419,'Expected UNIQUE violation');
  EXCEPTION WHEN DUP_VAL_ON_INDEX THEN NULL;
  END;
  BEGIN
    INSERT INTO vm116_registry_ref VALUES(712,'MISSING');
    RAISE_APPLICATION_ERROR(-20420,'Expected FK violation');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2291 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;
CREATE TABLE vm116_case_header(header_key NUMBER(19) PRIMARY KEY);
CREATE TABLE vm116_case_event (
  event_key NUMBER(19) PRIMARY KEY,
  header_fk NUMBER(19) NOT NULL REFERENCES vm116_case_header(header_key),
  event_seq NUMBER(10,0) NOT NULL
);
CREATE INDEX vm116_event_latest_idx ON vm116_case_event(header_fk,event_seq,event_key);
INSERT INTO vm116_case_header VALUES(801);
INSERT INTO vm116_case_header VALUES(802);
INSERT INTO vm116_case_header VALUES(803);
INSERT INTO vm116_case_event VALUES(811,801,5);
INSERT INTO vm116_case_event VALUES(812,801,5);
INSERT INTO vm116_case_event VALUES(813,801,4);
INSERT INTO vm116_case_event VALUES(821,802,99);
COMMIT;
DECLARE a NUMBER; b NUMBER; c NUMBER;
BEGIN
  SELECT (SELECT e.event_key FROM vm116_case_event e WHERE e.header_fk=h.header_key
          ORDER BY e.event_seq DESC,e.event_key DESC FETCH FIRST 1 ROW ONLY)
    INTO a FROM vm116_case_header h WHERE h.header_key=801;
  SELECT (SELECT e.event_key FROM vm116_case_event e WHERE e.header_fk=h.header_key
          ORDER BY e.event_seq DESC,e.event_key DESC FETCH FIRST 1 ROW ONLY)
    INTO b FROM vm116_case_header h WHERE h.header_key=802;
  SELECT (SELECT e.event_key FROM vm116_case_event e WHERE e.header_fk=h.header_key
          ORDER BY e.event_seq DESC,e.event_key DESC FETCH FIRST 1 ROW ONLY)
    INTO c FROM vm116_case_header h WHERE h.header_key=803;
  IF a IS NULL OR a<>812 OR b IS NULL OR b<>821 OR c IS NOT NULL THEN
    RAISE_APPLICATION_ERROR(-20421,'Latest-event tie/parent/null mismatch');
  END IF;
END;
/
ROLLBACK;
PROMPT Expected latest events 812 / 821 / NULL; Oracle manual only, no ORM execution.

-- AG2b: versioned retirement CAS and physical identifier contract. Manual SQL only.
CREATE TABLE vm116_versioned_retire (
  id NUMBER(19) PRIMARY KEY,
  version_no NUMBER(19) NOT NULL,
  deleted_flag NUMBER(1) NOT NULL CHECK(deleted_flag IN (0,1)),
  title VARCHAR2(100 CHAR) NOT NULL
);
INSERT INTO vm116_versioned_retire VALUES(1101,0,0,'original');
INSERT INTO vm116_versioned_retire VALUES(1102,0,0,'original');
COMMIT;
DECLARE n NUMBER;
BEGIN
  UPDATE vm116_versioned_retire SET title='winner',version_no=version_no+1
    WHERE id=1101 AND version_no=0;
  IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20422,'Expected winner edit'); END IF;
  UPDATE vm116_versioned_retire SET deleted_flag=1,version_no=version_no+1
    WHERE id=1101 AND version_no=0 AND deleted_flag=0;
  IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20423,'Stale retire changed row'); END IF;
  UPDATE vm116_versioned_retire SET deleted_flag=1,version_no=version_no+1
    WHERE id=1102 AND version_no=0 AND deleted_flag=0;
  IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20424,'Expected retire'); END IF;
  UPDATE vm116_versioned_retire SET title='stale writer',version_no=version_no+1
    WHERE id=1102 AND version_no=0;
  IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20425,'Stale edit changed row'); END IF;
  SELECT COUNT(*) INTO n FROM vm116_versioned_retire WHERE id=1102
    AND deleted_flag=1 AND version_no=1 AND title='original';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20426,'Retired physical row mismatch'); END IF;
END;
/
ROLLBACK;
-- This models expected affected rows, not two Oracle sessions or Hibernate row checking.
CREATE TABLE vm116_naming_probe (
  id NUMBER(19) PRIMARY KEY,
  display_name VARCHAR2(40 CHAR),
  legacy_code VARCHAR2(40 CHAR),
  "ExactCode" VARCHAR2(40 CHAR)
);
INSERT INTO vm116_naming_probe VALUES(1,'display','legacy','quoted');
SELECT display_name,legacy_code,"ExactCode" FROM vm116_naming_probe WHERE id=1;
SELECT column_name FROM user_tab_columns WHERE table_name='VM116_NAMING_PROBE'
  ORDER BY column_id;
-- Expected DISPLAY_NAME, LEGACY_CODE and ExactCode (quoted), not PG lower-case folding.
ROLLBACK;
PROMPT AG2b manual-only SQL; no Oracle ORM or concurrency runtime.

-- AG3a: expected pooled-lo source boundaries and discriminator-value constraints.
-- Fresh disposable schema only. This is SQL evidence when run, not Oracle Hibernate execution.
CREATE SEQUENCE vm116_pooled_seq START WITH 1 INCREMENT BY 5 NOCACHE NOCYCLE;
CREATE TABLE vm116_pooled_entry(id NUMBER(19) PRIMARY KEY, label VARCHAR2(40 CHAR) NOT NULL);
DECLARE a NUMBER; j NUMBER; b NUMBER; c NUMBER;
BEGIN
  SELECT vm116_pooled_seq.NEXTVAL INTO a FROM dual;
  SELECT vm116_pooled_seq.NEXTVAL INTO j FROM dual;
  SELECT vm116_pooled_seq.NEXTVAL INTO b FROM dual;
  IF a<>1 OR j<>6 OR b<>11 THEN RAISE_APPLICATION_ERROR(-20427,'Unexpected allocation boundaries'); END IF;
  -- Simulate allocation ownership explicitly; no Hibernate or concurrent session execution.
  INSERT INTO vm116_pooled_entry VALUES(a,'factory A');
  INSERT INTO vm116_pooled_entry VALUES(j,'JDBC writer');
  INSERT INTO vm116_pooled_entry VALUES(b,'factory B');
  FOR i IN 1..4 LOOP
    INSERT INTO vm116_pooled_entry VALUES(a+i,'factory A remaining block');
  END LOOP;
  SELECT vm116_pooled_seq.NEXTVAL INTO c FROM dual;
  IF c<>16 THEN RAISE_APPLICATION_ERROR(-20428,'Unexpected next block'); END IF;
  INSERT INTO vm116_pooled_entry VALUES(c,'factory A next block');
END;
/
SELECT id,label FROM vm116_pooled_entry ORDER BY id;
-- Expected: 1,2,3,4,5,6,11,16. Sequence values are not transactional.
ROLLBACK;
CREATE TABLE vm116_delivery_plan(
  id NUMBER(19) PRIMARY KEY,
  delivery_kind VARCHAR2(12 CHAR) NOT NULL,
  delivery_label VARCHAR2(40 CHAR) NOT NULL,
  delivery_email VARCHAR2(100 CHAR),
  delivery_phone VARCHAR2(40 CHAR),
  CONSTRAINT vm116_delivery_shape_ck CHECK (
    (delivery_kind='EMAIL' AND delivery_email IS NOT NULL AND delivery_phone IS NULL)
    OR
    (delivery_kind='SMS' AND delivery_phone IS NOT NULL AND delivery_email IS NULL)
  )
);
INSERT INTO vm116_delivery_plan VALUES(1201,'EMAIL','main','test@example.invalid',NULL);
UPDATE vm116_delivery_plan SET delivery_kind='SMS',delivery_label='new',
    delivery_email=NULL,delivery_phone='00002' WHERE id=1201;
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_delivery_plan WHERE id=1201 AND delivery_kind='SMS'
    AND delivery_email IS NULL AND delivery_phone='00002';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20429,'Subtype transition mismatch'); END IF;
  BEGIN
    UPDATE vm116_delivery_plan SET delivery_email='invalid@example.invalid' WHERE id=1201;
    RAISE_APPLICATION_ERROR(-20430,'Expected subtype shape CHECK violation');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2290 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;
PROMPT AG3a manual-only SQL. No Oracle provider runtime or sequence migration executed.

-- AG3b: native identity import rules (manual-only, Oracle 19c).
-- Fresh disposable schema; DDL implicit commits. Never run on production tables.
CREATE TABLE vm116_id_default (
  id NUMBER(19) GENERATED BY DEFAULT AS IDENTITY (START WITH 1 INCREMENT BY 1 NOCACHE) PRIMARY KEY
);
CREATE TABLE vm116_id_on_null (
  id NUMBER(19) GENERATED BY DEFAULT ON NULL AS IDENTITY (START WITH 1 INCREMENT BY 1 NOCACHE) PRIMARY KEY
);
CREATE TABLE vm116_id_always (
  id NUMBER(19) GENERATED ALWAYS AS IDENTITY (START WITH 1 INCREMENT BY 1 NOCACHE) PRIMARY KEY,
  note_text VARCHAR2(20 CHAR)
);
INSERT INTO vm116_id_default(id) VALUES(DEFAULT);
INSERT INTO vm116_id_default(id) VALUES(100);
INSERT INTO vm116_id_default(id) VALUES(DEFAULT);
INSERT INTO vm116_id_on_null(id) VALUES(NULL);
INSERT INTO vm116_id_on_null(id) VALUES(100);
INSERT INTO vm116_id_on_null(id) VALUES(NULL);
INSERT INTO vm116_id_always(note_text) VALUES('generated');
DECLARE n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM vm116_id_default WHERE id IN (1,2,100);
  IF n<>3 THEN RAISE_APPLICATION_ERROR(-20431,'BY DEFAULT IDs mismatch'); END IF;
  SELECT COUNT(*) INTO n FROM vm116_id_on_null WHERE id IN (1,2,100);
  IF n<>3 THEN RAISE_APPLICATION_ERROR(-20432,'BY DEFAULT ON NULL IDs mismatch'); END IF;
  BEGIN
    INSERT INTO vm116_id_always(id,note_text) VALUES(100,'explicit');
    RAISE_APPLICATION_ERROR(-20433,'Expected ALWAYS rejection');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-32795 THEN RAISE; END IF;
  END;
  BEGIN
    INSERT INTO vm116_id_default(id) VALUES(NULL);
    RAISE_APPLICATION_ERROR(-20434,'Expected NULL rejection');
  EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-1400 THEN RAISE; END IF;
  END;
END;
/
ROLLBACK;
-- Stable discriminator codes, independent business ordering.
CREATE TABLE vm116_notification (
  id NUMBER(19) PRIMARY KEY,
  notification_kind NUMBER(2,0) NOT NULL,
  subject VARCHAR2(40 CHAR) NOT NULL,
  email_address VARCHAR2(100 CHAR),
  phone_number VARCHAR2(40 CHAR),
  CONSTRAINT vm116_notification_shape_ck CHECK (
    (notification_kind=10 AND email_address IS NOT NULL AND phone_number IS NULL)
    OR (notification_kind=20 AND phone_number IS NOT NULL AND email_address IS NULL)
  )
);
INSERT INTO vm116_notification VALUES(1301,10,'email','test@example.invalid',NULL);
INSERT INTO vm116_notification VALUES(1303,20,'sms B',NULL,'00002');
INSERT INTO vm116_notification VALUES(1302,20,'sms A',NULL,'00001');
SELECT id FROM vm116_notification
  ORDER BY CASE WHEN notification_kind=20 THEN 0 ELSE 1 END,id;
-- Expected: 1302,1303,1301. This is native SQL, not Oracle Hibernate TYPE rendering.
ROLLBACK;
PROMPT AG3b manual-only; no Oracle runtime.
