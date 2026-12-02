# VM-30 — Hibernate upgrades, internal SPI и vendor-specific portability

### Бърза справка: PostgreSQL и Oracle

Hibernate upgrade не е доказан само от version assertion или H2 Oracle mode. OracleDialect/driver compatibility, actual generated SQL (sequences, pagination, locks, types), migration validation, JDBC error handling и DB-specific regression suite трябва да се проверят отделно от PostgreSQL. Pin/review exact driver + database versions, не hardcode стар dialect без причина.

[Подробно сравнение, примери и доказателства](../POSTGRESQL-ORACLE-PERSISTENCE.md#orm) · [Индекс по DB теми](../../../database/README.md). Oracle runtime: manual-only, освен ако изрично е посочено реално изпълнение.

## Production incident

Екипът upgrade-ва Hibernate минорна/major версия заради нови оптимизации, без да тества query shape, JSON types, dialect detection, collection pagination и Envers. Локалният H2 suite е зелен, но PostgreSQL или Oracle плановете и mappings се различават.

Няма безопасен „само увеличи version“ подход при ORM upgrade. Изискваме **baseline, compatibility contract и real vendor tests**.

## Mental model

```text
Baseline Java/Spring/Jakarta/Hibernate versions
  → compile against supported public API
  → H2/JPA semantics and mapping regression tests
  → PostgreSQL 17 integration + EXPLAIN + query-count checks
  → manual Oracle 19c smoke/plan for Oracle-specific SQL
  → staged rollout with database/resource metrics
```

## Доказателство и README → код

- [HibernateUpgradeGuardTest.java](../src/test/java/bg/hristomanov/education/hperf/HibernateUpgradeGuardTest.java) проверява наличната major version 7 и че локалният test dialect е **H2**, не PostgreSQL/Oracle. Тестът умишлено ще сигнализира за неизследван upgrade към major 8.
- [PostgresHibernateDialectIT.java](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernateDialectIT.java) със ServiceConnection проверява, че реалната DB e PostgreSQL 17, а избраният Hibernate dialect е PostgreSQLDialect.
- [VM-22 JSON mapping и Postgres IT](VM-22-ADVANCED-TYPES.md), [VM-13 bounded fetch/pagination](VM-13-DTO-PAGINATION.md), [VM-27 Envers revisions](VM-27-AUDITING-CDC.md) и [VM-20 Oracle vs PostgreSQL](../../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md) са отделни regression checkpoints.

**Внимание:** `SessionFactoryImplementor` е Hibernate SPI (internal API), не обещание за source compatibility при major upgrade. Използван е **само в тестовете**, за да проверим dialect contract. Production кодът трябва да предпочита standard JPA/Hibernate public APIs.

## Bad → Good

**Bad:** `hibernate.hbm2ddl.auto=update` в production, без versioned миграции; suppress warning за in-memory pagination; нов Hibernate с празни интеграционни тестове.

**Good:** фиксирай и провери dependency tree, compiler bytecode и Jakarta version; пусни всички SQL/JPA tests, включително targeted PostgreSQL профил. Сравни SQL count, INSERT batching, fetch plans, dialect-specific JSON и temporal mapping. Спри rollout при невалидни инварианти, дори всички unit tests да са зелени.

## Decision contract

| Въпрос | Отговор |
|---|---|
| Проблем | ORM/dialect regression при library и database upgrades |
| Кога | Всеки Hibernate, Spring Data, JDBC driver, DB version upgrade |
| Кога НЕ | Не добавяй dependency или Hibernate extension без измерима нужда |
| Печалба | Коректност и контролирана миграция |
| Загуба | Повече CI, версия-специфични tests, multi-vendor support cost |
| По-проста алтернатива | Остани на поддържана baseline версия до планиран upgrade window |
| Доказателство | [Hibernate version test](../src/test/java/bg/hristomanov/education/hperf/HibernateUpgradeGuardTest.java) + [Postgres dialect IT](../src/test/java/bg/hristomanov/education/hperf/PostgresHibernateDialectIT.java) |

## Граници

Тези тестове доказват използваната версия и dialect. **Не доказват** Oracle compatibility, пълна API/ABI migration readiness или че всяка Hibernate internal оптимизация е идентична. Всяка актуализация изисква изпълнение на функционални, performance и schema tests, реална PostgreSQL и отделен Oracle test environment при нужда.

`mvn -pl persistence/hibernate-performance test`

`mvn -pl persistence/hibernate-performance -Ppostgres-integration verify`

## Оригинални източници

- [Vlad — Hibernate tutorials](https://vladmihalcea.com/tutorials/hibernate/)
- [Hibernate ORM migration guides](https://docs.hibernate.org/orm/7.4/migration-guide/migration-guide.html)
- [Spring Boot dependency management](https://docs.spring.io/spring-boot/reference/using/build-systems.html)
- [Jakarta Persistence 3.2 specification](https://jakarta.ee/specifications/persistence/3.2/)

## Spring Framework migration and configuration regression
[Spring Configuration & DI](../../../spring/boot4/06-CONFIGURATION-AND-DI.md) maps historical Boot3/Hibernate6 advice to current Boot4/Framework7, typed config and bean identity contracts, driver-specific properties and existing database regression gates.

## Real migration and mapping validation gate

[VM-25/30 Schema Lifecycle](VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md) tests actual PG17 Flyway migration and Hibernate mapping validation, including missing/wrong-type columns and an unmapped business CHECK counterexample. Jakarta Persistence 3.2 SchemaManager and Hibernate 7.4 configurable index/unique-key validation are discussed; no complete-schema or Oracle runtime guarantee.

## AJ1 — Bootstrap contracts and mapping metadata (Jakarta Persistence 3.2)

### Choosing the persistence-unit bootstrap

A persistence unit defines the managed types, provider, transaction strategy, data source, mapping resources and configuration properties. Its EntityManagerFactory is normally long-lived; entity managers are bounded units of work and are not generally shared across threads. Distinguish application-managed Java SE bootstrap from a container-managed persistence unit. No framework automatically makes two independently obtained connections part of one atomic local transaction.

| Bootstrap | Appropriate use | Boundary |
| --- | --- | --- |
| META-INF/persistence.xml | Named persistence units, explicit XML configuration | Use the correct Jakarta schema/version and list managed classes explicitly when portability/isolation matters |
| Spring Boot / LocalContainerEntityManagerFactoryBean | Framework-owned data sources, lifecycle and transaction integration | Check effective configuration and managed-type scope; do not build a parallel factory by accident |
| PersistenceConfiguration (JPA 3.2+) | Standalone, application-managed unit without XML | Does not configure a container-managed unit |
| Hibernate Configuration / MetadataSources | Deliberately provider-specific bootstrap and metadata diagnostics | Version-dependent ORM APIs; keep internal SPI out of domain logic |

Historical [persistence.xml guide](https://vladmihalcea.com/jpa-persistence-xml/) uses JPA 2.2 XML and javax properties. Jakarta Persistence 3.0 changes the namespace and property prefix, while 3.2 introduces its own XSD. A named XML unit may specify provider, RESOURCE_LOCAL/JTA, class entries, exclude-unlisted-classes, mapping-file, shared-cache-mode and validation-mode. In Java SE enumerate managed classes for portable discovery. SharedCacheMode is unit-level eligibility, not the per-query cache setting or per-operation cache.storeMode. ValidationMode.CALLBACK requires an available Bean Validation provider; NONE disables automatic lifecycle validation, not DB constraints. Do not copy the original cache storeMode example as a SharedCacheMode setting.

Illustrative 3.2 XML (no credentials in source control; supply trusted runtime data source/properties):

```xml
<persistence xmlns="https://jakarta.ee/xml/ns/persistence"
             xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
             xsi:schemaLocation="https://jakarta.ee/xml/ns/persistence
               https://jakarta.ee/xml/ns/persistence/persistence_3_2.xsd"
             version="3.2">
  <persistence-unit name="document-unit" transaction-type="RESOURCE_LOCAL">
    <provider>org.hibernate.jpa.HibernatePersistenceProvider</provider>
    <class>example.Document</class>
    <exclude-unlisted-classes>true</exclude-unlisted-classes>
    <shared-cache-mode>NONE</shared-cache-mode>
    <properties>
      <property name="jakarta.persistence.schema-generation.database.action" value="validate"/>
    </properties>
  </persistence-unit>
</persistence>
```

[2015 native bootstrap](https://vladmihalcea.com/how-to-bootstrap-hibernate-without-the-persistence-xml-file/) and [2017 programmatic JPA bootstrap](https://vladmihalcea.com/how-to-bootstrap-jpa-programmatically-without-the-persistence-xml-configuration-file/) explain historical builder/container SPI and isolated test mappings. Current Jakarta Persistence 3.2 provides PersistenceConfiguration without implementing PersistenceUnitInfo yourself. This does not replace the Spring/container lifecycle or require all settings to become provider independent.

```java
var configuration = new PersistenceConfiguration("document-unit")
    .transactionType(PersistenceUnitTransactionType.RESOURCE_LOCAL)
    .managedClass(Document.class)
    .property("jakarta.persistence.jdbc.url", url)
    .property("jakarta.persistence.jdbc.user", user)
    .property("jakarta.persistence.jdbc.password", password)
    .property("jakarta.persistence.schema-generation.database.action", "validate");
try (var emf = configuration.createEntityManagerFactory()) {
    emf.runInTransaction(em -> em.persist(document));
}
```

The new [real PG17 schema lifecycle test](../src/test/java/bg/hristomanov/education/schemalifecycle/PostgresSchemaLifecycleIT.java) uses the existing migrated document fixture, explicitly registers only NewDocument as an application entity (the existing Blaze integration contributes a synthetic ValuesEntity, explicitly allowlisted in the metamodel assertion; all other unexpected types still fail), verifies the detected PostgreSQL dialect, commits one row and rolls back a flushed second row after a deliberately thrown exception. It checks the committed state and migration history after closing the factory. The JPA 3.2 runInTransaction/callInTransaction helpers manage resource-local transaction and persistence context lifecycle in this isolated unit; they are not Spring @Transactional, a JTA coordinator or an automatic retry. XML, JTA, alternate providers and Oracle are not executed in this new test.

### JDBC driver coordinates, URL and dialect selection

[Driver URL article](https://vladmihalcea.com/jdbc-driver-connection-url-strings/) (direct retrieval retry unavailable; indexed original sections reviewed) and [driver Maven dependency article](https://vladmihalcea.com/jdbc-driver-maven-dependency/) are references, not a version-lock list. Do not copy demonstration credentials. Example target strings use fictitious hosts:

| | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| JDBC URL | jdbc:postgresql://db.example.invalid:5432/appdb | jdbc:oracle:thin:@//db.example.invalid:1521/appservice |
| Driver coordinate | org.postgresql:postgresql | com.oracle.database.jdbc:ojdbc17 (verify exact supported driver/JDK/server combination) |
| Target meaning | Database, then explicit schema/search_path | Service (often PDB service), then user/owner/current schema |
| ORM dialect | PostgreSQLDialect | OracleDialect |

Use BOM-managed or deliberately reviewed compatible driver versions. Oracle server version does not by itself determine driver/JDK compatibility; verify the exact driver release and patch, especially with Java 25. SID and service name are not interchangeable. Never infer service, owner, or grants from an arbitrary JDBC URL. Verify actual database product/version, current database/schema or Oracle service/owner, TLS configuration and runtime privileges; keep secrets external. No new dependency or Oracle connection is added.

Since Hibernate 6, built-in dialect selection is normally automatic from JDBC metadata, with server-version-aware capabilities; explicit versioned dialect classes from older examples should not be copied. [Dialect article](https://vladmihalcea.com/hibernate-dialect/) and [Hibernate 7 guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) explain the mechanism. If startup metadata access is deliberately disabled (hibernate.boot.allow_jdbc_metadata_access=false), explicitly configure the actual DB product and version using jakarta.persistence.database-product-name/major-version/minor-version, or a supported custom dialect as appropriate; this is not evidence that the actual database matches the declared metadata. Existing H2 and PG dialect guards and the new PG bootstrap verify detected dialect, not every SQL capability. Do not point OracleDialect at H2 and claim Oracle support.

### Mapping model versus database metadata

The [Hibernate 5 metadata article](https://vladmihalcea.com/how-to-get-access-to-database-table-metadata-with-hibernate-5/) (direct retrieval unavailable in AJ1; selected original Hibernate 5 Integrator sections directly rechecked in AJ4) and [entity-table bindings article](https://vladmihalcea.com/how-to-get-the-entity-mapping-to-database-table-binding-metadata-from-hibernate/) inspect Hibernate's built mapping model, not the live database catalog. In native bootstrap MetadataSources.buildMetadata() exposes the model without capturing a global Integrator singleton. Use the actual 7.4 boot/model APIs, not old iterator or internal builder signatures. JPA Metamodel describes managed Java attributes; it is not a physical table/column dictionary. JDBC DatabaseMetaData and vendor catalog queries describe live objects subject to privileges and naming/driver rules.

The second new PG test constructs Metadata for the migrated NewDocument model, checks the table and mapped status column, independently reads JDBC DatabaseMetaData.getColumns, deliberately drops status in the disposable test schema, verifies that mapping metadata still declares status while the live JDBC column is absent, and requires Hibernate validate to fail. The registry is explicitly destroyed. This is diagnostic test code, not a generic entity-to-table mapper: formulas, secondary tables, inheritance, join tables, naming/quoting, multi-column mappings and computed attributes need separate handling. Property.getColumns() can reject formula mappings; inspect selectables when appropriate. A metadata snapshot is not a migration, schema validation or database authorization.

Oracle19c manual repeat uses an authorized disposable owner, uppercase unquoted metadata identifiers where required by Oracle JDBC, and pre-created versioned DDL; verify product/version, service/owner and actual live columns. Oracle DDL has implicit commit boundaries; do not use destructive drift experiments in a shared schema. No Oracle driver/runtime claim.

Sources: [JPA 3.2 PersistenceConfiguration](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/PersistenceConfiguration.html), [JPA XML schemas](https://jakarta.ee/xml/ns/persistence/), [JPA 3.2 spec](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html), [Hibernate Metadata](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/boot/Metadata.html), [Property](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/mapping/Property.html), [pgJDBC URLs](https://jdbc.postgresql.org/documentation/use/), [Oracle19c URL/service syntax](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/data-sources-and-URLs.html). See [schema lifecycle](VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md). Both new PG tests await CI.

## AJ4 — quoted identifiers and boot metadata recheck

[Escaping reserved identifiers (2019)](https://vladmihalcea.com/escape-sql-reserved-keywords-jpa-hibernate/) directly reviewed. Prefer nonreserved, consistent names when schema is under our control. Legacy quoted mixed-case identifiers require exact case and migration/mapping agreement; PG folds unquoted names to lower case while Oracle folds to upper case. Explicit quoting is narrower than global quoting; a global switch can change generated DDL/column definitions and break existing schema. Check the physical catalog and actual migration on both engines; existing [MappingAuditContract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) verifies quoted naming preservation, not every reserved word or global quoting setting. Reopened Hibernate 5 Integrator article concerns bootstrap mapping metadata, not JDBC database metadata; earlier 7.4 boot/validation contract is the current alternative. JDBC URL article remains partial, but retrieved indexed PG/Oracle examples emphasize checking service name vs SID rather than copying old URLs. Oracle manual-only.

## Final access note — JDBC URLs and vendor specialization

The original [JDBC URL article](https://vladmihalcea.com/jdbc-driver-connection-url-strings/) and [portability by specialization](https://vladmihalcea.com/database-specific-hibernate-features-portability/) were retrieved via indexed substantive original sections; direct reader open still fails. Use the existing PG17 and Oracle19c versioned JDBC references above; historical driver/dialect classes and example credentials are not deployment instructions. Prefer a single portable implementation when it satisfies semantics and measured cost; separate implementations behind one domain interface only when actual engine behavior or performance requires it. Test each supported engine independently. No extra DB adapter or driver added.
