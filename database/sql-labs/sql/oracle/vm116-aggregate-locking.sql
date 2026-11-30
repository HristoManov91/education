-- Oracle 19c manual-only; no Oracle runtime verification.
-- Use a new disposable schema and SQL*Plus/SQLcl, autocommit OFF.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
CREATE TABLE vm116_lock_root (
  id NUMBER(19,0) PRIMARY KEY,
  capacity NUMBER(10,0) NOT NULL,
  version_no NUMBER(19,0) NOT NULL
);
CREATE TABLE vm116_lock_line (
  id NUMBER(19,0) PRIMARY KEY,
  root_id NUMBER(19,0) NOT NULL REFERENCES vm116_lock_root(id),
  units NUMBER(10,0) NOT NULL CHECK(units >= 0),
  version_no NUMBER(19,0) NOT NULL
);
CREATE INDEX vm116_lock_line_root_ix ON vm116_lock_line(root_id);
INSERT INTO vm116_lock_root VALUES(1,100,0);
INSERT INTO vm116_lock_root VALUES(2,100,0);
INSERT INTO vm116_lock_root VALUES(3,100,0);
INSERT INTO vm116_lock_line VALUES(11,1,40,0);
INSERT INTO vm116_lock_line VALUES(12,1,40,0);
INSERT INTO vm116_lock_line VALUES(21,2,40,0);
INSERT INTO vm116_lock_line VALUES(22,2,40,0);
INSERT INTO vm116_lock_line VALUES(31,3,40,0);
INSERT INTO vm116_lock_line VALUES(32,3,40,0);
COMMIT;

-- Conditional update proof; rollback version bump.
DECLARE n NUMBER;
BEGIN
  UPDATE vm116_lock_root SET version_no=version_no+1 WHERE id=3 AND version_no=0;
  IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20601,'Expected CAS success'); END IF;
  UPDATE vm116_lock_root SET version_no=version_no+1 WHERE id=3 AND version_no=0;
  IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20602,'Expected stale CAS rejection'); END IF;
  ROLLBACK;
  SELECT version_no INTO n FROM vm116_lock_root WHERE id=3;
  IF n<>0 THEN RAISE_APPLICATION_ERROR(-20603,'Version bump must roll back'); END IF;
END;
/
ROLLBACK;
-- Leave committed fixtures for the separate two-session exercise.
SELECT r.id,r.capacity,r.version_no,SUM(l.units) AS total
 FROM vm116_lock_root r JOIN vm116_lock_line l ON l.root_id=r.id
 GROUP BY r.id,r.capacity,r.version_no ORDER BY r.id;
PROMPT Review expected total 80/root version 0 for each root.
PROMPT Continue with ORACLE-JPA-LOCKING-EXERCISES.md in two physical sessions.
