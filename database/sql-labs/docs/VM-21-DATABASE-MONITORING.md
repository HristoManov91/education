# VM-21/26 — Database Monitoring, Diagnostics & Performance Tuning

> P1 · PostgreSQL 17 (real JDBC contracts, CI passed in merged PR #147) / Oracle 19c (manual-only). Не създаваме нов VM ID. [SQL observability](../../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md) · [execution plans](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) · [pool sizing](../../transaction-labs/VM-26-POOL-BACKPRESSURE.md) · [DB index](../../README.md).

## 1. Production problem: справката е бавна, но кое точно?

API за протоколи работи нормално сутринта, а след обяд p99 се увеличава. Не започваме с индекс, по-голям pool или рестарт. Първо разделяме end-to-end latency: admission/queue → connection acquisition → prepare/execute → fetch/network → mapping/serialization → response. Една заявка с малко CPU може да чака lock; хиляди бързи SQL заявки може да създадат по-голям общ товар от един slow SQL. Събираме rate, errors и duration distributions за еднакъв интервал, версия на приложението и база.

~~~mermaid
flowchart TD
 A[API p95/p99 regression] --> B{Pool acquisition increased?}
 B -->|Yes| C[Pending leases, transaction hold time, database capacity]
 B -->|No| D{Database execution or fetch?}
 D -->|Fetch| E[Rows, JDBC fetch, network, mapping]
 D -->|Execution| F[Live waits and blocker graph]
 F --> G[Interval SQL deltas, CPU, I/O, memory]
 G --> H[Actual plan for identified SQL and binds]
 H --> I[One hypothesis, correct results, workload re-test]
 C --> F
~~~

## 2. Live activity и blocking

PostgreSQL: pg_stat_activity има state, wait_event_type/event, xact_start, query_start, state_change, backend_start, query_id и application_name. Active може да чака; idle in transaction може да държи lock и стар snapshot, без да изпълнява SQL. При idle query_start е за последната заявка, не текуща latency. Възраст на транзакция ≠ възраст на заявка. Използвай независима кратка read-only/autocommit diagnostic сесия; дълга monitoring транзакция може да кешира snapshot. pg_stat_clear_snapshot() освобождава локалния snapshot, не нулира counters. pg_blocking_pids() показва и queue blockers; не конструирай lock graph чрез наивен join само на relation. PID може да се преизползва; идентичност = cluster + PID + backend_start. Prepared transaction може да се представи с PID 0; липсата на ред в pg_stat_activity не доказва липса на блокер. Избягвай агресивно polling на всички PID-и.

Oracle: GV$SESSION е за RAC, V$SESSION за локална инстанция. SID + SERIAL# + INST_ID + container context са нужни за идентичност; SQL_ID/SQL_CHILD_NUMBER са cursor identity, не request ID. При STATE='WAITING' EVENT е текущ wait; иначе може да е последният. BLOCKING_SESSION_STATUS='VALID' означава идентифициран блокер; BLOCKING_INSTANCE е съществен при RAC. FINAL_BLOCKING_SESSION може да помогне за веригата, но не е причина да се прекъсне автоматично сесия. INACTIVE с отворена транзакция е възможна. Сравнявай с V$TRANSACTION / GV$TRANSACTION при нужда от transaction ownership. Не kill-вай сесии по продължителност или един snapshot: провери бизнес операция, owner, retry/rollback impact и DBA процедура.

[PG read-only queries](../sql/postgresql/vm116-monitoring.sql) · [Oracle read-only queries](../sql/oracle/vm116-monitoring.sql).

## 3. Измерване чрез два snapshots, не lifetime average

PostgreSQL pg_stat_statements се зарежда чрез shared_preload_libraries (рестарт при промяна), query IDs трябва да са включени, CREATE EXTENSION се прави в diagnostic database с DBA approval. Не го приемай за автоматично налично. Ключ за сравнение: cluster/engine version + dbid/userid/queryid/toplevel + stats_since. Следи pg_stat_statements_info.stats_reset/dealloc и entry eviction; queryid не е глобално стабилен между кластери/версии. Нормализацията на literal values групира SQL shape; не е гаранция за redaction или един и същ plan. SQL text е ограничен до разрешен diagnostic достъп. Не reset-вай production counters за измерване.

Oracle V$SQL е per child cursor, cache lifetime. Ключ: instance + CON_ID + SQL_ID + CHILD_NUMBER + child/load identity, plan hash; при reload/eviction/restart не сравнявай несъвместими записи. V$SQL.ELAPSED_TIME и CPU_TIME са microseconds; PG total_exec_time е milliseconds. Parse/execute/fetch counters имат различна семантика; при Oracle parallel execution elapsed може да включва сумарно време на coordinator/workers, а END_OF_FETCH_COUNT показва завършени fetch-ове. Не сумирай child averages без weights.

| Metric | Формула за интервал | Интерпретация |
| --- | --- | --- |
| calls/s | Δcalls / Δseconds | честота |
| average exec | Δtotal execution time / Δcalls (ако >0) | weighted mean, НЕ p95/p99 |
| total demand | Δtotal execution time | приоритизация на SQL по работа, не latency на request |
| rows/call | Δrows / Δcalls | промяна на резултат, селективност или query shape |
| work/call | Δlogical reads / Δcalls | механизъм, не директно disk I/O |
| wait share | Δwait duration / интервал или DB time (ясен знаменател) | concurrent waits могат да надхвърлят wall clock |

Пример (илюстративен): за 60 s SQL A има 12000 calls × 2 ms = 24 s; SQL B 12 calls × 1000 ms = 12 s. A изразходва повече сумарно време, B може да нарушава индивидуалния SLA. Ако counters намаляват, identity/reset се променя или Δseconds ≤0, интервалът е invalid; не превръщай в нула. Нов/липсващ cursor е отделна категория. Не изваждай min/max или p95 между snapshots; percentiles изискват histogram/samples. pg_stat_statements не е trace и не знае кое HTTP искане е инициатор.

## 4. CPU / memory / disk I/O / commits

| Симптом | PostgreSQL 17 | Oracle 19c | Следваща проверка |
| --- | --- | --- | --- |
| CPU saturation | active non-waiting sessions + OS CPU/run queue | ΔDB CPU от V$SYS_TIME_MODEL + OS CPU | cgroup/host quota, expensive expressions, loops; active без wait не доказва CPU |
| Lock wait | wait_event_type Lock, pg_blocking_pids | V$SESSION WAITING, напр. enq: TX - row lock contention | holder transaction, timeouts, lock order |
| Data read | pg_stat_io + pg_stat_database, track_io_timing | User I/O wait deltas, V$SQL disk_reads | physical device latency, throughput, cache, storage throttling |
| Temp spill | temp_blks_written, temp_bytes, EXPLAIN sort/hash | temp read/write waits, execution workarea plan | cardinality, sorts/hash, work_mem vs PGA; не увеличавай глобално |
| Commit pressure | pg_stat_wal, WAL waits, checkpointer; track_wal_io_timing | log file sync / log file parallel write (различни роли) | commits/s, redo/WAL storage, batch business transactions |
| Old transactions / maintenance | xact_start, backend_xmin, pg_stat_user_tables, vacuum | V$TRANSACTION, undo retention/pressure | дълги TX, snapshot, cleanup, write amplification |

PG pg_stat_io е cluster-wide и не е per-query; reads могат да се обслужат от OS cache. read_time/write_time са 0 когато timing не е включен, не доказателство за нулева latency. В Oracle V$SYSTEM_EVENT foreground cumulative waits (TIME_WAITED_MICRO_FG) не са request latency; exclude Idle, сравнявай еднакъв scope. V$SYS_TIME_MODEL DB time включва foreground CPU и non-idle waits (приблизително при сравнение на интервали); ΔDB time seconds / wall seconds е average active sessions (AAS), не CPU utilization. Не събирай вложени time model counters. OS CPU, disk latency/queue, network, JVM allocation/GC, connection usage са независими сигнали. Hit ratio и free RAM сами по себе си не са цел. Разгледай [tuning knobs](VM-21-POSTGRESQL-DIAGNOSTICS-EXTENSION.md) и [actual plans](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) преди конфигурационни промени.

Oracle ASH (V$ACTIVE_SESSION_HISTORY), AWR/ADDM и техни reports/APIs са Diagnostics Pack функции; Real-Time SQL Monitoring и SQL Tuning Advisor са Tuning Pack (изисква Diagnostics Pack). Провери конкретната edition, entitlement и CONTROL_MANAGEMENT_PACK_ACCESS с DBA; наличност на view или параметър не е лиценз. Тази лаборатория не използва packs. Ако са лицензирани, ASH е sampled activity, AWR е snapshot history, а не пълен trace; по-дълги операции са по-видими в samples. Pack-free алтернатива за този учебен казус: собствени кратки snapshots на разрешени basic dynamic views, OS metrics и app telemetry. Не извличай DBA_HIST/ASH като default.

## 5. Hikari, Spring Boot и transaction ownership

Actuator/Micrometer: jdbc.connections.active/idle/max/min gauges; Hikari-specific hikaricp.connections.active/idle/pending/max, acquire/usage timers и timeout counter (провери действително наличните meters в инстанцията; registry променя exported names). Разграничи acquire latency от connection usage и statement duration. max active + pending и ниско DB CPU може да означава long transactions, blocking, external HTTP вътре в transaction, или недостатъчен pool; повече connections не е универсално решение. При N pods общият потенциален pool budget е sum(pool max), плюс други clients. Съобрази с DB capacity, connection acquisition timeout, transaction deadline, DB statement/lock timeout и upstream retry budget; не ги приравнявай.

PG lock_timeout се прилага към отделно lock acquisition, statement_timeout към statement. В explicit transaction грешка 55P03/57014 обичайно оставя transaction aborted (25P02), нужен rollback или rollback to savepoint. Oracle SELECT FOR UPDATE NOWAIT/WAIT n е конкретна lock policy, не глобален еквивалент; DDL_LOCK_TIMEOUT е за DDL lock queue, не general DML row wait. Oracle JDBC query timeout/cancel е driver boundary; провери действителна cancellation и transaction state. Обикновена Oracle statement error по правило отменя само statement, не цялата transaction; JPA/Spring може да маркира rollback-only независимо от engine. Не retry-вай частично изпълнена бизнес операция без idempotency.

Използвай low-cardinality tags (route template, operation, pool, result), не SQL text, user ID, протокол или trace ID като metric label. Trace ID остава в trace/log с ограничен достъп. Диагностичен PG application_name или Oracle DBMS_APPLICATION_INFO module/action: scope до физическата връзка, reset преди връщане в pool; не използвай raw personal data. Actuator endpoints с минимална exposure и auth, не public /env /configprops, не endpoint за произволен SQL. [Existing observability lab](../../../spring/observability/otel-agent-demo/README.md) и [Hikari lab](../../transaction-labs/VM-26-POOL-BACKPRESSURE.md) са преизползвани; няма нов Spring runtime test.

## 6. Bad → Good / decision contract

Bad: сортираш lifetime avg, добавяш индекс на първата заявка, вдигаш work_mem/PGA и pool. Good: baseline и incident interval със същия workload; capture blocking graph; rank Δtotal time и per-call work, trace high p99; конкретен SQL + binds + действителен plan; променяш само един фактор и проверяваш correctness, throughput, percentiles, CPU/IO, write cost, rollback. Не пускай EXPLAIN ANALYZE на arbitrary DML/side-effect query в production. Не нулирай counters, не flush-вай shared pool/cache, не спирай vacuum или durability. Diagnostic access с най-малки необходими права и ограничени retention/egress; SQL literals и binds могат да съдържат чувствителни данни. Форматирай обезличен SQL локално (IDE/offline formatter); не изпращай production SQL към публична formatting API.

Инструментите (PMM за PG/MySQL, Performance Schema за MySQL, Releem recommendations за MySQL, Hypersistence Optimizer за ORM) не са еквивалент на oracle/PG metrics. Използвай като допълнителен източник на хипотези. Историческите версии и vendor examples не са deployment instructions; няма добавен PMM/Releem/Optimizer, няма изпращане на metrics към външен SaaS. За MySQL специфичните privileges/instrumentation, не пренасяме директно към Oracle/PG. Не повтаряме измерените от автора timings; автоматични performance guardrails могат да използват query-count, actual rows, bounded waits и transaction assertions, без нестабилен latency SLA в CI.

## 7. Практика и evidence

[PostgresMonitoringIT](../src/test/java/bg/hristomanov/education/sql/PostgresMonitoringIT.java): реална PG17 база с pg_stat_statements, 4 отделни contracts: actual blocker and idle transaction, lock timeout vs aborted transaction, statement timeout and recovery, normalized SQL shape and interval deltas. Polling с bounded deadline, без fixed sleep като доказателство. Не твърди CPU/IO benchmark, histogram или Oracle runtime.

~~~bash
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresMonitoringIT verify
~~~

Oracle 19c manual: само disposable schema и DBA-approved monitoring account. Сесия A: създай учебна таблица с 2 реда, commit; update на row 1 без commit. B: UPDATE на същия row (контролирано и с предварително зададен client timeout); C: прочети GV$SESSION и потвърди blocker/wait identity. Rollback A, B довършва и rollback; потвърди първоначалната стойност. За NOWAIT: повтори holder и SELECT FOR UPDATE NOWAIT от B, очаквай ORA-00054; rollback и приключи всички сесии. Събери два snapshots с V$SQL за собствена уникална SQL shape, сравни child identity и Δexecutions. Без ASH/AWR. Изтрий само собствената учебна таблица след края (DDL implicit commit). Не се изпълнява в CI.

[Exercises](../EXERCISES-DATABASE-MONITORING.md) · [NotebookLM](../NOTEBOOKLM-DATABASE-MONITORING.md).

## Оригинални източници

- Vlad Mihalcea: [PMM (2020)](https://vladmihalcea.com/percona-pmm-beginner-guide/) — collector/dashboard, query and OS correlation; стар PMM2 пример, не актуална инсталация.
- [MySQL Performance Schema (2021)](https://vladmihalcea.com/mysql-query-profiling-performance-schema/) — instrument/consumer scope, stage profiling; MySQL-only.
- [Releem tuning (2025)](https://vladmihalcea.com/mysql-performance-tuning-releem/) и [query optimization (2025)](https://vladmihalcea.com/mysql-query-optimization-releem/) — hypothesis from dashboard and before/after plan, vendor tooling не е възпроизведено; privileges/egress require separate review.
- [CLI SQL formatting (2022)](https://vladmihalcea.com/format-sql-command-line/) — отделно форматиране от log ingestion, вместо външен API тук offline-only.
- [Spring tuning (2019)](https://vladmihalcea.com/spring-boot-performance-tuning/), [Spring monitoring (2020)](https://vladmihalcea.com/spring-boot-performance-monitoring/), [Petclinic (2019)](https://vladmihalcea.com/spring-petclinic-hypersistence-optimizer/) — early automated ORM regression detection, target engine and session/flush budgets; commercial dependency optional, historical MySQL/Hibernate examples not reproduced.
- PG17 [monitoring statistics](https://www.postgresql.org/docs/17/monitoring-stats.html), [pg_stat_statements](https://www.postgresql.org/docs/17/pgstatstatements.html), [information functions](https://www.postgresql.org/docs/17/functions-info.html), [timeouts](https://www.postgresql.org/docs/17/runtime-config-client.html).
- Oracle19c [V$SESSION](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SESSION.html), [V$SQL](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SQL.html), [V$SYSTEM_EVENT](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SYSTEM_EVENT.html), [V$SYS_TIME_MODEL](https://docs.oracle.com/en/database/oracle/oracle-database/19/refrn/V-SYS_TIME_MODEL.html), [licensing](https://docs.oracle.com/en/database/oracle/oracle-database/19/dblic/Licensing-Information.html).
- Spring Boot [metrics](https://docs.spring.io/spring-boot/reference/actuator/metrics.html), [endpoints and exposure](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html).

## Distributed SQL — architecture and transaction boundaries

[SD-09/11/12 · Distributed SQL](../../../system-design/08-DISTRIBUTED-SQL.md) — sharding, per-group quorum, multi-tablet transaction status, connection/failure semantics and PG17/Oracle19c/YugabyteDB comparison. Real local PG prepared transaction contracts and deterministic Java model; YB and Oracle manual-only.

## Transaction identity is not a request ID
[VM-21](VM-13-NESTED-SQL-AND-IDENTITY.md) demonstrates non-allocating xid8 lookup, explicit allocation, top-level savepoint identity, concurrent transactions and rollback. Oracle19c PL/SQL DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE) alternative. SQL Server diagnostics are reviewed notes.

## Scoped application correlation and management access

[Safe diagnostics](../../../spring/boot4/07-SAFE-DIAGNOSTICS-AND-LOCAL-INTEGRATION.md) complements database metrics with actual PG17 MDC transaction-scope tests and secured Actuator summary contracts. Oracle LOCAL_TRANSACTION_ID(FALSE) is a manual PL/SQL/JDBC diagnostic; do not generate XIDs just for logging, conflate them with trace IDs or expose raw advisor messages. CI pending for the new tests.

## SQL Server deadlock diagnostics — version-aware source note

[Original 2021 article](https://vladmihalcea.com/sql-server-deadlock-trace-flags/) describes error-log output from trace flags 1204/1222 (different layouts of participating sessions/resources). The current [Microsoft SQL Server deadlocks guide](https://learn.microsoft.com/en-us/sql/relational-databases/sql-server-deadlocks-guide?view=sql-server-ver17) recommends Extended Events xml_deadlock_report; SQL Server system_health captures it by default. Avoid global trace flags on high-load servers; use authorized read-only diagnostics and limit/redact collected SQL. Do not equate lock waits and a deadlock or retry one statement inside a failed transaction. PG17 deadlock SQLSTATE 40P01 and Oracle19c ORA-00060 need engine-aware recovery. Existing PG deadlock/monitoring evidence, Oracle manual-only, SQL Server concept-only. The original article was retrieved as indexed substantive content; direct URL open remains unavailable.
