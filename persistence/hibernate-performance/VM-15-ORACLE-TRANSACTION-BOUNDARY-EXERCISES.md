# VM-05/06/15 — Oracle19c manual transaction ownership and JTA exercise

[Chapter](docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md). Manual-only. Run on an authorized disposable Oracle19c schema and actual supported ojdbc driver. Disable client auto-commit and verify database service/PDB, schema and user. Do not reuse existing objects or run against production. DDL implicitly commits; separate setup from the DML exercise.

~~~sql
CREATE TABLE edu_ad_ora_doc(id NUMBER(19) PRIMARY KEY);
CREATE TABLE edu_ad_ora_receipt(id NUMBER(19) PRIMARY KEY);
CREATE TABLE edu_ad_ora_independent(id NUMBER(19) PRIMARY KEY);
~~~

1. Configure a separate Spring local test context with one EntityManagerFactory, JpaTransactionManager and JdbcTemplate using the same actual DataSource. Use Oracle-reviewed mappings and explicit DDL. Persist and flush one JPA document, select it through JdbcTemplate, write the receipt. Use SYS_CONTEXT('USERENV','SID') for a session diagnostic; in RAC include instance and PDB. Use DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE) in PL/SQL where allowed (not a SQL BOOLEAN literal). Verify both accesses use the intended connection/transaction; do not compare the Oracle identifier format to PG xid8.
2. Throw a runtime exception after both writes; fresh connection must find neither row. Repeat successful commit. Deliberately use a second raw connection to write independent table and commit it before throwing; prove that row survives the local rollback. Do not treat this as global coordination.
3. In separate sessions demonstrate statement vs transaction snapshots. For SERIALIZABLE start with SET TRANSACTION ISOLATION LEVEL SERIALIZABLE before the first transaction statement, read a row, have B update and commit the same row, then try conflicting UPDATE in A; expect ORA-08177 in the appropriate conflict scenario and rollback/retry entire unit. Oracle19c does not support a separate REPEATABLE READ isolation level. Verify actual JDBC setTransactionIsolation/getTransactionIsolation and DB behavior; annotations alone are insufficient.
4. Adapt NEVER/MANDATORY/NOT_SUPPORTED and ALL_EXCEPTIONS/explicit noRollbackFor tests with real Oracle datasource and isolated context. Observe lease ownership; NOT_SUPPORTED does not release the suspended transaction's connection. For strict inner REQUIRED isolation mismatch verify Spring rejection before attempting unsupported Oracle levels.

XA/JTA is a separate authorized lab, not a SQL*Plus simulation. Select exact compatible Oracle XA driver and Jakarta coordinator integration, persistent recovery log, two independently configured resource managers (or a documented valid topology), distinct resource names and DBA-reviewed recovery privileges. Verify enlistment, two-phase commit/rollback, prepare failure, coordinator interruption before/after durable decision, recovery after restart and no leaked in-doubt branches. Inspect applicable Oracle recovery views/manager logs; do not issue COMMIT FORCE/ROLLBACK FORCE as a routine repair or copy PG max_prepared_transactions settings. Test actual error and recovery behavior; no Oracle XA execution or coordinator evidence is recorded.

Cleanup only the exact disposable tables created above after resolving all owned lab transactions:
~~~sql
DROP TABLE edu_ad_ora_independent;
DROP TABLE edu_ad_ora_receipt;
DROP TABLE edu_ad_ora_doc;
~~~
