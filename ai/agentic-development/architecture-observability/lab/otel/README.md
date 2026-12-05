# Real OpenTelemetry Java SDK — test-scope instrumentation

Java 25, OTel SDK 1.49.0 (selected reproducible lab pin), JUnit 5.12.2. Run `mvn -B test` here. SimpleSpanProcessor + InMemorySpanExporter; test-only explicit instrumentation, no Java Agent or network in the fast SDK tests. A synthetic call flow creates root and child spans and checks actual exported parent IDs, forbidden module edges and query counts. This tests the SDK evidence boundary, not real HTTP/JDBC or ORM performance. For real Java Agent HTTP run, reuse existing otel-agent-demo; end-to-end integration of the Java Agent output is not implemented.

## Real HTTP/JDBC/Flyway integration

`mvn -B verify -Ppostgres-integration` (Docker required). [PostgresArchitectureIT](src/test/java/bg/hristomanov/education/aog/PostgresArchitectureIT.java) uses the same migration files as the psql lab, PostgreSQL 17 Testcontainers, Flyway target 1 then 2 and real FK constraint. Actual SQL queries vary cardinality (1/4 orders) and compare exact result with a join. Loopback JDK HTTP server receives real W3C trace context, then positive and negative DB access are observed. Explicit test instrumentation, not auto-instrumentation or Hibernate-specific SQL. No request/body/bind values captured. No external collector/Tempo. All runtime results await CI.

The real HTTP test exports allowed/forbidden bundles to target/aog-runtime. CI passes exact checkout SHA via AOG_HEAD and invokes [runtime_report.py](../runtime_report.py), which verifies both and generates .puml and JSON reports. Local: after `mvn -B verify -Ppostgres-integration` with no AOG_HEAD, from parent lab directory run `python3 runtime_report.py local`. These diagrams show parent-child relationships, not wall-clock ordering.
