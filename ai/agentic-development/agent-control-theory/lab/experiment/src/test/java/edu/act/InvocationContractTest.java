package edu.act;

import io.github.markpollack.experiment.agent.InvocationContext;
import io.github.markpollack.experiment.agent.InvocationResult;
import io.github.markpollack.experiment.agent.MockAgentInvoker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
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

    @Test void realMockInvokerPreservesItemAndTerminalFailure() throws Exception {
        var invoker = new MockAgentInvoker()
                .onItem("R2",InvocationResult.error("fixture build failure",Map.of()));
        var complete = invoker.invoke(context("R1"));
        var failed = invoker.invoke(context("R2"));
        assertTrue(complete.success());
        assertFalse(failed.success());
        assertEquals("fixture build failure",failed.errorMessage());
        assertEquals(2,invoker.invocationCount());
        assertEquals("R1",invoker.invocations().get(0).metadata().get("itemId"));
        assertEquals("R2",invoker.invocations().get(1).metadata().get("itemId"));
    }

    @Test void completionIsNotIndependentVerifiedAcceptance() throws Exception {
        var complete = new MockAgentInvoker().invoke(context("R3"));
        assertTrue(complete.success());
        boolean independentLockRulePassed = false; // authored negative oracle
        assertFalse(complete.success() && independentLockRulePassed);
    }
}
