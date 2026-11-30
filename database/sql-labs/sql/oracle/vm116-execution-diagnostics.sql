-- Oracle 19c, manual-only, NOT executed. Run ONCE in fresh disposable schema.
-- Requires table quota, CREATE TABLE/INDEX, DBMS_STATS and approved cursor read privileges.
-- DDL commits implicitly. Do not run against production or shared application schema.
SET SERVEROUTPUT OFF
SET AUTOTRACE OFF
SET AUTOCOMMIT OFF
SET LINESIZE 240
SET PAGESIZE 100
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK

CREATE TABLE vm116_diag_event (
  id NUMBER(10) PRIMARY KEY,
  status VARCHAR2(10) NOT NULL,
  event_time DATE NOT NULL,
  payload VARCHAR2(100) NOT NULL
);
INSERT INTO vm116_diag_event
SELECT LEVEL, CASE WHEN MOD(LEVEL,100)=0 THEN 'RETRY' ELSE 'DONE' END,
       DATE '2026-01-01' + MOD(LEVEL-1,10) + FLOOR((LEVEL-1)/10)/86400,
       RPAD('x',100,'x')
FROM dual CONNECT BY LEVEL <= 10000;
COMMIT;
CREATE INDEX vm116_diag_status_ix ON vm116_diag_event(status);
CREATE INDEX vm116_diag_time_ix ON vm116_diag_event(event_time);

DECLARE rare_n NUMBER; common_n NUMBER; day_n NUMBER; inclusive_n NUMBER; trunc_n NUMBER;
BEGIN
  SELECT COUNT(*) INTO rare_n FROM vm116_diag_event WHERE status='RETRY';
  SELECT COUNT(*) INTO common_n FROM vm116_diag_event WHERE status='DONE';
  SELECT COUNT(*) INTO day_n FROM vm116_diag_event
    WHERE event_time>=DATE '2026-01-03' AND event_time<DATE '2026-01-04';
  SELECT COUNT(*) INTO inclusive_n FROM vm116_diag_event
    WHERE event_time BETWEEN DATE '2026-01-03' AND DATE '2026-01-04';
  SELECT COUNT(*) INTO trunc_n FROM vm116_diag_event WHERE TRUNC(event_time)=DATE '2026-01-03';
  IF rare_n<>100 OR common_n<>9900 OR day_n<>1000 OR inclusive_n<>1001 OR trunc_n<>day_n
    THEN RAISE_APPLICATION_ERROR(-20901,'Diagnostic fixture correctness mismatch');
  END IF;
END;
/

BEGIN
  DBMS_STATS.GATHER_TABLE_STATS(USER,'VM116_DIAG_EVENT',
    method_opt=>'FOR ALL COLUMNS SIZE 1', cascade=>TRUE, no_invalidate=>FALSE);
END;
/
PROMPT Estimated plan only, no target SQL execution.
EXPLAIN PLAN SET STATEMENT_ID='VM116_DIAG' FOR
SELECT COUNT(*), SUM(LENGTH(payload)) FROM vm116_diag_event WHERE status='RETRY';
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE','VM116_DIAG','TYPICAL +PREDICATE'));

VARIABLE diag_status VARCHAR2(10)
EXEC :diag_status := 'RETRY'
PROMPT Actual cursor without column histogram; expected count=100, sum=10000.
SELECT /*+ GATHER_PLAN_STATISTICS */ /* VM116_DIAG_BIND */
       COUNT(*), SUM(LENGTH(payload))
FROM vm116_diag_event WHERE status=:diag_status;
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));

BEGIN
  DBMS_STATS.GATHER_TABLE_STATS(USER,'VM116_DIAG_EVENT',
    method_opt=>'FOR ALL COLUMNS SIZE 1 FOR COLUMNS SIZE 254 STATUS',
    cascade=>TRUE, no_invalidate=>FALSE);
END;
/
SELECT column_name, num_distinct, density, histogram, num_buckets
FROM user_tab_col_statistics WHERE table_name='VM116_DIAG_EVENT' ORDER BY column_name;

PROMPT Same bound SQL after histogram. Observe, do not assert plan hash or ACS children.
SELECT /*+ GATHER_PLAN_STATISTICS */ /* VM116_DIAG_BIND */
       COUNT(*), SUM(LENGTH(payload))
FROM vm116_diag_event WHERE status=:diag_status;
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));
EXEC :diag_status := 'DONE'
SELECT /*+ GATHER_PLAN_STATISTICS */ /* VM116_DIAG_BIND */
       COUNT(*), SUM(LENGTH(payload))
FROM vm116_diag_event WHERE status=:diag_status;
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));

PROMPT Identify candidate SQL_ID/child. Prefix filter excludes this discovery query itself.
SELECT sql_id, child_number, plan_hash_value, executions, end_of_fetch_count,
       is_bind_sensitive, is_bind_aware, buffer_gets, last_active_time
FROM v$sql
WHERE parsing_schema_name=SYS_CONTEXT('USERENV','CURRENT_SCHEMA')
  AND sql_text LIKE 'SELECT /*+ GATHER_PLAN_STATISTICS */ /* VM116_DIAG_BIND */%'
ORDER BY last_active_time DESC, child_number;
PROMPT Repeat the exact bound statement manually with both values to observe ACS if present.
PROMPT If implicit previous SQL lookup is wrong, copy actual SQL_ID/child and run DISPLAY_CURSOR explicitly.
PROMPT Compare equivalent day predicates; fixed DATE literals only in the synthetic lab.
SELECT /*+ GATHER_PLAN_STATISTICS */ COUNT(*) FROM vm116_diag_event
WHERE TRUNC(event_time)=DATE '2026-01-03';
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));
SELECT /*+ GATHER_PLAN_STATISTICS */ COUNT(*) FROM vm116_diag_event
WHERE event_time>=DATE '2026-01-03' AND event_time<DATE '2026-01-04';
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));

ROLLBACK;
-- After inspection in the disposable schema only: DROP TABLE vm116_diag_event PURGE;
-- Do not flush shared pool, change instance settings, or enable packs.
