-- PG17, manual companion; independent disposable session; Java integration tests provide separate evidence.
BEGIN;
CREATE TEMP TABLE vm116_diag_event(id int PRIMARY KEY,status varchar(10) NOT NULL,
  event_time timestamp NOT NULL,payload varchar(100) NOT NULL);
INSERT INTO vm116_diag_event
SELECT g,CASE WHEN g%100=0 THEN 'RETRY' ELSE 'DONE' END,
       TIMESTAMP '2026-01-01'+((g-1)%10)*interval '1 day'+((g-1)/10)*interval '1 second',
       repeat('x',100)
FROM generate_series(1,10000) g;
CREATE INDEX ON vm116_diag_event(status);
CREATE INDEX ON vm116_diag_event(event_time);
ANALYZE vm116_diag_event;
SELECT status,count(*),sum(length(payload)) FROM vm116_diag_event GROUP BY status ORDER BY status;
SELECT attname,n_distinct,most_common_vals,most_common_freqs
FROM pg_stats WHERE tablename='vm116_diag_event' AND schemaname =
 (SELECT nspname FROM pg_namespace WHERE oid=pg_my_temp_schema());
PREPARE vm116_diag_q(varchar) AS SELECT count(*),sum(length(payload))
 FROM vm116_diag_event WHERE status=$1;
SET LOCAL plan_cache_mode=force_custom_plan;
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF) EXECUTE vm116_diag_q('RETRY');
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF) EXECUTE vm116_diag_q('DONE');
SET LOCAL plan_cache_mode=force_generic_plan;
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF) EXECUTE vm116_diag_q('RETRY');
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF) EXECUTE vm116_diag_q('DONE');
SELECT name,custom_plans,generic_plans FROM pg_prepared_statements WHERE name='vm116_diag_q';
DEALLOCATE vm116_diag_q;
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF) SELECT count(*) FROM vm116_diag_event
 WHERE date_trunc('day',event_time)=TIMESTAMP '2026-01-03';
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF) SELECT count(*) FROM vm116_diag_event
 WHERE event_time>=TIMESTAMP '2026-01-03' AND event_time<TIMESTAMP '2026-01-04';
SELECT count(*) FROM vm116_diag_event
 WHERE event_time BETWEEN TIMESTAMP '2026-01-03' AND TIMESTAMP '2026-01-04';
-- Correlated inner source: inspect Actual Rows and Actual Loops separately.
EXPLAIN (ANALYZE, BUFFERS, TIMING OFF)
SELECT sum((SELECT count(*) FROM vm116_diag_event e WHERE e.id<=x))
FROM generate_series(1,3) AS g(x);
ROLLBACK;
