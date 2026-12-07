package edu.act;

import io.github.markpollack.workflow.batch.durable.DurableWorkflows;
import io.github.markpollack.workflow.batch.durable.ExecutionCompatibility;
import io.github.markpollack.workflow.batch.durable.RunSnapshot;
import io.github.markpollack.workflow.batch.durable.StepRegistry;
import io.github.markpollack.workflow.batch.durable.WorkflowRefusal;
import io.github.markpollack.workflow.flows.Step;
import io.github.markpollack.workflow.flows.StepContext;
import io.github.markpollack.workflow.flows.Workflows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.markpollack.workflow.flows.compiler.WorkflowModel.Terminal.SUCCEEDED;
import static org.junit.jupiter.api.Assertions.*;

public class DurableControlTest {
    @TempDir Path dir;
    public record Request(String revision, int failed) {}
    public record Evidence(String revision, int failed) {}
    public record Decision(String revision, boolean eligible) {}

    public static final class Collect implements Step<Request, Evidence> {
        final AtomicInteger calls = new AtomicInteger();
        public Evidence execute(StepContext context, Request request) {
            calls.incrementAndGet();
            return new Evidence(request.revision(), request.failed());
        }
    }

    public static final class Review implements Step<Evidence, Decision> {
        final AtomicInteger calls = new AtomicInteger();
        private final int allowedFailures;
        Review(int allowedFailures) { this.allowedFailures = allowedFailures; }
        public Decision execute(StepContext context, Evidence evidence) {
            calls.incrementAndGet();
            return new Decision(evidence.revision(), evidence.failed() <= allowedFailures);
        }
    }

    @Test void durableCompletionReopensWithoutReExecutingAndConflictingInputRefuses() {
        var collect = new Collect();
        var review = new Review(0);
        var wf = Workflows.define("control-review").then(collect).then(review).terminate(SUCCEEDED).build();
        var registry = StepRegistry.builder().register("collect",collect).register("review",review).build();
        var compatibility = new ExecutionCompatibility("act-review","fixture-v1",Map.of("allowed","0"));
        var store = dir.resolve("runs");
        String id;
        try (var runtime = DurableWorkflows.open(store,registry,compatibility)) {
            var admitted = runtime.start(wf,"same",new Request("r17",1));
            id = admitted.runId();
            assertEquals(0,collect.calls.get());
            assertEquals(0,review.calls.get());
            assertEquals(id,runtime.start(wf,"same",new Request("r17",1)).runId());
            assertThrows(WorkflowRefusal.class,() -> runtime.start(wf,"same",new Request("r18",0)));
            assertEquals(RunSnapshot.Status.SUCCEEDED,runtime.resume(id,wf).status());
            assertEquals(new Decision("r17",false),runtime.result(id,wf));
        }
        try (var reopened = DurableWorkflows.open(store,registry,compatibility)) {
            assertEquals(RunSnapshot.Status.SUCCEEDED,reopened.resume(id,wf).status());
            assertEquals(new Decision("r17",false),reopened.result(id,wf));
            assertEquals(1,collect.calls.get());
            assertEquals(1,review.calls.get());
        }
    }

    @Test void separatePolicyDeploymentChangesLocalOutcomeWithoutChangingWorkflowShape() {
        for (int allowed : new int[]{0,1}) {
            var collect = new Collect();
            var review = new Review(allowed);
            var wf = Workflows.define("control-review").then(collect).then(review).terminate(SUCCEEDED).build();
            var registry = StepRegistry.builder().register("collect",collect).register("review",review).build();
            var compatibility = new ExecutionCompatibility("act-review","fixture-policy-"+allowed,Map.of("allowed",""+allowed));
            try (var runtime = DurableWorkflows.open(dir.resolve("policy-"+allowed),registry,compatibility)) {
                var run = runtime.start(wf,"review",new Request("r17",1));
                assertEquals(RunSnapshot.Status.SUCCEEDED,runtime.resume(run.runId(),wf).status());
                // Permissive policy is a synthetic negative control, never an approved gate.
                assertEquals(new Decision("r17",allowed==1),runtime.result(run.runId(),wf));
                assertEquals(1,review.calls.get());
            }
        }
    }
}
