# VM-27 — Hibernate Envers, auditing, soft delete и CDC

### Бърза справка: PostgreSQL и Oracle

Envers и Outbox са ORM/architecture concepts. PG logical decoding/WAL/LSN vs Oracle redo/SCN/LogMiner и compatible Debezium Oracle adapter имат различни logging/privilege/retention prerequisites. Oracle PL/SQL audit trigger :OLD/:NEW е част от caller TX; autonomous transaction променя rollback семантиката. GoldenGate/XStream имат отделни deployment/licensing requirements. CDC се доказва на реална среда, не с H2 audit test.

[Подробно сравнение, примери и доказателства](../../../spring/messaging/POSTGRESQL-ORACLE-DISTRIBUTED-PERSISTENCE.md#audit-cdc-replication-and-delivery) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Входен production казус

Поръчка е променила статус от DRAFT на APPROVED. След инцидент екипът трябва да отговори кога е станало това, каква е предишната стойност и дали събитие е било публикувано към други системи. **История на Entity ≠ надеждно доставено бизнес събитие.** Hibernate Envers съхранява ревизии в DB, а CDC и Transactional Outbox са интеграционни механизми.

## Mental model

- **Envers**: при Hibernate-managed INSERT/UPDATE/DELETE пише audit revision редове. Работи с промени, които минават през Hibernate ORM и неговите listeners; direct SQL извън ORM няма автоматично да бъде проследен.
- **Soft delete**: бизнес избор да запазим реда с логически флаг. Не замества аудита и може да усложни уникалните индекси, relations и recovery.
- **CDC**: логически stream от database change log (напр. PostgreSQL WAL); наблюдава DB промени извън конкретен ORM SessionFactory, но изисква инфраструктура, snapshot/restart, schema evolution и event processing.
- **Transactional Outbox**: запис на домейн събитие в същата DB транзакция с business state; relay изнася събитията с idempotency/retries.

## Bad → root cause → good

**Bad:** записваме status единствено в текущата таблица, а след това извикваме remote API за "audit" по време на транзакцията. Ако remote call успее и DB rollback-не, губим consistency; ако DB commit-не и network call се загуби, другата система не узнава промяната.

**Good за локална история:** [AuditedInvoice](../src/main/java/bg/hristomanov/education/hperf/domain/AuditedInvoice.java) има `@Audited`. Първа транзакция създава DRAFT; втора променя на APPROVED. [AuditingAndInheritanceTest](../src/test/java/bg/hristomanov/education/hperf/AuditingAndInheritanceTest.java) използва `AuditReaderFactory` да прочете двете revisions и валидира историята.

**Good за интеграция:** разгледай [Transactional Outbox/Inbox](../../../spring/messaging/outbox-inbox/README.md) и [Decathlon PostgreSQL CDC case study](../../../docs/case-studies/001-decathlon-kafka-business-table-cdc.md). Не включваме Debezium/Kafka container само за този Envers урок; CDC частта е **архитектурна бележка** с връзки към вече съществуващ материал, не тестван в настоящия модул.

## Decision contract

| Подход | Кога | Кога НЕ | Полза | Компромис |
|---|---|---|---|---|
| Hibernate Envers | История на Hibernate-managed entities | Direct JDBC/друг writer е основният път за промени | Ревизии и лесен JPA read API | Audit tables, storage, schema/version complexity |
| Soft delete | Задължително запазване на записи / restore | Данните трябва реално да се изтрият по retention policy | Възстановяване на запис | Predicate leakage, uniqueness, joins |
| CDC | Наблюдаваме database changes извън ORM | Не можем да оперираме WAL/stream pipeline | Интеграционен change stream | Snapshot, offsets, schema drift, at-least-once |
| Outbox | Reliable domain event след commit | Само локална история ни е нужна | Atomic write на state + outbox | Relay, retries, deduplication |

**Алтернатива:** ако трябва само "last modified by/at", две колони и DB/application validation може да са по-прости от пълна Envers система.

## README → код и доказателство

- [AuditedInvoice.java](../src/main/java/bg/hristomanov/education/hperf/domain/AuditedInvoice.java)
- [AuditingAndInheritanceTest.java](../src/test/java/bg/hristomanov/education/hperf/AuditingAndInheritanceTest.java) — 2 транзакции → 2 revisions → стара и нова статусна стойност
- [Existing CDC engineering case](../../../docs/case-studies/001-decathlon-kafka-business-table-cdc.md)
- [Outbox/Inbox](../../../spring/messaging/outbox-inbox/README.md)

`mvn -pl persistence/hibernate-performance test`

**Доказано:** Envers H2 single-process JPA lifecycle, не PostgreSQL WAL replay, Oracle triggers, distributed delivery или правни retention гаранции.

## Оригинални източници

- [Vlad Mihalcea — Hibernate tutorials](https://vladmihalcea.com/tutorials/hibernate/)
- [Hibernate ORM Envers Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/#envers)
- [Debezium PostgreSQL connector](https://debezium.io/documentation/reference/stable/connectors/postgresql.html)
- [PostgreSQL 17 logical decoding](https://www.postgresql.org/docs/17/logicaldecoding.html)


Продължение: [Transactional DB audit triggers (PG17)](../../../database/sql-labs/docs/VM-27-POSTGRESQL-AUDIT-TRIGGERS.md) — #116, explicit evidence and limitations.

## Практическо надграждане

[Soft delete, uniqueness and lifecycle](VM-27-SOFT-DELETE.md) — actual ORM test contracts, decision trade-offs and PostgreSQL/Oracle comparison.

## Audit lifecycle extension

[Entity listeners, audit metadata and revision history](VM-27-ENTITY-LISTENERS-AUDITING.md) — current ORM/Spring APIs, rollback and bypass boundaries, PostgreSQL/Oracle comparison.

## Routine-based checkpoint versus committed change stream

[VM-23 extension](../../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md#7-cache-synchronization-via-database-function--useful-idea-not-guaranteed-cdc) demonstrates why a timestamp watermark alone can miss late commits, and why database rollback cannot undo external cache writes. PG17 test; Oracle redo/SCN differs from WAL; no CDC infrastructure executed.

## Queryable JSON before/after snapshots

[Advanced JSON](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) covers SQL/JSON relational extraction and explicit null/error/schema policies, PG17 JSONB versus Oracle19c textual JSON, duplicate keys and indexing. JSON normalization does not preserve signed raw bytes. Native patch bypasses managed audit callbacks; retain explicit audit/CDC policy.

## Practical CDC extension — log extraction and replay

[VM-27 CDC log decoding and recovery](../../../database/sql-labs/docs/VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) extends the previous architecture-only CDC section with actual PG17 non-streaming test_decoding contracts, committed versus rolled-back changes, source transaction grouping, replica identity, replay and late commits; separate local SQL inbox/full-state projection and multi-row audit tests. [PG/Oracle operations runbook](../../../database/sql-labs/docs/VM-27-CDC-OPERATIONS-RUNBOOK.md) covers pgoutput versus LogMiner, retention/snapshot, connector configuration and recovery. Oracle manual-only; the test does not execute Debezium/Kafka or Oracle.

## Distributed SQL — architecture and transaction boundaries

[SD-09/11/12 · Distributed SQL](../../../system-design/08-DISTRIBUTED-SQL.md) — sharding, per-group quorum, multi-tablet transaction status, connection/failure semantics and PG17/Oracle19c/YugabyteDB comparison. Real local PG prepared transaction contracts and deterministic Java model; YB and Oracle manual-only.
