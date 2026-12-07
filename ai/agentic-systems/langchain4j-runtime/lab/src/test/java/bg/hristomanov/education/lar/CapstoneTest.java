package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.*;
import dev.langchain4j.agentic.observability.AgentListener;
import dev.langchain4j.agentic.observability.AgentMonitor;
import dev.langchain4j.agentic.observability.AgentInvocationError;
import dev.langchain4j.agentic.observability.AgentResponse;
import dev.langchain4j.agentic.observability.HtmlReportGenerator;
import dev.langchain4j.service.V;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.lar.Fixture.*;

@Timeout(30)
class CapstoneTest {
    public static final class ReviewCandidate {
        final AtomicInteger calls;final boolean improves;
        ReviewCandidate(AtomicInteger c,boolean i){calls=c;improves=i;}
        @Agent(name="reviewCandidate",outputKey="candidate") public String review(@V("quote") String q){
            assertEquals(QUOTE,q);return calls.incrementAndGet()>=2&&improves?q:"P1:1:3";
        }
    }
    public static final class Publish {
        final AtomicInteger calls;Publish(AtomicInteger c){calls=c;}
        @Agent(name="publishVerified",outputKey="proposal") public String publish(@V("quote") String quote,@V("candidate") String candidate){
            if(!QUOTE.equals(quote)||!QUOTE.equals(candidate))return UNKNOWN;
            calls.incrementAndGet();return quote;
        }
    }
    static UntypedAgent system(Executor pool,List<String> receipts,AtomicInteger reviews,AtomicInteger published,boolean improves,AgentMonitor monitor,AgentListener listener){
        var parallel=AgenticServices.parallelBuilder().name("catalogReads")
            .subAgents(new Price(receipts),new Stock(receipts)).executor(pool).outputKey("quote").output(Fixture::verified).build();
        var loop=AgenticServices.loopBuilder().name("boundedReview").subAgents(new ReviewCandidate(reviews,improves))
            .maxIterations(3).exitCondition(s->QUOTE.equals(s.readState("candidate",""))).outputKey("candidate").build();
        // 1.22.0: direct non-AI children do not inherit listeners from setParent.
        // Register on the leaf explicitly; retain the independent publication counter.
        var publisher=new Publish(published);
        var leaf=AgenticServices.nonAiAgentBuilder(scope->publisher.publish(scope.readState("quote",""),scope.readState("candidate","")))
            .name("publishVerified").inputKeys(String.class,"quote",String.class,"candidate").outputType(String.class)
            .outputKey("proposal").listener(monitor).listener(listener).build();
        return AgenticServices.sequenceBuilder().name("quoteCapstone").subAgents(parallel,loop,leaf)
            .outputKey("proposal").listener(monitor).listener(listener).build();
    }
    static AgentListener observe(List<String> events){
        return new AgentListener(){
            @Override public boolean inheritedBySubagents(){return true;}
            @Override public void afterAgentInvocation(AgentResponse response){events.add(response.agentName());}
        };
    }
    @Test void actualNestedWorkflowMonitorAndHtmlArtifactReflectVerifiedExecution()throws Exception{
        var receipts=Collections.synchronizedList(new ArrayList<String>());var events=Collections.synchronizedList(new ArrayList<String>());
        var reviews=new AtomicInteger();var published=new AtomicInteger();var monitor=new AgentMonitor();
        try(var pool=Executors.newFixedThreadPool(2)){
            var flow=system(pool,receipts,reviews,published,true,monitor,observe(events));
            assertEquals(QUOTE,flow.invoke(Map.of("product",PRODUCT)));assertEquals(2,reviews.get());assertEquals(1,published.get());
            assertEquals(Set.of("price","stock"),Set.copyOf(receipts));
            assertTrue(events.containsAll(List.of("price","stock","reviewCandidate","publishVerified")),events.toString());
            assertEquals(1,monitor.successfulExecutions().size());
            var exec=monitor.successfulExecutions().getFirst();assertTrue(exec.done());assertFalse(exec.hasError());
            var root=exec.topLevelInvocations();assertEquals(3,root.nestedInvocations().size());assertEquals(QUOTE,root.output());
            assertEquals(List.of("catalogReads","boundedReview","publishVerified"),root.nestedInvocations().stream().map(n->n.agent().name()).toList());
            assertEquals(2,root.nestedInvocations().get(0).nestedInvocations().size());
            assertEquals(2,root.nestedInvocations().get(1).nestedInvocations().size());
            assertEquals(QUOTE,root.nestedInvocations().get(2).output());
            assertTrue(root.duration().toNanos()>=0);
            Path report=Path.of("target","lar-report.html");Files.createDirectories(report.getParent());HtmlReportGenerator.generateReport(monitor,report);
            String html=Files.readString(report);assertTrue(html.toLowerCase(Locale.ROOT).contains("<html"));assertTrue(html.contains("catalogReads")&&html.contains("boundedReview")&&html.contains("publishVerified"));
            System.out.println("LAR_HTML_REPORT_PASS bytes="+Files.size(report));
        }
    }
    @Test void actualCapstoneExhaustedReviewNeverPublishesVerifiedProposal(){
        var receipts=Collections.synchronizedList(new ArrayList<String>());var reviews=new AtomicInteger();var published=new AtomicInteger();
        var monitor=new AgentMonitor();
        try(var pool=Executors.newFixedThreadPool(2)){
            var flow=system(pool,receipts,reviews,published,false,monitor,observe(Collections.synchronizedList(new ArrayList<>())));
            assertEquals(UNKNOWN,flow.invoke(Map.of("product",PRODUCT)));assertEquals(3,reviews.get());assertEquals(0,published.get());
        }
    }
    @Test void actualInheritedFailureListenerRecordsFailureWithoutSuccess(){
        var errors=new AtomicInteger();var monitor=new AgentMonitor();
        var listener=new AgentListener(){
            @Override public boolean inheritedBySubagents(){return true;}
            @Override public void onAgentInvocationError(AgentInvocationError error){errors.incrementAndGet();}
        };
        var flow=AgenticServices.sequenceBuilder().subAgents(new WorkflowRuntimeTest.BrokenStock()).outputKey("stock")
            .listener(monitor).listener(listener).build();
        assertThrows(RuntimeException.class,()->flow.invoke(Map.of("product",PRODUCT)));
        assertTrue(errors.get()>0);assertTrue(monitor.successfulExecutions().isEmpty());assertFalse(monitor.failedExecutions().isEmpty());
    }
}
