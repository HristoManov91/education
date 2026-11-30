# VM-14 · pgJDBC batch rewriting — observe the server (P1)

## Production case
Hibernate batch_size=50; application logs show one JDBC executeBatch, yet DB handles many separate INSERT executions. Network round-trips, JDBC batch calls, server statements and committed rows are different metrics.

```mermaid
flowchart TD
  H["Hibernate / JDBC addBatch × N"] --> J["executeBatch"]
  J --> P["rewrite=false: multiple executions"]
  J --> R["rewrite=true: compatible multi-row INSERT"]
  P --> D["Same logical rows if committed"]
  R --> D
```

pgJDBC `reWriteBatchedInserts=true` permits compatible INSERT batches to be rewritten into fewer multi-values statements. It is not a universal rewrite for UPDATE/DELETE, arbitrary SQL, generated keys or every RETURNING/ON CONFLICT variant. Driver may split batches. Enable JDBC batching itself first, then inspect server statements; identity generation, flush boundaries and mixed SQL shapes can limit Hibernate batching.

```java
PGSimpleDataSource ds = new PGSimpleDataSource();
// server URL and trusted credentials from configuration
ds.setReWriteBatchedInserts(true);
// normal bound PreparedStatement, addBatch/executeBatch
```

Spring Boot example (Hikari, PostgreSQL-specific): `spring.datasource.hikari.data-source-properties.reWriteBatchedInserts=true`. Confirm actual driver receives the property; don't copy to Oracle or MySQL (different drivers/properties). Per-row update counts may be SUCCESS_NO_INFO (-2); never sum arbitrary update counts as row count. Rollback failed batch explicitly if the operation is meant to be all-or-nothing. With triggers, statement-level semantics change (one execution can affect many rows), so inspect audit rules, statement triggers/transition tables and generated-key behavior before enabling.

## Decision contract
Use for large homogeneous INSERT workloads with measured server processing overhead and compatible SQL. Not for tiny single inserts or where per-statement trigger semantics are required and incompatible. Gain fewer server executions; price larger statements, potential generated-key/row-count differences, memory and new failure surface. Alternative standard JDBC batch, explicit multi-row SQL, COPY for bulk ingestion with its own validation/transaction policy. Benchmark actual workload, not an old article's timing.

## Evidence
[PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) jdbcBatchRewriteChangesServerStatementCountNotRowsAndRollsBackOnFailure uses a statement-level trigger as independent DB oracle. Eight normal INSERT batch items → eight server INSERT events; rewriting → fewer than eight, exactly eight rows and checksum 36. We do not assert exact rewrite grouping. Duplicate-key batch in explicit transaction must fail (23505); rollback retains eight rows and the same prior statement log. No network round-trip or latency measurement. The test trigger deliberately counts statements and is not a production instrumentation recommendation.

Sources: [Vlad pgJDBC rewrite](https://vladmihalcea.com/postgresql-multi-row-insert-rewritebatchedinserts-property/), [pgJDBC configuration](https://jdbc.postgresql.org/documentation/use/), [PG17 triggers](https://www.postgresql.org/docs/17/trigger-definition.html), [VM-14 Hibernate batch/bulk](../../../persistence/hibernate-performance/docs/VM-14-BATCH-BULK.md).

## Oracle 19c — сравнение на диалектите

Oracle JDBC: стандартните PreparedStatement.addBatch()/executeBatch() групират операции и намаляват round trips; `reWriteBatchedInserts` е pgJDBC-specific, не Oracle property. Oracle 19c INSERT ALL е различна SQL операция, не автоматично следствие от JDBC batching. Проверявай update counts/BatchUpdateException, commit/rollback с autoCommit=false, generated keys и statement triggers на реалния Oracle driver; не обещавай PG trigger count или speedup.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#batch). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Beyond JDBC rewrite: staged imports and Oracle array DML

[VM-14/24 advanced bulk import](VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) compares pgJDBC COPY/CSV, standard Oracle JDBC batching (old proprietary update batching is no-op on 12.2+ driver), FORALL SAVE EXCEPTIONS, SQL*Loader and explicit commit/error policy. MySQL/SQL Server driver flags retained as reviewed concepts, not runtime proof. PG17 integration tests and Oracle manual script.
