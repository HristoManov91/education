# Real OpenTelemetry Java SDK — test-scope instrumentation

Java 25, OTel SDK 1.49.0 (selected reproducible lab pin), JUnit 5.12.2. Run `mvn -B test` here. SimpleSpanProcessor + InMemorySpanExporter; test-only explicit instrumentation, no Java Agent or network. A synthetic call flow creates root and child spans and checks actual exported parent IDs, forbidden module edges and query counts. This tests the SDK evidence boundary, not real HTTP/JDBC or ORM performance. For real Java Agent HTTP run, reuse existing otel-agent-demo; end-to-end integration of that output is a follow-up.
