# VM-21/16 — Safe Spring diagnostics, transaction correlation and local integration testing

> Java 25 · Boot 4.1.1 security and persistence labs, existing Boot 4.1.2 learning chapter. Five Boot Actuator/Spring Security MVC tests plus four real PostgreSQL17 transaction MDC tests; nine intended executions, CI pending. Oracle19c manual-only. One BOM-managed Actuator starter added at test scope to the security module; no deployed endpoint, public tunnel, paid optimizer, dependency upgrade or new VM ID.

[SQL observability](../../persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md) · [Database monitoring](../../database/sql-labs/docs/VM-21-DATABASE-MONITORING.md) · [Security lab](../security/bootiful-security/README.md) · [Loom context propagation](../../java/concurrency/project-loom/MDC-CONTEXT-PROPAGATION.md).

## 1. Production case — useful diagnostics without new exposure

A slow inspection export produces many SQL messages. Operations needs to connect application work to the real DB transaction, and see a bounded summary of persistence warnings. Development also needs to test a payment-like callback that normally originates from an external service. Adding all Actuator endpoints to the public API, printing full advisor descriptions, resolving a database transaction ID at every log event, or opening the entire developer application through a public tunnel may create more resource load and security risk than diagnostic value.

Treat logging, metrics, management endpoints and inbound integration tests as distinct boundaries. A diagnostic correlation value is never an authenticated identity or a database commit guarantee.

## 2. Actuator: three independent controls

| Control | Question |
| --- | --- |
| Access | Are endpoint operations enabled, and are they read-only? |
| Exposure | Are enabled operations reachable over HTTP or JMX? |
| Authentication/authorization | Who may call the exposed operation through that transport? |

The historical 2024 custom Actuator article exposes persistence advisor messages and enables every HTTP endpoint. Retain the useful custom endpoint mechanism, but not broad exposure or direct publication of advisor text. An advisor may name classes, mapped fields and configuration; raw events are useful in a reviewed local report, not a public health response. Hypersistence Optimizer is a separate commercial tool; this lab does not install or emulate it.

~~~java
@Endpoint(id = "persistencesummary")
public class SummaryEndpoint {
    @ReadOperation
    public Map<String, Integer> summary() {
        return Map.of("checkedCount", 3, "warningCount", 1);
    }
}
~~~

These are **synthetic counts**, not observations from an actual optimizer. In production publish a bounded allowlisted DTO of already computed measurements or sampled snapshots; no arbitrary SQL, entities, user IDs, secrets, stack traces or configuration values. Include timestamp/freshness/source where needed, cap collection sizes and keep management reads cheap. If the underlying diagnostics can block or fail, bound them independently and distinguish stale/unavailable data from zero warnings. Use Micrometer counters, gauges or timers for operational measurements, with bounded tag cardinality. A custom endpoint is not a substitute for metrics history, tracing, audit or actual plans.

A conservative Boot 4.1 configuration (explicit test fixture values):

~~~properties
management.endpoints.access.default=none
management.endpoints.access.max-permitted=read-only
management.endpoint.health.access=read-only
management.endpoint.persistencesummary.access=unrestricted
management.endpoints.web.exposure.include=health,persistencesummary
management.endpoints.jmx.exposure.exclude=*
management.endpoint.health.show-details=never
~~~

The global maximum caps even the individually unrestricted endpoint. The fixture deliberately adds a harmless synthetic WriteOperation canary, and proves via real WebEndpointsSupplier discovery that only READ is registered and a POST with authenticated operator and valid CSRF does not invoke it. A production read-only endpoint should omit write operations altogether and explicitly opt in to read-only access. Access is not role authorization. Exposing all HTTP endpoints is not an appropriate default. Health details, env, configprops, heap/thread dumps and logs deserve separate privacy/permission review; built-in sanitization is not a reason to expose sensitive endpoints.

Use a dedicated management network/port and authentication appropriate to deployment; configure TLS and avoid reusable test credentials. If custom SecurityFilterChain beans exist, Boot's default actuator security backs off. Cover management routes and the rest of the application with explicit rules. Boot 4.1 EndpointRequest can match actual Actuator endpoints under a configured management path; the test uses the fixed /actuator/** path and denies every other path. Keep CSRF enabled where browser credentials may be used. No network listener, separate management port, reverse proxy, TLS, JMX authentication or production account is tested here.

[ActuatorExposureTest](../../spring/security/bootiful-security/src/test/java/bg/hristomanov/education/actuatorcontracts/ActuatorExposureTest.java) uses actual Boot actuator discovery, MockMvc and Spring Security HTTP Basic with synthetic in-memory users: unauthenticated 401; authenticated viewer 403; operator 200 with exactly two fields; write cap enforced despite valid CSRF; unexposed fixture endpoint and env absent, unrelated route denied. The test-scoped starter does not expose an endpoint in deployed application configuration. The existing security module's custom deny-by-default chain is not replaced.

## 3. MDC: application operation ID is not a DB transaction ID

| Identity | Scope |
| --- | --- |
| Request/trace/span | Application or cross-service causality, not authorization |
| Logical operation | One application invocation; may participate in another transaction |
| Persistence context | EntityManager/Session lifetime; can exist outside a DB transaction |
| Physical session / transaction ID | Database and connection/transaction scoped; possibly not assigned yet |
| Commit outcome | Separate observation after transaction completion; assigned ID alone proves nothing |

The original 2022 Spring MDC article uses a Hibernate SessionEventListener to sample database transaction ID after statement execution and clean up session-associated metadata. The useful idea is correlation with actual DB work, not generating a transaction ID or doing diagnostic SQL at every callback. Historical auto-session-listener SPI and transaction-ID helper APIs are version-sensitive. A listener must account for reentrancy, connection acquisition, multiple physical transactions, suspension/resumption, callback ordering, and cleanup. An ORM event cannot by itself prove commit or that every log line belongs to one transaction. Do not copy the historical provider-disables-autocommit configuration without verifying the actual connection provider contract.

SLF4J MDC is thread-local logging state. MDCCloseable removes its key on close; it is not a general nested previous-value restoration mechanism. Preserve and restore just the keys the component owns. Do not clear the entire MDC and erase request/trace context of other components. Do not copy transaction IDs or EntityManager/connection ownership to async tasks; propagate only approved correlation keys through explicit context bridges. New virtual threads do not magically inherit ordinary MDC; reused workers need cleanup. If automatic transaction synchronization/advice is required, separately test REQUIRED sharing, REQUIRES_NEW/NOT_SUPPORTED suspension, exception/rollback and afterCompletion ordering, thread scope and data source identity. Do not mistake lexical cleanup for a general transaction manager hook.

[TransactionLogScope](../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/observabilitycontracts/TransactionLogScope.java) deliberately models an explicit lexical operation scope, created outside the transaction invocation, with generated operation ID and cleared DB-XID key. It performs no JDBC operation at construction. The caller deliberately samples the assigned DB XID after intended business SQL through the same JdbcTemplate and transaction-bound DataSource. Nested scope is opened before a REQUIRES_NEW invocation, restores the outer owned values after the inner finishes, and the outer restores its predecessor after commit/rollback. This is not global automatic advice or a commit-outcome tracker; it does not instrument arbitrary service calls, logs during all suspend/resume callbacks, MDC export or external tracing.

~~~java
try (var scope = new TransactionLogScope()) {
    tx.executeWithoutResult(status -> {
        // business SQL on the transaction-bound DataSource
        scope.captureAssignedPostgresXid(dataSource, jdbc);
        // scoped diagnostic logs, if needed
    });
}
~~~

Only sample on an actual expected resource transaction, not before first business SQL, from an unrelated connection or after transaction failure. The sample is still an extra SQL statement, and a failure can itself affect a transaction. Keep disabled or sampled in normal hot paths, choose least-privilege queries and budget the cost; never blindly swallow a DB error and continue an aborted transaction. Prefer existing driver/trace/session correlation if it meets the question. No number of DB round trips, performance gain or overhead is measured by the fixture.

[Four real PG17 MDC contracts](../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/observabilitycontracts/PostgresTransactionMdcIT.java) check: no connection acquisition or invented ID from scope alone; no assigned XID after plain read and actual XID after DML; nested independent transaction gets a different XID and restores the outer on rollback; failed transaction restores owned keys, preserves unrelated request metadata and does not leak into the next task on the same worker. Actual SLF4J MDC, Hikari and Spring JDBC local transactions; no log-export pipeline, instrumentation agent or new Hibernate listener runtime.

### PostgreSQL17 and Oracle19c diagnostic differences

| Concern | PostgreSQL17 | Oracle19c |
| --- | --- | --- |
| Observe already-assigned transaction ID | pg_current_xact_id_if_assigned()::text; NULL if not assigned | DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE), PL/SQL Boolean parameter; NULL if no local transaction |
| Session identity | Database/cluster + pg_backend_pid() and backend_start | Service/PDB/instance + SID and SERIAL# (approved V$/GV$ access) |
| App session labels | application_name, scoped application-controlled context | DBMS_APPLICATION_INFO module/action, CLIENT_IDENTIFIER; reset before returning pooled connection |
| Live diagnostics | pg_stat_activity, pg_stat_statements, pg_locks | V$/GV$SESSION, V$SQL, DBMS_XPLAN; privileges and management-pack licensing matter |

Avoid pg_current_xact_id() when only observing because it can assign a new XID. In Oracle19c call DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE) through a supported PL/SQL block or JDBC CallableStatement (FALSE is not a general SQL Boolean literal in 19c):

~~~java
// Manual Oracle19c example on the intended connection, after actual business SQL.
try (var call = connection.prepareCall(
        "begin ? := DBMS_TRANSACTION.LOCAL_TRANSACTION_ID(FALSE); end;")) {
    call.registerOutParameter(1, java.sql.Types.VARCHAR);
    call.execute();
    String localId = call.getString(1); // possibly null
}
~~~

Check EXECUTE rights and actual driver behavior in an approved disposable Oracle schema. Include instance/PDB scope for correlation; do not treat a local transaction ID as an application business identifier, commit order or global trace. No Oracle execution here. Existing [DB transaction identity lab](../../database/sql-labs/docs/VM-13-NESTED-SQL-AND-IDENTITY.md) and [Oracle diagnostics](../../database/sql-labs/docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md) own other evidence.

## 4. Localhost tunnel for integration testing — decision and security runbook

The historical 2021 tunnel article explains why a remote callback provider or external web test cannot reach a developer's loopback address, and introduces ngrok. This is a legitimate development need, not a reason to expose an entire workstation or production-like application. A reverse tunnel changes the network trust boundary; an application bound to localhost may become reachable through the tunnel. A random URL and HTTPS are not caller authentication.

Prefer, in order appropriate to the case: local fake provider / recorded synthetic fixtures and contract tests; an approved isolated QA endpoint; temporary restricted tunnel only if real inbound callback behavior is needed. A tunnel cannot establish that production network latency, proxy headers, TLS termination, authorization or replay handling match production.

~~~mermaid
flowchart LR
 P["Sandbox callback provider"] --> G["Approved temporary ingress / auth"]
 G --> W["Only specific webhook route"]
 W --> V["Signature, freshness, dedup and validation"]
 V --> D["Disposable synthetic data"]
 G -. "deny" .-> X["Management, debug, DB, admin and unrelated routes"]
~~~

Before a temporary tunnel, obtain organization approval, use a separate sandbox process and synthetic data/credentials, verify the tool from its official source, and restrict destination/routes and caller identity. Use provider-specific signature verification on raw request bytes with documented timestamp tolerance; apply idempotency/replay handling and rate/body-size limits. Reject invalid or expired signatures and duplicates according to provider protocol. Do not trust caller-controlled forwarding headers; define trusted proxy configuration. Use appropriate ingress authentication (provider signatures, mTLS or approved access controls) compatible with callback service. Never bypass SSO, expose a database, admin/debug endpoints, production secrets or management port, or forward a whole corporate network.

Verify allowed synthetic callback and negative cases (bad signature, replay, unexpected path, wrong role, oversized payload, disabled tunnel). Keep TLS, access scope and request capture/retention under review; development traffic inspectors may retain sensitive bodies. Stop and revoke the temporary route when the test ends, remove registered sandbox callback and rotate test credentials if exposed. Use only provider-supported official setup; no public tunnel, external callback, ngrok account/agent or external endpoint is created/executed in this change. Existing local HTTP [OTel test](../observability/otel-agent-demo/src/test/java/bg/hristomanov/education/otel/TelemetryDemoHttpTest.java) shows a local fake upstream, not external webhook proof. [Outbox/Inbox](../messaging/outbox-inbox/README.md) covers durable intent and deduplication principles separately. Oracle and PG have the same ingress boundary; DB privileges, schema, transaction and idempotency constraints still need vendor-specific verification.

## 5. Restricted JpaRepository recheck — retain existing evidence

The 2022 article was directly accessible on recheck. Its broad-interface critique motivates deliberate persist/merge contracts, but it contains historical Session.update and repository override examples. Existing [VM-16 explicit repository](../../persistence/hibernate-performance/docs/VM-16-EXPLICIT-REPOSITORY-EXISTS.md) and [actual Spring repository design](../../persistence/hibernate-performance/docs/VM-16-REPOSITORY-DESIGN.md) already cover the narrower API and transaction-owned behavior with H2/PG tests. No duplicate repository, Hypersistence dependency or old Session.update API introduced. Standard JpaRepository remains valid for reviewed use cases; removing broad methods is not a security guarantee.

## 6. Evidence and decision

Five security MVC tests and four actual PostgreSQL17 MDC tests with mandatory CI report guards, CI pending. Oracle manual diagnostics and tunnel runbook are not executed. No licensed optimizer, remote services, production config or new dependencies beyond the test-scoped Actuator starter.

~~~bash
mvn -pl spring/security/bootiful-security -Dtest=ActuatorExposureTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresTransactionMdcIT verify
~~~

[Exercises](EXERCISES-SAFE-DIAGNOSTICS.md) · [NotebookLM](NOTEBOOKLM-SAFE-DIAGNOSTICS.md).

## Original sources (direct sections reviewed 2026-12-01)

- [Spring MDC Transaction Logging, 2022-12-21](https://vladmihalcea.com/spring-mdc-transaction-logging/) — direct access succeeded on retry.
- [The best Spring Data JpaRepository, 2022-06-07](https://vladmihalcea.com/best-spring-data-jparepository/) — direct access succeeded on retry; existing VM-16 evidence.
- [Custom Spring Boot Actuator Endpoint, 2024-08-26](https://vladmihalcea.com/custom-spring-boot-actuator-endpoint/) — substantive indexed content inspected; initial direct HTTP429, subsequent access through canonical Spring index succeeded.
- [How to tunnel localhost to the public Internet, 2021-11-18](https://vladmihalcea.com/tunnel-localhost-public-internet/) — conceptual/security runbook, no tunnel execution.

Primary: [Boot 4.1 endpoint access/exposure/security](https://docs.spring.io/spring-boot/4.1/reference/actuator/endpoints.html), [SLF4J MDC](https://www.slf4j.org/apidocs/org/slf4j/MDC.html), [PG17 system/transaction information](https://www.postgresql.org/docs/17/functions-info.html), [Oracle19c DBMS_TRANSACTION](https://docs.oracle.com/en/database/oracle/oracle-database/19/arpls/DBMS_TRANSACTION.html), [ngrok endpoint access controls](https://ngrok.com/docs/gateway/endpoints/index) and [provider-specific webhook verification](https://ngrok.com/docs/gateway/traffic-policy/actions/verify-webhook). The original articles' product examples are historical; this chapter is an independent teaching adaptation.
