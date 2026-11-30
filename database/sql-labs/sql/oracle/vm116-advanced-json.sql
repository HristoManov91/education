-- Oracle19c MANUAL-ONLY. Fresh disposable schema. DDL implicitly commits.
-- Never run in production. Requires CREATE TABLE/INDEX, quota; optional plan privileges.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_json_doc(id NUMBER(10) PRIMARY KEY,
 payload CLOB CHECK(payload IS JSON (STRICT) WITH UNIQUE KEYS));
INSERT INTO vm116_json_doc VALUES(1,'{"flag":null,"label":"","risk":7,"items":[{"code":"A","qty":2},{"code":"B","qty":3}]}');
INSERT INTO vm116_json_doc VALUES(2,'{"risk":9,"items":[]}');
INSERT INTO vm116_json_doc VALUES(3,NULL);
INSERT INTO vm116_json_doc VALUES(4,'{"risk":{"invalid":true}}');
COMMIT;

DECLARE n NUMBER; v VARCHAR2(100); fragment VARCHAR2(4000);
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_json_doc WHERE id=1 AND JSON_EXISTS(payload,'$.flag');
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20901,'JSON null exists'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_json_doc WHERE id=2 AND JSON_EXISTS(payload,'$.flag');
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20902,'Missing flag'); END IF;
 SELECT JSON_VALUE(payload,'$.flag') INTO v FROM vm116_json_doc WHERE id=1;
 IF v IS NOT NULL THEN RAISE_APPLICATION_ERROR(-20903,'JSON null scalar'); END IF;
 SELECT JSON_VALUE(payload,'$.label') INTO v FROM vm116_json_doc WHERE id=1;
 IF v IS NOT NULL THEN RAISE_APPLICATION_ERROR(-20904,'Oracle empty string scalar'); END IF;
 SELECT JSON_VALUE(payload,'$.risk' RETURNING NUMBER ERROR ON ERROR) INTO n FROM vm116_json_doc WHERE id=1;
 IF n IS NULL OR n<>7 THEN RAISE_APPLICATION_ERROR(-20905,'Numeric extraction'); END IF;
 SELECT JSON_VALUE(payload,'$.missing' RETURNING NUMBER ERROR ON ERROR DEFAULT 42 ON EMPTY) INTO n FROM vm116_json_doc WHERE id=1;
 IF n IS NULL OR n<>42 THEN RAISE_APPLICATION_ERROR(-20906,'Empty policy'); END IF;
 SELECT JSON_VALUE(payload,'$.risk' RETURNING NUMBER NULL ON ERROR) INTO n FROM vm116_json_doc WHERE id=4;
 IF n IS NOT NULL THEN RAISE_APPLICATION_ERROR(-20907,'Error policy'); END IF;
 SELECT JSON_QUERY(payload,'$.items' RETURNING VARCHAR2(4000) ERROR ON ERROR) INTO fragment
 FROM vm116_json_doc WHERE id=1;
 IF fragment IS NULL THEN RAISE_APPLICATION_ERROR(-20908,'Array fragment'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_json_doc d,
 JSON_TABLE(d.payload,'$.items[*]' COLUMNS(ord FOR ORDINALITY,
 code VARCHAR2(20) PATH '$.code',qty NUMBER PATH '$.qty')) j
 WHERE d.id=1 AND ((j.ord=1 AND j.code='A' AND j.qty=2) OR (j.ord=2 AND j.code='B' AND j.qty=3));
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20909,'JSON_TABLE rows'); END IF;
 SELECT COUNT(j.ord) INTO n FROM vm116_json_doc d
 LEFT JOIN JSON_TABLE(d.payload,'$.items[*]' COLUMNS(ord FOR ORDINALITY)) j ON 1=1
 WHERE d.id=2;
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20910,'Empty child count'); END IF;

 BEGIN
  INSERT INTO vm116_json_doc VALUES(90,'{"x":1,"x":2}');
  RAISE_APPLICATION_ERROR(-20911,'Duplicate member unexpectedly accepted');
 EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2290 THEN RAISE; END IF;
 END;
END;
/
ROLLBACK;

CREATE TABLE vm116_json_required(id NUMBER(10) PRIMARY KEY,
 payload CLOB NOT NULL CHECK(payload IS JSON (STRICT) WITH UNIQUE KEYS),
 risk_num NUMBER GENERATED ALWAYS AS (JSON_VALUE(payload,'$.risk' RETURNING NUMBER NULL ON ERROR)) VIRTUAL,
 CHECK(risk_num IS NOT NULL AND risk_num BETWEEN 0 AND 100));
INSERT INTO vm116_json_required(id,payload) VALUES(1,'{"risk":7}');
DECLARE
 PROCEDURE reject_value(doc VARCHAR2) IS
 BEGIN
  INSERT INTO vm116_json_required(id,payload) VALUES(2,doc);
  RAISE_APPLICATION_ERROR(-20912,'Expected required numeric value failure');
 EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2290 THEN RAISE; END IF;
 END;
BEGIN
 reject_value('{}');reject_value('{"risk":null}');reject_value('{"risk":101}');
 -- numeric string conversion is not strict JSON number validation; app validates types.
END;
/
COMMIT;
CREATE INDEX vm116_json_risk_ix ON vm116_json_required
 (JSON_VALUE(payload,'$.risk' RETURNING NUMBER ERROR ON ERROR NULL ON EMPTY));
SELECT id FROM vm116_json_required
 WHERE JSON_VALUE(payload,'$.risk' RETURNING NUMBER ERROR ON ERROR NULL ON EMPTY)=7;
-- Optional actual plan: run a SELECT with GATHER_PLAN_STATISTICS then DISPLAY_CURSOR.
-- Never assume index chosen on this tiny fixture; collect representative workload separately.

CREATE TABLE vm116_json_evolution(id NUMBER(10) PRIMARY KEY,
 payload CLOB NOT NULL CHECK(payload IS JSON (STRICT) WITH UNIQUE KEYS));
INSERT INTO vm116_json_evolution VALUES(1,'{"schemaVersion":1,"source":"WEB","extension":{"x":5}}');
INSERT INTO vm116_json_evolution VALUES(2,'{"schemaVersion":2,"channel":"MOBILE","extension":{"x":6}}');
COMMIT;
DECLARE n NUMBER; changed NUMBER;
 PROCEDURE backfill(affected OUT NUMBER) IS
 BEGIN
  UPDATE vm116_json_evolution SET payload=JSON_MERGEPATCH(payload,
    JSON_OBJECT('schemaVersion' VALUE 2,'channel' VALUE JSON_VALUE(payload,'$.source'),'source' VALUE NULL NULL ON NULL)
    RETURNING CLOB ERROR ON ERROR)
   WHERE JSON_VALUE(payload,'$.schemaVersion' RETURNING NUMBER)=1
     AND JSON_VALUE(payload,'$.source') IS NOT NULL AND NOT JSON_EXISTS(payload,'$.channel');
  affected:=SQL%ROWCOUNT;
 END;
BEGIN
 backfill(changed);
 IF changed<>1 THEN RAISE_APPLICATION_ERROR(-20913,'Backfill first run'); END IF;
 backfill(changed);
 IF changed<>0 THEN RAISE_APPLICATION_ERROR(-20914,'Backfill idempotency'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_json_evolution WHERE id=1
 AND JSON_VALUE(payload,'$.schemaVersion' RETURNING NUMBER)=2
 AND JSON_VALUE(payload,'$.channel')='WEB'
 AND JSON_VALUE(payload,'$.extension.x' RETURNING NUMBER)=5
 AND NOT JSON_EXISTS(payload,'$.source');
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20915,'Backfill preservation'); END IF;
END;
/
COMMIT;

CREATE TABLE vm116_json_patch(id NUMBER(10) PRIMARY KEY,version NUMBER(19,0) NOT NULL,
 payload CLOB NOT NULL CHECK(payload IS JSON (STRICT) WITH UNIQUE KEYS));
INSERT INTO vm116_json_patch VALUES(1,0,'{"a":1,"b":1,"flag":null}');
INSERT INTO vm116_json_patch VALUES(2,0,'{"a":1,"b":1}');
COMMIT;
DECLARE n NUMBER;
BEGIN
 UPDATE vm116_json_patch SET payload=JSON_MERGEPATCH(payload,'{"a":2}' RETURNING CLOB ERROR ON ERROR),
  version=version+1 WHERE id=1;
 UPDATE vm116_json_patch SET payload=JSON_MERGEPATCH(payload,'{"b":2,"flag":null}' RETURNING CLOB ERROR ON ERROR),
  version=version+1 WHERE id=1;
 SELECT COUNT(*) INTO n FROM vm116_json_patch WHERE id=1 AND version=2
 AND JSON_VALUE(payload,'$.a' RETURNING NUMBER)=2 AND JSON_VALUE(payload,'$.b' RETURNING NUMBER)=2
 AND NOT JSON_EXISTS(payload,'$.flag');
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20916,'Merge patch deletes null member'); END IF;
 UPDATE vm116_json_patch SET payload=JSON_MERGEPATCH(payload,'{"a":2}' RETURNING CLOB ERROR ON ERROR),
  version=version+1 WHERE id=2 AND version=0;
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20917,'CAS first writer'); END IF;
 UPDATE vm116_json_patch SET payload=JSON_MERGEPATCH(payload,'{"b":2}' RETURNING CLOB ERROR ON ERROR),
  version=version+1 WHERE id=2 AND version=0;
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20918,'Stale CAS accepted'); END IF;
END;
/
ROLLBACK;
PROMPT Expected assertions only; no Oracle execution claimed.
PROMPT Two-session exercise: repeat updates from independent sessions and observe visibility, version and row counts.
-- Cleanup disposable tables only when done. Do not alter production settings.
