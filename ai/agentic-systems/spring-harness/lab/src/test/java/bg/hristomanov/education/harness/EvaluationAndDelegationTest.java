package bg.hristomanov.education.harness;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.GuardrailRefusal;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.YesNoAnswer;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.augment.AugmentedToolCallbackProvider;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import static org.junit.jupiter.api.Assertions.*;

class EvaluationAndDelegationTest {
    public record SelectionNote(String justification) {}

    public static final class Catalog {
        private final AtomicInteger calls = new AtomicInteger();
        @Tool(description = "Read fixture price")
        public String lookup(String product) {
            calls.incrementAndGet();
            return product.equals("P1") ? "14900" : "unknown";
        }
    }

    private static ChatResponse text(String value) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(value))));
    }

    @Test void actualAugmentedCallbackSeparatesDiagnosticArgumentFromBusinessInput() {
        Catalog catalog = new Catalog();
        AtomicReference<SelectionNote> note = new AtomicReference<>();
        ToolCallback callback = AugmentedToolCallbackProvider.<SelectionNote>builder()
                .toolObject(catalog).argumentType(SelectionNote.class)
                .argumentConsumer(event -> note.set(event.arguments()))
                .removeExtraArgumentsAfterProcessing(true).build().getToolCallbacks()[0];
        assertTrue(callback.getToolDefinition().inputSchema().contains("justification"));
        assertTrue(callback.call("{\"product\":\"P1\",\"justification\":\"catalog lookup\"}").contains("14900"));
        assertEquals(new SelectionNote("catalog lookup"), note.get());
        assertEquals(1, catalog.calls.get());
    }

    // Only read-only generation: never wrap a write-capable tool loop in this retry.
    private record BoundedJudge(DecisionModel judge, int maxAttempts) implements CallAdvisor {
        @Override public String getName() { return "fixture-judge"; }
        @Override public int getOrder() { return 10; }
        @Override public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
            for (int attempt = 0; attempt < maxAttempts; attempt++) {
                ChatClientResponse response = chain.copy(this).nextCall(request);
                ChatResponse chat = response.chatResponse();
                if (GuardrailRefusal.isRefusal(chat) || chat.hasToolCalls()) return response;
                String candidate = chat.getResult().getOutput().getText();
                DecisionPrompt evaluation = DecisionPrompt.builder().text(candidate)
                        .question("supported", YesNoQuestion.of("Is the candidate supported?")).build();
                DecisionResponse verdict = judge.call(evaluation);
                if (verdict.getAnswer("supported") instanceof YesNoAnswer answer
                        && answer.getProbability() >= .9) return response;
            }
            throw new IllegalStateException("No accepted candidate within budget");
        }
    }

    @Test void decisionJudgeRetriesWithinBudgetAndIndependentOracleChecksResult() {
        AtomicInteger generated = new AtomicInteger(), judged = new AtomicInteger();
        ChatModel model = prompt -> text(generated.incrementAndGet() == 1 ? "uncertain" : "EUR 149");
        DecisionModel judge = prompt -> DecisionResponse.builder(prompt)
                .answer("supported", YesNoAnswer.builder()
                        .probability(judged.incrementAndGet() == 1 ? .2 : .95).build()).build();
        String answer = ChatClient.builder(model).defaultAdvisors(new BoundedJudge(judge, 2))
                .build().prompt("fixture").call().content();
        assertEquals("EUR 149", answer);
        assertEquals(2, generated.get());
        assertEquals(2, judged.get());
    }

    @Test void lowScoresNeverProduceSuccessAfterBudgetIsExhausted() {
        AtomicInteger generated = new AtomicInteger();
        DecisionModel judge = prompt -> DecisionResponse.builder(prompt)
                .answer("supported", YesNoAnswer.builder().probability(.1).build()).build();
        ChatClient client = ChatClient.builder(prompt -> {
            generated.incrementAndGet(); return text("unsupported");
        }).defaultAdvisors(new BoundedJudge(judge, 2)).build();
        assertThrows(IllegalStateException.class, () -> client.prompt("fixture").call().content());
        assertEquals(2, generated.get());
    }

    @Test void refusalDoesNotTriggerJudgeOrRetry() {
        AtomicInteger generated = new AtomicInteger();
        ChatClient client = ChatClient.builder(prompt -> {
            generated.incrementAndGet();
            return new ChatResponse(List.of(GuardrailRefusal.generation("Not permitted")));
        }).defaultAdvisors(new BoundedJudge(prompt -> {
            throw new AssertionError("Refusal is not a candidate");
        }, 3)).build();
        assertTrue(GuardrailRefusal.isRefusal(client.prompt("fixture").call().chatResponse()));
        assertEquals(1, generated.get());
    }

    public static final class Delegate {
        private final ChatClient child;
        Delegate(ChatClient child) { this.child = child; }
        @Tool(description = "Delegate a read-only catalog question")
        public String research(String product) {
            if (!"P1".equals(product)) throw new IllegalArgumentException("Unapproved product");
            return child.prompt("Find fixture price for " + product).call().content();
        }
    }

    @Test void actualNestedChatClientsSegregateContextAndReturnOnlySummary() {
        AtomicInteger childCalls = new AtomicInteger(), parentCalls = new AtomicInteger();
        ChatClient child = ChatClient.create(prompt -> {
            childCalls.incrementAndGet();
            assertFalse(prompt.getContents().contains("parent-only-marker"));
            assertTrue(prompt.getContents().contains("P1"));
            return text("EUR 149");
        });
        ChatModel parent = prompt -> {
            if (parentCalls.incrementAndGet() == 1) {
                return new ChatResponse(List.of(new Generation(AssistantMessage.builder().content("")
                        .toolCalls(List.of(new AssistantMessage.ToolCall("delegate", "function", "research",
                                "{\"product\":\"P1\"}"))).build())));
            }
            assertTrue(prompt.getContents().contains("EUR 149") ||
                    prompt.getInstructions().stream().anyMatch(m -> m.toString().contains("EUR 149")));
            return text("Final: EUR 149");
        };
        String result = ChatClient.builder(new ToolAwareModel(parent)).defaultTools(new Delegate(child))
                .defaultAdvisors(ToolCallingAdvisor.builder()
                        .toolCallingManager(ToolCallingManager.builder().resolutionFallbackEnabled(false).build())
                        .build())
                .build().prompt("parent-only-marker: quote P1").call().content();
        assertEquals("Final: EUR 149", result);
        assertEquals(2, parentCalls.get());
        assertEquals(1, childCalls.get());
    }
}
