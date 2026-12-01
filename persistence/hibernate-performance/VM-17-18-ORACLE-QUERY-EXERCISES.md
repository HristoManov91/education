# VM-17/18 — Oracle19c manual query and fetch-size exercise

[Chapter](docs/VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md). **Manual-only** in an authorized disposable test schema using the actual 19c database and a supported ojdbc client. No Oracle execution is recorded. Do not run against production objects; DDL implicitly commits.

~~~sql
CREATE TABLE edu_ab_manual (
  id NUMBER(19) PRIMARY KEY,
  tenant_id NUMBER(19) NOT NULL,
  status VARCHAR2(20) NOT NULL,
  title VARCHAR2(100) NOT NULL,
  priority NUMBER(10) NOT NULL,
  large_payload VARCHAR2(500) NOT NULL,
  version_no NUMBER(19) NOT NULL
);
INSERT INTO edu_ab_manual VALUES(1,10,'OPEN','needle',0,'private-1',0);
INSERT INTO edu_ab_manual VALUES(2,10,'CLOSED','needle',5,'private-2',0);
INSERT INTO edu_ab_manual VALUES(3,10,'OPEN','other',7,'private-3',0);
INSERT INTO edu_ab_manual VALUES(4,20,'CLOSED','needle',0,'foreign-4',0);
INSERT INTO edu_ab_manual VALUES(5,20,'OPEN','other',0,'foreign-5',0);
INSERT INTO edu_ab_manual VALUES(6,10,'CLOSED','other',0,'private-6',0);
COMMIT;

-- Probe default vs ignored priority: 1 vs 1,2.
SELECT id FROM edu_ab_manual WHERE tenant_id=10 AND title='needle' AND priority=0 ORDER BY id;
SELECT id FROM edu_ab_manual WHERE tenant_id=10 AND title='needle' ORDER BY id;

-- QBE matchingAny-like negative case: foreign id 4 appears.
SELECT id FROM edu_ab_manual WHERE tenant_id=10 OR title='needle' ORDER BY id;
-- Grouped mandatory scope: 1,2,3.
SELECT id FROM edu_ab_manual WHERE tenant_id=10 AND (status='OPEN' OR title='needle') ORDER BY id;
-- Projected Slice-like fetch page size + 1: returns 3 rows, keep first 2.
SELECT id,title FROM edu_ab_manual WHERE tenant_id=10 AND (status='OPEN' OR title='needle')
ORDER BY id FETCH FIRST 3 ROWS ONLY;
SELECT CASE WHEN '' IS NULL THEN 'NULL' ELSE 'NOT NULL' END FROM dual;

-- A versioned write of one permitted field; expect one affected row.
UPDATE edu_ab_manual SET title='renamed',version_no=version_no+1
WHERE id=1 AND tenant_id=10 AND version_no=0;
-- Repeating the stale version should affect zero rows; reject at application boundary.
UPDATE edu_ab_manual SET title='stale',version_no=version_no+1
WHERE id=1 AND tenant_id=10 AND version_no=0;
SELECT title,large_payload,version_no FROM edu_ab_manual WHERE id=1;
-- renamed, private-1, 1
ROLLBACK;
~~~

For an actual Oracle JDBC resource test use an independently configured approved DataSource, not the PG URL. Example procedure, inside the owner of the connection/transaction:

~~~java
String sql = "select id,title from edu_ab_manual where tenant_id=? order by id";
try (Connection c = dataSource.getConnection()) {
    c.setAutoCommit(false);
    try {
        try (PreparedStatement ps = c.prepareStatement(sql,
                ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            ps.setLong(1, 10);
            ps.setFetchSize(2); // standard JDBC, not an Oracle proprietary prefetch call
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    // For a controlled test assert the sequence 1,2,3,6.
                    consume(rs.getLong(1), rs.getString(2));
                }
            }
        }
        c.commit();
    } catch (SQLException | RuntimeException e) {
        try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
        throw e;
    }
}
~~~

The snippet is illustrative JDBC code (consume/DataSource supplied by the harness), not a new executable Oracle test. Repeat with fetch sizes 1 and 10; assert identical ordered IDs and close on consumer failure. Record actual driver version, fetch-size settings, connection return, and separate instrumentation if measuring round trips or memory. Oracle row prefetch and LOB prefetch differ; do not mix proprietary row-prefetch APIs with standard fetch-size APIs. The explicit local transaction in the snippet is for lifecycle, not a claim that Oracle needs PG-style autocommit=false for incremental fetch.

For true Spring/Hibernate Oracle evidence, run the shared contracts against a separate reviewed Oracle19c configuration and inspect generated SQL/binds, driver behavior, resource ownership, empty string and numeric mappings. The SQL above does not prove repository proxy behavior. Cleanup only the created table:

~~~sql
DROP TABLE edu_ab_manual;
~~~
