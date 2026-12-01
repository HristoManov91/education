# VM-10/14/27 — Association lifecycle: synchronize, delete, flush and observe

> Java 25 · Hibernate 7.4 / existing Spring Boot 4.1.1 module. Eight new shared ORM tests on H2 and real PostgreSQL17 (16 intended executions; CI pending). Hibernate listener SPI is scoped to the teaching SessionFactory, not installed on the application's Spring repositories. Oracle19c manual-only. No MySQL runtime, new dependencies or benchmark.

[VM-10 foundations](../../repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md) · [Identity and associations](VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md) · [Batching](VM-14-BATCH-BULK.md) · [Entity callbacks and audit](VM-27-ENTITY-LISTENERS-AUDITING.md).

## 1. Production case — deleting an aggregate without loading a giant object graph

A document owns revisions/comments and their votes. The write model may intentionally map only child → parent to avoid a giant parent collection. A delete must honor foreign keys, business ownership, concurrent edits, audit and transaction boundaries. The inverse collection of an already loaded bidirectional parent can also become stale if a child is persisted independently. The Java object graph, database foreign keys and ORM lifecycle are different contracts.

## 2. Bidirectional sync: do not confuse owning side and lifecycle ownership

For a bidirectional @OneToMany(mappedBy="parent") / @ManyToOne, the child writes the FK. Parent add/remove helpers maintain the in-memory invariant: add the child and set its owning reference; remove it from the collection and clear the reference. For orphanRemoval=true, a managed collection removal schedules deletion of a privately owned child. Do not move an orphan to another owner and assume portable ordering. Prevent duplicate attachment, reject reparenting unless the domain supports it, maintain both sides of one-to-one replacement too (including the old counterpart). With shared many-to-many targets, remove the link from both collections rather than cascade REMOVE to the shared entity. Use stable equality for collection operations.

Two different paths are useful:

- Existing parent and initialized collection: call the domain helper, because the application already observes that collection.
- Known valid parent ID, parent not needed in this unit of work: obtain a reference, persist a new child with that FK, avoid unnecessarily initializing the parent or its collection. A reference is not proof of existence, tenant ownership or permissions. Resolve those prerequisites explicitly.

The shared fixture tests both paths. It deliberately inserts a child using only the owning side while the parent collection is already initialized, shows that the Java list remains stale, then reads a new context and observes the persisted child. The helper adds/removes and orphanRemoval changes the actual rows. Another test uses getReference and inspects executed SQL to check that this particular child insertion does not select the parent. Do not generalize to every mapping or proxy configuration.

## 3. Delete mechanisms — choose based on required semantics

| Mechanism | Use when | What it does not guarantee |
| --- | --- | --- |
| CascadeType.REMOVE / orphanRemoval | Small, privately owned mapped aggregate | Cheap delete of arbitrary huge graphs; DB-wide audit |
| Explicit service-level entity removal | Need optimistic version checks, callbacks and explicit domain policy | Automatic cleanup for unmanaged/native/bulk writers |
| Explicit bulk DELETE (JPQL/HQL/SQL) | Bounded set of records intentionally removed without per-entity behavior | Synchronization of loaded entities, per-row version checks, ORM cascades or callbacks |
| Foreign key ON DELETE CASCADE | Referential action must work for all SQL writers | Child ORM callbacks/optimistic version checks or automatic cache eviction |
| Hibernate DeleteEventListener | Specific provider-level lifecycle policy, independently justified | Portability, bulk/native coverage, authorization or safe concurrency by itself |

The unidirectional fixture has Root ← Child ← Vote with restrictive FKs, and no inverse collection on Root. A parent-only bulk DELETE is rejected. Explicit bulk deletes must remove deepest descendants first in a transaction:

~~~sql
DELETE FROM edu_aa_vote WHERE child_id IN
  (SELECT id FROM edu_aa_child WHERE root_id = :root);
DELETE FROM edu_aa_child WHERE root_id = :root;
DELETE FROM edu_aa_root WHERE id = :root;
~~~

These are set-based mutations, not JDBC batching of per-entity DELETEs. No ORM lifecycle events are emitted for these bulk queries in the test. An already-loaded child stays managed and stale until clear/eviction and a fresh read. Flush pending intended changes before mutation, use a fresh bounded persistence context where possible, clear it afterward, and consider second-level/cache invalidation. Do not clear unflushed work accidentally. In Spring Data, derived deleteBy… can load entities and remove them individually; a declared @Modifying @Query("delete …") performs bulk mutation. @Modifying does not replace transaction configuration; flushAutomatically/clearAutomatically are deliberate options, not universal defaults. The new tests use actual Hibernate mutation queries; they do not execute a new Spring Data bulk proxy. See [repository transaction boundaries](VM-16-REPOSITORY-DESIGN.md).

## 4. Provider-level delete event — a narrow demonstration

~~~mermaid
flowchart TD
 A["Explicit remove of loaded Root in transaction"] --> B["Scoped DELETE listener"]
 B --> C["Load bounded Vote and Child rows"]
 C --> D["Schedule Vote then Child removal"]
 D --> E["Default Hibernate DELETE listener schedules Root"]
 E --> F["Flush: versioned DELETEs"]
 F --> G["POST_DELETE notifications"]
 G --> H{"Commit succeeds?"}
 H -->|Yes| I["Rows removed"]
 H -->|No| J["Rollback restores rows; notifications were not commit"]
~~~

[AssociationLifecycleContract](../src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java) prepends a small DeleteEventListener to an isolated Hibernate SessionFactory and preserves default listeners. It only handles the explicitly loaded teaching root, gathers affected children before scheduling removals and ignores recursive child events. A separate POST_DELETE listener records event order for the test. It is not a portable JPA @PreRemove callback: portable callbacks should not execute EntityManager queries or manipulate related entities. Do not perform new queries during flush, publish irreversible messages from this hook, replace Hibernate's default listener list, or register the example globally. The SPI and its integration points can change across Hibernate releases. Use explicit service coordination unless the cross-cutting invariant and provider-specific costs justify a listener. The fixture has globally unique IDs and one child/vote per root; no claim of general proxy/cascade/re-entrant/large-graph safety, tenant authorization or concurrent insertion handling.

Entity removal of versioned rows checks the ID and version at flush. In a separate negative scenario transaction A holds an old child version, transaction B changes and commits the child, then A attempts the listener-driven removal. The stale version rejects the deletion; the entire unit is rolled back, including earlier descendant work. Compare bulk/native delete, which does not automatically use that version predicate. A set-based delete can explicitly check version/affected-row counts where appropriate, but that is a different contract. Root locking alone is not protection against all child writes unless writers follow a proven aggregate protocol. For concurrent creation/deletion design FK constraints, lock order, ownership/tenant predicates and retries together.

POST_DELETE means execution of an ORM removal event, not successful transaction commit. The tests observe notifications after flush and then rollback; a fresh context still finds every row. Use [transactional outbox](../../../spring/messaging/outbox-inbox/README.md) for committed external events and DB-level audit/CDC for SQL writers, with their own delivery/retention guarantees. Do not treat in-memory event lists as an audit log.

## 5. DB cascade, cache and actual database behavior

A separate fixture uses Hibernate @OnDelete(CASCADE) on the FK mapping, with generated disposable DDL. A bulk parent delete cascades in the database; a loaded child remains stale in the persistence context and no child ORM delete event fires. Clear and re-read to verify actual absence. In production express FK rules in reviewed versioned migrations and verify catalog state. @OnDelete is not the same as CascadeType.REMOVE; their combination can change how Hibernate marks loaded entities and handles L2 cache. This fixture disables L2 and does not prove cache invalidation for other mappings. If auditing is mandatory, verify whether your chosen cascade path is observed by the particular database trigger/CDC and audit configuration. Do not assume JPA/Envers listeners see every physical deletion.

## 6. MySQL IDENTITY article and modern StatelessSession

The 2023 MySQL article addresses a real mismatch: ordinary Hibernate stateful IDENTITY insertion requires the database-generated ID and does not benefit from normal automatic entity INSERT batching in the same way as sequence/assigned IDs. Its custom generator, second mapping and internal flush/session integration are historical examples, not a recipe to copy into Hibernate 7.4. MySQL does not provide sequence objects equivalent to PG/Oracle; MariaDB differs. PostgreSQL17 and Oracle19c support sequences; where the model and migration permit, sequence allocation and stateful batching are simpler alternatives. Existing [VM-14](VM-14-BATCH-BULK.md) checks actual stateful JDBC batch events, not just prepared-statement counts.

Hibernate 7 exposes StatelessSession.insertMultiple(List), updateMultiple and deleteMultiple. StatelessSession has no stateful first-level cache, dirty checking, or ORM cascade on its basic operations. It can use L2 by default in Hibernate 7; some lifecycle callbacks can still execute. Do not assume "stateless" means no events or no transaction. The global hibernate.jdbc.batch_size setting alone does not configure stateless batching; prefer explicit multiple-operation API or documented per-session configuration. Own transaction and connection lifecycle; roll back on failure, do not assume stateless exceptions mark rollback-only. New shared test inserts assigned-ID rows with insertMultiple, changes a Java field without explicit update, commits and verifies the original value, then checks rollback of a separate insertMultiple transaction. It tests API semantics, not network batches, generated-key behavior or the historical MySQL workaround. No MySQL container or custom internal generator introduced.

## 7. PostgreSQL17 / Oracle19c differences

| Concern | PostgreSQL17 | Oracle19c |
| --- | --- | --- |
| FK restrict / delete cascade | NO ACTION/RESTRICT and ON DELETE CASCADE; SET NULL and other supported actions | Default restrictive FK; ON DELETE CASCADE / SET NULL; no general ON UPDATE CASCADE |
| Constraint failure | SQLSTATE 23503; explicit transaction normally aborted until rollback/savepoint | ORA-02292 for dependent rows on parent delete; normally statement rollback, not automatic whole transaction rollback |
| Indexing child FK | No automatic child FK index | No automatic child FK index; unindexed FK can cause locking/contention when parent keys change/delete |
| ID allocation | SEQUENCE/IDENTITY; pgJDBC generated keys and reWriteBatchedInserts driver-specific | SEQUENCE/IDENTITY; ojdbc standard JDBC batching; old Oracle proprietary update batching is no-op since 12.2 |
| Versioned delete | Affected-row check on actual version predicate; verify driver batch counts if batching | Same ORM policy; validate actual NUMBER binds and returned update counts; do not infer PG error codes |
| DDL | Many DDL operations transactional | DDL implicit commits; migration setup separate from rollback test |

See [Oracle19c manual exercises](../VM-10-ORACLE-DELETE-EXERCISES.md), [DB integrity](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) and [transaction errors](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md). Use appropriate FK indexes and bounded deletion jobs; assess lock duration, WAL/undo/redo, cascade fanout, recovery, audit, retention and maintenance. Neither tiny test rows nor one SQL statement establish a performance improvement.

## 8. Evidence and exercise

[Eight shared contracts](../src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleContract.java) with [H2](../src/test/java/bg/hristomanov/education/associationlifecycle/AssociationLifecycleTest.java) and [real PG17](../src/test/java/bg/hristomanov/education/associationlifecycle/PostgresAssociationLifecycleIT.java), intended 16 executions, guarded by the existing CI workflow. They verify reference insert, sync helpers/orphan removal, FK failure, bulk deletion/stale state, event-driven commit and rollback, stale child version, database cascade and stateless insert semantics. CI pending. Oracle SQL exercise is separate and not executed; no new Spring AOP, MySQL, cross-process, L2, listener-generalization or performance claim.

~~~bash
mvn -pl persistence/hibernate-performance -Dtest=AssociationLifecycleTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresAssociationLifecycleIT verify
~~~

[Exercises](../EXERCISES-ASSOCIATION-LIFECYCLE.md) · [NotebookLM](../NOTEBOOKLM-ASSOCIATION-LIFECYCLE.md).

## Original sources (direct sections reviewed 2026-12-01)

- [The best way to use JPA bidirectional sync methods (2023-08-16)](https://vladmihalcea.com/jpa-bidirectional-sync-methods/)
- [How to batch INSERT statements with MySQL and Hibernate (2023-10-18)](https://vladmihalcea.com/batch-insert-mysql-hibernate/)
- [How to cascade DELETE unidirectional associations with Spring Data JPA (2023-10-26)](https://vladmihalcea.com/cascade-delete-unidirectional-associations-spring/)
- [How to cascade DELETE with Spring and Hibernate events (2023-11-15)](https://vladmihalcea.com/cascade-delete-hibernate-events/)
- [Jakarta Persistence 3.2, relationships/callbacks/bulk DML](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2), [Hibernate 7.4 DeleteEventListener](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/event/spi/DeleteEventListener.html), [EventListenerRegistry](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/event/service/spi/EventListenerRegistry.html), [PostDeleteEventListener](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/event/spi/PostDeleteEventListener.html), [OnDelete](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/OnDelete.html), [StatelessSession](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/StatelessSession.html), [Spring Data query methods](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html), [PG17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html), [Oracle19c integrity](https://docs.oracle.com/en/database/oracle/oracle-database/19/adfns/data-integrity.html), [Oracle19c standard JDBC batching](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/performance-extensions.html).
