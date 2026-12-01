-- Oracle Database 19c. Manual-only, read-only, scoped DBA-approved access.
-- Use the intended PDB/instance; GV$ views preserve RAC instance identity.
-- No management pack views/APIs, no kill session, no global changes.
SELECT SYSTIMESTAMP AS sampled_at, inst_id, con_id, sid, serial#, username,
       module, action, status, state, event, wait_class, wait_time_micro,
       sql_id, sql_child_number, blocking_session_status, blocking_instance,
       blocking_session, final_blocking_session_status,
       final_blocking_instance, final_blocking_session
FROM gv$session
WHERE type='USER'
ORDER BY inst_id, sid;

SELECT w.inst_id AS waiter_instance, w.sid AS waiter_sid, w.serial# AS waiter_serial,
       w.con_id AS waiter_container, w.event,
       w.blocking_instance AS blocker_instance, w.blocking_session AS blocker_sid,
       b.serial# AS blocker_serial, b.con_id AS blocker_container, b.status AS blocker_status,
       b.module AS blocker_module
FROM gv$session w
LEFT JOIN gv$session b
  ON b.inst_id=w.blocking_instance AND b.sid=w.blocking_session
WHERE w.state='WAITING' AND w.blocking_session_status='VALID';

-- Snapshot only the known SQL_ID (bind set by client), no SQL text.
SELECT SYSTIMESTAMP AS sampled_at, inst_id, con_id, sql_id, child_number,
       child_address, first_load_time, last_load_time, plan_hash_value,
       executions, end_of_fetch_count, elapsed_time, cpu_time, buffer_gets,
       disk_reads, rows_processed, parse_calls, loads, invalidations
FROM gv$sql
WHERE sql_id=:diag_sqlid
ORDER BY inst_id, con_id, child_number;

-- Same instance/container and time window; durations in microseconds.
SELECT SYSTIMESTAMP AS sampled_at, inst_id, con_id, event_id, event, wait_class,
       total_waits_fg, time_waited_micro_fg
FROM gv$system_event WHERE wait_class<>'Idle';
SELECT SYSTIMESTAMP AS sampled_at, inst_id, con_id, stat_name, value
FROM gv$sys_time_model WHERE stat_name IN ('DB time','DB CPU');
SELECT inst_id, instance_name, startup_time FROM gv$instance;
-- If authorized separately, use the existing execution diagnostics lab for DISPLAY_CURSOR.
