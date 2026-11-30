-- Oracle 19c manual-only, not executed. Fresh disposable schema; DDL commits.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
CREATE TABLE vm116_q_parent(id NUMBER(19) PRIMARY KEY,title VARCHAR2(80) NOT NULL);
CREATE TABLE vm116_q_comment(id NUMBER(19) PRIMARY KEY,parent_id NUMBER(19) NOT NULL REFERENCES vm116_q_parent(id),
 label_text VARCHAR2(80) NOT NULL);
CREATE TABLE vm116_q_label(id NUMBER(19) PRIMARY KEY,parent_id NUMBER(19) NOT NULL REFERENCES vm116_q_parent(id),
 label_text VARCHAR2(80) NOT NULL);
INSERT INTO vm116_q_parent VALUES(1,'Alpha');
INSERT INTO vm116_q_parent VALUES(2,'Beta');
INSERT INTO vm116_q_parent VALUES(3,'Gamma');
INSERT INTO vm116_q_comment VALUES(11,1,'shared');
INSERT INTO vm116_q_comment VALUES(12,1,'shared');
INSERT INTO vm116_q_comment VALUES(21,2,'only-comment');
INSERT INTO vm116_q_label VALUES(101,1,'shared');
INSERT INTO vm116_q_label VALUES(102,1,'only-label');
INSERT INTO vm116_q_label VALUES(103,1,'third-label');
INSERT INTO vm116_q_label VALUES(301,3,'third-label');
COMMIT;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_q_parent p LEFT JOIN vm116_q_comment c ON c.parent_id=p.id
 LEFT JOIN vm116_q_label l ON l.parent_id=p.id WHERE p.id=1;
 IF n<>6 THEN RAISE_APPLICATION_ERROR(-20801,'Expected 6 joined rows'); END IF;
 SELECT COUNT(*) INTO n FROM (SELECT label_text FROM vm116_q_comment UNION ALL SELECT label_text FROM vm116_q_label);
 IF n<>7 THEN RAISE_APPLICATION_ERROR(-20802,'Expected UNION ALL count 7'); END IF;
 SELECT COUNT(*) INTO n FROM (SELECT label_text FROM vm116_q_comment UNION SELECT label_text FROM vm116_q_label);
 IF n<>4 THEN RAISE_APPLICATION_ERROR(-20803,'Expected UNION count 4'); END IF;
 SELECT COUNT(*) INTO n FROM (SELECT label_text FROM vm116_q_comment INTERSECT SELECT label_text FROM vm116_q_label);
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20804,'Expected INTERSECT count 1'); END IF;
 SELECT COUNT(*) INTO n FROM (SELECT label_text FROM vm116_q_comment MINUS SELECT label_text FROM vm116_q_label)
 WHERE label_text='only-comment';
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20805,'Expected MINUS result'); END IF;
END;
/
-- Independent JSON arrays, avoiding the sibling product; compare values/empty arrays.
SELECT p.id,
 COALESCE((SELECT JSON_ARRAYAGG(c.id ORDER BY c.id RETURNING CLOB)
  FROM vm116_q_comment c WHERE c.parent_id=p.id),TO_CLOB('[]')) AS comments,
 COALESCE((SELECT JSON_ARRAYAGG(l.id ORDER BY l.id RETURNING CLOB)
  FROM vm116_q_label l WHERE l.parent_id=p.id),TO_CLOB('[]')) AS labels
 FROM vm116_q_parent p ORDER BY p.id;
-- Expected: (1,[11,12],[101,102,103]), (2,[21],[]), (3,[],[301]).
CREATE TABLE vm116_q_ledger(id NUMBER(19) PRIMARY KEY,account_id NUMBER(19) NOT NULL,
 event_order NUMBER(10) NOT NULL,amount NUMBER(19) NOT NULL);
INSERT INTO vm116_q_ledger VALUES(1,10,1,100);
INSERT INTO vm116_q_ledger VALUES(2,10,1,-20);
INSERT INTO vm116_q_ledger VALUES(3,10,2,5);
INSERT INTO vm116_q_ledger VALUES(4,20,1,7);
COMMIT;
SELECT id,account_id,ROW_NUMBER() OVER(PARTITION BY account_id ORDER BY event_order,id) AS pos,
 SUM(amount) OVER(PARTITION BY account_id ORDER BY event_order,id
 ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS balance
 FROM vm116_q_ledger ORDER BY account_id,event_order,id;
-- Expected running totals 100,80,85; separate account 7.
CREATE TABLE vm116_q_node(id NUMBER(19) PRIMARY KEY,parent_id NUMBER(19));
INSERT INTO vm116_q_node VALUES(4,NULL);
INSERT INTO vm116_q_node VALUES(5,4);
INSERT INTO vm116_q_node VALUES(6,5);
COMMIT;
-- Oracle recursive subquery factoring; no RECURSIVE keyword.
WITH walk(id,depth) AS (
 SELECT id,0 FROM vm116_q_node WHERE id=4
 UNION ALL
 SELECT n.id,w.depth+1 FROM walk w JOIN vm116_q_node n ON n.parent_id=w.id WHERE w.depth<3
)
SELECT id,depth FROM walk ORDER BY depth,id;
-- Expected (4,0),(5,1),(6,2). See VM-29 for explicit cycle policy.
PROMPT Manual assertions and displayed expected values are not Oracle ORM evidence. Record actual results.
ROLLBACK;
