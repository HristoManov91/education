package bg.hristomanov.education.aog;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class PostgresArchitectureIT {
    @Container static final PostgreSQLContainer PG =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Set<String> before, after;
    private static final W3CTraceContextPropagator PROPAGATOR = W3CTraceContextPropagator.getInstance();

    static Connection connection() throws SQLException {
        return DriverManager.getConnection(PG.getJdbcUrl(), PG.getUsername(), PG.getPassword());
    }

    static Flyway flyway(String target) {
        return Flyway.configure().dataSource(PG.getJdbcUrl(), PG.getUsername(), PG.getPassword())
                .locations("filesystem:../db").target(target).load();
    }

    static Set<String> columns() throws SQLException {
        try (var c = connection(); var s = c.createStatement();
             var rs = s.executeQuery("SELECT table_name, column_name, data_type, is_nullable FROM information_schema.columns WHERE table_schema='aog_lab'")) {
            var result = new java.util.HashSet<String>();
            while (rs.next()) result.add(rs.getString(1)+":"+rs.getString(2)+":"+rs.getString(3)+":"+rs.getString(4));
            return Set.copyOf(result);
        }
    }

    @BeforeAll static void migrateAndSeed() throws SQLException {
        flyway("1").migrate();
        before = columns();
        var latest = flyway("2");
        latest.migrate();
        assertTrue(latest.validateWithResult().validationSuccessful);
        after = columns();
        try (var c = connection(); var s = c.createStatement()) {
            s.executeUpdate("INSERT INTO aog_lab.customer(id) VALUES (1),(2),(3),(4)");
            s.executeUpdate("INSERT INTO aog_lab.orders(id,customer_id) VALUES (1,1),(2,2),(3,3),(4,4)");
        }
    }

    @Test void actualFlywayUpgradeAndForeignKeyContract() throws SQLException {
        assertEquals(Set.of("customer:id:bigint:NO","orders:id:bigint:NO","orders:customer_id:bigint:NO"), before);
        var added = new java.util.HashSet<>(after);
        added.removeAll(before);
        assertEquals(Set.of("orders:note:character varying:YES"), added);
        assertTrue(after.containsAll(before));
        try (var c = connection(); var s = c.createStatement()) {
            var error = assertThrows(SQLException.class,
                    () -> s.executeUpdate("INSERT INTO aog_lab.orders(id,customer_id) VALUES (99,999)"));
            assertEquals("23503", error.getSQLState()); // actual PostgreSQL FK violation
        }
    }

    record Observation(List<SpanData> spans, List<Long> customers) {}

    // Explicit test-only instrumentation around real SQL, never record SQL bind values or bodies.
    static List<Long> query(Tracer tracer, String sql, long argument) throws SQLException {
        Span span = tracer.spanBuilder("order-db").setAttribute("lab.operation", "sql").startSpan();
        try (Scope ignored = span.makeCurrent(); var c = connection(); var statement = c.prepareStatement(sql)) {
            statement.setLong(1, argument);
            try (var rows = statement.executeQuery()) {
                var values = new ArrayList<Long>();
                while (rows.next()) values.add(rows.getLong(1));
                return values;
            }
        } finally { span.end(); }
    }

    static Observation readOrders(int limit, boolean joined) throws SQLException {
        var exporter = InMemorySpanExporter.create();
        try (var provider = SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()) {
            var tracer = provider.get("orders");
            Span root = tracer.spanBuilder("order").startSpan();
            List<Long> result;
            try (Scope ignored = root.makeCurrent()) {
                if (joined) {
                    result = query(tracer, "SELECT c.id FROM aog_lab.orders o JOIN aog_lab.customer c ON c.id=o.customer_id WHERE o.id<=? ORDER BY o.id", limit);
                } else {
                    result = new ArrayList<>();
                    for (long customer : query(tracer, "SELECT customer_id FROM aog_lab.orders WHERE id<=? ORDER BY id", limit)) {
                        result.addAll(query(tracer, "SELECT id FROM aog_lab.customer WHERE id=?", customer));
                    }
                }
            } finally { root.end(); }
            return new Observation(List.copyOf(exporter.getFinishedSpanItems()), List.copyOf(result));
        }
    }

    static long sqlCalls(Observation o) {
        return o.spans().stream().filter(s -> "order-db".equals(s.getName())).count();
    }

    @Test void actualJdbcNPlusOneGrowsWithCardinalityWhileJoinKeepsResultsAndBudget() throws SQLException {
        assertEquals(2, sqlCalls(readOrders(1, false)));
        var repeated = readOrders(4, false);
        var joined = readOrders(4, true);
        assertEquals(List.of(1L,2L,3L,4L), repeated.customers());
        assertEquals(repeated.customers(), joined.customers());
        assertEquals(5, sqlCalls(repeated));
        assertEquals(1, sqlCalls(joined));
        assertEquals(1, sqlCalls(readOrders(1, true)));
    }

    static final TextMapGetter<HttpExchange> GETTER = new TextMapGetter<>() {
        @Override public Iterable<String> keys(HttpExchange exchange) { return exchange.getRequestHeaders().keySet(); }
        @Override public String get(HttpExchange exchange, String key) {
            return exchange == null ? null : exchange.getRequestHeaders().getFirst(key);
        }
    };

    static List<SpanData> invokeNotification(boolean forbidden) throws Exception {
        var exporter = InMemorySpanExporter.create();
        try (var provider = SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()) {
            var tracer = provider.get("notification-http");
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/notification", exchange -> {
                Context remote = PROPAGATOR.extract(Context.root(), exchange, GETTER);
                Span notify = tracer.spanBuilder("notification").setParent(remote).startSpan();
                int status = 200;
                try (Scope ignored = notify.makeCurrent()) {
                    if (forbidden) query(tracer, "SELECT id FROM aog_lab.customer WHERE id=?", 1);
                } catch (SQLException e) {
                    status = 500;
                } finally {
                    notify.end();
                }
                try { exchange.sendResponseHeaders(status, -1); }
                finally { exchange.close(); }
            });
            server.start();
            Span root = tracer.spanBuilder("order").startSpan();
            try (Scope ignored = root.makeCurrent();
                 var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
                var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/notification"))
                        .timeout(Duration.ofSeconds(10)).GET();
                PROPAGATOR.inject(Context.current(), builder, (carrier,key,value) -> carrier.header(key,value));
                assertEquals(200, client.send(builder.build(), HttpResponse.BodyHandlers.discarding()).statusCode());
            } finally {
                root.end();
                server.stop(0);
            }
            return List.copyOf(exporter.getFinishedSpanItems());
        }
    }

    static Set<String> edges(List<SpanData> spans) {
        assertEquals(1, spans.stream().map(SpanData::getTraceId).distinct().count());
        Map<String, SpanData> byId = spans.stream().collect(Collectors.toMap(SpanData::getSpanId, s -> s));
        return spans.stream().filter(s -> s.getParentSpanContext().isValid())
                .map(s -> byId.get(s.getParentSpanId()).getName() + "->" + s.getName())
                .collect(Collectors.toSet());
    }

    // Only controlled module names and real trace/span IDs; no request payloads or SQL parameters.
    static void export(String file, List<SpanData> spans) throws java.io.IOException {
        String head = System.getenv().getOrDefault("AOG_HEAD", "local");
        if (!head.matches("[A-Za-z0-9_.-]+")) throw new IllegalArgumentException("Invalid evidence head");
        var rows = new ArrayList<String>();
        for (var span : spans) {
            String name = span.getName();
            if (!Set.of("order", "notification", "order-db").contains(name)) throw new IllegalArgumentException("Unexpected span");
            String parent = span.getParentSpanContext().isValid() ? "\"" + span.getParentSpanId() + "\"" : "null";
            rows.add(String.format("{\"id\":\"%s\",\"parent\":%s,\"trace\":\"%s\",\"module\":\"%s\",\"operation\":\"%s\"}",
                    span.getSpanId(), parent, span.getTraceId(), name, name.equals("order-db") ? "sql" : name));
        }
        var dir = java.nio.file.Path.of("target", "aog-runtime");
        java.nio.file.Files.createDirectories(dir);
        java.nio.file.Files.writeString(dir.resolve(file), "{\"head\":\"" + head + "\",\"spans\":[" +
                String.join(",", rows) + "],\"tests\":[],\"changed_paths\":[],\"deleted_tests\":[]}");
    }

    @Test void actualHttpContextPropagationAndForbiddenJdbcDependency() throws Exception {
        var allowed = Set.of("order->notification");
        var good = invokeNotification(false);
        var bad = invokeNotification(true);
        assertEquals(allowed, edges(good));
        var observed = edges(bad);
        assertEquals(Set.of("order->notification", "notification->order-db"), observed);
        assertFalse(allowed.containsAll(observed)); // negative control, actual executed network + DB
        export("allowed.json", good);
        export("forbidden.json", bad);
    }
}
