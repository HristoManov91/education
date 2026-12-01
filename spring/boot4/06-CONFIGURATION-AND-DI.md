# P1 — Spring Configuration & Dependency Injection: from properties to managed dependencies

> Java 25 · Spring Boot 4.1.2 in this module · Framework 7.x managed by the BOM. Ten new actual container/ConfigData tests await CI. No production service, database, external provider, Java agent or performance benchmark is started by these new tests. Extend existing Boot/VM lessons; no new VM ID.

## 1. Production case — a reporting backend with environment-specific limits

A Spring service exports protocols. Development uses a small page size and local test storage, production has separate read/write resource budgets, auditing and mandatory authorization. Teams add validators in separate modules. After deployment, a profile overrides a list of stages and unintentionally removes the base list. Another change injects a different bean by name; a lite @Configuration method calls another factory method directly, constructing an unmanaged second object. A JDBC pool or HTTP client duplicated this way can leak resources.

Bad: a large collection of untyped @Value strings with silent defaults, field injection, global mutable builders, allowing bean override to make startup pass, and relying on registration order for authorization. Good: validated typed configuration, an explicit dependency graph, deterministic extension points, distinct lifecycle ownership, and startup contracts that fail closed when a required dependency is absent. Never make security authorization optional merely because the list of plugins can be empty.

~~~mermaid
flowchart TD
 A["Base config data"] --> E["Environment / ordered property sources"]
 B["Active profile config"] --> E
 C["Environment variables / explicit CLI overrides"] --> E
 E --> S["Bind typed Settings + validate invariants"]
 S --> F["@Bean factory with dependency parameters"]
 V["Ordered validators and explicit qualifiers"] --> F
 F --> P["Managed pipeline / resource lifecycle"]
 S -->|invalid| X["Fail startup"]
~~~

## 2. Externalized configuration and precedence

Keep configuration of the same deployed artifact separate from credentials and deployment environment. Boot ConfigData handles application.properties/YAML, profile-specific documents, imports and configured locations. Typical production precedence (low → high, selected sources, not the full list): default properties, config data, OS environment, JVM system properties, SPRING_APPLICATION_JSON, CLI arguments. Test property sources add further overrides. Profile-specific files override base files within the relevant location; external locations can override packaged values. spring.config.location replaces the default search locations; spring.config.additional-location adds to them. Both must be available early. @PropertySource is added during refresh and is too late for some early settings (logging/spring.main). Consult the full [Boot 4.1 property order](https://docs.spring.io/spring-boot/4.1/reference/features/external-config.html).

~~~properties
# application.properties
education.phase-y.deadline=2s
education.phase-y.page-size=30
education.phase-y.stages[0]=authorize
education.phase-y.stages[1]=validate
education.phase-y.limits.read=100
education.phase-y.limits.write=20
# application-education-lab.properties (separate file)
education.phase-y.page-size=50
education.phase-y.stages[0]=audit
education.phase-y.limits.write=10
~~~

The lab's synthetic list deliberately demonstrates replacement, not a recommended security configuration: active profile yields pageSize=50, stages=[audit], limits={read:100,write:10}. A list is replaced by the higher-priority list; map entries can merge by key (higher priority for conflicts). CLI page-size=75 wins over profile. For nested maps use bracket notation when keys must retain special characters. Relaxed binding maps kebab-case to Java names; environment names use documented uppercase/underscore conversion (dashes removed). Never assume arbitrary keys survive normalization. Use one properties/YAML format per location. These real tests write owned temporary files and start a small SpringApplication with explicit config location/profile, no web server or auto-configuration. They do not prove Kubernetes secret/config refresh behavior.

Choose @ConfigurationProperties for related settings, Duration/DataSize/enum and immutable value types; @Value for small isolated values; Environment for infrastructure-level lookup, not scattered service dependencies. Constructor-bound record Settings checks positive deadline and page-size range, copies mutable collections. Invalid effective config fails at startup. Bean Validation (@Validated with validation provider and nested @Valid) is another option; no new dependency required by this fixture. @ConfigurationProperties is not a dynamic refresh guarantee. Keep secrets in approved secret storage/config tree, redact logs, restrict Actuator env/configprops, and rotate via documented lifecycle. Do not expose raw exception messages or assume TLS/forwarded headers trustworthy without a trusted proxy boundary. Separate static public asset caching from personalized responses.

## 3. Application properties for persistence: do not copy MySQL tuning to other engines

Vlad's 2022 article uses Aurora MySQL-specific choices. Copy the diagnostic questions, not hardcoded pool sizes, connection age, MySQL prepared-statement properties or the author's isolation choice. Even its example maxLifetime values differ between snippets; set explicit units according to the real infrastructure and driver.

| Concern | Shared Spring/Hibernate contract | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- | --- |
| Connection pool | Hikari budget across replicas/jobs; timeout, lifetime and leak observations | pgJDBC URL, server connection limits and pooler mode | ojdbc URL/service/PDB, session/process limits, UCP/RAC where appropriate |
| Statement reuse | Match driver-specific settings, monitor actual workload | prepareThreshold and preparedStatementCacheQueries/SizeMiB | Oracle implicit statement cache / supported driver settings, cursor limits |
| Transactions | autoCommit=false plus provider_disables_autocommit=true only if provider really guarantees disabled auto-commit on every acquired connection | READ COMMITTED statement snapshot, SSI SERIALIZABLE may abort | READ COMMITTED statement consistency, SERIALIZABLE conflict ORA-08177; not PG SSI |
| Schema | versioned migrations, validate mapping against actual schema; no automatic production ddl-auto=update | PG transactional DDL for many operations; PG types and sequences | Oracle DDL implicit commit; NUMBER, DATE/TIMESTAMP, LOB and sequences |
| Fetch & timezone | choose bounded DTO/fetch plan, explicitly test timezone/driver conversion | text/bytea, timestamp vs timestamptz | CLOB/BLOB, DATE includes time to seconds; timestamp variants |
| Diagnostics | SQL logging scoped/redacted; fail on collection fetch pagination where supported | pg_stat_activity/statements, real EXPLAIN | V$ views and DBMS_XPLAN; management pack license boundaries |

MySQL cachePrepStmts/useServerPrepStmts are not pgJDBC or Oracle options. Preserve javax.sql.DataSource (Java SE), don't rename it to jakarta.sql. The [lazy connection tests](src/test/java/bg/hristomanov/education/boot4/LazyConnectionsTest.java), [pool budgets](../../database/transaction-labs/VM-26-POOL-BACKPRESSURE.md), [DB monitoring](../../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md) and [dialect matrix](../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md) own actual DB-specific evidence. New configuration tests are DB-independent. Oracle manual-only throughout this extension. Tune OSIV, batching, statement padding and cache sizing from evidence, not as universally beneficial switches.

## 4. Constructor injection, collections and qualifier semantics

If a bean has one constructor, injection need not be annotated. Prefer immutable constructor/method parameters over field injection; dependencies are visible and required ones fail early. A single dependency must resolve a suitable candidate. @Primary resolves a single-valued ambiguity when applicable, but does not suppress other matching candidates in a collection. @Qualifier narrows candidates, not an arbitrary registry name lookup. A qualifier can be shared by multiple beans; qualifier values matching bean names/aliases can serve as fallback when no explicit contradictory qualifier is present.

In the fixture Stage has validate (order 10, primary and write qualifier), audit (20, write qualifier), report (30, canonical name reportStage, alias legacyReportStage). All list = validate/audit/report; write list = validate/audit; single by-type = validate; explicit alias-qualified single = report. Map injection uses canonical bean names, not aliases duplicated as independent candidates. @Order/Ordered controls supported ordering of injected lists/ordered streams, not singleton initialization order or transaction interceptor order. Equal priorities must not encode business-critical ordering without a tie policy; maps need not be execution ordered. Explicit dependencies or @DependsOn control initialization requirements; avoid hidden cycles.

Use ObjectProvider.orderedStream() for an intentionally optional extension point: empty is valid for our optional notification-like pipeline, not for required authorization. Single-valued required ambiguous dependencies are tested to fail. @Primary is not the same as @Qualifier; don't use bean-name coincidence or arbitrary getBean lookups to route tenant data. Spring singleton is one instance per definition/container, not one object globally. Prototype/request scopes, scoped proxies, and resource lifecycle require their own contracts. See [Builder/Singleton patterns](../../design-patterns/creational/README.md).

## 5. Alias vs override vs full/lite configuration

~~~java
@Bean(name = {"reportStage", "legacyReportStage"})
Stage reportStage() { return () -> "report"; }
~~~

One definition, two names, same singleton; the alias supports compatibility without creating another resource. Not two definitions, not an overriding test implementation, not a routing rule. The 2013 alias article uses XML shadowing of inherited Bitronix/HSQLDB data sources; modern Boot normally disallows definition overriding and an alias cannot shadow a different definition in that mode. The test deliberately attempts that collision with overriding disabled and checks both original definitions remain separate. Use explicit profile/conditional definitions, test-specific supported overrides, @Qualifier and @Primary for deliberate replacement. A non-XA test datasource does not prove XA correctness. Do not enable global override to bypass ambiguous production wiring.

~~~java
@Configuration(proxyBeanMethods = false)
class ResourceConfig {
    @Bean Resource resource() { return new Resource(); }
    @Bean Client client(Resource resource) { return new Client(resource); }
}
~~~

Full @Configuration (default proxyBeanMethods=true) intercepts eligible cross-method @Bean calls and redirects them through the container. In lite mode (false) direct resource() is a normal Java call; a second instance may bypass init/destruction/post-processors. Parameter injection works in both modes and makes ownership explicit. The three configurations in the test compare **identity**, not CPU/startup speed. This is configuration-class interception, different from Spring AOP transactional proxy self-invocation; neither guarantees distributed transaction semantics. For factories use plain Java builder/static factory inside an @Bean method, pass dependencies in parameters, validate build contract and publish immutable result, never reuse a mutable singleton builder for concurrent request construction. The 2014 FlexyPool builder article's XML method chaining is historical; existing [ReportRequest builder](../../design-patterns/creational/src/main/java/bg/hristomanov/education/patterns/creational/builder/ReportRequest.java) provides the pattern's own evidence. No FlexyPool dependency or second Builder implementation.

## 6. Spring 5 → 6 → 7 and Hibernate migration

The 2022 source describes Spring 6/Boot 3, not our Boot 4.1.2 environment. Spring 6 raised the Java baseline to 17 and adopted Jakarta EE 9+ APIs; Boot 3.0 used Jakarta EE 10/JPA 3.1 and Hibernate 6.1. Use [Boot 3.0 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide) and existing [Boot 4 migration](01-MIGRATION-AND-COMPATIBILITY.md) for the next step. Pin the target BOM and compile against actual versions. Migrate javax.persistence/servlet/validation to jakarta counterparts, not all javax.* imports (javax.sql/crypto remain Java SE). Check transitive API duplicates, Jakarta-compatible drivers/libs and removed legacy Hibernate Criteria. Text blocks and records help readability/DTOs; portable JPQL constructor uses fully qualified type, current HQL typed projections differ. Hibernate 6 introduced SQM, position-based JDBC result reading and automatic de-duplication of fetch-joined entity roots; none repairs SQL fanout or removes pagination constraints. Avoid obsolete PASS_DISTINCT_THROUGH hints, don't remove DISTINCT from unrelated scalar queries. Dialect inference depends on actual metadata/connection; H2 mode cannot prove Oracle. UUID mapping and generation depend on target versions/types, not blanket UUID bans; measure locality, key widths, security and allocation requirements. [VM-30 compatibility guard](../../persistence/hibernate-performance/docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md) and [VM-13 nested projections](../../persistence/hibernate-performance/docs/VM-13-NESTED-PROJECTIONS.md) retain tested evidence.

## 7. Build-time enhancement vs load-time weaving vs Spring proxies

| Mechanism | When / gain | Cost / when not |
| --- | --- | --- |
| Spring AOP proxy | managed service cross-cutting advice | self-invocation/visibility/proxy boundaries; not entity basic-field enhancement |
| Hibernate build-time enhancement | lazy basic attributes and inline dirty tracking with repeatable build | compiler/plugin/runtime version match, IDE build differences |
| Hibernate enhancement during class loading with Spring LTW | cannot change owning build and controlled runtime instrumentation | classloader order, startup agents, provider/container support, debugging and deployment complexity |
| AspectJ LTW | weaving aspect join points beyond ordinary proxy boundary where justified | extra weaver/pointcut scope and agent complexity; distinct from JPA transformation |
| DTO or split cold columns | simple read projection/lifecycle separation | mapping or schema change; often simpler than enhancement |

Spring @EnableLoadTimeWeaving registers LoadTimeWeaver support (supported classloader or matching spring-instrument agent). EntityManagerFactory/provider must actually register its transformer before relevant classes load; the annotation alone proves neither lazy field behavior nor dirty tracking. If evaluating with a disposable dedicated JVM, use matching exact Spring version spring-instrument JAR as startup -javaagent argument, explicitly disable AspectJ weaving if only JPA transformation is desired, verify provider integration and actual class-loading order, no unsupported dynamic attach. Do not attach instrumentation to production/shared JVM. The 2023 source has a later comment describing a historical Hibernate 6.5 class-loading issue, so do not treat it as a tested Boot 4 recipe. Existing [VM-09 build-time enhancement](../../persistence/hibernate-performance/docs/VM-09-BYTECODE-ENHANCEMENT.md) tests verify SQL columns/lazy groups/dirty tracking. LTW here is an architectural note and manual experiment plan, **not executed**, no new javaagent, plugin or dependency added. If attempting LTW, use a separate unenhanced fixture and compare first SQL, first basic-field access, repeated access, flush, detached access and errors; record classloader, versions, actual SQL and exact driver. Do not benchmark from a toy fixture. PG bytea/TOAST vs Oracle BLOB/CLOB/LOB locator behavior remains separate.

## 8. Practical evidence and decision

[ConfigurationContractsTest](src/test/java/bg/hristomanov/education/configuration/ConfigurationContractsTest.java) contains 10 tests: real profile/list/map merging, CLI precedence + immutability, invalid config, ordered candidate resolution, alias identity, ambiguous required dependency, optional extension, alias collision, full vs lite calls, safe parameter wiring. Root Verify checks the Surefire report for 10 executed tests, zero skips/failures/errors. No startup or throughput benchmark. CI pending.

~~~bash
mvn -pl spring/boot4 -Dtest=ConfigurationContractsTest test
~~~

Use typed config and required injection first; optional extension points only when domain policy permits; use aliases for compatibility names, not overriding; parameter-injected factories for shared resources; prefer build-time enhancement or projections over LTW unless a concrete constraint justifies it. [Exercises](EXERCISES-CONFIGURATION-AND-DI.md) · [NotebookLM](NOTEBOOKLM-CONFIGURATION-AND-DI.md).

## Оригинални източници

Six directly inspected articles, dates from the original pages:
- [Spring 6 migration (2022-11-22)](https://vladmihalcea.com/spring-6-migration/), [application properties (2022-02-09)](https://vladmihalcea.com/spring-boot-application-properties/).
- [Autowired lists (2013-09-30)](https://vladmihalcea.com/why-i-like-spring-autowired-for-list-types/), [bean aliasing (2013-12-15)](https://vladmihalcea.com/why-i-like-spring-bean-aliasing/), [Builder/Spring (2014-03-24)](https://vladmihalcea.com/the-builder-pattern-and-the-spring-framework/).
- [Spring LTW (2023-12-07)](https://vladmihalcea.com/spring-load-time-weaving/).

Official: [Boot 4.1 config data](https://docs.spring.io/spring-boot/4.1/reference/features/external-config.html), [Spring 7 autowiring](https://docs.spring.io/spring-framework/reference/7.0/core/beans/annotation-config/autowired.html), [qualifiers](https://docs.spring.io/spring-framework/reference/core/beans/annotation-config/autowired-qualifiers.html), [Bean naming](https://docs.spring.io/spring-framework/reference/core/beans/java/bean-annotation.html), [full/lite](https://docs.spring.io/spring-framework/reference/core/beans/java/basic-concepts.html), [LTW](https://docs.spring.io/spring-framework/reference/core/aop/using-aspectj.html), [Boot 3 migration](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide), [Hibernate 7.4 guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/Hibernate_User_Guide.html).

## Next applied chapter: repository composition

[VM-16 Repository Design](../../persistence/hibernate-performance/docs/VM-16-REPOSITORY-DESIGN.md) applies scoped bean discovery and managed resource ownership to actual Spring Data repository proxies, custom base/fragment composition and transaction boundaries. The prior configuration tests are confirmed by merged PR #150.
