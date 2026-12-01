-- PostgreSQL 17. Read-only inspection; run in a separate autocommit diagnostic session.
-- DBA must approve stats access and install pg_stat_statements separately; no resets here.
SELECT clock_timestamp() AS sampled_at, pid, backend_start, application_name, state,
       xact_start, query_start, state_change, wait_event_type, wait_event, query_id
FROM pg_stat_activity
WHERE datname=current_database() AND backend_type='client backend'
  AND pid<>pg_backend_pid()
ORDER BY xact_start NULLS LAST;

-- Direct edges; LEFT JOIN preserves unknown/prepared transaction (PID 0) blockers.
SELECT w.pid AS waiter_pid, w.backend_start AS waiter_start, w.wait_event,
       b.pid AS blocker_pid, h.backend_start AS blocker_start, h.state AS blocker_state,
       h.xact_start AS blocker_xact_start
FROM pg_stat_activity w
CROSS JOIN LATERAL unnest(pg_blocking_pids(w.pid)) AS b(pid)
LEFT JOIN pg_stat_activity h ON h.pid=b.pid
WHERE w.datname=current_database() AND w.wait_event_type='Lock';

-- Run twice; compare keys/stats_since and deltas outside the DB. No SQL text by default.
SELECT clock_timestamp() AS sampled_at, dbid, userid, queryid, toplevel, stats_since,
       calls, total_exec_time, rows, shared_blks_hit, shared_blks_read,
       temp_blks_read, temp_blks_written, wal_bytes
FROM pg_stat_statements
WHERE dbid=(SELECT oid FROM pg_database WHERE datname=current_database())
ORDER BY total_exec_time DESC;
SELECT stats_reset, dealloc FROM pg_stat_statements_info;

-- Cumulative statistics (not per-query / not physical disk telemetry).
SELECT clock_timestamp(), backend_type, object, context, reads, read_time,
       writes, write_time, evictions, fsyncs, fsync_time, stats_reset FROM pg_stat_io;
SELECT clock_timestamp(), datname, xact_commit, xact_rollback, temp_files, temp_bytes,
       deadlocks, blk_read_time, blk_write_time, stats_reset
FROM pg_stat_database WHERE datname=current_database();
SELECT clock_timestamp(), wal_records, wal_bytes, wal_write, wal_sync,
       wal_write_time, wal_sync_time, stats_reset FROM pg_stat_wal;
SELECT name, setting FROM pg_settings WHERE name IN
  ('track_io_timing','track_wal_io_timing','compute_query_id','track_activities');
