package bg.hristomanov.education.aig;

import io.opentelemetry.api.trace.*;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.api.common.AttributeKey;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.aig.RoutingPolicy.*;
class GovernanceTraceTest {
    @Test void actualExportedPolicyDecisionAndRedaction(){
        var exporter=InMemorySpanExporter.create();
        try(var provider=SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()){
            var tracer=provider.get("aig");var policy=RoutingPolicyTest.fixture();
            var root=tracer.spanBuilder("agent.request").startSpan();
            try(Scope ignored=root.makeCurrent()){
                for(var target:List.of("eu","outside")){
                    var span=tracer.spanBuilder("route.check").startSpan();
                    try{
                        var result=policy.reserve("a",Classification.INTERNAL,target,1);
                        span.setAttribute("policy.revision","fixture-v1");
                        span.setAttribute("policy.reason",result.reason().name());
                        span.setAttribute("route.allowed",result.allowed());
                    }finally{span.end();}
                }
            }finally{root.end();}
            var spans=exporter.getFinishedSpanItems();
            assertEquals(3,spans.size());assertEquals(1,spans.stream().map(s->s.getTraceId()).distinct().count());
            var checks=spans.stream().filter(s->s.getName().equals("route.check")).toList();
            assertEquals(Set.of("ALLOWED","RESIDENCY"),new HashSet<>(checks.stream()
                    .map(s->s.getAttributes().get(AttributeKey.stringKey("policy.reason"))).toList()));
            for(var check:checks){
                assertEquals(root.getSpanContext().getSpanId(),check.getParentSpanId());
                assertEquals(3,check.getAttributes().size());
                assertEquals("fixture-v1",check.getAttributes().get(AttributeKey.stringKey("policy.revision")));
            }
        }
    }
}
