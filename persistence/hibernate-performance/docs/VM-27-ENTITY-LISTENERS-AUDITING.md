# VM-27 — Entity listeners, audit metadata and revision history

> [VM-27 foundations](VM-27-AUDITING-CDC.md) · [Database index](../../../database/README.md) · [PostgreSQL/Oracle transactions](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). Java 25, Hibernate 7.4, Spring Data JPA 4.1. Oracle 19c manual-only. Tests require CI.

## Production problem
A document changes from Alice's original title to Bob's edit. We need creation and last-modification metadata, and sometimes all committed revisions including deletion. A maintenance job runs bulk SQL. A callback runs after flush, then commit fails. These are different audit requirements: current row metadata, historical revisions, database-wide change coverage and reliable event delivery.

| Mechanism | What it provides | Boundary |
| --- | --- | --- |
| JPA lifecycle callbacks | entity metadata and local lifecycle logic | managed lifecycle; bulk/native SQL bypass |
| Spring Data Auditing | creator/modifier and dates through provider/listener | same ORM boundary |
| Hibernate value generators | property values at configured events | vendor-specific; not all writers |
| Envers | historical entity state and revision metadata | audited ORM changes, transactional |
| Database trigger | row changes through SQL including other writers | DB-specific; privileged bypass, DDL and TRUNCATE differ |
| CDC/outbox | committed change stream / explicit domain events | operational delivery, retention and consumer idempotency |

## 1. Callbacks and reusable metadata

[AuditExamples](../src/main/java/bg/hristomanov/education/auditlab/AuditExamples.java) embeds four columns in an AuditFields value, registers an entity listener and uses @Version on the Note. At @PrePersist set both creation and modification values (explicit policy); @PreUpdate sets only modification values; @PreRemove requires an actor. @PostUpdate marks an in-memory flag. JPA also has @PostLoad, @PostPersist and @PostRemove; exact callback timing is tied to provider lifecycle/flush, not transaction commit. No-op flush need not call @PreUpdate.

```java
@PrePersist public void create(Note note) {
    note.audit.create(AuditScope.require());
}
@PreUpdate public void modify(Note note) {
    note.audit.modify(AuditScope.require());
}
```

JPA portable callbacks should not invoke EntityManager/query operations, access other entity instances or modify relationships in the same persistence context. Hibernate event listener SPI can support richer provider-specific operations; the earlier aggregate root lesson deliberately uses explicit command coordination rather than hidden listener scheduling. Embeddable callbacks in the historical article are Hibernate extensions, not portable JPA entity listener semantics.

Actor is obtained from trusted authenticated principal or explicit service/job identity, not a DTO or client header. [AuditScope](../src/main/java/bg/hristomanov/education/auditlab/AuditScope.java) is a small synchronous teaching boundary: server-provided actor and Instant, missing actor fails, previous scope restored in finally. Keep it open until transaction completion, because flush/revision callback may happen at commit. Async propagation must be explicit, not assumed from ThreadLocal. A thread-local value is not authorization. The fixture uses deterministic command time, not measured commit timestamp. Creation columns are updatable=false for ORM, not immutable against SQL; protect data with schema permissions and policy.

## 2. Spring Data Auditing

Use @CreatedBy, @CreatedDate, @LastModifiedBy, @LastModifiedDate and AuditingEntityListener with @EnableJpaAuditing. AuditorAware supplies identity; DateTimeProvider supplies time. In the actual [Spring test](../src/test/java/bg/hristomanov/education/hperf/SpringAuditingFieldsTest.java), isolated Spring context, real JpaTransactionManager, shared EntityManager and configured providers verify Alice's creation metadata and Bob's modification. modifyOnCreate=true explicitly sets both pairs on create. Spring aspects support must be present on classpath. Prefer a server clock and trusted principal; decide missing actor policy explicitly. For anonymous/public operations use explicit service/anonymous identity only if requirements allow. No need for a full web/security stack in this isolated test.

## 3. Hibernate custom generation

The original 2017 @GeneratorType/ValueGenerator example is historical. Current fixture uses @ValueGenerationType(generatedBy=ActorGenerator.class) and BeforeExecutionGenerator, with EventType.INSERT or INSERT + UPDATE. Generator reads scoped actor when Hibernate generates the DML value. Do not copy removed legacy API; test actual 7.4 provider. For timestamps alone @CreationTimestamp/@UpdateTimestamp are alternatives (VM default, configurable DB source where supported); they do not supply user identity. DB defaults apply to omitted values, not every UPDATE. Neither generator nor callback covers arbitrary native DML. Choose one owner of each audit column rather than competing callback/trigger updates. Timestamp annotations are discussed, not independently tested here.

## 4. Envers revision actor and validity history

Existing Envers lesson covers basic revisions. New fixture uses custom @RevisionEntity / RevisionListener with numeric revision ID, timestamp and actor, plus ValidityAuditStrategy and store_data_at_delete=true. Multiple audited entities changed in one transaction share a revision in this fixture. AuditReader loads old state; ADD/MOD/DEL and actor explain history. Default audit strategy stores start revision and uses lookup of latest applicable revision; validity strategy additionally updates previous audit row's end revision (REVEND). Trade-off: extra writes versus simpler interval predicates; measure indexes and actual plans. This is not append-only immutable storage: validity strategy updates historical interval metadata. Audit tables need restricted writes/reads, retention, privacy and backup controls.

Deletion snapshots are an explicit setting, not a universal default. Revisions may have gaps, and sequence allocation or revision timestamp is not a guaranteed global commit ordering. Do not treat revision number as a CDC cursor or domain event sequence. Spring Data Envers RevisionRepository is an optional repository abstraction over Envers; this lesson uses AuditReader, not a separate Spring Data Envers dependency or API test.

## 5. Failure and coverage

[Shared tests](../src/test/java/bg/hristomanov/education/hperf/AuditLifecycleContract.java) exercise PostUpdate after flush followed by rollback; fresh session sees unchanged business data and no new revision. Never send irreversible HTTP/email/payment from a lifecycle callback as if commit succeeded. Use outbox for reliable publication, see [Outbox](../../../spring/messaging/outbox-inbox/README.md). Bulk HQL and direct JDBC bypass callbacks/Envers and may leave managed state stale; fixture intentionally demonstrates this and unchanged version/audit values. Explicit bulk audit/version policy or DB trigger required; do not silently assume history is complete. A no-op read does not create revision. Reuse earlier [transactional PostgreSQL triggers](../../../database/sql-labs/docs/VM-27-POSTGRESQL-AUDIT-TRIGGERS.md), not a duplicate trigger lab.

## PostgreSQL 17 ↔ Oracle 19c

| Concern | PostgreSQL | Oracle |
| --- | --- | --- |
| Absolute audit time | timestamptz, session display zone | TIMESTAMP WITH TIME ZONE or reviewed UTC storage |
| Clock | CURRENT_TIMESTAMP is transaction start; statement_timestamp/clock_timestamp differ | CURRENT_TIMESTAMP session TZ, SYSTIMESTAMP system clock/offset; not a commit timestamp |
| DB actor | current_user / session_user, distinct from application user | SYS_CONTEXT USERENV SESSION_USER, CLIENT_IDENTIFIER not authentication |
| Trigger | PL/pgSQL OLD/NEW | PL/SQL :OLD/:NEW |
| Rollback | ordinary trigger writes rollback with DML | ordinary trigger writes rollback; autonomous transaction deliberately changes contract |
| Revision identity | sequence/identity | sequence/identity; DDL implicit commits |

ORM callbacks/Envers principle is shared. Oracle NUMBER/DATE/TIMESTAMP, bind precision, generated DDL and indexes require actual Oracle driver tests; no Oracle ORM evidence. Session audit context can leak via pooled connections; use trusted identity, cleanup or discard on failure. [Oracle manual example](../../../database/sql-labs/sql/oracle/vm116-audit-lifecycle.sql) proves expected SQL behavior only when executed. [Time zones](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md).

## Decision and evidence
Use metadata fields when only creator/last editor required, Envers for managed history, DB triggers or supported DB auditing when other writers must be captured, outbox/CDC for integration. Avoid adding listeners for cross-aggregate business workflows or external side effects. Storage, write amplification, actor provenance, retention and migration complexity must justify full history.

Six common H2/PG tests: metadata/no-op, flush rollback, shared revision/delete/REVEND, bulk/direct SQL bypass, current actor generator, missing context/restoration. One isolated Spring H2 test validates actual Spring Auditing. No Oracle execution or benchmark. See [exercises](../EXERCISES-AUDIT-LIFECYCLE.md).

## Sources
- [Vlad entity listeners and embeddable audit fields](https://vladmihalcea.com/how-to-audit-entity-modifications-using-the-jpa-entitylisteners-embedded-and-embeddable-annotations/), [embeddable callbacks](https://vladmihalcea.com/prepersist-preupdate-embeddable-jpa-hibernate/), [Spring Hibernate entity listeners](https://vladmihalcea.com/spring-hibernate-entity-listeners/), [historical GeneratorType](https://vladmihalcea.com/how-to-emulate-createdby-and-lastmodifiedby-from-spring-data-using-the-generatortype-hibernate-annotation/), [Spring Data Envers](https://vladmihalcea.com/spring-data-envers/). Selected article sections reviewed; fixtures and validity/rollback tests are our extensions.
- [Spring Data JPA 4.1 auditing](https://docs.spring.io/spring-data/jpa/reference/4.1/auditing.html), [Hibernate 7.4 guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [BeforeExecutionGenerator](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/generator/BeforeExecutionGenerator.html), [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html).
- [PG17 time functions](https://www.postgresql.org/docs/17/functions-datetime.html), [Oracle CURRENT_TIMESTAMP](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/CURRENT_TIMESTAMP.html), [Oracle SYSTIMESTAMP](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SYSTIMESTAMP.html).

## Delete events, versions and rollback

[Association lifecycle](VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) demonstrates a provider-specific DELETE listener in an isolated factory. Version predicates and POST_DELETE timing are compared with bulk and DB-side cascade, which bypass child ORM notifications. Prefer explicit service ownership and outbox for external delivery; do not install the fixture globally.

AG2b source recheck: първоначалната статия за entity listener и embeddable metadata и статията за embeddable callbacks са повторно прегледани. Последната описва историческо Hibernate 5.2.17 поведение; current fixture използва explicit entity listener, не претендира за portable embeddable callback test. Запазваме съществуващите actor/rollback/Envers/native bypass contracts; не добавяме дублирана auditing лаборатория.

## AJ3 — ревизия на транзакция, а не на flush

Реален казус: редактираме документ, извикваме flush за проверка на constraint, после правим окончателна редакция и commit. Ако compliance изисква всички междинни действия, Envers не е достатъчен за това изискване. При тази конфигурация две UPDATE операции в една транзакция се обединяват в един committed snapshot. Друга entity може да създаде глобална ревизия, без нашият документ да има нов audit ред.

| Подход | Кога | Кога не / цена |
| --- | --- | --- |
| DefaultAuditStrategy | Основно записване на история, ограничени point-in-time заявки | Изборът на последната приложима ревизия изисква допълнителна работа при четене; измери реалния план |
| ValidityAuditStrategy | Чести исторически справки с интервална семантика | Допълнителен UPDATE на предходния audit ред, DDL/backfill, write contention и storage; не е immutable append-only log |
| Отделен domain event / audit action | Всяко значимо действие трябва да е различимо | Дефинирай business event, атомичност и права; не разчитай на броя flush операции |

При validity интервалът е [REV, REVEND), с NULL край за текущия audit ред; DEL не означава, че редът съществува към тази ревизия. Revision ID не е брояч на редакциите на конкретна entity и не доказва глобален ред на commit при конкурентни транзакции. Не мигрирай стратегия чрез смяна на property само: новата схема и backfill трябва да запазят историческите snapshots (включително delete/reinsert policy). Default strategy също не прави audit таблиците защитени от DBA/native SQL. Изборът се измерва на типични historical queries и запис, не се приема автоматично за performance improvement.

[Нов shared test](../src/test/java/bg/hristomanov/education/hperf/AuditLifecycleContract.java) multipleFlushesProduceOneCommittedRevisionAndAsOfReadsCrossRevisionGaps доказва при успешно CI: две version increments, един нов committed audit snapshot, правилно as-of четене към несвързана ревизия, actor и два физически history реда с точно затворен първи интервал. Съществуващите rollback/delete/bypass tests остават. H2 и PG17; два нови intended executions, общо седем метода на engine. Oracle19c manual-only. И при PG и Oracle sequence gaps са допустими; Oracle NUMBER и DDL implicit commits спрямо PG transactional DDL изискват отделно миграционно доказателство. Не сравняваме производителността на двете стратегии, не променяме production config.

Оригинал: [Vlad — Envers audit strategies (2017-08-22)](https://vladmihalcea.com/the-best-way-to-implement-an-audit-log-using-hibernate-envers/). Старият Maven group/примерен DDL не е текуща инструкция: използваме вече конфигуриран Hibernate 7.4 Envers, [AuditReader 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/envers/AuditReader.html) и [Envers user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/#envers). Доказателството е за Envers, не за друг audit provider.
