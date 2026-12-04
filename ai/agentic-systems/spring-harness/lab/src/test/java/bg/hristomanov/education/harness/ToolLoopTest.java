package bg.hristomanov.education.harness;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallConfirmationRequiredException;
import org.springframework.ai.model.tool.ToolCallDecision;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallLimitExceededException;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import static org.junit.jupiter.api.Assertions.*;

class ToolLoopTest {
    public static final class FixtureTools {
        final AtomicInteger reads = new AtomicInteger();
        final AtomicInteger confirmations = new AtomicInteger();

        @Tool(name = "lookup", description = "Read fixture value")
        public String lookup(String product) { reads.incrementAndGet(); return "P1".equals(product) ? "14900" : "unknown"; }

        @Tool(name = "confirm", description = "Confirm synthetic proposal", requiresConfirmation = true)
        public String confirm(String product) { confirmations.incrementAndGet(); return "confirmed " + product; }
    }

    private static AssistantMessage.ToolCall call(String id, String name) {
        return new AssistantMessage.ToolCall(id, "function", name, "{\"product\":\"P1\"}");
    }

    private static ChatResponse response(AssistantMessage.ToolCall... calls) {
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder()
                .content("").toolCalls(List.of(calls)).build())));
    }

    private static Prompt prompt(FixtureTools tools) {
        return new Prompt(List.of(new UserMessage("fixture")),
                ToolCallingChatOptions.builder().toolCallbacks(
                        MethodToolCallbackProvider.builder().toolObjects(tools).build().getToolCallbacks()).build());
    }

    private static ToolCallingManager manager() {
        return ToolCallingManager.builder().resolutionFallbackEnabled(false).build();
    }

    @Test void realAdvisorLoopsAndFeedsActualToolResponseBackToModel() {
        FixtureTools tools = new FixtureTools();
        AtomicInteger calls = new AtomicInteger();
        ChatModel model = p -> {
            if (calls.incrementAndGet() == 1) return response(call("read-1", "lookup"));
            assertTrue(p.getInstructions().stream().filter(ToolResponseMessage.class::isInstance)
                    .map(ToolResponseMessage.class::cast).flatMap(m -> m.getResponses().stream())
                    .anyMatch(r -> r.id().equals("read-1") && r.responseData().contains("14900")));
            return new ChatResponse(List.of(new Generation(new AssistantMessage("EUR 149.00"))));
        };
        ChatClient client = ChatClient.builder(new ToolAwareModel(model)).defaultTools(tools).defaultAdvisors(
                ToolCallingAdvisor.builder().toolCallingManager(manager()).build()).build();
        assertEquals("EUR 149.00", client.prompt("fixture").call().content());
        assertEquals(2, calls.get());
        assertEquals(1, tools.reads.get());
        assertEquals(0, tools.confirmations.get());
    }

    @Test void realManagerPausesWholeReplyBeforeAnyToolExecutes() {
        FixtureTools tools = new FixtureTools();
        ToolCallConfirmationRequiredException pause = assertThrows(ToolCallConfirmationRequiredException.class,
                () -> manager().executeToolCalls(prompt(tools), response(call("r", "lookup"), call("c", "confirm"))));
        assertTrue(pause.getToolCallIds().contains("c"));
        assertEquals(0, tools.reads.get());
        assertEquals(0, tools.confirmations.get());
    }

    @Test void actualAdvisorReturnsPendingCallWithoutRunningEitherTool() {
        FixtureTools tools = new FixtureTools();
        AtomicInteger modelCalls = new AtomicInteger();
        ChatModel model = p -> {
            modelCalls.incrementAndGet();
            return response(call("r", "lookup"), call("c", "confirm"));
        };
        ChatResponse paused = ChatClient.builder(new ToolAwareModel(model)).defaultTools(tools).defaultAdvisors(
                ToolCallingAdvisor.builder().toolCallingManager(manager()).build()).build()
                .prompt("fixture").call().chatResponse();
        assertTrue(ToolCallDecisions.isAwaitingDecision(paused));
        assertEquals(1, modelCalls.get());
        assertEquals(0, tools.reads.get());
        assertEquals(0, tools.confirmations.get());
    }

    @Test void resumeWithFreshManagerExecutesOnlyAllowedCall() {
        FixtureTools tools = new FixtureTools();
        Prompt original = prompt(tools);
        ChatResponse paused = response(call("r", "lookup"), call("c", "confirm"));
        assertThrows(ToolCallConfirmationRequiredException.class,
                () -> manager().executeToolCalls(original, paused));
        ToolExecutionResult resumed = manager().executeToolCalls(original, paused,
                ToolCallDecisions.of(ToolCallDecision.allow("r"), ToolCallDecision.deny("c", "Not approved")));
        assertEquals(1, tools.reads.get());
        assertEquals(0, tools.confirmations.get());
        ToolResponseMessage results = assertInstanceOf(ToolResponseMessage.class, resumed.conversationHistory().getLast());
        assertEquals(2, results.getResponses().size());
        assertTrue(results.getResponses().stream().anyMatch(r -> r.id().equals("c")
                && r.responseData().contains("Not approved")));
    }

    @Test void incompleteDecisionsOrUnknownCallIdsRejectBeforeSideEffect() {
        FixtureTools tools = new FixtureTools();
        Prompt original = prompt(tools);
        ChatResponse paused = response(call("r", "lookup"), call("c", "confirm"));
        assertThrows(IllegalArgumentException.class, () -> manager().executeToolCalls(original, paused,
                ToolCallDecisions.of(ToolCallDecision.allow("r"))));
        assertThrows(IllegalArgumentException.class, () -> manager().executeToolCalls(original, paused,
                ToolCallDecisions.of(ToolCallDecision.allow("r"), ToolCallDecision.allow("wrong"))));
        assertEquals(0, tools.reads.get());
        assertEquals(0, tools.confirmations.get());
    }

    @Test void confirmedCallCanRunButFrameworkDecisionIsNotIdempotency() {
        FixtureTools tools = new FixtureTools();
        Prompt original = prompt(tools);
        ChatResponse paused = response(call("c", "confirm"));
        ToolCallDecisions decisions = ToolCallDecisions.of(ToolCallDecision.allow("c"));
        manager().executeToolCalls(original, paused, decisions);
        manager().executeToolCalls(original, paused, decisions);
        // Deliberate negative control: no durable domain guard on this fake method.
        assertEquals(2, tools.confirmations.get());
    }

    @Test void toolLimitStopsRepeatedCallAcrossActualManagerHistory() {
        FixtureTools tools = new FixtureTools();
        Prompt initial = prompt(tools);
        ToolCallingManager limited = ToolCallingManager.builder().maxCallsPerTool(1)
                .maxTotalToolCalls(2).resolutionFallbackEnabled(false).build();
        ToolExecutionResult first = limited.executeToolCalls(initial, response(call("r1", "lookup")));
        Prompt next = new Prompt(first.conversationHistory(), initial.getOptions());
        assertThrows(ToolCallLimitExceededException.class,
                () -> limited.executeToolCalls(next, response(call("r2", "lookup"))));
        assertEquals(1, tools.reads.get());
    }
}
