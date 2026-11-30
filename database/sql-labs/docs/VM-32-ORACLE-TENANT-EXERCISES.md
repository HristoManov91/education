# VM-32 — Oracle 19c tenant isolation manual exercises

> [Main multi-tenancy lesson](../../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md). Manual-only, not executed. Oracle DBMS_RLS is EE-only. Ask DBA to provision a new disposable PDB/schema and the three local lab users listed in [setup](../sql/oracle/vm32-vpd-tenant.sql). No production data, no shared DB, no SYS/exempt policy account for negative tests. Credentials supplied separately by authorized DBA; never commit them. Verify exact edition/licensing and least grants. All DDL/policy registration outside business TX.

## 1. Separate schema is name resolution, not permissions

Using two independent least-privileged schema users in lab, create identically named local table in each via authorized owner setup. Verify SESSION_USER and CURRENT_SCHEMA separately:
```sql
SELECT SYS_CONTEXT('USERENV','SESSION_USER'), SYS_CONTEXT('USERENV','CURRENT_SCHEMA') FROM dual;
ALTER SESSION SET CURRENT_SCHEMA = VM32_BETA;
```
Under VM32_ALPHA the session identity remains VM32_ALPHA. Access to BETA's private ungranted table must fail; changing CURRENT_SCHEMA does not grant access. Restore CURRENT_SCHEMA before pool reuse. Session changes can survive commit/rollback; prove actual reset or discard connection. Separate credentials avoid broadly privileged schema switching. Compare PG current_schema/search_path. A PDB/service target is distinct from a schema in a PDB.

## 2. Database-enforced row policy with real DB identity

Run [setup script](../sql/oracle/vm32-vpd-tenant.sql) as VM32_OWNER; it installs a policy on synthetic shared rows. Independently log in as VM32_ALPHA and VM32_BETA. Do not grant EXEMPT ACCESS POLICY or DDL. SQL*Plus autocommit OFF. As each runtime user execute:
```sql
SELECT tenant_id,id,title FROM VM32_OWNER.vm32_tenant_doc ORDER BY id;
```
Expected exactly own row with id 1. In ALPHA session:
```sql
UPDATE VM32_OWNER.vm32_tenant_doc SET title='should not change'
WHERE tenant_id='VM32_BETA' AND id=1;
-- expected 0 rows
INSERT INTO VM32_OWNER.vm32_tenant_doc VALUES ('VM32_BETA',2,'bad','bad');
-- expected policy violation (normally ORA-28115)
ROLLBACK;
UPDATE VM32_OWNER.vm32_tenant_doc SET tenant_id='VM32_BETA', id=3
WHERE tenant_id='VM32_ALPHA' AND id=1;
-- expected policy violation; rollback whole unit
ROLLBACK;
UPDATE VM32_OWNER.vm32_tenant_doc SET title='alpha updated' WHERE id=1;
-- expected one row
COMMIT;
```
Run DELETE with explicit other tenant, expect 0. Check BETA still reads only beta row. Check own updates and rollbacks from fresh sessions. If unexpected result, record actual Oracle error/row count, don't consider passing. Runtime user changes CURRENT_SCHEMA must not change policy's SESSION_USER. Compare same physical pool session context; this example uses distinct credentials rather than a mutable shared app session tenant. For shared login design trusted package/application context; ensure unset context fails closed, verify clear/reset on success and exception, no arbitrary setter or CLIENT_IDENTIFIER-based authentication. Tests should use ordinary users, not policy-exempt account. Capture actual generated Hibernate SQL with real Oracle driver separately (not included). Dispose of isolated schema/PDB with DBA after exercise.

## References
[Oracle DBMS_RLS](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_RLS.html), [VPD security guide](https://docs.oracle.com/en/database/oracle/oracle-database/19/dbseg/using-oracle-vpd-to-control-data-access.html), [ALTER SESSION](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/ALTER-SESSION.html), [DBMS_SESSION](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_SESSION.html).
