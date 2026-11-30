-- Oracle19c, MANUAL-ONLY. Fresh disposable schema; do not run in production.
-- DDL commits implicitly. Run once with approved CREATE TABLE/INDEX privileges.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_page_rank(id NUMBER(10) PRIMARY KEY,tenant_id NUMBER(10) NOT NULL,score NUMBER(10));
INSERT ALL INTO vm116_page_rank VALUES(1,10,90) INTO vm116_page_rank VALUES(2,10,80)
 INTO vm116_page_rank VALUES(3,10,80) INTO vm116_page_rank VALUES(4,10,60)
 INTO vm116_page_rank VALUES(5,10,NULL) INTO vm116_page_rank VALUES(6,10,NULL)
 INTO vm116_page_rank VALUES(7,20,1000) SELECT 1 FROM dual;
CREATE TABLE vm116_page_live(scenario VARCHAR2(12),id NUMBER(10),score NUMBER(10) NOT NULL,
 PRIMARY KEY(scenario,id));
INSERT INTO vm116_page_live
 SELECT s.scenario,g.id,60-g.id*10
 FROM (SELECT 'insert' scenario FROM dual UNION ALL SELECT 'delete' FROM dual
       UNION ALL SELECT 'move' FROM dual UNION ALL SELECT 'rc' FROM dual UNION ALL SELECT 'rr' FROM dual) s
 CROSS JOIN (SELECT LEVEL id FROM dual CONNECT BY LEVEL<=5) g;
CREATE TABLE vm116_page_big(id NUMBER(10) PRIMARY KEY,tenant_id NUMBER(10) NOT NULL,sort_key NUMBER(10) NOT NULL);
INSERT INTO vm116_page_big SELECT LEVEL,10,TRUNC(LEVEL/5) FROM dual CONNECT BY LEVEL<=10000;
INSERT INTO vm116_page_big SELECT 10000+LEVEL,20,TRUNC((10000+LEVEL)/5) FROM dual CONNECT BY LEVEL<=1000;
CREATE INDEX vm116_page_big_seek ON vm116_page_big(tenant_id,sort_key DESC,id DESC);
CREATE TABLE vm116_page_parent(id NUMBER(10) PRIMARY KEY,tenant_id NUMBER(10) NOT NULL);
CREATE TABLE vm116_page_child(id NUMBER(10) PRIMARY KEY,parent_id NUMBER(10) REFERENCES vm116_page_parent(id) NOT NULL,
 status VARCHAR2(10) NOT NULL);
INSERT ALL INTO vm116_page_parent VALUES(1,10) INTO vm116_page_parent VALUES(2,10)
 INTO vm116_page_parent VALUES(3,10) INTO vm116_page_parent VALUES(4,10)
 INTO vm116_page_parent VALUES(5,20) SELECT 1 FROM dual;
INSERT ALL INTO vm116_page_child VALUES(1,1,'OK') INTO vm116_page_child VALUES(2,1,'OK')
 INTO vm116_page_child VALUES(3,1,'OK') INTO vm116_page_child VALUES(4,2,'OK')
 INTO vm116_page_child VALUES(5,3,'PENDING') INTO vm116_page_child VALUES(6,5,'OK') SELECT 1 FROM dual;
CREATE INDEX vm116_page_child_filter ON vm116_page_child(parent_id,status);
COMMIT;

DECLARE
 result_ids VARCHAR2(4000);
 n NUMBER;
 PROCEDURE check_ids(actual VARCHAR2,expected VARCHAR2,context_label VARCHAR2) IS
 BEGIN
  IF actual IS NULL OR actual<>expected THEN
   RAISE_APPLICATION_ERROR(-20901,context_label||': expected '||expected||', got '||NVL(actual,'NULL'));
  END IF;
 END;
BEGIN
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY score DESC NULLS LAST,id ASC) INTO result_ids
 FROM (SELECT id,score FROM vm116_page_rank WHERE tenant_id=10 ORDER BY score DESC NULLS LAST,id ASC FETCH FIRST 2 ROWS ONLY);
 check_ids(result_ids,'1,2','Fixed top N');
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY score DESC NULLS LAST,id ASC) INTO result_ids
 FROM (SELECT id,score FROM vm116_page_rank WHERE tenant_id=10 ORDER BY score DESC NULLS LAST FETCH FIRST 2 ROWS WITH TIES);
 check_ids(result_ids,'1,2,3','Business ties');
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY score DESC NULLS LAST,id ASC) INTO result_ids
 FROM (SELECT id,score FROM (SELECT id,score FROM vm116_page_rank WHERE tenant_id=10 ORDER BY score DESC NULLS LAST,id ASC) WHERE ROWNUM<=2);
 check_ids(result_ids,'1,2','Legacy ordered ROWNUM');
 SELECT COUNT(*) INTO n FROM vm116_page_rank WHERE ROWNUM>1;
 IF n<>0 THEN RAISE_APPLICATION_ERROR(-20902,'ROWNUM negative control mismatch'); END IF;

 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY score DESC NULLS LAST,id ASC) INTO result_ids
 FROM (SELECT id,score FROM vm116_page_rank WHERE tenant_id=10
  AND (score<80 OR (score=80 AND id>2) OR score IS NULL)
  ORDER BY score DESC NULLS LAST,id ASC FETCH FIRST 2 ROWS ONLY);
 check_ids(result_ids,'3,4','Mixed direction seek');
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY id ASC) INTO result_ids
 FROM (SELECT id FROM vm116_page_rank WHERE tenant_id=10 AND score IS NULL AND id>5 ORDER BY id ASC FETCH FIRST 2 ROWS ONLY);
 check_ids(result_ids,'6','Null group continuation');

 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY sort_key DESC,id DESC) INTO result_ids
 FROM (SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10
  ORDER BY sort_key DESC,id DESC OFFSET 9000 ROWS FETCH NEXT 10 ROWS ONLY);
 check_ids(result_ids,'1000,999,998,997,996,995,994,993,992,991','Deep offset');
 SELECT LISTAGG(id,',') WITHIN GROUP(ORDER BY sort_key DESC,id DESC) INTO result_ids
 FROM (SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10
  AND (sort_key<200 OR (sort_key=200 AND id<1001))
  ORDER BY sort_key DESC,id DESC FETCH FIRST 10 ROWS ONLY);
 check_ids(result_ids,'1000,999,998,997,996,995,994,993,992,991','Deep seek');

 SELECT COUNT(*) INTO n FROM vm116_page_parent p JOIN vm116_page_child c ON c.parent_id=p.id
 WHERE p.tenant_id=10 AND c.status='OK';
 IF n<>4 THEN RAISE_APPLICATION_ERROR(-20903,'Joined row count mismatch'); END IF;
 SELECT COUNT(DISTINCT p.id) INTO n FROM vm116_page_parent p JOIN vm116_page_child c ON c.parent_id=p.id
 WHERE p.tenant_id=10 AND c.status='OK';
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20904,'Distinct parent count mismatch'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_page_parent p WHERE p.tenant_id=10
 AND EXISTS (SELECT 1 FROM vm116_page_child c WHERE c.parent_id=p.id AND c.status='OK');
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20905,'Exists parent count mismatch'); END IF;
 SELECT COUNT(*) INTO n FROM (SELECT p.id FROM vm116_page_parent p JOIN vm116_page_child c ON c.parent_id=p.id
 WHERE p.tenant_id=10 AND c.status='OK' GROUP BY p.id HAVING COUNT(*)>=2);
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20906,'Group count mismatch'); END IF;
 DBMS_OUTPUT.PUT_LINE('Expected manual assertions passed if this block runs successfully.');
END;
/
ROLLBACK;
PROMPT Follow two-session exercises for committed insert/delete/mutable sort keys and RC vs READ ONLY.
PROMPT Optional plans: run the two statements separately with approved DBMS_XPLAN privileges.
-- SELECT /*+ GATHER_PLAN_STATISTICS */ id,sort_key FROM vm116_page_big WHERE tenant_id=10
-- ORDER BY sort_key DESC,id DESC OFFSET 9000 ROWS FETCH NEXT 10 ROWS ONLY;
-- SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));
-- SELECT /*+ GATHER_PLAN_STATISTICS */ id,sort_key FROM vm116_page_big WHERE tenant_id=10
-- AND (sort_key<200 OR (sort_key=200 AND id<1001)) ORDER BY sort_key DESC,id DESC FETCH FIRST 10 ROWS ONLY;
-- SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));
-- Compare row sources, A-Rows/Starts/buffers, not assumed operator or timing.
-- Dispose of these teaching tables only in the sandbox after both sessions finish.
