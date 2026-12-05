package bg.hristomanov.education.aog;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

class TraceContractTest {
    private List<SpanData> run(boolean forbidden, int queries) {
        var exporter = InMemorySpanExporter.create();
        try (var provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()) {
            Tracer tracer = provider.get("aog-lab");
            Span root = tracer.spanBuilder("order").startSpan();
            try (Scope ignored = root.makeCurrent()) {
                Span notify = tracer.spanBuilder("notification").startSpan();
                try (Scope notification = notify.makeCurrent()) {
                    if (forbidden) tracer.spanBuilder("order-db").startSpan().end();
                } finally { notify.end(); }
                for (int i = 0; i < queries; i++) tracer.spanBuilder("order-db").startSpan().end();
            } finally { root.end(); }
            return List.copyOf(exporter.getFinishedSpanItems());
        }
    }

    private Set<String> edges(List<SpanData> spans) {
        Map<String, SpanData> byId = spans.stream().collect(Collectors.toMap(SpanData::getSpanId, s -> s));
        return spans.stream().filter(s -> s.getParentSpanContext().isValid())
                .map(s -> byId.get(s.getParentSpanId()).getName() + "->" + s.getName())
                .collect(Collectors.toSet());
    }

    @Test void actualExportedParentAndTraceIdentity() {
        var spans = run(false, 1);
        assertEquals(3, spans.size());
        assertEquals(1, spans.stream().map(SpanData::getTraceId).distinct().count());
        assertEquals(Set.of("order->notification", "order->order-db"), edges(spans));
    }

    @Test void forbiddenDependencyIsVisible() {
        assertTrue(edges(run(true, 1)).contains("notification->order-db"));
        assertFalse(edges(run(false, 1)).contains("notification->order-db"));
    }

    @Test void queryCardinalityIsVisible() {
        assertEquals(1, run(false, 1).stream().filter(s -> s.getName().equals("order-db")).count());
        assertEquals(4, run(false, 4).stream().filter(s -> s.getName().equals("order-db")).count());
    }
}
