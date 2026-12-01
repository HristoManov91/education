# VM-16 — Oracle 19c manual repository semantics

[Chapter](docs/VM-16-REPOSITORY-DESIGN.md). **Manual-only**. Run in an authorized disposable test schema using SQLcl/SQL*Plus; never in production. The table/column names below are explicit manual SQL, not a claim about the generated Hibernate physical naming strategy. Disable auto-commit. DDL implicitly commits; setup and cleanup are outside the DML rollback exercise. No Oracle execution is recorded here.

~~~sql
CREATE TABLE edu_z_doc_manual (
  id NUMBER(19) PRIMARY KEY,
  tenant_id NUMBER(19) NOT NULL,
  status VARCHAR2(20) NOT NULL,
  title VARCHAR2(100) NOT NULL,
  version_no NUMBER(19) DEFAULT 0 NOT NULL
);
CREATE TABLE edu_z_receipt_manual (
  id NUMBER(19) PRIMARY KEY,
  tenant_id NUMBER(19) NOT NULL
);
INSERT INTO edu_z_doc_manual VALUES (1,10,'OPEN','literal%_title',0);
INSERT INTO edu_z_doc_manual VALUES (2,10,'CLOSED','needle',0);
INSERT INTO edu_z_doc_manual VALUES (3,20,'CLOSED','needle',0);
INSERT INTO edu_z_doc_manual VALUES (4,10,'OPEN','literalXYtitle',0);
INSERT INTO edu_z_doc_manual VALUES (5,20,'OPEN','foreign-open',0);
COMMIT;

-- Unsafe negative example: 1,2,3,4.
SELECT id FROM edu_z_doc_manual
WHERE tenant_id=10 AND status='OPEN' OR title='needle'
ORDER BY id;
-- Safe grouping: 1,2,4.
SELECT id FROM edu_z_doc_manual
WHERE tenant_id=10 AND (status='OPEN' OR title='needle')
ORDER BY id;

-- Manual escape convention (!) is not a promise about Hibernate's escape character.
-- Literal "%_" matches 1; wildcard pattern matches 1,2,4.
SELECT id FROM edu_z_doc_manual WHERE tenant_id=10
AND title LIKE '%!%!_%' ESCAPE '!' ORDER BY id;
SELECT id FROM edu_z_doc_manual WHERE tenant_id=10
AND title LIKE '%_%' ORDER BY id;

-- Bounded keyset scalar reads, then repeat with id>1 and id>4.
SELECT id,title FROM edu_z_doc_manual
WHERE tenant_id=10 AND status='OPEN' AND id>0
ORDER BY id FETCH FIRST 1 ROWS ONLY;
-- Expected first id 1; next id 4; then none.
SELECT CASE WHEN '' IS NULL THEN 'NULL' ELSE 'NOT NULL' END FROM dual;

-- Simulate SQL at flush: update a managed row with version predicate and create receipt.
UPDATE edu_z_doc_manual SET status='PUBLISHED',version_no=version_no+1
WHERE id=1 AND tenant_id=10 AND status='OPEN' AND version_no=0;
-- Expect exactly one changed row.
INSERT INTO edu_z_receipt_manual VALUES (1,10);
ROLLBACK;
SELECT status,version_no FROM edu_z_doc_manual WHERE id=1;
SELECT COUNT(*) FROM edu_z_receipt_manual WHERE id=1;
-- Expected OPEN,0 and 0.
-- Repeat the successful statements and COMMIT; expect PUBLISHED,1 and receipt count 1.
-- Clean up only the two objects created by this run.
DROP TABLE edu_z_receipt_manual;
DROP TABLE edu_z_doc_manual;
~~~

For actual Oracle ORM validation, create a separate approved local test configuration with the correct ojdbc driver and 19c service/schema; run the same seven repository contracts, review schema/physical names, inspect Hibernate-generated SQL/row limits/escape binding and transaction behavior. Do not use H2 Oracle mode as proof of this. The SQL script demonstrates predicate and transaction semantics, not Spring AOP, Hibernate statistics, Jakarta Data or a performance comparison.
