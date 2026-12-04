package bg.hristomanov.education.harness;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.GuardrailRefusal;
import static org.junit.jupiter.api.Assertions.*;

class AdvisorLoopTest {
    public record Quote(String product, int cents) {}

    private static ChatResponse text(String value) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(value))));
    }

    private record TraceAdvisor(String name, int order, List<String> trace) implements CallAdvisor {
        @Override public String getName() { return name; }
        @Override public int getOrder() { return order; }
        @Override public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
            trace.add(name + ":before");
            ChatClientResponse response = chain.nextCall(request);
            trace.add(name + ":after");
            return response;
        }
    }

    private record RepeatAdvisor(String name, int order, int rounds, List<String> trace) implements CallAdvisor {
        @Override public String getName() { return name; }
        @Override public int getOrder() { return order; }

        // tag::recursive-copy[]
        @Override public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
            trace.add(name + ":enter");
            ChatClientResponse result = null;
            for (int i = 0; i < rounds; i++) {
                result = chain.copy(this).nextCall(request);
            }
            return java.util.Objects.requireNonNull(result);
        }
        // end::recursive-copy[]
    }

    @Test void orderAndRecursiveCopyOnlyRepeatDownstreamAdvisors() {
        List<String> trace = new ArrayList<>();
        ChatModel model = prompt -> { trace.add("model"); return text("done"); };
        ChatClient client = ChatClient.builder(model).defaultAdvisors(
                new TraceAdvisor("inner", 40, trace), new RepeatAdvisor("loop", 20, 2, trace),
                new TraceAdvisor("outer", 10, trace)).build();
        assertEquals("done", client.prompt("fixture").call().content());
        assertEquals(List.of("outer:before", "loop:enter", "inner:before", "model", "inner:after",
                "inner:before", "model", "inner:after", "outer:after"), trace);
    }

    @Test void nestedLoopsMultiplyModelCallsAndKeepOuterAdvisorOnce() {
        List<String> trace = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        ChatModel model = prompt -> { calls.incrementAndGet(); return text("done"); };
        ChatClient client = ChatClient.builder(model).defaultAdvisors(
                new TraceAdvisor("outer", 10, trace), new RepeatAdvisor("A", 20, 2, trace),
                new RepeatAdvisor("B", 30, 3, trace)).build();
        assertEquals("done", client.prompt("fixture").call().content());
        assertEquals(6, calls.get());
        assertEquals(List.of("outer:before", "A:enter", "B:enter", "B:enter", "outer:after"), trace);
    }

    @Test void realStructuredOutputValidatorRetriesSchemaMismatchThenConverts() {
        AtomicInteger calls = new AtomicInteger();
        ChatModel model = prompt -> text(calls.incrementAndGet() == 1
                ? "{\"product\":\"P1\",\"cents\":\"not-a-number\"}"
                : "{\"product\":\"P1\",\"cents\":14900}");
        ChatClient client = ChatClient.builder(model).defaultAdvisors(
                StructuredOutputValidationAdvisor.builder().outputType(Quote.class)
                        .maxRepeatAttempts(1).build()).build();
        assertEquals(new Quote("P1", 14900), client.prompt("Return quote").call().entity(Quote.class));
        assertEquals(2, calls.get());
    }

    @Test void structurallyValidQuoteStillRequiresIndependentBusinessValidation() {
        ChatModel model = prompt -> text("{\"product\":\"P1\",\"cents\":1}");
        Quote result = ChatClient.create(model).prompt("Return quote").call().entity(Quote.class);
        assertEquals(new Quote("P1", 1), result);
        assertNotEquals(new Quote("P1", 14900), result, "JSON shape is not the price oracle");
    }

    @Test void markedGuardrailRefusalIsNotRetriedBySchemaValidator() {
        AtomicInteger calls = new AtomicInteger();
        ChatModel model = prompt -> {
            calls.incrementAndGet();
            return new ChatResponse(List.of(GuardrailRefusal.generation("Not permitted")));
        };
        ChatClient client = ChatClient.builder(model).defaultAdvisors(
                StructuredOutputValidationAdvisor.builder().outputType(Quote.class)
                        .maxRepeatAttempts(3).build()).build();
        ChatResponse result = client.prompt("fixture").call().chatResponse();
        assertTrue(GuardrailRefusal.isRefusal(result));
        assertEquals(1, calls.get());
    }
}
