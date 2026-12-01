# VM-25/30 — Oracle19c manual schema migration and implicit commit exercise

[Chapter](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md). **Manual only, not Oracle CI evidence.** Use an approved empty disposable schema in the correct PDB/service. Disable client auto-commit and inspect current user/schema/service; stop if any named object exists. Run statements individually and check row counts. DDL implicitly commits; the destructive examples operate only on synthetic data.

## 1. Expand/contract compatibility

~~~sql
SELECT SYS_CONTEXT('USERENV','SESSION_USER') AS session_user,
       SYS_CONTEXT('USERENV','CURRENT_SCHEMA') AS current_schema,
       SYS_CONTEXT('USERENV','CON_NAME') AS container_name
FROM dual;
CREATE TABLE edu_ac_ora_doc (
  id NUMBER(19) PRIMARY KEY,
  title VARCHAR2(80) NOT NULL,
  legacy_note VARCHAR2(80)
);
INSERT INTO edu_ac_ora_doc(id,title,legacy_note) VALUES(1,'original','old note');
COMMIT;
-- New model should fail until status exists.
ALTER TABLE edu_ac_ora_doc ADD (status VARCHAR2(16) DEFAULT 'OPEN' NOT NULL);
ALTER TABLE edu_ac_ora_doc ADD CONSTRAINT edu_ac_ora_status_ck
    CHECK (status IN ('OPEN','PUBLISHED'));
-- Old writer omits status.
INSERT INTO edu_ac_ora_doc(id,title,legacy_note) VALUES(2,'old writer','still supported');
INSERT INTO edu_ac_ora_doc(id,title,status) VALUES(3,'new writer','PUBLISHED');
COMMIT;
SELECT id,title,status FROM edu_ac_ora_doc ORDER BY id;
-- Expected OPEN, OPEN, PUBLISHED.
SELECT column_name,data_type,nullable,data_default FROM user_tab_columns
WHERE table_name='EDU_AC_ORA_DOC' ORDER BY column_id;
SELECT constraint_name,constraint_type,status,validated FROM user_constraints
WHERE table_name='EDU_AC_ORA_DOC';
-- Expect ORA-02290, rollback the unit.
INSERT INTO edu_ac_ora_doc(id,title,status) VALUES(4,'bad','UNKNOWN');
ROLLBACK;
-- Contract only after old mappings/queries/jobs have retired; this is a lab.
ALTER TABLE edu_ac_ora_doc DROP COLUMN legacy_note;
SELECT id,title,status FROM edu_ac_ora_doc ORDER BY id;
-- Old query referencing legacy_note should now fail with ORA-00904.
SELECT legacy_note FROM edu_ac_ora_doc WHERE id=1;
~~~

No SQL BOOLEAN column in 19c. NUMBER(19) needs range validation for Java long; VARCHAR2 empty string becomes NULL. Do not use H2 Oracle mode as real Oracle evidence. To test Hibernate, use separate actual ojdbc/19c context(s) and reviewed vendor-specific Flyway artifacts; inspect resolved owner, physical types, versioned data/history and explicit constraints.

## 2. Partial migration even when rollback is called

~~~sql
CREATE TABLE edu_ac_ora_commit_probe (id NUMBER(10) PRIMARY KEY);
INSERT INTO edu_ac_ora_commit_probe VALUES(1);
-- Do not commit explicitly; the next DDL does.
ALTER TABLE edu_ac_ora_commit_probe ADD (label VARCHAR2(20));
INSERT INTO edu_ac_ora_commit_probe(id,label) VALUES(2,'second');
-- Syntactically valid DDL fails because the column already exists.
ALTER TABLE edu_ac_ora_commit_probe ADD (label VARCHAR2(20));
-- Expect ORA-01430. The preceding DML was implicitly committed before failed DDL.
ROLLBACK;
SELECT id,label FROM edu_ac_ora_commit_probe ORDER BY id;
-- Expected two rows; label column remains. This is why a script is not always atomic.
SELECT column_name,data_type FROM user_tab_columns
WHERE table_name='EDU_AC_ORA_COMMIT_PROBE' ORDER BY column_id;
~~~

Compare existing actual PG transactional-DDL failure tests and the PG nontransactional index failure exercise. Oracle ONLINE index operations have different capabilities and restrictions; verify licensing/edition, exact statement support and lock/undo/redo impact. Inspect USER_INDEXES status and actual definition (partitioned indexes need partition-level checks); do not infer PG invalid-index flags. No Flyway repair/clean command is executed here. Review any real partial failure with a DBA and confirm physical state before correcting history.

Cleanup only the exact objects created in this exercise after checking ownership:
~~~sql
DROP TABLE edu_ac_ora_commit_probe;
DROP TABLE edu_ac_ora_doc;
~~~
