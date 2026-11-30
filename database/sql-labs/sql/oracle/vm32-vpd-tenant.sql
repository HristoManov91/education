-- Oracle 19c EE manual-only; NOT executed. Disposable authorized PDB/schema only.
-- DBA must provision local users VM32_OWNER, VM32_ALPHA, VM32_BETA with
-- unique credentials out-of-band. Connect as VM32_OWNER (not SYS).
-- Owner needs table/procedure creation quota/privileges and direct EXECUTE on DBMS_RLS.
-- Runtime users need CREATE SESSION; no DBA, EXEMPT ACCESS POLICY or DDL rights.
-- Policy registration and DDL commit; never run inside app transaction.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

BEGIN
  IF SYS_CONTEXT('USERENV','SESSION_USER') <> 'VM32_OWNER' THEN
    RAISE_APPLICATION_ERROR(-20701,'Run as VM32_OWNER in the disposable lab');
  END IF;
END;
/
CREATE TABLE vm32_tenant_doc(
  tenant_id VARCHAR2(40 CHAR) NOT NULL,
  id NUMBER(19,0) NOT NULL,
  business_key VARCHAR2(80 CHAR) NOT NULL,
  title VARCHAR2(200 CHAR) NOT NULL,
  PRIMARY KEY (tenant_id,id),
  UNIQUE (tenant_id,business_key)
);
INSERT INTO vm32_tenant_doc VALUES ('VM32_ALPHA',1,'common','alpha only');
INSERT INTO vm32_tenant_doc VALUES ('VM32_BETA',1,'common','beta only');
COMMIT;

CREATE OR REPLACE FUNCTION vm32_policy (
  object_schema IN VARCHAR2,
  object_name IN VARCHAR2
) RETURN VARCHAR2 AUTHID DEFINER IS
BEGIN
  -- Same predicate expression for any caller, evaluated using actual session user.
  -- No dynamic concatenation of user input and no arbitrary context setter.
  RETURN 'tenant_id = SYS_CONTEXT(''USERENV'',''SESSION_USER'')';
END;
/
SHOW ERRORS
BEGIN
  DBMS_RLS.ADD_POLICY(
    object_schema=>'VM32_OWNER', object_name=>'VM32_TENANT_DOC',
    policy_name=>'VM32_TENANT_SCOPE', function_schema=>'VM32_OWNER',
    policy_function=>'VM32_POLICY',
    statement_types=>'SELECT,INSERT,UPDATE,DELETE',
    update_check=>TRUE,
    policy_type=>DBMS_RLS.DYNAMIC);
END;
/
GRANT SELECT, INSERT, UPDATE, DELETE ON vm32_tenant_doc TO VM32_ALPHA;
GRANT SELECT, INSERT, UPDATE, DELETE ON vm32_tenant_doc TO VM32_BETA;

PROMPT Open independent VM32_ALPHA and VM32_BETA sessions.
PROMPT Follow VM-32-ORACLE-TENANT-EXERCISES.md; no Oracle runtime validation claimed.
