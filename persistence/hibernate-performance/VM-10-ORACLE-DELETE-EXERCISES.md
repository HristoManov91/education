# VM-10 — Oracle19c manual association deletion exercises

[Chapter](docs/VM-10-ASSOCIATION-DELETE-LIFECYCLE.md). Run only in an authorized disposable test schema, using a supported Oracle19c driver/client. Disable client auto-commit; DDL implicitly commits. Never run on existing production tables. No Oracle execution is recorded here.

~~~sql
CREATE TABLE edu_aa_m_root(id NUMBER(19) PRIMARY KEY, version_no NUMBER(19) NOT NULL);
CREATE TABLE edu_aa_m_child(id NUMBER(19) PRIMARY KEY, root_id NUMBER(19) NOT NULL,
  version_no NUMBER(19) NOT NULL,
  CONSTRAINT edu_aa_m_c_fk FOREIGN KEY(root_id) REFERENCES edu_aa_m_root(id));
CREATE INDEX edu_aa_m_c_ix ON edu_aa_m_child(root_id);
CREATE TABLE edu_aa_m_vote(id NUMBER(19) PRIMARY KEY, child_id NUMBER(19) NOT NULL,
  version_no NUMBER(19) NOT NULL,
  CONSTRAINT edu_aa_m_v_fk FOREIGN KEY(child_id) REFERENCES edu_aa_m_child(id));
CREATE INDEX edu_aa_m_v_ix ON edu_aa_m_vote(child_id);
INSERT INTO edu_aa_m_root VALUES(1,0);
INSERT INTO edu_aa_m_child VALUES(11,1,0);
INSERT INTO edu_aa_m_vote VALUES(111,11,0);
COMMIT;

-- Negative: expect ORA-02292. Roll back the unit even though Oracle normally
-- rolls back the failed DML statement, unlike an aborted PG transaction.
DELETE FROM edu_aa_m_root WHERE id=1;
ROLLBACK;

-- Explicit ordered bulk cleanup: expect one affected row each.
DELETE FROM edu_aa_m_vote WHERE child_id IN
  (SELECT id FROM edu_aa_m_child WHERE root_id=1);
DELETE FROM edu_aa_m_child WHERE root_id=1;
DELETE FROM edu_aa_m_root WHERE id=1;
ROLLBACK;
SELECT COUNT(*) FROM edu_aa_m_root WHERE id=1;
SELECT COUNT(*) FROM edu_aa_m_child WHERE root_id=1;
SELECT COUNT(*) FROM edu_aa_m_vote WHERE child_id=11;
-- Expect 1,1,1.

-- A reads child version 0. In B (another session):
UPDATE edu_aa_m_child SET version_no=version_no+1 WHERE id=11;
COMMIT;
-- In A, try deepest delete followed by stale version predicate:
DELETE FROM edu_aa_m_vote WHERE id=111 AND version_no=0;
DELETE FROM edu_aa_m_child WHERE id=11 AND version_no=0;
-- Expect affected-row counts 1 then 0; application must reject and rollback.
ROLLBACK;
SELECT version_no FROM edu_aa_m_child WHERE id=11;
SELECT COUNT(*) FROM edu_aa_m_vote WHERE id=111;
-- Expect 1 and 1.

CREATE TABLE edu_aa_m_dbp(id NUMBER(19) PRIMARY KEY);
CREATE TABLE edu_aa_m_dbc(id NUMBER(19) PRIMARY KEY, parent_id NUMBER(19) NOT NULL,
  CONSTRAINT edu_aa_m_db_fk FOREIGN KEY(parent_id) REFERENCES edu_aa_m_dbp(id) ON DELETE CASCADE);
CREATE INDEX edu_aa_m_db_ix ON edu_aa_m_dbc(parent_id);
INSERT INTO edu_aa_m_dbp VALUES(1);
INSERT INTO edu_aa_m_dbc VALUES(11,1);
COMMIT;
SELECT constraint_name,delete_rule,status FROM user_constraints
WHERE constraint_name='EDU_AA_M_DB_FK';
-- CASCADE, ENABLED.
DELETE FROM edu_aa_m_dbp WHERE id=1;
SELECT COUNT(*) FROM edu_aa_m_dbc WHERE id=11;
-- Expect 0. Rollback restores both.
ROLLBACK;
SELECT COUNT(*) FROM edu_aa_m_dbc WHERE id=11;
-- Expect 1. Repeat delete and COMMIT to test the committed path.
DROP TABLE edu_aa_m_dbc;
DROP TABLE edu_aa_m_dbp;
DROP TABLE edu_aa_m_vote;
DROP TABLE edu_aa_m_child;
DROP TABLE edu_aa_m_root;
~~~

The script verifies database-side semantics only. For ORM callback/version tests use a separate approved 19c test configuration with the correct driver and run the shared test contract after reviewing DDL and SQL. Standard JDBC batching uses addBatch/executeBatch; test actual update counts and rollback, especially for optimistic locking. Do not use proprietary Oracle update batching or pgJDBC rewrite flags in ojdbc. Do not infer Oracle runtime from H2 Oracle mode or PostgreSQL.
