# VM-04 / VM-18 / VM-21 — Oracle 19c execution diagnostics и PostgreSQL 17

> Един практически runbook към съществуващите теми, не нов VM ID. Oracle 19c: **manual-only**, няма изпълнение срещу Oracle в CI. PG17: [реални integration contracts](../src/test/java/bg/hristomanov/education/sql/PostgresExecutionDiagnosticsIT.java); резултатите от CI са отделно доказателство. [DB index](../../README.md) · [Indexes](VM-04-INDEXES-AND-PLANS.md) · [Prepared statements](VM-18-POSTGRESQL-PLAN-CACHE.md) · [PG diagnostics](VM-21-POSTGRESQL-DIAGNOSTICS-EXTENSION.md).

## 1. Production problem: една заявка, различна латентност

Spring Boot API търси протоколи по статус и период. За редкия статус резултатът е 100 реда, за масовия — 9 900. DBA вижда TABLE ACCESS FULL, но приложението използва prepared statement. Понякога p99 е висок само за определени bind values. Не приемай автоматично, че full scan е грешка, че EXPLAIN показва изпълнения план, или че повече connection-и помагат.

Преди оптимизацията: отдели pool acquisition, DB execute, fetch/network, DTO mapping и serialization. N+1 може да е проблем при всяка евтина заявка; блокиране може да е бавност без лош план. За всяка конкретна SQL shape установи честота, bind types, размер на резултата и latency distribution. Работи със synthetic или обезличени стойности.

~~~mermaid
flowchart TD
 A["Slow API: trace + SQL shape + binds (redacted)"] --> B{"Pool wait or DB wait?"}
 B -->|Pool| C["Hikari lease, concurrency, long transactions"]
 B -->|DB| D["Exact SQL_ID + child + instance / PG query and backend"]
 D --> E{"Runtime row-source stats available?"}
 E -->|No| F["Controlled reproduction, full fetch, targeted collection"]
 E -->|Yes| G["Read cardinality, starts, access/filter, buffers and waits"]
 F --> G
 G --> H["Hypothesis: skew, stats, index, conversion, join, locking"]
 H --> I["Change one factor, retest correctness and workload"]
~~~

## 2. Estimated plan vs actual cursor

**Estimated**: EXPLAIN PLAN не изпълнява целевата заявка, а записва план в PLAN_TABLE. STATEMENT_ID отделя конкретната проба; оценката може да е различна от cached/runtime плана (bind types/values, optimizer environment, adaptive behavior). PLAN_TABLE може да се променя от самия EXPLAIN; не е просто read-only statement.

~~~sql
EXPLAIN PLAN SET STATEMENT_ID='VM116_DIAG' FOR
SELECT COUNT(*), SUM(LENGTH(payload))
FROM vm116_diag_event WHERE status='RETRY';

SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY('PLAN_TABLE','VM116_DIAG','TYPICAL +PREDICATE'));
~~~

**Executed**: когато има права и безопасна среда, измери реалното изпълнение. В lab SQL*Plus/SQLcl: SERVEROUTPUT OFF, AUTOTRACE OFF, изпълни и изчети целия result set. След това DISPLAY_CURSOR в същата physical session. Ако клиентът изпълнява други команди между двете, използвай изрично SQL_ID и CHILD_NUMBER. Hint-ът променя SQL text/SQL_ID, така че instrumented replay не е доказателство за вече случилото се production execution.

~~~sql
SELECT /*+ GATHER_PLAN_STATISTICS */ /* VM116_DIAG_BIND */
       COUNT(*), SUM(LENGTH(payload))
FROM vm116_diag_event WHERE status=:diag_status;

SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL,NULL,'ALLSTATS LAST +PREDICATE'));
-- Production evidence: pass the actual cursor identifiers, not a random previous statement.
SELECT * FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(:diag_sqlid,:diag_child,'ALLSTATS LAST +PREDICATE'));
~~~

ALLSTATS LAST не създава липсващи runtime statistics; те трябва да са събрани при изпълнение (GATHER_PLAN_STATISTICS или STATISTICS_LEVEL=ALL). LAST е последното отчетено изпълнение на child cursor, не непременно твоят request при concurrent reuse; може да има partial fetch или cursor eviction. Не разчитай на LAST като уникален trace ID. ALLSTATS без LAST е натрупано. Oracle actual row-source collection, PG EXPLAIN ANALYZE и tracing добавят overhead. Не включвай session-wide ALL в общ pool; при необходимост използвай отделна диагностична връзка и възстанови предишната настройка, не винаги TYPICAL. Ако reset се провали — discard physical connection. Не изпълнявай произволни DML/SELECT със side effects заради план; rollback не отменя всички side effects.

## 3. Как се чете планът

| Oracle | PostgreSQL | Какво значи |
| --- | --- | --- |
| Operation / Name | Node Type / Relation Name | Как се достъпват редовете, не гаранция за скорост |
| E-Rows | Plan Rows | Estimated output на операцията, обичайно per start |
| A-Rows / Starts | Actual Rows / Actual Loops | Oracle actual output total; PG actual rows средно за loop (може да е закръглено) |
| Buffers / Reads | shared/local hits/reads, temp read/write | Logical buffer work vs physical reads; не ги приравнявай между engine-и |
| A-Time | Actual Total Time | Измерено operator време с descendants, не събирай наивно всички редове; PG per-loop |
| Cost / E-Time | Startup / Total Cost | Optimizer estimates, не измерено време и не cross-engine сравнение |
| access / filter predicates | Index Cond / Filter / Recheck Cond | Разлика между намиране на кандидати и отсяване |
| Used-Mem / temp spill | Sort Method / Hash Batches / temp buffers | Натиск върху work area, възможен disk spill |
| Pstart / Pstop | partitions / subplans removed | Partition pruning; провери runtime pruning и bind effects |

Илюстрация (измислени, не измерени числа): inner INDEX RANGE SCAN има E-Rows=1, Starts=100, A-Rows=1 000. Сравняваме estimated total около 100 с actual total 1 000: приблизително 10x грешка, не 1 000x. В PG съответният пример би бил Plan Rows=1, Actual Rows=10, Actual Loops=100. Starts=0 означава неизпълнен row source (например adaptive alternative), не дели на нула. Сравнявай по операция и условия, търси първото голямо отклонение отдолу нагоре; нулеви и неизвестни estimates се разглеждат отделно.

TABLE ACCESS BY INDEX ROWID може да прави много table lookups; INDEX RANGE SCAN не значи евтин достъп. TABLE ACCESS FULL може да печели при 99% matches. Nested loops са добри за малко outer rows с евтин inner access; лоша cardinality може да увеличи probes. Hash join / sort merge имат други memory/ordering trade-offs. Виж [join algorithms](VM-03-JOIN-ALGORITHMS-ANALYTICS.md). Не насилвай join hint преди да разбереш данните.

## 4. Намери реалния child cursor и waits

Read-only diagnostic SQL (в същия PDB/instance, с ограничени права; изпълни от DBA/diagnostic account). Bind variables по-долу се задават от клиента; не са string interpolation.

~~~sql
SELECT sql_id, child_number, plan_hash_value, executions, end_of_fetch_count,
       parse_calls, loads, invalidations, rows_processed,
       ROUND(elapsed_time / NULLIF(executions,0) / 1000, 2) AS avg_elapsed_ms,
       buffer_gets, disk_reads, is_bind_sensitive, is_bind_aware, last_active_time
FROM v$sql
WHERE sql_id=:diag_sqlid
ORDER BY child_number;

SELECT id, operation, options, object_name, cardinality AS e_rows,
       last_starts, last_output_rows AS a_rows, last_cr_buffer_gets,
       last_disk_reads, last_elapsed_time
FROM v$sql_plan_statistics_all
WHERE sql_id=:diag_sqlid AND child_number=:diag_child
ORDER BY id;

SELECT sid, serial#, sql_id, sql_child_number, module, action,
       status, state, event, wait_class, blocking_session_status, blocking_session
FROM v$session
WHERE type='USER' AND sql_id=:diag_sqlid;
~~~

V$SQL е per child и cache lifetime, не histogram на latency. ELAPSED_TIME е в microseconds (при parallel execution може да включва сумарно време на coordinator/workers), EXECUTIONS е count; quotient не е p99 и може да включва partial/in-flight executions. END_OF_FETCH_COUNT помага да различим пълни fetch-ове; ROWS_PROCESSED и BUFFER_GETS също са cumulative. Вземи 2 snapshots със същия child/load identity за deltas; cursor reload/eviction/reset правят сравняването невалидно. Не събирай деца с различни планове, ако търсиш regression.

V$SESSION е моментна снимка: когато STATE не е WAITING, EVENT може да е последният wait, не текущ. Idle waits, blocking transaction, I/O и CPU се диагностицират различно. За блокер: SID + SERIAL# и instance в RAC; не kill-вай автоматично. При RAC използвай GV$SQL/GV$SESSION с INST_ID, свържи се към правилната инстанция за DISPLAY_CURSOR; при multitenant отчети CON_ID и PDB. Не JOIN-вай само SQL_ID без child/instance/container context.

DISPLAY_CURSOR изисква достъп до V$SQL, V$SQL_PLAN, V$SESSION и V$SQL_PLAN_STATISTICS_ALL (виж документацията). DBA може да осигури narrowly scoped диагностичен достъп; не давай DBA или SELECT ANY DICTIONARY на приложението. SQL text, predicates и PEEKED_BINDS могат да съдържат чувствителни стойности — не логвай без одобрение. AWR/ASH/ADDM обичайно са Diagnostics Pack, Real-Time SQL Monitoring и SQL Tuning Advisor са Tuning Pack (с Diagnostics prerequisite); провери edition/entitlement, не използвай само защото view/API е достъпно. Този lab не използва management packs.

## 5. Bind peeking, adaptive cursor sharing и statistics

Hard parse създава/оптимизира executable child; soft parse може да намери съвместим cached child. SQL_ID идентифицира parent SQL text; child_number разграничава версии в shared pool. Bind types, optimizer settings, schema, privileges и други mismatches могат да създадат child cursors; не всеки допълнителен child е ACS. PLAN_HASH_VALUE е удобен fingerprint, не доказателство за идентични predicates и runtime поведение.

При hard parse Oracle може да peek-не bind value, за да оцени selectivity. При skew планът за RETRY може да е неподходящ за DONE. Adaptive cursor sharing следи поведението и може да избере различни child plans за диапазони на selectivity. IS_BIND_SENSITIVE и IS_BIND_AWARE са clues, не гаранция за конкретен брой children/планове. V$SQL_CS_SELECTIVITY и V$SQL_CS_STATISTICS са допълнителни DBA инструменти; различавай ACS от adaptive join plan и statistics feedback. V$SQL_BIND_CAPTURE е sampled/incomplete, не регистър на всеки bind. PEEKED_BINDS показва стойности използвани при parse, не последното изпълнение. Продължавай да bind-ваш параметри; не лекувай skew чрез SQL string concatenation или глобално CURSOR_SHARING=FORCE.

~~~sql
SELECT table_name, num_rows, blocks, last_analyzed, stale_stats
FROM user_tab_statistics
WHERE table_name='VM116_DIAG_EVENT' AND partition_name IS NULL;

SELECT column_name, num_distinct, density, histogram, num_buckets, last_analyzed
FROM user_tab_col_statistics
WHERE table_name='VM116_DIAG_EVENT';

-- Only in the disposable teaching schema:
BEGIN
  DBMS_STATS.GATHER_TABLE_STATS(USER,'VM116_DIAG_EVENT',
    method_opt=>'FOR ALL COLUMNS SIZE 1 FOR COLUMNS SIZE 254 STATUS',
    cascade=>TRUE, no_invalidate=>FALSE);
END;
/
~~~

NDV alone may hide skew. Histogram captures distribution of frequent or range values; it can improve estimates but adds collection/storage overhead and affects plan selection and stability. Stale statistics after bulk load, correlations between tenant/status/time, expressions and mismatched bind types deserve investigation. Extended column-group/expression stats are candidates for correlated predicates; test on representative data. Do not blanket-gather all schema stats or force histogram size in production; consider auto stats, workload, DBA change control and reversible plan. Gather may invalidate cursors and commit independently of your app DML. Index clustering factor and physical data layout matter for ROWID access. PG17 uses ANALYZE, pg_stats (most_common_vals/freqs, histogram_bounds) and CREATE STATISTICS; these are not one-for-one equivalents.

PG17 custom vs generic is a distinct mechanism: PREPARE is session-local; in auto mode it initially tries five custom plans for parameterized statements and compares estimated costs with generic. plan_cache_mode can force a mode for an experiment, not globally by default. See [VM-18](VM-18-POSTGRESQL-PLAN-CACHE.md). Oracle ACS is not PG force_custom_plan; Hibernate HQL interpretation cache and JDBC statement cache are separate from server cursor/plan cache.

## 6. Sargability and JDBC: bad → good

~~~sql
-- Oracle DATE stores time too; TRUNC on indexed column may prevent ordinary range access.
SELECT COUNT(*) FROM vm116_diag_event WHERE TRUNC(event_time)=DATE '2026-01-03';
-- same calendar-day semantics for this DATE fixture, exclusive next-day boundary:
SELECT COUNT(*) FROM vm116_diag_event
WHERE event_time >= DATE '2026-01-03' AND event_time < DATE '2026-01-04';
~~~

If a function-based index matches the expression, the first query may also be efficient; do not assume TRUNC always causes full scan. Half-open intervals avoid double-counting midnight (BETWEEN includes both ends). For TIMESTAMP WITH TIME ZONE and business days derive start/end in the intended region, including DST; do not add a fixed 24h to every Instant. Bind compatible JDBC types (NUMBER, DATE/TIMESTAMP, VARCHAR2); Oracle implicit conversion can alter semantics or index usage. Inspect actual predicates for TO_NUMBER/TO_CHAR/internal conversions. Never concatenate untrusted input or rely on NLS implicit date parsing. [Temporal types](../../../persistence/hibernate-performance/docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md).

Hibernate 7.4 exposes Query.addQueryHint (native DB hint, not JPA setHint) and setComment. In a controlled Oracle session, for a known HQL query q, call:

~~~java
q.unwrap(org.hibernate.query.Query.class)
    .addQueryHint("GATHER_PLAN_STATISTICS")
    .setComment("VM116_DIAG_HQL")
    .getResultList();
~~~

Inspect emitted SQL for hint/comment placement with the actual Oracle dialect; Hibernate SQL comments may require hibernate.use_sql_comments=true. Fixed, trusted marker only: unique per request comments fragment SQL text/cursor sharing; do not use user input. Do not query arbitrary V$SQL with a broad LIKE that can match the diagnostic SQL itself. Use actual SQL_ID/child, exact SQL prefix and parsing schema/module as context. Do not attach this privilege or collection to all ORM requests. This snippet is **concept/manual**, not an Oracle Hibernate integration test. [Original 2018 article](https://vladmihalcea.com/execution-plan-oracle-hibernate-query-hints/) uses historical API/query pagination; use current dialect output rather than copying old ROWNUM wrappers.

## 7. Lab / decision contract

1. Fresh disposable Oracle 19c schema, CREATE TABLE/INDEX and quota, DBMS_STATS and plan read permissions as approved by DBA; SQL*Plus or SQLcl. Execute [vm116-execution-diagnostics.sql](../sql/oracle/vm116-execution-diagnostics.sql). It inserts 10 000 synthetic rows; PL/SQL assertions check 100 RETRY, 9 900 DONE, 1 000 rows/day, inclusive-boundary negative control. Run once in a fresh schema; DDL implicit commits; drop disposable objects after inspection. If dynamic views are denied stop and ask DBA, never grant broad rights to app.
2. Compare EXPLAIN estimate, actual cursor with no histogram then explicit status histogram, repeated same bind SQL with both values. Record SQL_ID/child, starts, rows, buffers, bind type and stats. No promised plan shape, child count, timing or improvement. Inspect from own diagnostic session, not a shared production query. No flush shared pool or buffer cache.
3. PostgreSQL: [matching manual script](../sql/postgresql/vm116-execution-diagnostics.sql), [PG17 integration tests](../src/test/java/bg/hristomanov/education/sql/PostgresExecutionDiagnosticsIT.java). Run from repo root: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). Test exact data/cardinality and loop semantics, not fixed operator or elapsed time. PG tests do not validate Oracle.
4. Production change: confirm hypothesis with evidence, compare representative bind distribution, same workload and results, warm/cold context and concurrency, p95/p99, DB time, buffers/reads, writes and plan stability. Prefer one change at a time; rollback plan/index/statistics/config via approved procedure.

| Use | When | When not / trade-off |
| --- | --- | --- |
| EXPLAIN PLAN | fast estimate, no target execution | not evidence of actual cached plan or elapsed time |
| DISPLAY_CURSOR | investigate a particular executed child | missing stats or shared LAST ambiguity; targeted instrumentation overhead |
| Histograms | measured nonuniform predicates | blanket stats changes risk regressions, extra parse and maintenance |
| Composite/function-based index | access/predicate evidence and read benefit | adds storage/write cost; common values or tiny table may not benefit |
| Bind + ACS investigation | same shape, varying latency by binds | don't inline values or force optimizer global settings |
| Scoped trace/waits | blocking or inconsistent plan/runtime evidence | privacy/overhead; avoid indefinite global tracing and unlicensed features |

### Exercises and sources

[Exercises](../EXERCISES-ORACLE-DIAGNOSTICS.md) · [NotebookLM prompt](../NOTEBOOKLM-ORACLE-DIAGNOSTICS.md). Original Vlad articles: [Oracle execution plans, 2019](https://vladmihalcea.com/sql-execution-plan-oracle/) (existing VM-SRC-020, re-reviewed) and [Oracle Hibernate hints, 2018](https://vladmihalcea.com/execution-plan-oracle-hibernate-query-hints/) (VM-SRC-140). Our original fixtures and operational guardrails extend these articles.

Oracle 19c primary references: [DBMS_XPLAN](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_XPLAN.html), [V$SQL](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SQL.html), [V$SESSION](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SESSION.html), [V$SQL_PLAN_STATISTICS_ALL](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SQL_PLAN_STATISTICS_ALL.html), [Cursor sharing / ACS](https://docs.oracle.com/en/database/oracle/oracle-database/19/tgsql/improving-rwp-cursor-sharing.html), [Histograms](https://docs.oracle.com/en/database/oracle/oracle-database/19/tgsql/histograms.html), [DBMS_STATS](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_STATS.html), [Licensing](https://docs.oracle.com/en/database/oracle/oracle-database/19/dblic/Licensing-Information.html).
PG17: [Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html), [EXPLAIN](https://www.postgresql.org/docs/17/sql-explain.html), [PREPARE](https://www.postgresql.org/docs/17/sql-prepare.html). Hibernate [Query 7.4 API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/Query.html).

## Database monitoring — live waits and interval diagnostics (VM-21/26)

[Practical PostgreSQL 17 / Oracle 19c runbook](VM-21-DATABASE-MONITORING.md) — blocker graph, SQL counter deltas, CPU/I/O/memory, timeout boundaries, Hikari metrics and Oracle licensing. Oracle manual-only; PG integration tests await CI.
