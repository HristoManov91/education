# SA-HARNESS-03 · Session API, compaction и recall

**Лекция 00:17–25; GA follow-up 30.11.2026.** Разделяме durable conversation log, current model-visible view и application business state. ChatMemory е deprecated в 2.1 (планирано removal в 3.0); не заменяме механично старите интеграции. Vector-store memory е различен механизъм. SessionService управлява events, active view, search и compaction. Window strategy може да остави последните N turns; summary strategy може да добави condensed context, но summary е производна информация, не lossless история.

```mermaid
flowchart LR
    L["Full event log"] --> W["Compaction boundary"]
    W --> V["Active turns"]
    L --> R["Scoped recall of archived events"]
    R --> V
    V --> M["Model"]
```

Тестовата история: old invoice AX-42 → lookup P1 с tool call/result → финален turn. След compaction до два turns, старият invoice се намира чрез keyword recall, но не присъства в active view; tool call и result остават заедно. Не отрязвай по произволен брой messages. [In-memory tests](lab/src/test/java/bg/hristomanov/education/harness/SessionContractTest.java) и [JDBC PostgreSQL tests](lab/src/test/java/bg/hristomanov/education/harness/PostgresSessionIT.java) използват реален Session API, официален PostgreSQL schema resource и нов Spring context върху същата база. Проверяват също event ID replay, optimistic append version и tenant/subject metadata guard. [SessionBoundary](lab/src/main/java/bg/hristomanov/education/harness/SessionBoundary.java) показва server-owned scope. Не е пълна authentication система.

**PostgreSQL/Oracle:** PG 17 е проверяван с Testcontainers. В 2.1 JDBC repository има dialect-и за PostgreSQL, MySQL/MariaDB, SQL Server и H2; Oracle няма built-in dialect. За Oracle 19c трябва custom SQL/dialect, CLOB/JSON подход, timestamp semantics, generated identity/sequence, NUMBER(1) вместо SQL BOOLEAN при нужда; миграции и transactional version-update race тестове върху реалния двигател. Не представяме PG тест като Oracle proof. Retention/expiry, per-session ACL, explicit deletion, encryption at rest и race policy остават application obligations. Recall е keyword search, не доказателство за semantic retrieval.

[Migration guide](https://spring.io/blog/2026/11/30/spring-ai-chat-memory-to-session-api/), [JDBC session](https://docs.spring.io/spring-ai/reference/api/session/jdbc.html), [compaction](https://docs.spring.io/spring-ai/reference/api/session/compaction.html).
