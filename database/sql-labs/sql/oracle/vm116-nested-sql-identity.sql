-- Oracle Database 19c manual-only. SQL*Plus/SQLcl, owned disposable schema only.
-- Do not run against existing objects or real data. DDL implicitly commits.
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
SET SERVEROUTPUT ON
SET LONG 100000
CREATE TABLE edu_x_doc(tenant NUMBER(10), id NUMBER(10), title VARCHAR2(100), PRIMARY KEY(tenant,id));
CREATE TABLE edu_x_comment(tenant NUMBER(10), doc NUMBER(10), id NUMBER(10), label VARCHAR2(100),
 PRIMARY KEY(tenant,doc,id), FOREIGN KEY(tenant,doc) REFERENCES edu_x_doc(tenant,id));
CREATE TABLE edu_x_vote(tenant NUMBER(10), doc NUMBER(10), comment_id NUMBER(10), id NUMBER(10),
 PRIMARY KEY(tenant,doc,comment_id,id), FOREIGN KEY(tenant,doc,comment_id) REFERENCES edu_x_comment(tenant,doc,id));
CREATE TABLE edu_x_tag(tenant NUMBER(10), doc NUMBER(10), id NUMBER(10), label VARCHAR2(100),
 PRIMARY KEY(tenant,doc,id), FOREIGN KEY(tenant,doc) REFERENCES edu_x_doc(tenant,id));
INSERT INTO edu_x_doc VALUES(10,1,'first');
INSERT INTO edu_x_doc VALUES(10,2,'empty');
INSERT INTO edu_x_doc VALUES(20,1,'foreign');
INSERT INTO edu_x_comment VALUES(10,1,2,NULL);
INSERT INTO edu_x_comment VALUES(10,1,1,'same');
INSERT INTO edu_x_comment VALUES(20,1,1,'foreign');
INSERT INTO edu_x_vote VALUES(10,1,1,9);
INSERT INTO edu_x_vote VALUES(10,1,1,3);
INSERT INTO edu_x_vote VALUES(20,1,1,99);
INSERT INTO edu_x_tag VALUES(10,1,8,'same');
INSERT INTO edu_x_tag VALUES(10,1,7,'same');
INSERT INTO edu_x_tag VALUES(10,1,6,'third');
INSERT INTO edu_x_tag VALUES(20,1,99,'foreign');
COMMIT;

-- Bad flat result: 9 rows for tenant=10 and id=1; do not limit this as a parent page.
SELECT COUNT(*) AS expected_9
FROM edu_x_doc p
LEFT JOIN edu_x_comment c ON c.tenant=p.tenant AND c.doc=p.id
LEFT JOIN edu_x_vote v ON v.tenant=c.tenant AND v.doc=c.doc AND v.comment_id=c.id
LEFT JOIN edu_x_tag t ON t.tenant=p.tenant AND t.doc=p.id
WHERE p.tenant=10 AND p.id=1;

-- Good: independently aggregate each relation after selecting the root page.
-- Repeat with FETCH FIRST 1 ROWS ONLY; children must remain complete.
-- Repeat with tenant=20: only foreign tenant rows should be returned.
WITH page AS (
 SELECT tenant,id FROM edu_x_doc WHERE tenant=10 AND id>0
 ORDER BY id FETCH FIRST 2 ROWS ONLY
), vote_lists AS (
 SELECT v.tenant,v.doc,v.comment_id,
        JSON_ARRAYAGG(v.id ORDER BY v.id RETURNING CLOB) AS votes
 FROM edu_x_vote v JOIN page p ON p.tenant=v.tenant AND p.id=v.doc
 GROUP BY v.tenant,v.doc,v.comment_id
), comment_lists AS (
 SELECT c.tenant,c.doc,
        JSON_ARRAYAGG(
          JSON_OBJECT('id' VALUE c.id,'label' VALUE c.label,
             'votes' VALUE COALESCE(v.votes,TO_CLOB('[]')) FORMAT JSON
             NULL ON NULL RETURNING CLOB) FORMAT JSON
          ORDER BY c.id RETURNING CLOB) AS comments
 FROM edu_x_comment c JOIN page p ON p.tenant=c.tenant AND p.id=c.doc
 LEFT JOIN vote_lists v ON v.tenant=c.tenant AND v.doc=c.doc AND v.comment_id=c.id
 GROUP BY c.tenant,c.doc
), tag_lists AS (
 SELECT t.tenant,t.doc,
        JSON_ARRAYAGG(JSON_OBJECT('id' VALUE t.id,'label' VALUE t.label NULL ON NULL RETURNING CLOB)
          FORMAT JSON ORDER BY t.id RETURNING CLOB) AS tags
 FROM edu_x_tag t JOIN page p ON p.tenant=t.tenant AND p.id=t.doc
 GROUP BY t.tenant,t.doc
)
SELECT p.id,COALESCE(c.comments,TO_CLOB('[]')) AS comments,
       COALESCE(t.tags,TO_CLOB('[]')) AS tags
FROM page p
LEFT JOIN comment_lists c ON c.tenant=p.tenant AND c.doc=p.id
LEFT JOIN tag_lists t ON t.tenant=p.tenant AND t.doc=p.id
ORDER BY p.id;
-- Expected: parent 1 comments [{"id":1,"label":"same","votes":[3,9]},{"id":2,"label":null,"votes":[]}],
-- tags [{"id":6,"label":"third"},{"id":7,"label":"same"},{"id":8,"label":"same"}].
-- Parent 2 comments=[] tags=[]. JSON object member order immaterial, array order matters.
-- Check CLOB payload using actual driver/JSON parser, not visual string equality.

CREATE TABLE edu_x_heap(id NUMBER(10) PRIMARY KEY, sort_key NUMBER(10), payload VARCHAR2(100));
CREATE TABLE edu_x_iot(id NUMBER(10) PRIMARY KEY, sort_key NUMBER(10), payload VARCHAR2(100))
 ORGANIZATION INDEX;
CREATE INDEX edu_x_iot_sort ON edu_x_iot(sort_key);
INSERT INTO edu_x_heap VALUES(1,30,'a');
INSERT INTO edu_x_heap VALUES(2,10,'b');
INSERT INTO edu_x_heap VALUES(3,20,'c');
INSERT INTO edu_x_iot SELECT * FROM edu_x_heap;
COMMIT;
SELECT table_name,iot_type FROM user_tables WHERE table_name IN ('EDU_X_HEAP','EDU_X_IOT');
SELECT table_name,index_name,index_type,uniqueness FROM user_indexes
 WHERE table_name IN ('EDU_X_HEAP','EDU_X_IOT') ORDER BY table_name,index_name;
SELECT payload FROM edu_x_heap ORDER BY sort_key;
SELECT payload FROM edu_x_iot ORDER BY sort_key;
-- Both b,c,a. IOT_TYPE distinguishes storage; no performance/physical row order claim.

-- PL/SQL Boolean argument, not SELECT ... FALSE in Oracle 19c SQL.
-- Requires permission to execute DBMS_TRANSACTION.
DECLARE
  before_xid VARCHAR2(100);
  assigned_xid VARCHAR2(100);
  after_xid VARCHAR2(100);
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM edu_x_heap;
  before_xid := DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE);
  IF before_xid IS NOT NULL THEN
    RAISE_APPLICATION_ERROR(-20001,'Unexpected existing transaction in fresh lab session');
  END IF;
  UPDATE edu_x_heap SET payload='changed' WHERE id=1;
  assigned_xid := DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE);
  IF assigned_xid IS NULL THEN RAISE_APPLICATION_ERROR(-20002,'No assigned local transaction'); END IF;
  ROLLBACK;
  after_xid := DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE);
  IF after_xid IS NOT NULL THEN RAISE_APPLICATION_ERROR(-20003,'Transaction still active'); END IF;
  SELECT COUNT(*) INTO n FROM edu_x_heap WHERE id=1 AND payload='a';
  IF n<>1 THEN RAISE_APPLICATION_ERROR(-20004,'Rollback failed'); END IF;
  DBMS_OUTPUT.PUT_LINE('Local transaction assigned and rollback observed; no durable business ID claim');
END;
/
-- Cleanup only objects created above by this run; on failed run inspect ownership first.
DROP TABLE edu_x_vote;
DROP TABLE edu_x_comment;
DROP TABLE edu_x_tag;
DROP TABLE edu_x_doc;
DROP TABLE edu_x_iot;
DROP TABLE edu_x_heap;
