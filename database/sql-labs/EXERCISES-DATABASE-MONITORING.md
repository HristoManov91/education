# VM-21/26 — Упражнения: database monitoring

[Урок](docs/VM-21-DATABASE-MONITORING.md) · [PG SQL](sql/postgresql/vm116-monitoring.sql) · [Oracle SQL](sql/oracle/vm116-monitoring.sql) · [PG integration tests](src/test/java/bg/hristomanov/education/sql/PostgresMonitoringIT.java).

1. Изпълни PG integration profile. Докажи, че holder е idle in transaction, waiter чака Lock и конкретният PID е blocker. Защо SELECT може да чете старата стойност? Какво се променя след commit?
2. Сравни 55P03, 57014 и 25P02. Обясни защо в Oracle statement error и Spring rollback-only не са едно и също. Не тествай timeout чрез произволен latency threshold.
3. За интервал 60 s: A calls 100→12100, total time 200→24200 ms; B calls 20→32, total time 5000→17000 ms. Намери Δcalls/s, средно време и общо време. Кой първо според DB demand? Кой според latency? От тези данни можеш ли да изчислиш p99?
4. При следващ snapshot calls са 10, stats_since е нов. Какво правиш с интервала? Как Oracle child reload се различава от PG eviction?
5. Hikari active=max, pending>0, DB CPU 15%, wait Lock. Предложи диагностика и remediation без по-голям pool. Как ще докажеш подобрение?
6. Oracle 19c: DBA разрешава V$SESSION/V$SQL, но няма Diagnostics Pack. Изпълни само manual read-only query set в тестов PDB и три-сесийния сценарий от урока. Какво не трябва да използваш?
7. Има високо temp I/O и предложен индекс. Изолирай hypothesis, провери резултати/plan и write overhead преди промяна. Не изпращай production SQL към външен formatter.

## Самопроверка

3: A 200 calls/s, 2 ms/call, 24 s; B 0.2 calls/s, 1000 ms/call, 12 s. p99 не се извежда от mean. 4: несъпоставим интервал; нова series. 5: наблюдавай holder transaction, connection usage, retry amplification; коригирай причината, измери acquisition и end-to-end latency отново. 6: без ASH/AWR/ADDM и Real-Time SQL Monitoring; използвай basic dynamic views с одобрен достъп. За останалите отговори дай собствено доказателство, не отбелязвай learned автоматично.
