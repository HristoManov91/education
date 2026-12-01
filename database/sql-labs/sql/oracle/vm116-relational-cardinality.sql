-- Oracle19c MANUAL-ONLY. Fresh disposable schema; DDL implicitly commits.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
CREATE TABLE vm116_rel_parent(tenant_id NUMBER NOT NULL,id NUMBER NOT NULL,status VARCHAR2(10) NOT NULL,PRIMARY KEY(tenant_id,id));
CREATE TABLE vm116_rel_event(event_id NUMBER PRIMARY KEY,tenant_id NUMBER NOT NULL,id NUMBER NOT NULL,
 status VARCHAR2(10) NOT NULL,day_no NUMBER NOT NULL,amount NUMBER NOT NULL,
 FOREIGN KEY(tenant_id,id) REFERENCES vm116_rel_parent(tenant_id,id));
CREATE TABLE vm116_rel_day(day_no NUMBER PRIMARY KEY);
CREATE TABLE vm116_rel_tag(tenant_id NUMBER NOT NULL,id NUMBER NOT NULL,tag VARCHAR2(10) NOT NULL,
 PRIMARY KEY(tenant_id,id,tag),FOREIGN KEY(tenant_id,id) REFERENCES vm116_rel_parent(tenant_id,id));
INSERT ALL INTO vm116_rel_parent VALUES(10,1,'OPEN') INTO vm116_rel_parent VALUES(10,2,'OPEN')
 INTO vm116_rel_parent VALUES(20,1,'CLOSED') SELECT 1 FROM dual;
INSERT ALL INTO vm116_rel_event VALUES(11,10,1,'PAID',1,10) INTO vm116_rel_event VALUES(12,10,1,'PAID',1,10)
 INTO vm116_rel_event VALUES(21,20,1,'PAID',2,90) SELECT 1 FROM dual;
INSERT ALL INTO vm116_rel_day VALUES(1) INTO vm116_rel_day VALUES(2) SELECT 1 FROM dual;
INSERT ALL INTO vm116_rel_tag VALUES(10,1,'A') INTO vm116_rel_tag VALUES(10,1,'B')
 INTO vm116_rel_tag VALUES(10,1,'C') SELECT 1 FROM dual;
CREATE TABLE vm116_rel_a(id NUMBER PRIMARY KEY,value NUMBER);
CREATE TABLE vm116_rel_b(id NUMBER PRIMARY KEY,value NUMBER);
INSERT ALL INTO vm116_rel_a VALUES(1,10) INTO vm116_rel_a VALUES(2,NULL)
 INTO vm116_rel_a VALUES(3,30) INTO vm116_rel_a VALUES(4,40) SELECT 1 FROM dual;
INSERT ALL INTO vm116_rel_b VALUES(1,10) INTO vm116_rel_b VALUES(2,NULL)
 INTO vm116_rel_b VALUES(3,31) INTO vm116_rel_b VALUES(5,50) SELECT 1 FROM dual;
CREATE TABLE vm116_rel_ref(parent_id NUMBER,flag VARCHAR2(1) NOT NULL);
INSERT ALL INTO vm116_rel_ref VALUES(1,'Y') INTO vm116_rel_ref VALUES(NULL,'Y') SELECT 1 FROM dual;
CREATE TABLE vm116_rel_metric(id NUMBER PRIMARY KEY,observed_sec NUMBER NOT NULL,total NUMBER NOT NULL);
INSERT ALL INTO vm116_rel_metric VALUES(1,0,100) INTO vm116_rel_metric VALUES(2,10,120)
 INTO vm116_rel_metric VALUES(3,10,125) INTO vm116_rel_metric VALUES(4,20,5)
 INTO vm116_rel_metric VALUES(5,30,35) SELECT 1 FROM dual;
COMMIT;

DECLARE
 n NUMBER; v NUMBER; total NUMBER; distinct_total NUMBER; result VARCHAR2(4000);
 PROCEDURE check_num(actual NUMBER, expected NUMBER, label VARCHAR2) IS
 BEGIN
  IF actual IS NULL OR actual<>expected THEN RAISE_APPLICATION_ERROR(-20901,label); END IF;
 END;
 PROCEDURE check_text(actual VARCHAR2, expected VARCHAR2, label VARCHAR2) IS
 BEGIN
  IF actual IS NULL OR actual<>expected THEN RAISE_APPLICATION_ERROR(-20902,label); END IF;
 END;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_rel_parent CROSS JOIN vm116_rel_day;
 check_num(n,6,'Cross product');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent p JOIN vm116_rel_event e ON e.id=p.id WHERE p.tenant_id=10;
 check_num(n,3,'Incomplete composite key negative control');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent p JOIN vm116_rel_event e ON e.tenant_id=p.tenant_id AND e.id=p.id WHERE p.tenant_id=10;
 check_num(n,2,'Full key');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent JOIN vm116_rel_event USING(tenant_id,id);
 check_num(n,3,'USING');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent NATURAL JOIN vm116_rel_event;
 check_num(n,0,'NATURAL adds status');
 SELECT LISTAGG(tenant_id||':'||id||':'||day_no||':'||cnt,',') WITHIN GROUP(ORDER BY tenant_id,id,day_no)
 INTO result FROM (
  SELECT p.tenant_id,p.id,d.day_no,COUNT(e.event_id) cnt
  FROM vm116_rel_parent p CROSS JOIN vm116_rel_day d
  LEFT JOIN vm116_rel_event e ON e.tenant_id=p.tenant_id AND e.id=p.id
   AND e.day_no=d.day_no AND e.status='PAID'
  GROUP BY p.tenant_id,p.id,d.day_no);
 check_text(result,'10:1:1:2,10:1:2:0,10:2:1:0,10:2:2:0,20:1:1:0,20:1:2:1','Report grid');

 SELECT LISTAGG(id||':'||classification,',') WITHIN GROUP(ORDER BY id) INTO result
 FROM (SELECT COALESCE(a.id,b.id) id,
  CASE WHEN a.id IS NULL THEN 'ONLY_B' WHEN b.id IS NULL THEN 'ONLY_A'
       WHEN a.value=b.value OR (a.value IS NULL AND b.value IS NULL) THEN 'SAME'
       ELSE 'DIFFERENT' END classification
  FROM vm116_rel_a a FULL OUTER JOIN vm116_rel_b b ON a.id=b.id);
 check_text(result,'1:SAME,2:SAME,3:DIFFERENT,4:ONLY_A,5:ONLY_B','Reconciliation');
 SELECT COUNT(*) INTO n FROM vm116_rel_a a FULL JOIN vm116_rel_b b ON a.id=b.id WHERE a.value IS NULL;
 check_num(n,2,'Null value not presence marker');

 SELECT COUNT(*),SUM(e.amount),SUM(DISTINCT e.amount) INTO n,total,distinct_total
 FROM vm116_rel_parent p JOIN vm116_rel_event e ON e.tenant_id=p.tenant_id AND e.id=p.id
 JOIN vm116_rel_tag t ON t.tenant_id=p.tenant_id AND t.id=p.id WHERE p.tenant_id=10 AND p.id=1;
 check_num(n,6,'Fanout');check_num(total,60,'Inflated sum');check_num(distinct_total,10,'Distinct sum wrong');
 SELECT LISTAGG(p.id||':'||COALESCE(e.total,0)||':'||COALESCE(t.tags,0),',') WITHIN GROUP(ORDER BY p.id)
 INTO result FROM vm116_rel_parent p
 LEFT JOIN (SELECT tenant_id,id,SUM(amount) total FROM vm116_rel_event GROUP BY tenant_id,id) e
 ON e.tenant_id=p.tenant_id AND e.id=p.id
 LEFT JOIN (SELECT tenant_id,id,COUNT(*) tags FROM vm116_rel_tag GROUP BY tenant_id,id) t
 ON t.tenant_id=p.tenant_id AND t.id=p.id WHERE p.tenant_id=10;
 check_text(result,'1:20:3,2:0:0','Preaggregate');

 SELECT (SELECT amount FROM vm116_rel_event WHERE event_id=99) INTO v FROM dual;
 IF v IS NOT NULL THEN RAISE_APPLICATION_ERROR(-20903,'Empty scalar'); END IF;
 SELECT (SELECT amount FROM vm116_rel_event WHERE event_id=11) INTO v FROM dual;
 check_num(v,10,'Single scalar');
 BEGIN
  SELECT (SELECT amount FROM vm116_rel_event WHERE tenant_id=10 AND id=1) INTO v FROM dual;
  RAISE_APPLICATION_ERROR(-20904,'Expected ORA-01427');
 EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-1427 THEN RAISE; END IF;
 END;
 SELECT LISTAGG(p.id||':'||a.cnt||':'||b.doubled,',') WITHIN GROUP(ORDER BY p.id) INTO result
 FROM vm116_rel_parent p CROSS APPLY (
  SELECT COUNT(*) cnt,COALESCE(SUM(e.amount),0) total FROM vm116_rel_event e
  WHERE e.tenant_id=p.tenant_id AND e.id=p.id
 ) a CROSS APPLY (SELECT a.total*2 doubled FROM dual) b WHERE p.tenant_id=10;
 check_text(result,'1:2:40,2:0:0','Chained APPLY');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent p OUTER APPLY (
  SELECT event_id FROM vm116_rel_event e WHERE e.tenant_id=p.tenant_id AND e.id=p.id
  ORDER BY event_id DESC FETCH FIRST 1 ROW ONLY
 ) a WHERE p.tenant_id=10;
 check_num(n,2,'OUTER APPLY preserves missing');

 SELECT COUNT(*) INTO n FROM vm116_rel_parent p WHERE p.tenant_id=10
 AND p.id IN(SELECT id FROM vm116_rel_ref r WHERE r.flag='Y');
 check_num(n,2,'Unqualified outer capture');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent p WHERE p.tenant_id=10
 AND p.id IN(SELECT r.parent_id FROM vm116_rel_ref r WHERE r.flag='Y');
 check_num(n,1,'Qualified reference');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent p WHERE p.tenant_id=10
 AND p.id NOT IN(SELECT r.parent_id FROM vm116_rel_ref r WHERE r.flag='Y');
 check_num(n,0,'NOT IN nullable');
 SELECT COUNT(*) INTO n FROM vm116_rel_parent p WHERE p.tenant_id=10
 AND NOT EXISTS(SELECT 1 FROM vm116_rel_ref r WHERE r.flag='Y' AND r.parent_id=p.id);
 check_num(n,1,'Anti join');

 SELECT LISTAGG(id||':'||NVL(TO_CHAR(rate),'NA'),',') WITHIN GROUP(ORDER BY id)
 INTO result FROM (
  SELECT id,CASE WHEN total>=prev_total AND observed_sec>prev_sec
   THEN (total-prev_total)/(observed_sec-prev_sec) END rate
  FROM (SELECT id,total,observed_sec,LAG(total) OVER(ORDER BY observed_sec,id) prev_total,
   LAG(observed_sec) OVER(ORDER BY observed_sec,id) prev_sec FROM vm116_rel_metric) w);
 check_text(result,'1:NA,2:2,3:NA,4:NA,5:3','Counter reset and duplicate time');

 SELECT COUNT(*) INTO n FROM (SELECT id FROM vm116_rel_a ORDER BY DBMS_RANDOM.VALUE,id FETCH FIRST 2 ROWS ONLY);
 check_num(n,2,'Random top N');
END;
/
ROLLBACK;
-- Optional: observe row sample, not a fixed count. Oracle SEED attempts repeatability.
SELECT id FROM vm116_rel_a SAMPLE (25) SEED (42) ORDER BY id;
PROMPT Expected assertions only; Oracle not executed here.
