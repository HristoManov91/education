-- Oracle19c MANUAL-ONLY. Fresh disposable schema; DDL implicitly commits.
-- Never use on a production schema. Expected assertions, not observed Oracle results.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
CREATE TABLE vm116_di_account(id NUMBER PRIMARY KEY);
INSERT ALL INTO vm116_di_account VALUES(1) INTO vm116_di_account VALUES(2) SELECT 1 FROM dual;
CREATE TABLE vm116_di_weak_details(id NUMBER PRIMARY KEY,account_id NUMBER NOT NULL REFERENCES vm116_di_account(id));
CREATE TABLE vm116_di_unique_details(id NUMBER PRIMARY KEY,account_id NUMBER NOT NULL UNIQUE REFERENCES vm116_di_account(id));
CREATE TABLE vm116_di_shared_details(account_id NUMBER PRIMARY KEY REFERENCES vm116_di_account(id));
CREATE TABLE vm116_di_parent(tenant_id NUMBER NOT NULL,id NUMBER NOT NULL,PRIMARY KEY(tenant_id,id));
INSERT ALL INTO vm116_di_parent VALUES(10,1) INTO vm116_di_parent VALUES(20,2) SELECT 1 FROM dual;
CREATE TABLE vm116_di_simple(id NUMBER PRIMARY KEY,tenant_id NUMBER,parent_id NUMBER,
 FOREIGN KEY(tenant_id,parent_id) REFERENCES vm116_di_parent(tenant_id,id));
-- Oracle19c: emulate MATCH FULL using ordinary composite FK and explicit all-or-none check.
CREATE TABLE vm116_di_full(id NUMBER PRIMARY KEY,tenant_id NUMBER,parent_id NUMBER,
 FOREIGN KEY(tenant_id,parent_id) REFERENCES vm116_di_parent(tenant_id,id),
 CHECK((tenant_id IS NULL AND parent_id IS NULL) OR (tenant_id IS NOT NULL AND parent_id IS NOT NULL)));
CREATE TABLE vm116_di_tenant(id NUMBER PRIMARY KEY);
INSERT INTO vm116_di_tenant VALUES(30);
CREATE TABLE vm116_di_user(tenant_id NUMBER REFERENCES vm116_di_tenant(id),id NUMBER,PRIMARY KEY(tenant_id,id));
INSERT ALL INTO vm116_di_user VALUES(30,1) INTO vm116_di_user VALUES(30,2) SELECT 1 FROM dual;
CREATE TABLE vm116_di_owned(tenant_id NUMBER,id NUMBER,PRIMARY KEY(tenant_id,id),
 FOREIGN KEY(tenant_id,id) REFERENCES vm116_di_user(tenant_id,id) ON DELETE CASCADE);
-- Retain mandatory tenant while NULLing BOTH columns of the optional author reference.
CREATE TABLE vm116_di_document(id NUMBER PRIMARY KEY,tenant_id NUMBER NOT NULL REFERENCES vm116_di_tenant(id),
 author_tenant_id NUMBER,author_id NUMBER,
 FOREIGN KEY(author_tenant_id,author_id) REFERENCES vm116_di_user(tenant_id,id) ON DELETE SET NULL,
 CHECK((author_tenant_id IS NULL AND author_id IS NULL) OR
       (author_tenant_id IS NOT NULL AND author_id IS NOT NULL AND author_tenant_id=tenant_id)));
CREATE TABLE vm116_di_reference(id NUMBER PRIMARY KEY,tenant_id NUMBER NOT NULL,user_id NUMBER NOT NULL,
 FOREIGN KEY(tenant_id,user_id) REFERENCES vm116_di_user(tenant_id,id));
INSERT INTO vm116_di_owned VALUES(30,1);
INSERT INTO vm116_di_document VALUES(1,30,30,1);
INSERT INTO vm116_di_reference VALUES(1,30,2);
CREATE TABLE vm116_di_weak_asset(id NUMBER PRIMARY KEY,kind VARCHAR2(10) NOT NULL,capacity NUMBER,
 CHECK(kind<>'VAN' OR capacity>0));
CREATE TABLE vm116_di_asset(id NUMBER PRIMARY KEY,kind VARCHAR2(10) NOT NULL,capacity NUMBER,flight_minutes NUMBER,
 CHECK((kind='VAN' AND capacity IS NOT NULL AND capacity>0 AND flight_minutes IS NULL) OR
 (kind='DRONE' AND flight_minutes IS NOT NULL AND flight_minutes>0 AND capacity IS NULL)));
CREATE TABLE vm116_di_base(id NUMBER PRIMARY KEY,kind VARCHAR2(10) NOT NULL CHECK(kind IN('VAN','DRONE')),UNIQUE(id,kind));
CREATE TABLE vm116_di_van(id NUMBER PRIMARY KEY,kind VARCHAR2(10) NOT NULL CHECK(kind='VAN'),capacity NUMBER NOT NULL CHECK(capacity>0),
 FOREIGN KEY(id,kind) REFERENCES vm116_di_base(id,kind));
CREATE TABLE vm116_di_drone(id NUMBER PRIMARY KEY,kind VARCHAR2(10) NOT NULL CHECK(kind='DRONE'),flight_minutes NUMBER NOT NULL CHECK(flight_minutes>0),
 FOREIGN KEY(id,kind) REFERENCES vm116_di_base(id,kind));
INSERT ALL INTO vm116_di_base VALUES(1,'VAN') INTO vm116_di_base VALUES(2,'DRONE') INTO vm116_di_base VALUES(3,'VAN') SELECT 1 FROM dual;
CREATE TABLE vm116_di_position(id NUMBER PRIMARY KEY,position NUMBER NOT NULL,
 CONSTRAINT vm116_di_uq_position UNIQUE(position) DEFERRABLE INITIALLY IMMEDIATE);
INSERT ALL INTO vm116_di_position VALUES(1,1) INTO vm116_di_position VALUES(2,2) SELECT 1 FROM dual;
CREATE TABLE vm116_di_legacy(id NUMBER PRIMARY KEY,amount NUMBER NOT NULL);
INSERT ALL INTO vm116_di_legacy VALUES(1,-5) INTO vm116_di_legacy VALUES(2,10) SELECT 1 FROM dual;
COMMIT;

DECLARE
 n NUMBER;
 PROCEDURE eq(actual NUMBER, expected NUMBER, label VARCHAR2) IS
 BEGIN
  IF actual IS NULL OR actual<>expected THEN RAISE_APPLICATION_ERROR(-20901,label); END IF;
 END;
 PROCEDURE fails(stmt VARCHAR2, expected NUMBER) IS
 BEGIN
  EXECUTE IMMEDIATE stmt;
  RAISE_APPLICATION_ERROR(-20902,'Expected statement failure');
 EXCEPTION WHEN OTHERS THEN IF SQLCODE<>expected THEN RAISE; END IF;
 END;
BEGIN
 INSERT INTO vm116_di_weak_details VALUES(1,1);
 INSERT INTO vm116_di_weak_details VALUES(2,1);
 SELECT COUNT(*) INTO n FROM vm116_di_weak_details; eq(n,2,'FK alone permits duplicates');
 INSERT INTO vm116_di_unique_details VALUES(1,1);
 fails('INSERT INTO vm116_di_unique_details VALUES(2,1)',-1);
 INSERT INTO vm116_di_shared_details VALUES(1);
 fails('INSERT INTO vm116_di_shared_details VALUES(1)',-1);
 fails('INSERT INTO vm116_di_shared_details VALUES(99)',-2291);
 SELECT COUNT(*) INTO n FROM vm116_di_account a LEFT JOIN vm116_di_shared_details d ON d.account_id=a.id WHERE d.account_id IS NULL;
 eq(n,1,'Parent may exist without child');
 INSERT INTO vm116_di_simple VALUES(1,999,NULL);
 INSERT INTO vm116_di_simple VALUES(2,NULL,999);
 fails('INSERT INTO vm116_di_simple VALUES(3,10,2)',-2291);
 INSERT INTO vm116_di_full VALUES(1,NULL,NULL);
 INSERT INTO vm116_di_full VALUES(2,10,1);
 fails('INSERT INTO vm116_di_full VALUES(3,999,NULL)',-2290);
 fails('INSERT INTO vm116_di_full VALUES(4,10,2)',-2291);

 fails('DELETE FROM vm116_di_user WHERE tenant_id=30 AND id=2',-2292);
 SAVEPOINT before_delete;
 DELETE FROM vm116_di_user WHERE tenant_id=30 AND id=1;
 SELECT COUNT(*) INTO n FROM vm116_di_owned; eq(n,0,'Cascade');
 SELECT COUNT(*) INTO n FROM vm116_di_document WHERE tenant_id=30 AND author_tenant_id IS NULL AND author_id IS NULL;
 eq(n,1,'Optional reference cleared, tenant retained');
 ROLLBACK TO before_delete;
 SELECT COUNT(*) INTO n FROM vm116_di_owned; eq(n,1,'Cascade rollback');

 INSERT INTO vm116_di_weak_asset VALUES(1,'VAN',NULL);
 INSERT INTO vm116_di_asset VALUES(1,'VAN',10,NULL);
 INSERT INTO vm116_di_asset VALUES(2,'DRONE',NULL,20);
 fails(q'[INSERT INTO vm116_di_asset VALUES(3,'VAN',NULL,NULL)]',-2290);
 fails(q'[INSERT INTO vm116_di_asset VALUES(3,'DRONE',10,20)]',-2290);
 fails(q'[INSERT INTO vm116_di_asset VALUES(3,'OTHER',NULL,NULL)]',-2290);
 fails('INSERT INTO vm116_di_asset VALUES(3,NULL,10,NULL)',-1400);
 INSERT INTO vm116_di_van VALUES(1,'VAN',10);
 INSERT INTO vm116_di_drone VALUES(2,'DRONE',20);
 fails(q'[INSERT INTO vm116_di_drone VALUES(1,'DRONE',30)]',-2291);
 SELECT COUNT(*) INTO n FROM vm116_di_base b LEFT JOIN vm116_di_van v ON v.id=b.id LEFT JOIN vm116_di_drone d ON d.id=b.id WHERE v.id IS NULL AND d.id IS NULL;
 eq(n,1,'Joined model still permits missing subtype');
END;
/
COMMIT;

-- Constraint timing and position swap. Use new transaction; do not interleave DDL.
SET CONSTRAINTS vm116_di_uq_position DEFERRED;
UPDATE vm116_di_position SET position=2 WHERE id=1;
UPDATE vm116_di_position SET position=1 WHERE id=2;
SET CONSTRAINTS vm116_di_uq_position IMMEDIATE;
COMMIT;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM vm116_di_position WHERE (id=1 AND position=2) OR (id=2 AND position=1);
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20903,'Swap mismatch'); END IF;
END;
/
-- Negative deferred commit exercise separately in EXERCISES; do not treat failed COMMIT as success.

-- Existing bad data remains until validation. DDL commits implicitly.
ALTER TABLE vm116_di_legacy ADD CONSTRAINT vm116_di_amount CHECK(amount>=0) ENABLE NOVALIDATE;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM user_constraints WHERE constraint_name='VM116_DI_AMOUNT' AND status='ENABLED' AND validated='NOT VALIDATED';
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20904,'Expected enabled not validated'); END IF;
 BEGIN
  INSERT INTO vm116_di_legacy VALUES(3,-1);
  RAISE_APPLICATION_ERROR(-20905,'New invalid row unexpectedly accepted');
 EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2290 THEN RAISE; END IF;
 END;
 SELECT COUNT(*) INTO n FROM vm116_di_legacy WHERE amount<0;
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20906,'Legacy row should remain'); END IF;
END;
/
-- Deliberate validation failure. DDL is isolated; not part of an application transaction.
DECLARE
BEGIN
 EXECUTE IMMEDIATE 'ALTER TABLE vm116_di_legacy ENABLE VALIDATE CONSTRAINT vm116_di_amount';
 RAISE_APPLICATION_ERROR(-20907,'Expected legacy validation error');
EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2293 THEN RAISE; END IF;
END;
/
UPDATE vm116_di_legacy SET amount=0 WHERE id=1;
COMMIT;
ALTER TABLE vm116_di_legacy ENABLE VALIDATE CONSTRAINT vm116_di_amount;
DECLARE n NUMBER;
BEGIN
 SELECT COUNT(*) INTO n FROM user_constraints WHERE constraint_name='VM116_DI_AMOUNT' AND status='ENABLED' AND validated='VALIDATED';
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20908,'Expected validated constraint'); END IF;
END;
/

CREATE TABLE vm116_di_index_child(id NUMBER PRIMARY KEY,tenant_id NUMBER NOT NULL,parent_id NUMBER NOT NULL,
 FOREIGN KEY(tenant_id,parent_id) REFERENCES vm116_di_parent(tenant_id,id));
-- Inspect leading key columns before and after creating explicit FK index.
SELECT i.index_name,i.uniqueness,c.column_position,c.column_name FROM user_indexes i
 JOIN user_ind_columns c ON c.index_name=i.index_name AND c.table_name=i.table_name
 WHERE i.table_name='VM116_DI_INDEX_CHILD' ORDER BY i.index_name,c.column_position;
CREATE INDEX vm116_di_idx_full ON vm116_di_index_child(tenant_id,parent_id,id);
SELECT i.index_name,i.uniqueness,c.column_position,c.column_name FROM user_indexes i
 JOIN user_ind_columns c ON c.index_name=i.index_name AND c.table_name=i.table_name
 WHERE i.table_name='VM116_DI_INDEX_CHILD' ORDER BY i.index_name,c.column_position;
PROMPT Expected assertions only. Oracle execution not claimed.
