-- Oracle 19c, MANUAL only: disposable PDB, never production.
-- Run each section in a separate connection with the stated identity.
-- Choose fresh dedicated users; passwords entered at provisioning, never committed.
-- 1. DBA: provision SEC02_OWNER with CREATE SESSION, CREATE TABLE and bounded quota
--    on the lab tablespace; provision SEC02_RUNTIME with CREATE SESSION only.
--    No DBA, RESOURCE, ANY privileges, owner role membership or grants to PUBLIC.
-- 2. Connect SEC02_OWNER:
CREATE TABLE documents (id NUMBER(10) PRIMARY KEY, title VARCHAR2(100) NOT NULL);
CREATE TABLE private_notes (id NUMBER(10) PRIMARY KEY, note VARCHAR2(100));
INSERT INTO documents VALUES (1, 'draft');
INSERT INTO private_notes VALUES (1, 'fixture');
COMMIT;
GRANT SELECT, INSERT, UPDATE ON documents TO SEC02_RUNTIME;
-- 3. Connect SEC02_RUNTIME: positive checks.
-- Execute in a separate session using that login, not as the owner/DBA.
SELECT title FROM SEC02_OWNER.documents WHERE id = 1;
UPDATE SEC02_OWNER.documents SET title = 'approved' WHERE id = 1;
SELECT title FROM SEC02_OWNER.documents WHERE id = 1;
ROLLBACK;
-- 4. Negative checks: execute individually only as SEC02_RUNTIME.
-- Expected: ORA-00942 or ORA-01031 according to operation/visibility.
-- SELECT note FROM SEC02_OWNER.private_notes;
-- ALTER TABLE SEC02_OWNER.documents ADD (unexpected NUMBER);
-- DELETE FROM SEC02_OWNER.documents WHERE id = 1;
-- CREATE TABLE unexpected (id NUMBER);
-- No negative statement should succeed. Investigate actual grants if it does.
-- Oracle DDL commits implicitly: do NOT rely on rollback for DDL cleanup.
-- 5. DBA: inspect DBA_SYS_PRIVS, DBA_ROLE_PRIVS, DBA_TAB_PRIVS,
-- including inherited roles and PUBLIC. Remove disposable PDB/users after lab.
