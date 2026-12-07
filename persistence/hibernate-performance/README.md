# High-Performance Hibernate — Vlad Mihalcea (VM-11–VM-14 и VM-16)

## Hibernate, JDBC и различните бази

[PostgreSQL ↔ Oracle persistence guide](POSTGRESQL-ORACLE-PERSISTENCE.md) обяснява identifiers/sequences, fetch/pagination, IN ограничения, batching, cursor/prefetch/statement cache, mapping, generated SQL и stored routines. [Типове и constraints](../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md) · [Transactions](../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). Общите JPA принципи остават на същото място; Oracle 19c examples/manual validation не са Oracle CI.


**Java 25 / Spring Boot 4.1.1 / Hibernate ORM 7.4.5.Final (проверен в CI) / H2 / PostgreSQL 17 Testcontainers.** Продължение на [VM-01–VM-10](../../docs/sources/vlad-mihalcea/README.md), не препечатка на оригиналните статии.

## Допълнителен дълбок урок — Spring Boot Optimizing Writes & Reads

- [**Пълна синтезираща глава по двете лекции на Vlad Mihalcea и Jos Roseboom**](docs/WEBINAR-READ-WRITE-PERFORMANCE.md): проверени английски субтитри, реален [PetClinic fork](https://github.com/vladmihalcea/spring-petclinic), step-by-step writes/reads, performance числа от оригиналното demo с граници на интерпретацията, решения/trade-offs, PostgreSQL vs Oracle.
- [Сценарни упражнения и измервателен worksheet](WEBINAR-EXERCISES.md) · [NotebookLM prompt](NOTEBOOKLM-READ-WRITE-WEBINAR.md) · [manual PostgreSQL COPY rollback SQL](sql/copy-transaction-demo.sql).
- Новите automated доказателства: [PostgreSQL IT](src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) покрива `StatelessSession.insertMultiple`, липса на cascade, pgJDBC rewrite чрез `pg_stat_statements` и `CopyManager` rollback; [BlazeEntityViewTest](src/test/java/bg/hristomanov/education/hperf/BlazeEntityViewTest.java) проверява nested Entity Views и pagination върху H2/Hibernate 7.4.
- **Не дублираме JPA лабораториите**: преизползваме VM-11/12/13/14/16 тестовете. Blaze-Persistence 1.6.20 е **само test-scope**, не влиза в production dependencies. PostgreSQL специфичните тестове се изпълняват само с `-Ppostgres-integration` и Docker.

## 1. Първо реалният проблем

В production имаме 3 symptoms: import на хиляди orders изпълнява твърде много INSERT calls; API за поръчки прави N+1 и изпраща прекалено много SQL; страницирането на joined collection започва да връща резултати само след изтегляне на огромен набор в memory.

Не решаваме тези проблеми с „по-голям JDBC pool“, а като разберем **ID generation → batching → fetch plan → bounded pagination → managed state**. Този модул превръща всяка хипотеза в изпълним тест.

## 2. Глави / ред за учене

| ID | Проблем и подход | Доказателство |
|---|---|---|
| [VM-11: IDENTITY vs SEQUENCE](docs/VM-11-IDENTIFIERS.md) | Кога ID става известен и дали може да се batch-ва INSERT | [Fast+PostgreSQL tests](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) |
| [VM-12: N+1 и fetch plans](docs/VM-12-FETCH-NPLUS1.md) | LAZY getter → 6 SQL, JOIN FETCH/EntityGraph → 1 SQL | [Fast N+1 test](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) + [PG IT](src/test/java/bg/hristomanov/education/hperf/PostgresHibernatePerformanceIT.java) |
| [VM-13: DTO, keyset, collection pages](docs/VM-13-DTO-PAGINATION.md) | Bounded projection, stable cursor, Hibernate 7.4 nested collection pagination | [Reader](src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) и tests |
| [VM-14: JDBC batching / bulk DML](docs/VM-14-BATCH-BULK.md) | Реални batch events, flush/clear, bulk stale entity | [SessionEventListener proof](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) |
| [VM-19: Hibernate L2 и Query Cache](docs/VM-19-HIBERNATE-CACHE.md) | Кога L2 е полезен, как query cache invalidates, кога direct SQL оставя stale data? | [CachedCatalogItem](src/main/java/bg/hristomanov/education/hperf/domain/CachedCatalogItem.java) · [Cache tests](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) |
| [VM-16: Spring Data pitfalls](docs/VM-16-SPRING-DATA-TRAPS.md) | findAll vs Page/Slice, findById vs getReferenceById | [Repositories](src/main/java/bg/hristomanov/education/hperf/repository/PerfOrderRepository.java) и tests |
| [VM-17: QueryDSL + Specification](../specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) | Dynamic filters, explicit count, count-free slice | Надградена [Specification + QueryDSL лаборатория](../specification-querydsl/README.md) |

## VM-21 — Измерване преди оптимизация

- [Production SQL/ORM observability: как различаваме Hibernate SQL count, Hikari pool pressure, DB plans и locks](VM-21-SQL-OBSERVABILITY.md). Архитектурен runbook с директни връзки към съществуващите изпълними тестове, без дублиране.

## VM-19 — separate cache lab

- [Подробен урок с decision contract, сравнение READ_ONLY/READ_WRITE/NONSTRICT_READ_WRITE/TRANSACTIONAL и сценарий за stale reads](docs/VM-19-HIBERNATE-CACHE.md).
- [Cache suite с test-only Caffeine JCache provider](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java).
- [NotebookLM аудио урок](NOTEBOOKLM-VM19.md).

## VM-22 — JSON, enums и timezone round-trip

[VM-22 advanced types](docs/VM-22-ADVANCED-TYPES.md) добавя PostgreSQL JSONB mapping, enum и `Instant` с [реални JPA integration tests](src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedTypesIT.java). DB-specific JSON операторите не се извеждат от H2 тестове.

## VM-27/28/30 — Auditing, inheritance и version/dialect guard

- [VM-27 — Envers revisions, CDC/outbox trade-offs](docs/VM-27-AUDITING-CDC.md) с [real JPA audit tests](src/test/java/bg/hristomanov/education/hperf/AuditingAndInheritanceTest.java); CDC е концептуална част, не нов Debezium container.
- [VM-28 — JOINED inheritance и polymorphic cost](docs/VM-28-ENTITY-INHERITANCE.md) с [реални entity/table tests](src/test/java/bg/hristomanov/education/hperf/AuditingAndInheritanceTest.java).
- [VM-30 — Hibernate upgrade safety и dialect checks](docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) с [version guard](src/test/java/bg/hristomanov/education/hperf/HibernateUpgradeGuardTest.java) и [PostgreSQL dialect IT](src/test/java/bg/hristomanov/education/hperf/PostgresHibernateDialectIT.java).

## 3. README → код

| Mental model | Code | Real test |
|---|---|---|
| DB-generated identity vs pooled sequence | [IdentityEntry](src/main/java/bg/hristomanov/education/hperf/domain/IdentityEntry.java) / [SequenceEntry](src/main/java/bg/hristomanov/education/hperf/domain/SequenceEntry.java) | [HibernatePerformanceTest](src/test/java/bg/hristomanov/education/hperf/HibernatePerformanceTest.java) |
| Explicit to-one fetch / EntityGraph | [PerfOrderReader](src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) / [PerfOrderRepository](src/main/java/bg/hristomanov/education/hperf/repository/PerfOrderRepository.java) | SQL statement count tests |
| Record projection / seek pagination | [OrderRow](src/main/java/bg/hristomanov/education/hperf/read/OrderRow.java) / [Reader](src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) | Offset/keyset parity tests |
| Collection fetch pagination | [Reader](src/main/java/bg/hristomanov/education/hperf/read/PerfOrderReader.java) | raw JOIN/LIMIT negative + nested SQL capture + two-step ID page |
| JDBC batch vs prepared statement count | [application.properties](src/main/resources/application.properties) | Hibernate SessionEventListener + Postgres IT |
| L2 + Query Cache + direct JDBC invalidation | [CachedCatalogItem](src/main/java/bg/hristomanov/education/hperf/domain/CachedCatalogItem.java) | [HibernateCacheLabTest](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) |
| Spring Data Page vs Slice | [Repo](src/main/java/bg/hristomanov/education/hperf/repository/PerfOrderRepository.java) | H2 SQL-count comparison |
| StatelessSession insertMultiple / no cascade | Hibernate 7.4 `StatelessSession` | PostgreSQL IT: generated IDs, rows and explicit child insert contract |
| pgJDBC batch rewrite | `reWriteBatchedInserts` connection property | PostgreSQL `pg_stat_statements` calls: 64 plain vs fewer rewritten executions |
| PostgreSQL COPY transaction | pgJDBC `CopyManager` | PostgreSQL IT: 2 rows visible before rollback, 0 after |
| Blaze nested Entity Views + parent pagination | [BlazeCustomerView](src/test/java/bg/hristomanov/education/hperf/blaze/BlazeCustomerView.java) / [BlazeOrderView](src/test/java/bg/hristomanov/education/hperf/blaze/BlazeOrderView.java) | [BlazeEntityViewTest](src/test/java/bg/hristomanov/education/hperf/BlazeEntityViewTest.java), H2/Hibernate 7.4; test-scope dependency only |

## 4. Как се стартира

~~~bash
# От root, бързи H2/JPA тестове:
mvn -pl persistence/hibernate-performance test
mvn -pl persistence/specification-querydsl test

# С работещ Docker: PostgreSQL 17 реално потвърждение на N+1, batching и pages:
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
~~~

Testcontainers ITs (`*IT.java`) **не са част от default Surefire**; Failsafe се включва само от explicit profile. [Таргетиран GitHub Actions workflow](../../.github/workflows/vlad-hibernate-performance.yml) се пуска само при релевантни промени и проверява XML reports/брой изпълнени tests. Blaze-Persistence 1.6.20 е добавен единствено в test scope, за да не влиза в production dependency graph. Общият root Maven reactor продължава с H2-only tests.

## 5. Граници на експериментите

- SQL statement counts са **контекстно зависими**: фикстура, първо ниво cache, Hibernate версия, fetch settings.
- `SessionEventListener.jdbcExecuteBatchStart` е реален Hibernate JDBC execution event, но **не е network packet counter**, нито универсална performance оценка.
- PostgreSQL IT доказва PostgreSQL behavior; **Oracle 19c не е тестван**. Oracle SEQUENCE syntax, driver specifics и query plans изискват отделна лаборатория.
- Тестовете доказват technical correctness; **„усвоено“ изисква проверени отговори** по [учебния протокол](../../docs/learning/ASSESSMENT-PROTOCOL.md).
- Всяка техника трябва да има причина, „кога/кога НЕ“, trade-off, по-проста алтернатива и работещ тест — виж отделните глави.

## 6. Финален checklist на началния казус

- ID strategy: имам ли реална нужда от SEQUENCE, настроен ли е allocation size?
- INSERT batching: проверих ли `jdbcExecuteBatchStart`, вместо да съдя по броя SQL логове?
- API: имам ли N+1 при cold persistence context, и може ли DTO да намали overfetch?
- Collection + Page: прави ли Hibernate 7.4 nested SQL limit, или in-memory fallback?
- Page/Slice: нужна ли е точна total count query?
- Bulk UPDATE: managed entity остава ли stale до `refresh/clear`?

### Оригинални източници

- [Vlad Mihalcea — Hibernate articles](https://vladmihalcea.com/tutorials/hibernate/), [book topic index](https://vladmihalcea.com/books/high-performance-java-persistence/).
- [Hibernate 7.4 ORM User Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/).
- [Spring Data JPA Reference](https://docs.spring.io/spring-data/jpa/reference/).


## Advanced ORM mappings — #116 Phase C

| Тема | Урок |
| --- | --- |
| equals/hashCode, @MapsId, association entity | [VM-10](docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) |
| @DynamicUpdate, static SQL, version predicate | [VM-14](docs/VM-14-DYNAMIC-UPDATE.md) |
| @NaturalId / @NaturalIdCache | [VM-19](docs/VM-19-NATURAL-ID-CACHE.md) |
| @Formula, @Generated, @Subselect, @Immutable | [VM-22](docs/VM-22-CALCULATED-AND-READ-MODELS.md) |
| @SoftDelete, uniqueness and lifecycle | [VM-27](docs/VM-27-SOFT-DELETE.md) |

[Production-like mapping fixtures](src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) are explicitly registered in an isolated SessionFactory, outside the existing Spring entity scan. [17 shared contracts (AG2b passed #163; 3 AG3a methods await CI)](src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) run in H2 and real PostgreSQL IT, plus [Natural ID cache](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) on H2; dedicated CI checks reports. No new dependencies. [Exercises](EXERCISES-ORM-MAPPINGS.md) · [NotebookLM](NOTEBOOKLM-ORM-MAPPINGS.md) · [Oracle SQL manual examples](../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql). Every lesson contains Oracle19c/PG17 comparison and limitations.

## Advanced Hibernate performance — #116 Phase D

| Тема | Урок |
| --- | --- |
| Bytecode enhancement, @Basic LAZY, @LazyGroup, inline dirty tracking | [VM-09](docs/VM-09-BYTECODE-ENHANCEMENT.md) |
| SELECT/BATCH/SUBSELECT/JOIN | [VM-12](docs/VM-12-BATCH-SUBSELECT-FETCHING.md) |
| Read-only entities and transactions | [VM-15](docs/VM-15-READ-ONLY-ENTITIES.md) |
| ORM plan cache and IN padding | [VM-17](docs/VM-17-QUERY-PLAN-CACHE-AND-IN-PADDING.md) |
| Versioned bulk DML | [VM-14](docs/VM-14-BULK-OPTIMISTIC-LOCKING.md) |

[7 shared test contracts](src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java), [H2](src/test/java/bg/hristomanov/education/hperf/PerformanceAuditTest.java), [PG17 IT](src/test/java/bg/hristomanov/education/hperf/PostgresPerformanceAuditIT.java), [enhanced fixture](src/main/java/bg/hristomanov/education/ormaudit/EnhancedDocument.java). Build-time plugin scoped to this class, not existing entities; clean build recommended. [Exercises](EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](NOTEBOOKLM-ORM-PERFORMANCE.md). Oracle19c comparisons within each chapter; Oracle runtime manual-only. No new runtime dependency or Maven module. No performance benchmark claims.

## Spring & Spring Data performance — #116 Phase E

| Тема | Урок |
| --- | --- |
| Lazy JDBC acquisition, provider autocommit promise | [VM-05](docs/VM-05-SPRING-LAZY-CONNECTIONS.md) |
| Read/write routing, consistency and propagation | [VM-26](docs/VM-26-SPRING-READ-WRITE-ROUTING.md) |
| Explicit base repository, persist/merge and exists query | [VM-16](docs/VM-16-EXPLICIT-REPOSITORY-EXISTS.md) |
| WindowIterator / keyset | [VM-13](docs/VM-13-SPRING-DATA-WINDOW-ITERATOR.md) |
| Request/operation memoization | [VM-19](docs/VM-19-REQUEST-MEMOIZATION.md) |
| Transaction boundary testing / cleanup | [VM-21](docs/VM-21-TRANSACTION-BOUNDARY-TESTING.md) |

[Shared contracts](src/test/java/bg/hristomanov/education/hperf/SpringPersistenceAuditContract.java) · [PG17 IT](src/test/java/bg/hristomanov/education/hperf/PostgresSpringPersistenceAuditIT.java) · [memo tests](src/test/java/bg/hristomanov/education/hperf/OperationMemoTest.java) · [Exercises](EXERCISES-SPRING-PERSISTENCE.md) · [NotebookLM](NOTEBOOKLM-SPRING-PERSISTENCE.md). No new dependencies; real Spring JDBC manager, isolated JpaRepositoryFactory with native transaction control. PG route targets are separate schemas, not replication. Oracle19c comparison manual-only.

## Domain type contracts — #116 Phase F

[Temporal, DST and AttributeConverter](docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) · [UUID and key storage](docs/VM-11-UUID-AND-KEY-STORAGE.md) · [Shared test contract](src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) · [PG-only checks](src/test/java/bg/hristomanov/education/hperf/PostgresTypeAuditIT.java) · [Oracle manual SQL](../../database/sql-labs/sql/oracle/vm116-domain-types.sql) · [Exercises](EXERCISES-DOMAIN-TYPES.md) · [NotebookLM](NOTEBOOKLM-DOMAIN-TYPES.md). 5 common + 2 PG-only methods, 12 intended executions, no new dependencies. Oracle not executed; no benchmark.

## Advanced JPA locking — #116 Phase G

[LockModeType, FORCE_INCREMENT, aggregate root and Spring Data @Lock](docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [Versionless ALL/DIRTY, detached merge and retry](docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) · [Shared test contract](src/test/java/bg/hristomanov/education/hperf/AdvancedLockingContract.java) · [PG17 lock compatibility](src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedLockingIT.java) · [Exercises](EXERCISES-ADVANCED-LOCKING.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-LOCKING.md) · [Oracle manual two-session exercises](../../database/transaction-labs/ORACLE-JPA-LOCKING-EXERCISES.md). 9 common + 1 PG-only methods, 19 intended executions, no new dependencies. Oracle runtime unverified.

## Multi-tenancy — #116 Phase H

[VM-32 — shared tables, separate schemas/databases, tenant authorization and RLS/VPD](docs/VM-32-MULTI-TENANCY.md) · [H2/PG test contract](src/test/java/bg/hristomanov/education/hperf/TenantAuditContract.java) · [PG17-specific tests](src/test/java/bg/hristomanov/education/hperf/PostgresTenantAuditIT.java) · [Exercises](EXERCISES-MULTI-TENANCY.md) · [NotebookLM](NOTEBOOKLM-MULTI-TENANCY.md) · [Oracle manual SQL and instructions](../../database/sql-labs/docs/VM-32-ORACLE-TENANT-EXERCISES.md). Five shared and five PG-only methods (15 executions intended). No new dependencies or Maven module. PostgreSQL RLS uses nonowner role and transaction-local application-controlled context; no arbitrary SQL authorization claim. Oracle runtime unverified.

## Advanced HQL, JPQL & Projections — #116 Phase I

[Multiple bags and split collection fetch](docs/VM-12-MULTIPLE-COLLECTION-FETCH.md) · [Nested records, transformers, native mapping and nested aggregates](docs/VM-13-NESTED-PROJECTIONS.md) · [Set operations, range joins, windows and CTE](docs/VM-17-ADVANCED-HQL-JPQL.md) · [Shared test contract](src/test/java/bg/hristomanov/education/hperf/AdvancedQueryContract.java) · [PG-specific tests](src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java) · [Exercises](EXERCISES-ADVANCED-QUERIES.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-QUERIES.md) · [Oracle manual SQL](../../database/sql-labs/sql/oracle/vm116-advanced-queries.sql). Nine common + two PG-only methods (20 executions intended); no new module/dependency, no Oracle or Blaze MULTISET API runtime claim.

## Entity listeners and auditing — #116 Phase J

[VM-27](docs/VM-27-ENTITY-LISTENERS-AUDITING.md) · [Exercises](EXERCISES-AUDIT-LIFECYCLE.md) · [NotebookLM](NOTEBOOKLM-AUDIT-LIFECYCLE.md) · [Shared test](src/test/java/bg/hristomanov/education/hperf/AuditLifecycleContract.java) · [Spring test](src/test/java/bg/hristomanov/education/hperf/SpringAuditingFieldsTest.java). Six common and one Spring H2 method (13 intended executions); Oracle manual only.

## Phase M — Stored routines and managed state

[VM-23 chapter](../../database/sql-labs/docs/VM-23-STORED-ROUTINES-JDBC.md) · [real PG17 Hibernate tests](src/test/java/bg/hristomanov/education/hperf/PostgresRoutinePersistenceIT.java). Explicit flush before opaque JDBC function, actual ProcedureCall, stale entity/refresh and rollback. Oracle19c manual comparison, no Oracle runtime claim.

## Phase P — typed JSON and dynamic updates

[Advanced JSON relational integration](../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md) · [typed fixture](src/test/java/bg/hristomanov/education/jsonlab/JsonRiskDocument.java) · [3 PG17 Hibernate contracts](src/test/java/bg/hristomanov/education/hperf/PostgresJsonMappingIT.java). Native SQL JSON updates bypass managed state; refresh/version/rollback test. Oracle19c manual examples; no new dependencies.

## Phase Z — Spring Data JPA Repository Design (VM-16)

[Chapter](docs/VM-16-REPOSITORY-DESIGN.md) · [shared contract](src/test/java/bg/hristomanov/education/hperf/RepositoryDesignContract.java) · [exercises](EXERCISES-REPOSITORY-DESIGN.md) · [NotebookLM](NOTEBOOKLM-REPOSITORY-DESIGN.md) · [Oracle19c manual](VM-16-ORACLE-REPOSITORY-EXERCISES.md). Actual container-created repository base + fragments, scoped derived predicates and service-owned commit/rollback. Seven shared methods, 14 intended H2+PG17 executions; CI pending. No new dependency or Oracle/Jakarta Data/Hypersistence runtime claim.

## Phase AA — Association lifecycle and delete strategies (VM-10/14/27)

[Chapter](docs/VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) · [shared contract](src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java) · [exercises](EXERCISES-ASSOCIATION-LIFECYCLE.md) · [NotebookLM](NOTEBOOKLM-ASSOCIATION-LIFECYCLE.md) · [Oracle19c manual](VM-10-ORACLE-DELETE-EXERCISES.md). Reference-only insertion vs loaded inverse collection, deepest-first bulk cleanup, isolated Hibernate DELETE events and stale version rejection, DB cascade and stateless insertMultiple commit/rollback. Eight shared methods, 16 intended H2+PG17 executions; CI pending. No new dependency, global listener, Oracle/MySQL runtime or benchmark claim.

## Phase AB — Advanced Spring Data queries, projections and streaming (VM-13/16/17/18)

[Chapter](docs/VM-13-17-18-ADVANCED-SPRING-DATA-QUERIES.md) · [shared contract](src/test/java/bg/hristomanov/education/querycontracts/AdvancedSpringQueryContract.java) · [exercises](EXERCISES-ADVANCED-SPRING-QUERIES.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-SPRING-QUERIES.md) · [Oracle19c manual](VM-17-18-ORACLE-QUERY-EXERCISES.md). Mandatory scope and optional OR, fluent projected Slice, QBE primitive/matchingAny counterexamples, dynamic DTO projections, stream transaction and pool lifecycle, explicit versioned write commands. Nine shared methods, 18 intended H2+PG17 executions; CI pending. No new dependency, Oracle runtime or fetch-performance claim.

## Phase AC — Flyway, schema lifecycle and validation (VM-25/30)

[Chapter](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) · [seven real PG17 contracts](src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) · [exercises](EXERCISES-SCHEMA-LIFECYCLE.md) · [NotebookLM](NOTEBOOKLM-SCHEMA-LIFECYCLE.md) · [Oracle19c manual](VM-25-ORACLE-MIGRATION-EXERCISES.md). Actual Flyway migrations followed by Hibernate validation, V1/V2/V3 old/new compatibility, history vs physical drift vs business constraints, explicit Spring initialization and concurrent-index failure residue. CI pending. Existing BOM-managed Flyway artifacts reused at test scope; no new production dependency, Oracle runtime or zero-downtime claim.

## Phase AD — Spring transaction boundaries, RESOURCE_LOCAL and XA (VM-05/06/15)

[Chapter](docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) · [seven Spring PG17 tests](src/test/java/bg/hristomanov/education/transactionboundaries/PostgresSpringTransactionBoundaryIT.java) · [two pgJDBC XA tests](../../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresXaResourceIT.java) · [Oracle19c manual](VM-15-ORACLE-TRANSACTION-BOUNDARY-EXERCISES.md) · [Exercises](EXERCISES-TRANSACTION-BOUNDARIES.md) · [NotebookLM](NOTEBOOKLM-TRANSACTION-BOUNDARIES.md). Real same-resource JPA/JDBC participation, independent local commit counterexample, entry policies and suspension, actual isolation and strict joining, checked-exception rollback rules, prepared XA recovery. Nine new PG17 executions await CI; no new dependencies or JTA coordinator/Oracle runtime claim.

## Phase AG1a — Built-in JSON/ARRAY and native parameter contracts (VM-22/17)

[Chapter](docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [7 PG17 integration methods](src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [Oracle19c manual](VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md) · [Exercises](EXERCISES-DOMAIN-TYPE-BINDING.md) · [NotebookLM](NOTEBOOKLM-DOMAIN-TYPE-BINDING.md). Physical JSONB and array types, mutable and equal-value JSON changes, list/array mutation and null/empty, JPA 3.2 stable enum values, native SQL parameter typing and rollback. All seven tests passed in merged PR #158. No new dependency or Hypersistence Utils/Oracle runtime claim. Further advanced domain types remain for review.

## Phase AG1b1 — Custom UserType, range, INET and interval (VM-22)

[Chapter](docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) · [7 PG17 integration methods](src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) · [Oracle19c manual](VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md) · [Exercises](EXERCISES-NATIVE-DOMAIN-TYPES.md) · [NotebookLM](NOTEBOOKLM-NATIVE-DOMAIN-TYPES.md). Mutable copy/cache/dirty contract, discrete int4range and typed PGobject binding, host-only INET and fixed-second Duration. All seven tests passed in merged PR #159, no L2 cache runtime, Oracle runtime or Hypersistence Utils dependency. Further AG1b sources remain open.

## AG1b2 — focused calendar/money extension (same VM-22 chapter and suite)

[Existing chapter](docs/VM-22-TEMPORAL-AND-DOMAIN-TYPES.md#6-отчетен-период-и-парична-стойност--само-новите-domain-contracts) · [Existing shared tests](src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) · [Oracle SQL](../../database/sql-labs/sql/oracle/vm116-domain-types.sql) · [Exercises](EXERCISES-DOMAIN-TYPES.md). Three additional shared tests (six executions across H2/PG, passed in #160); existing methods retained. No new chapter, suite or dependency. Two new domain contracts, historical date/time and converter sources reused.

## AG1b3 — selective specialized JSON/ENUM/ARRAY review (same VM-22/17)

[Existing chapter](docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [Existing PG contract](src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [Oracle19c manual](VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md). Three additional methods (10 total) passed in #161: explicit logical JSON kind/unknown rejection, scalar named enum + typed JDBC enum array, multidimensional SQL shape. Historical encryption, mapper and scalar extraction notes only. No new dependency or lesson.

## AG2a — candidate keys and derived associations (existing VM-10)

[Existing chapter](docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) · [MappingExamples](src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) · [MappingAuditContract](src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [Oracle SQL](../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql). Three new shared H2/PG methods, six executions passed #162. No new lesson/suite/dependency; existing equality, shared PK and lifecycle sources reused.

## AG2b — mapping and version boundaries (existing VM-22/27/25)

[Same-table read model](docs/VM-22-CALCULATED-AND-READ-MODELS.md) · [Versioned soft delete](docs/VM-27-SOFT-DELETE.md) · [Naming and validation](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) · [Existing MappingAuditContract](src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java). Three new shared H2/PG methods (six executions) passed in #163. No new chapter/suite/dependency; Oracle manual-only. Historical XML, fluent style, auditing and encryption are decision notes or links, not duplicate runtime labs.

## AG3a — identifier generation and embeddable inheritance (existing VM-11/28)

[Identifiers](docs/VM-11-IDENTIFIERS.md) · [Inheritance](docs/VM-28-ENTITY-INHERITANCE.md) · [MappingAuditContract](src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [Oracle SQL](../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql). Three additional shared H2/PG methods (17 per engine) passed #164. No new lesson file, test suite or dependency. Composite-key and historical migration material linked as decision notes.

## AG3b — identity import and entity inheritance (existing VM-11/28)

[Identifiers](docs/VM-11-IDENTIFIERS.md) · [UUID/TSID](docs/VM-11-UUID-AND-KEY-STORAGE.md) · [Inheritance](docs/VM-28-ENTITY-INHERITANCE.md) · [Shared test](src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) · [PG-only identity SQL](src/test/java/bg/hristomanov/education/hperf/PostgresMappingAuditIT.java). One added shared method and one PG-only method (18 H2/19 PG; three extra executions) passed #165. No new lesson/suite/dependency. Oracle manual-only; TABLE/TSID/batch sequence/mixed generators are reviewed decision notes, not runtime.

## AH1 — persistence context internals (existing VM-08/09/10)

[Lifecycle](../repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md) · [Flush](../repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md) · [Collection reconciliation](../repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md). Two added mapping methods (20 H2/21 PG) and one association method (9 per engine), six additional executions, CI pending. No new lesson/suite/dependency. Oracle manual-only.

## AH2a — targeted fetch plan and proxy contracts

[VM-12 extended chapter](docs/VM-12-FETCH-NPLUS1.md) · [shared contract](src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) · [Exercises](EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](NOTEBOOKLM-ORM-PERFORMANCE.md). Default EAGER vs loadgraph/fetchgraph, Hibernate 7.0+ ordered multi-ID load (missing IDs and managed identity), explicit proxy initialization and detach boundary. Three additional test methods on H2 and PG17, ten methods per engine passed CI guards in #167. Oracle19c comparison manual-only.

## AH2b — remaining fetching and enhancement

[VM-12 nested graph and collection probes](docs/VM-12-FETCH-NPLUS1.md) · [VM-13 native keyed pagination and guard](docs/VM-13-DTO-PAGINATION.md) · [VM-09 migration](docs/VM-09-BYTECODE-ENHANCEMENT.md) · [VM-29](../../database/sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md) · [VM-18 JDBC fetch size](../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md). Three added shared tests (13 per engine targeted), no new module or dependency. AH2a tests passed CI in #167; AH2b runtime awaits CI. Oracle manual-only.

## AI1a — query semantics and execution controls

[VM-17 SQM/EXISTS/DISTINCT](docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-21 query controls](VM-21-SQL-OBSERVABILITY.md) · [Exercises](EXERCISES-ADVANCED-QUERIES.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-QUERIES.md). Four added shared query methods and one PG17-only timeout method; 13 H2/16 PG methods targeted, CI pending. AH2b passed all four workflows in #168; 13 performance methods per H2/PG engine. Oracle19c manual-only.

## AI1b — native SQL and result mapping

[VM-13 map projections and legacy migration](docs/VM-13-NESTED-PROJECTIONS.md) · [VM-17 latest-state query](docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-23 schema and parameter types](../../database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md) · [VM-18 stream](../../database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md) · [Exercises](EXERCISES-ADVANCED-QUERIES.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-QUERIES.md). AI1a passed both workflows in #169. AI1b adds two shared and two PG17-only methods, 15 H2/20 PG advanced-query methods targeted; CI pending. Oracle19c manual-only.

## AI1c — Criteria and ORM bulk/upsert

[VM-17 Criteria and SQL shape](docs/VM-17-ADVANCED-HQL-JPQL.md) · [VM-14 version-guarded Criteria bulk](docs/VM-14-BULK-OPTIMISTIC-LOCKING.md) · [VM-24 ORM upsert](../../database/sql-labs/docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) · [Exercises](EXERCISES-ADVANCED-QUERIES.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-QUERIES.md). Two shared and two PG17-only methods; CI guards mapping 21 H2/22 PG, performance 14/14, advanced query 15 H2/22 PG. AI1b passed all four workflows in #170. Oracle manual-only.

## AI2a — cache consistency and query layout

[VM-19 cache chapter](docs/VM-19-HIBERNATE-CACHE.md) · [natural ID](docs/VM-19-NATURAL-ID-CACHE.md) · [existing H2/JCache suite](src/test/java/bg/hristomanov/education/hperf/HibernateCacheLabTest.java) · [Exercises](EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](NOTEBOOKLM-ORM-PERFORMANCE.md). Four added methods, ten H2 tests targeted: SHALLOW query reconstruction, DTO external-write staleness and separate eviction, empty result caching, flushed update rollback. No new provider/dependency, production setting, collection/XA/distributed runtime or PG/Oracle cache execution. AI1c passed all three workflows in #171. Oracle manual-only.

## AI2b — locking, identity and version boundaries

[VM-07 lock scope and ownership](docs/VM-07-JPA-LOCK-MODES-AGGREGATES.md) · [versioned detached merge](docs/VM-07-VERSIONLESS-LOCKING-AND-RETRY.md) · [VM-06 isolation](../../database/transaction-labs/docs/VM-06-MVCC-ISOLATION.md) · [Exercises](EXERCISES-ADVANCED-LOCKING.md) · [NotebookLM](NOTEBOOKLM-ADVANCED-LOCKING.md). Three new shared H2/PG tests (six intended executions), 12 H2/13 PG locking methods guarded. AI2a passed both workflows in #172. Oracle manual-only; no new dependencies.

## AI2c — connection and batch boundaries

[VM-05 lease release](docs/VM-05-SPRING-LAZY-CONNECTIONS.md) · [VM-14 session batch and failure diagnostics](docs/VM-14-BATCH-BULK.md) · [VM-21 observability](VM-21-SQL-OBSERVABILITY.md) · [VM-26](../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md) · [Exercises](EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](NOTEBOOKLM-ORM-PERFORMANCE.md). Two new shared and two PG17-only methods; guards PerformanceAudit 15 H2/16 PG, SpringPersistenceAudit 9 H2/10 PG, AdvancedQuery 15 H2/23 PG. AI2b passed all three workflows in #173. No new dependency; Oracle manual-only, new tests await CI.

## AJ1 — bootstrap and schema metadata

[VM-30 bootstrap/driver/dialect](docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) · [VM-25/30 schema actions](docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) · [existing PG17 schema lifecycle suite](src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) · [Exercises](EXERCISES-SCHEMA-LIFECYCLE.md) · [NotebookLM](NOTEBOOKLM-SCHEMA-LIFECYCLE.md). Two new methods (nine total): JPA 3.2 application-managed programmatic bootstrap/commit/rollback, mapping metadata versus actual JDBC metadata and physical drift validation. AI2c passed all three workflows in #174. Oracle manual-only; no new dependency, XML/container runtime or production configuration change. New methods await CI.

## AJ2 — performance regression practices

[VM-21 performance workflow](VM-21-SQL-OBSERVABILITY.md) · [VM-12 declared fetch policy](docs/VM-12-FETCH-NPLUS1.md) · [VM-05/06/15 doWork boundary](docs/VM-05-06-15-TRANSACTION-BOUNDARIES.md) · [VM-14 ROWID/ctid notes](docs/VM-14-DYNAMIC-UPDATE.md) · [Exercises](EXERCISES-ORM-PERFORMANCE.md) · [NotebookLM](NOTEBOOKLM-ORM-PERFORMANCE.md). Two shared methods added (four intended executions), guards 17 H2/18 PG performance methods. Existing query/transaction/plan/pool evidence reused; no commercial optimizer dependency or runtime, no Oracle runtime or benchmark.

## Production vector retrieval extension

[VS-01–10](../../ai/retrieval/vector-search/README.md) — constrained vector/SQL/spatial search, actual PostgreSQL pgvector/PostGIS and Hibernate Vector, lifecycle CAS, authorized retrieval and Phoenix evidence; Oracle 23ai/26ai opt-in, 19c distinctions. Existing material remains canonical for its own contracts.

## Spec-driven delivery extension

[SDD-01–12](../../ai/agentic-development/spec-driven-development/README.md) — durable requirements/UC, executable traceability, actual API/PG and jOOQ generated schema, Hibernate parity, independent acceptance and brownfield governance. Existing material remains canonical for its own contracts. No automatic acceptance or live models.
