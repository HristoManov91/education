# Database engineering — общи принципи, PostgreSQL и Oracle

Това е входът за **търсене по концепция**, независимо от източника на лекцията. Не учим отделен Oracle и PostgreSQL курс: четем основната тема, после сравняваме значимите engine/driver differences на същото място. Базови версии PostgreSQL 17 / Oracle 19c; Java 25, Spring Boot 4.x, Hibernate 7.4 за актуалните лаборатории. При по-нова Oracle версия проверяваме feature availability отделно.

## Намери тема

| Търся | Основен урок | PostgreSQL ↔ Oracle специфика |
| --- | --- | --- |
| ACID, MVCC, isolation, snapshots, dirty/non-repeatable/phantom read, write skew | [VM-06](transaction-labs/docs/VM-06-MVCC-ISOLATION.md) | [Transactions — isolation](transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#isolation) |
| COMMIT, ROLLBACK, savepoint, SQL error, rollback-only, deadlock/retry | [VM-15 Spring](../persistence/repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md), [VM-07 locks](transaction-labs/docs/VM-07-LOCKING.md) | [Transactions — failure](transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure), [Spring propagation](transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#spring) |
| Pessimistic/optimistic lock, NOWAIT, SKIP LOCKED, FK locks, advisory lock | [VM-07](transaction-labs/docs/VM-07-LOCKING.md) | [Transactions — locking](transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#locking), [advanced VM-20](sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#fk) |
| Connections, JDBC, Hikari, acquisition, read-only routing | [VM-05](transaction-labs/docs/VM-05-JDBC-POOL.md), [VM-26](transaction-labs/VM-26-POOL-BACKPRESSURE.md) | [Transactions — resources](transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#resources) |
| NULL, CHAR, VARCHAR2, implicit conversions | [VM-01](sql-labs/docs/VM-01-SQL-SEMANTICS.md) | [SQL fundamentals](sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#semantics) |
| PK/FK/UNIQUE/CHECK, deferrable constraints | [VM-02](sql-labs/docs/VM-02-RELATIONAL-CONSTRAINTS.md) | [SQL constraints](sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#constraints) |
| JOIN, CTE, windows, LATERAL, percentiles, hierarchical queries | [VM-03](sql-labs/docs/VM-03-CTE-WINDOWS.md), [VM-29](sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md) | [Advanced comparison](sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#relational) |
| Index types, actual plans, statistics, HOT, partitioning | [VM-04](sql-labs/docs/VM-04-INDEXES-AND-PLANS.md), [VM-31](sql-labs/docs/VM-31-TABLE-PARTITIONING.md) | [Advanced comparison](sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#indexes) |
| SQL types, JSON, Boolean, DATE/timezone, LOB, ARRAY | [VM-22](../persistence/hibernate-performance/docs/VM-22-ADVANCED-TYPES.md) | [SQL types](sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types) |
| Sequence/identity, Hibernate allocationSize | [VM-11](../persistence/hibernate-performance/docs/VM-11-IDENTIFIERS.md) | [Persistence — IDs](../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#identifiers) |
| DTO, N+1, pagination, QueryDSL, IN lists | [VM-12](../persistence/hibernate-performance/docs/VM-12-FETCH-NPLUS1.md), [VM-13](../persistence/hibernate-performance/docs/VM-13-DTO-PAGINATION.md), [VM-17](../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) | [Persistence — queries](../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#queries) |
| JDBC fetchSize, Oracle prefetch, statements, batching | [VM-18](transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md), [VM-14](../persistence/hibernate-performance/docs/VM-14-BATCH-BULK.md) | [Persistence — JDBC](../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#jdbc) |
| Entity lifecycle, flush/dirty checking, cascade, cache, Hibernate upgrade | [VM-08–10](../persistence/repository-unit-of-work/README.md), [VM-19](../persistence/hibernate-performance/docs/VM-19-HIBERNATE-CACHE.md), [VM-30](../persistence/hibernate-performance/docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) | [Persistence — ORM](../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#orm) |
| Entity equality, HashSet, shared PK, MapsId, association entity | [VM-10 extension](../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) | [DB differences](../persistence/hibernate-performance/docs/VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md#4-postgresql-17--oracle-19c) |
| Dirty columns, DynamicUpdate, optimistic version | [VM-14 extension](../persistence/hibernate-performance/docs/VM-14-DYNAMIC-UPDATE.md) | [DB-specific SQL and storage](../persistence/hibernate-performance/docs/VM-14-DYNAMIC-UPDATE.md#database-specifics-pg17--oracle19c) |
| Natural ID, resolution cache | [VM-19 extension](../persistence/hibernate-performance/docs/VM-19-NATURAL-ID-CACHE.md) | [DB uniqueness and ORM cache](../persistence/hibernate-performance/docs/VM-19-NATURAL-ID-CACHE.md#postgresql-vs-oracle) |
| Soft delete, retained rows, active-only uniqueness | [VM-27 extension](../persistence/hibernate-performance/docs/VM-27-SOFT-DELETE.md) | [PG partial vs Oracle function-based](../persistence/hibernate-performance/docs/VM-27-SOFT-DELETE.md#database-specifics--pg17-and-oracle19c) |
| Formula, Generated, Subselect, Immutable read models | [VM-22 extension](../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md) | [DB-generated values and native expressions](../persistence/hibernate-performance/docs/VM-22-CALCULATED-AND-READ-MODELS.md#postgresql-17--oracle-19c) |
| Native SQL, stored routines, PL/SQL package/REF CURSOR | [VM-23](sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md) | [Persistence — routines](../persistence/hibernate-performance/POSTGRESQL-ORACLE-PERSISTENCE.md#routines) |
| UPSERT/MERGE, Flyway, DDL commits | [VM-24](sql-labs/docs/VM-24-ATOMIC-UPSERT.md), [VM-25](sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md) | [SQL — migrations and upsert](sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#changes) |
| Audit/CDC, replication, Outbox/Inbox, idempotency, Event Sourcing | [VM-27](../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md), [Outbox](../spring/messaging/outbox-inbox/README.md), [Idempotency](../spring/reliability/idempotency/README.md), [Event Sourcing](../spring/architecture/event-sourcing/README.md) | [Distributed persistence](../spring/messaging/POSTGRESQL-ORACLE-DISTRIBUTED-PERSISTENCE.md) |
| DB slow query, wait events, actual plans, Hikari, replication | [VM-21](../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md) | [Advanced diagnostics](sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md#diagnostics) |

## Практически лаборатории

[SQL](sql-labs/README.md) · [Transactions/JDBC](transaction-labs/README.md) · [Hibernate](../persistence/hibernate-performance/README.md) · [Spring JPA](../persistence/repository-unit-of-work/README.md).

- PostgreSQL integration tests: explicit Maven profile, Testcontainers, observed results per CI.
- H2: fast tests for Java/Spring/JPA and generic semantics, NOT Oracle or PostgreSQL-specific runtime evidence.
- Oracle 19c: [SQL manual exercises](sql-labs/sql/oracle/), [transaction manual guide](transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#manual), [advanced examples](sql-labs/docs/VM-20-ADVANCED-POSTGRESQL-ORACLE.md). No Oracle runtime execution is claimed unless separate evidence is recorded.

[Учебна карта DB-01–16](../docs/learning/ROADMAP.md) · [Vlad source catalog](../docs/sources/vlad-mihalcea/README.md) · [общ учебен стандарт](../docs/LEARNING-MODULE-TEMPLATE.md). Този индекс е navigation layer; детайлът остава в canonical topic chapters.
