# VM-18 · Prepared statements — generic vs custom plan (P1)

## Production case
Една SQL заявка по status има 1% rare matches и 99% common. С bind parameter SQL text е същият, но optimal plan може да е различен. Naive: „prepared statement винаги използва един оптимален план“ или замяна с interpolated SQL. Второто създава SQL injection risk и ненужни parse costs.

```mermaid
flowchart TD
  J["JDBC PreparedStatement / pgJDBC"] --> P["Server prepared statement in physical session"]
  P --> A{"plan_cache_mode"}
  A -->|"force_custom_plan"| C["Plan with current bind values"]
  A -->|"force_generic_plan"| G["Reusable parameter-independent plan"]
  A -->|"auto"| X["Cost-based choice"]
  C --> E["Execute"]
  G --> E
  X --> E
```

SQL PREPARE създава session-local server object. PostgreSQL auto първоначално използва custom plans (пет изпълнения с параметри), след това сравнява generic estimated cost с average custom cost; може да продължи с custom. Generic не знае конкретния bind при planning; custom може да използва статистики за конкретната стойност. Отделно pgJDBC има prepareThreshold, driver statement cache per connection; JDBC PreparedStatement не означава, че server PREPARE вече е настъпил. SQL/Hibernate plan cache и PostgreSQL plan cache са различни нива.

```sql
PREPARE vm_plan(text) AS SELECT count(*) FROM tasks WHERE status=$1;
SET plan_cache_mode=force_custom_plan;
EXECUTE vm_plan('RETRY');
SET plan_cache_mode=force_generic_plan;
EXECUTE vm_plan('RETRY');
SELECT custom_plans,generic_plans FROM pg_prepared_statements WHERE name='vm_plan';
```

## Decision cards
- auto: default за general workloads; не насилвай режим без доказано parameter skew. Печелим адаптивен planning cost trade-off, но планът може да е suboptimal за конкретен bind.
- custom: при доказан parameter sensitivity / skew и expensive bad plan; не за tiny uniform high-frequency statement без measured benefit. Печелим bind-aware planning; плащаме replan CPU. Алтернатива: пренапиши query, подобри статистики, различни legitimate query shapes.
- generic: когато plan quality е близка за параметрите и planning cost значим; не при тежък skew без измерване. Печелим reuse, губим parameter-specific optimizations. Използвай scoped SET LOCAL в транзакция за експеримент, не променяй indiscriminately global/pool settings; reset session configuration. И двата режима продължават да използват bind parameters.

## Evidence
[PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java) preparedStatementCustomAndGenericPlansReturnSameResultsAndHaveSeparateCounters: fixture 10 RETRY и 990 DONE; две изпълнения на режим; assert резултати и реалните custom_plans/generic_plans counters. Отпечатваме EXPLAIN JSON, без fixed optimizer node/timing. Използваме SQL PREPARE, не доказваме pgJDBC threshold или Hibernate cache behavior. Няма production benchmark.

Exit: обясни защо connection pool може да има различен warm-up state за всяка физическа връзка. Измервай planning/execution distribution, bind skew, actual rows; не сравнявай само един elapsed time. [VM-18 JDBC](../../transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md).

Източници: [Vlad plan_cache_mode](https://vladmihalcea.com/postgresql-plan-cache-mode/) — предишният опит върна HTTP 429; директно прегледан в AJ4 (2026-12-02). Примерът със skew и force_custom_plan е полезен, но не приемай описанието за фиксиран преход към generic на пето изпълнение. Точният PG17 алгоритъм е потвърден от [PostgreSQL 17 PREPARE](https://www.postgresql.org/docs/17/sql-prepare.html), [pg_prepared_statements](https://www.postgresql.org/docs/17/view-pg-prepared-statements.html).

## Oracle 19c — сравнение на диалектите

Oracle 19c: shared cursor/library cache, hard/soft parse, bind peeking и adaptive cursor sharing (възможни child cursors за различна bind selectivity). Не са PostgreSQL session-local PREPARE и auto/custom/generic heuristic. Диагностика с V$SQL и DBMS_XPLAN.DISPLAY_CURSOR с actual SQL_ID/child_number и събрани row-source statistics; не копирай plan_cache_mode или prepareThreshold. Не използвай CURSOR_SHARING=FORCE като универсална поправка.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#plans). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

### Практическа Oracle диагностика (VM-04/18/21)

[Oracle 19c execution diagnostics ↔ PG17](VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) — actual cursor, SQL_ID/child, E-Rows/A-Rows/Starts, bind peeking/ACS, histograms, waits, SQL predicates, safe manual SQL and real PG integration contracts. Oracle manual-only.

## Distinguish driver threshold from server plan choice

[VM-18 JDBC statement caching](../../transaction-labs/docs/VM-18-JDBC-STATEMENT-CACHING.md) adds real pgJDBC protocol-created prepared statements (from_sql=false), threshold/cache/physical reuse and Oracle implicit/explicit cursor comparison. Named preparation is not a generic-plan guarantee.

AJ4: PostgreSQL server auto mode performs five initial custom plans for parameterized prepared statements, then compares estimated costs and may continue using custom. The pgJDBC default prepareThreshold is a different driver mechanism. Use actual same-connection pg_prepared_statements and EXPLAIN EXECUTE counters/shape, not an assumed execution number or author's historical timings. Existing PG17 contracts retained; Oracle adaptive cursor sharing is not a direct translation.
