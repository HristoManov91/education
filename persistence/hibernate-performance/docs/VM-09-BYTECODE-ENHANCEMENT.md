# VM-09 — Hibernate bytecode enhancement: lazy attributes и inline dirty tracking (P1)

> Java 25 / Hibernate 7.4 (version managed by Spring Boot). [VM-09 dirty checking](../../repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md) · [VM-12 fetch](VM-12-FETCH-NPLUS1.md) · [Database index](../../../database/README.md).

## Production case
Document listing loads title, large body and private notes even though the UI only needs title. @Basic(fetch=LAZY) alone is a JPA hint and without instrumentation the provider may fetch the whole row. Separately, a large persistence context can spend time comparing snapshots during flush. Do not equate annotation, proxy, enhancement and query projection.

```mermaid
flowchart TD
  B["javac: ordinary entity.class"] --> E["Hibernate Maven enhance goal"]
  E --> I["Enhanced class: attribute interception + dirty tracking"]
  I --> F["find: load non-lazy attributes"]
  F --> G["body getter: load lazy group on demand"]
  I --> T["setter: track changed attributes"]
  T --> U["flush: normal DML / version checks"]
```

[EnhancedDocument](../src/main/java/bg/hristomanov/education/ormaudit/EnhancedDocument.java) has two `@Basic(fetch=LAZY)` fields in different `@LazyGroup` groups and @Version. [PlainDocument](../src/main/java/bg/hristomanov/education/ormaudit/PerformanceExamples.java) has equivalent mappings but is not enhanced. Build-time enhancer rewrites access within the class to let Hibernate intercept read/write. Unlike a lazy association proxy, this can defer a basic column within an already instantiated entity. In-place mutation of mutable values is more subtle than replacing a String field; don't assume all mutation patterns are tracked without tests. Snapshot/state can still be necessary; enhancement does not eliminate the persistence context, versioning, flush, transactions or memory pressure.

## Current Maven integration (not the Hibernate 5/6 plugin)

```xml
<plugin>
  <groupId>org.hibernate.orm</groupId>
  <artifactId>hibernate-maven-plugin</artifactId>
  <version>${hibernate.version}</version>
  <executions>
    <execution>
      <phase>process-classes</phase>
      <goals><goal>enhance</goal></goals>
    </execution>
  </executions>
</plugin>
```

This is the generic shape for an application deliberately enhancing its entity model. Our actual [pom.xml](../pom.xml) additionally uses fileSets with the default classes root and exact EnhancedDocument.class include: other lessons and PlainDocument stay unchanged. Use a clean build for baseline/changed configurations. Hibernate 7.0 replaced org.hibernate.orm.tooling:hibernate-enhance-maven-plugin; 7.1.5+ defaults lazy initialization and dirty tracking on. Don't copy deprecated flags or association-management examples blindly; maintain both sides of associations explicitly. Runtime/compiler/plugin versions must agree. IDE compiler alone may skip Maven process-classes. The tests fail if enhancement silently did not happen.

## Decision contract

| Approach | Use when | Avoid / cost |
| --- | --- | --- |
| DTO projection | read only screen/report with known fields | entity mutation required; explicit mapping |
| Split cold columns into child table | distinct lifecycle/access and measured storage benefit | extra joins/schema complexity |
| Basic lazy groups + enhancement | entities needed, large seldom-read attributes | touching every body in loop creates secondary SELECT N+1; build/serialization complexity |
| Inline dirty tracking | measured ORM flush overhead with many managed fields | tiny bounded persistence contexts may not benefit; mutable state still needs testing |

Prefer DTO for a read-only screen, bounded persistence context and explicit fetch plans. Lazy attributes accessed outside owning session may fail; do not turn OSIV on just to hide the failure. No CPU/heap improvement numbers from a tiny correctness fixture.

## PostgreSQL 17 ↔ Oracle 19c
Enhancement is ORM bytecode behavior, not a database feature. PG text/bytea and TOAST, Oracle VARCHAR2/CLOB/BLOB and LOB locator/prefetch differ; our bounded strings are not a real LOB benchmark. Column excluded from SELECT is a concrete benefit in requested columns, not proof of disk/network savings. Oracle generated SQL, bind and LOB stream lifetime, session state and long consistent read/undo pressure need actual driver tests. Both support version predicates. [Types and LOB comparison](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#types) · [JDBC fetching](../POSTGRESQL-ORACLE-PERSISTENCE.md#jdbc). Oracle runtime manual-only.

## Evidence
[Shared tests](../src/test/java/bg/hristomanov/education/hperf/PerformanceAuditContract.java) enhancementDefersBasicAttributesAndSeparatesLazyGroups asserts bytecode marker (internal SPI only in test), plain SELECT includes both columns, enhanced SELECT excludes them, body and notes each use their own secondary SELECT, repeat access no SQL. enhancedDirtyTrackingPersistsChangesWithoutLoadingUnchangedLazyGroups verifies tracked title, actual UPDATE, version and persisted unchanged values. Intended on H2 and PG17; Oracle not executed. For Oracle use same isolated model in disposable schema with reviewed DDL/real driver and inspect SQL, actual bytes/LOB API separately.

Sources: [Vlad basic lazy attributes, 2016](https://vladmihalcea.com/the-best-way-to-lazy-load-entity-attributes-using-jpa-and-hibernate/), [Enhance plugin](https://vladmihalcea.com/maven-gradle-hibernate-enhance-plugin/), [dirty checking](https://vladmihalcea.com/how-to-enable-bytecode-enhancement-dirty-checking-in-hibernate/). Historical examples adapted with [Hibernate 7.0 migration](https://docs.hibernate.org/orm/7.0/migration-guide/), [7.1 migration](https://docs.hibernate.org/orm/7.1/migration-guide/), [7.4 guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [7.4.5 plugin source](https://github.com/hibernate/hibernate-orm/blob/7.4.5/tooling/hibernate-maven-plugin/src/main/java/org/hibernate/orm/tooling/maven/HibernateEnhancerMojo.java).

## Runtime load-time weaving is a different proof boundary
[Spring Configuration & DI](../../../spring/boot4/06-CONFIGURATION-AND-DI.md) reviews the original LTW article, agent/classloader/provider requirements and manual experiment plan. Current build-time enhancement tests remain evidence only for build-time enhancement, not runtime weaving or AspectJ advice. Oracle manual-only.

## AH2b — исторически annotations и enhancement migration

[Hibernate LazyToOne](https://vladmihalcea.com/hibernate-lazytoone-annotation/) разглежда старата NO_PROXY стратегия за inverse OneToOne. Hibernate 7.0 премахва @LazyToOne и @LazyCollection; не пренасяй старите annotations или enableLazyInitialization flags без проверка. LAZY на inverse optional one-to-one не е универсална SQL гаранция — ORM трябва да знае дали има child. Сравни shared PK/MapsId, unidirectional child-to-parent, enhancement и explicit query plan; виж [VM-10](VM-10-ENTITY-IDENTITY-AND-ASSOCIATIONS.md). Тук няма нов inverse one-to-one enhancement runtime test.

[Hibernate 4.3 dirty tracking](https://vladmihalcea.com/hibernate-4-bytecode-enhancement/) описва исторически Ant/Javassist instrumentation и незавършена dirty-tracking интеграция; direct content retry HTTP429, indexed substantive text inspected, PARTIAL_SOURCE retained. Не добавяме Ant tasks, Javassist dependency или стар plugin. Актуалните два enhancement теста и Maven integration по-горе остават доказателството. [7.0 migration](https://docs.hibernate.org/orm/7.0/migration-guide/) · [current Hibernate utility semantics](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/Hibernate.html). PG/Oracle runtime distinction unchanged.
