-- Oracle 19c, manual-only, NOT executed. Run ONCE in fresh disposable schema.
-- DDL commits implicitly. Do not run against production.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

-- Negative-control accounts deliberately omit CHECK(balance>=0). Production should enforce it.
CREATE TABLE vm116_tx_account(id NUMBER(10) PRIMARY KEY,balance NUMBER(19,0) NOT NULL);
INSERT ALL INTO vm116_tx_account VALUES(1,100) INTO vm116_tx_account VALUES(2,0)
 INTO vm116_tx_account VALUES(3,100) INTO vm116_tx_account VALUES(4,0)
 INTO vm116_tx_account VALUES(5,100) SELECT 1 FROM dual;
CREATE TABLE vm116_tx_snapshot(id NUMBER(10) PRIMARY KEY,amount NUMBER(10) NOT NULL);
INSERT ALL INTO vm116_tx_snapshot VALUES(1,10) INTO vm116_tx_snapshot VALUES(2,10)
 INTO vm116_tx_snapshot VALUES(11,10) INTO vm116_tx_snapshot VALUES(12,10) SELECT 1 FROM dual;
CREATE TABLE vm116_tx_optional(id NUMBER(10) PRIMARY KEY);
INSERT INTO vm116_tx_optional VALUES(1);
CREATE TABLE vm116_tx_doc(id NUMBER(10) PRIMARY KEY,title VARCHAR2(30),
 stamp TIMESTAMP(0),version NUMBER(19,0) NOT NULL);
INSERT INTO vm116_tx_doc VALUES(1,'initial',TIMESTAMP '2026-01-01 10:00:00.100',0);
INSERT INTO vm116_tx_doc VALUES(2,'initial',TIMESTAMP '2026-01-01 10:00:00.100',0);
COMMIT;

PROMPT Missing destination: debit succeeds but full rollback is required.
DECLARE n NUMBER;
BEGIN
 UPDATE vm116_tx_account SET balance=balance-80 WHERE id=5 AND balance>=80;
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20901,'Debit setup mismatch'); END IF;
 UPDATE vm116_tx_account SET balance=balance+80 WHERE id=99;
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20902,'Unexpected destination'); END IF;
 SELECT balance INTO n FROM vm116_tx_account WHERE id=5;
 IF n<>20 THEN RAISE_APPLICATION_ERROR(-20903,'Pending debit mismatch'); END IF;
END;
/
ROLLBACK;
DECLARE n NUMBER;
BEGIN
 SELECT balance INTO n FROM vm116_tx_account WHERE id=5;
 IF n<>100 THEN RAISE_APPLICATION_ERROR(-20904,'Rollback mismatch'); END IF;
END;
/

PROMPT Oracle ordinary duplicate-key error rolls back statement, not earlier work.
DECLARE n NUMBER;
BEGIN
 INSERT INTO vm116_tx_optional VALUES(2);
 SAVEPOINT optional_work;
 BEGIN
  INSERT INTO vm116_tx_optional VALUES(3);
  INSERT INTO vm116_tx_optional VALUES(1);
  RAISE_APPLICATION_ERROR(-20905,'Expected duplicate key');
 EXCEPTION WHEN DUP_VAL_ON_INDEX THEN
  -- Exception caught INSIDE PL/SQL block; prior successful statements remain pending.
  SELECT COUNT(*) INTO n FROM vm116_tx_optional;
  IF n<>3 THEN RAISE_APPLICATION_ERROR(-20906,'Statement atomicity mismatch'); END IF;
 END;
 ROLLBACK TO optional_work;
 SELECT COUNT(*) INTO n FROM vm116_tx_optional;
 IF n<>2 THEN RAISE_APPLICATION_ERROR(-20907,'Savepoint mismatch'); END IF;
 INSERT INTO vm116_tx_optional VALUES(4);
END;
/
COMMIT;

PROMPT Low-precision timestamp collision versus numeric CAS.
DECLARE stale_stamp TIMESTAMP(0); stale_version NUMBER; n NUMBER;
BEGIN
 SELECT stamp INTO stale_stamp FROM vm116_tx_doc WHERE id=1;
 UPDATE vm116_tx_doc SET title='first',stamp=TIMESTAMP '2026-01-01 10:00:00.200'
 WHERE id=1 AND stamp=stale_stamp;
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20908,'First timestamp CAS mismatch'); END IF;
 UPDATE vm116_tx_doc SET title='stale',stamp=TIMESTAMP '2026-01-01 10:00:00.300'
 WHERE id=1 AND stamp=stale_stamp;
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20909,'Expected coarse timestamp collision'); END IF;
 SELECT version INTO stale_version FROM vm116_tx_doc WHERE id=2;
 UPDATE vm116_tx_doc SET title='first',version=version+1 WHERE id=2 AND version=stale_version;
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20910,'First version CAS mismatch'); END IF;
 UPDATE vm116_tx_doc SET title='stale',version=version+1 WHERE id=2 AND version=stale_version;
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20911,'Stale version accepted'); END IF;
 SELECT COUNT(*) INTO n FROM vm116_tx_doc WHERE id=2 AND title='first' AND version=1;
 IF n<>1 THEN RAISE_APPLICATION_ERROR(-20912,'Numeric version mismatch'); END IF;
END;
/
COMMIT;
SELECT * FROM vm116_tx_doc ORDER BY id;
PROMPT Expected: id1 stale, id2 first/version1. No Oracle runtime result claimed.
PROMPT Remaining accounts/snapshot rows are seeded for two-session exercises.
-- Follow EXERCISES-TRANSACTION-ANOMALIES.md with two separate physical sessions.
-- End every open transaction. Drop teaching objects only in disposable schema after both sessions finish.
