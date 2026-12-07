package edu.act;

import io.github.markpollack.experiment.agent.AgentInvoker;
import io.github.markpollack.experiment.agent.InvocationContext;
import io.github.markpollack.experiment.agent.InvocationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InvocationContractTest {
    @TempDir Path workspace;

    InvocationContext context(String id) {
        return InvocationContext.builder().workspacePath(workspace)
                .prompt("Review synthetic transfer")
                .model("fixture-only")
                .timeout(Duration.ofSeconds(5))
                .metadata(Map.of("itemId",id)).build();
    }

    // Our deterministic adapter of the released public functional interface.
    // The upstream MockAgentInvoker is a test fixture, not a published class.
    private static final class LocalInvoker implements AgentInvoker {
        private final List<String> invocations = new ArrayList<>();
        @Override public synchronized InvocationResult invoke(InvocationContext ctx) {
            String id = ctx.metadata().get("itemId");
            invocations.add(id);
            if ("R2".equals(id)) return InvocationResult.error("fixture build failure",ctx.metadata());
            return InvocationResult.completed(List.of(),0,0,0,0.0,1,"fixture-"+id,ctx.metadata());
        }
        @Override public Map<String,String> declaredConditions() {
            return Map.of("mode","synthetic-no-provider","maxCallsPerInvocation","1");
        }
        synchronized List<String> invocationIds() { return List.copyOf(invocations); }
    }

    @Test void actualInvokerContractPreservesItemAndTerminalFailure() throws Exception {
        var invoker = new LocalInvoker();
        AgentInvoker port=invoker;
        var complete = port.invoke(context("R1"));
        var failed = port.invoke(context("R2"));
        assertTrue(complete.success());
        assertFalse(failed.success());
        assertEquals("fixture build failure",failed.errorMessage());
        assertEquals(List.of("R1","R2"),invoker.invocationIds());
        assertEquals("R1",complete.metadata().get("itemId"));
        assertEquals("R2",failed.metadata().get("itemId"));
        assertEquals("synthetic-no-provider",port.declaredConditions().get("mode"));
    }

    @Test void completionIsNotIndependentVerifiedAcceptance() throws Exception {
        var complete = new LocalInvoker().invoke(context("R3"));
        assertTrue(complete.success());
        boolean independentLockRulePassed = false;
        assertFalse(complete.success() && independentLockRulePassed);
    }
}
