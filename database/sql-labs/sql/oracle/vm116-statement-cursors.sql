-- Oracle19c MANUAL-ONLY: read-only session diagnostic, no runtime result claimed.
-- Run on a disposable/authorized session. V$ access requires approved narrow privileges.
-- For an external observer, identify exact SID + SERIAL# + instance + PDB; do not use
-- these current-session queries to claim another application's measurements.
SET LINESIZE 220
SET PAGESIZE 100
SELECT SYS_CONTEXT('USERENV','SID') AS sid,
       SYS_CONTEXT('USERENV','CON_NAME') AS con_name FROM dual;

SELECT n.name,m.value
FROM v$mystat m JOIN v$statname n ON n.statistic#=m.statistic#
WHERE n.name IN ('opened cursors current','opened cursors cumulative',
                 'parse count (total)','parse count (hard)','session cursor cache hits')
ORDER BY n.name;

-- Includes both open and cached cursors; NOT a count of active Java ResultSets.
-- Omit SQL_TEXT/binds to reduce exposure.
SELECT cursor_type,sql_id,COUNT(*) AS entries
FROM v$open_cursor
WHERE sid=TO_NUMBER(SYS_CONTEXT('USERENV','SID'))
GROUP BY cursor_type,sql_id ORDER BY entries DESC;

SELECT resource_name,current_utilization,max_utilization,initial_allocation,limit_value
FROM v$resource_limit WHERE resource_name IN ('processes','sessions');

-- Parameters are server configuration, not driver cache configuration.
SELECT name,value FROM v$parameter
WHERE name IN ('open_cursors','session_cached_cursors','processes','sessions');

-- Take before/after snapshots with the SAME physical session and a bounded
-- synthetic workload. The diagnostic statements add some parse/cursor work themselves.
-- Do not infer a leak from one snapshot; do not flush shared pool or change instance settings.
