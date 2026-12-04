package bg.hristomanov.education.harness;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.toolsearch.ToolSearchToolCallingAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.YesNoAnswer;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.toolsearch.ToolReference;
import org.springframework.ai.tool.toolsearch.ToolSearchRequest;
import org.springframework.ai.tool.toolsearch.index.decision.DecisionToolIndex;
import org.springframework.ai.tool.toolsearch.index.regex.RegexToolIndex;
import static org.junit.jupiter.api.Assertions.*;

class ToolDiscoveryTest {
    public static final class Tools {
        final AtomicInteger reads = new AtomicInteger();
        @Tool(name = "lookup", description = "Lookup catalog price")
        public String lookup(String product) { reads.incrementAndGet(); return "14900"; }
        @Tool(name = "weather", description = "Weather fixture")
        public String weather(String city) { throw new AssertionError("Unexpected tool"); }
    }

    private static ChatResponse call(String id, String tool, String json) {
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(id, "function", tool, json))).build())));
    }

    @Test void actualToolSearchAdvisorDisclosesOnlyDiscoveredToolOnNextRound() throws Exception {
        Tools tools = new Tools();
        AtomicInteger round = new AtomicInteger();
        try (RegexToolIndex index = new RegexToolIndex()) {
            ChatModel model = prompt -> {
                Set<String> names = ((ToolCallingChatOptions) prompt.getOptions()).getToolCallbacks().stream()
                        .map(c -> c.getToolDefinition().name()).collect(Collectors.toSet());
                int n = round.incrementAndGet();
                if (n == 1) {
                    assertEquals(Set.of("toolSearchTool"), names);
                    return call("search", "toolSearchTool", "{\"query\":\"lookup\",\"maxResults\":1}");
                }
                if (n == 2) {
                    assertEquals(Set.of("toolSearchTool", "lookup"), names);
                    return call("read", "lookup", "{\"product\":\"P1\"}");
                }
                assertEquals(3, n);
                return new ChatResponse(List.of(new Generation(new AssistantMessage("EUR 149.00"))));
            };
            ChatClient client = ChatClient.builder(new ToolAwareModel(model)).defaultTools(tools).defaultAdvisors(
                    ToolSearchToolCallingAdvisor.builder().toolIndex(index).sessionIdKeyName("trusted-scope")
                            .toolCallingManager(ToolCallingManager.builder().resolutionFallbackEnabled(false).build())
                            .maxResults(1).build()).build();
            assertEquals("EUR 149.00", client.prompt("fixture")
                    .advisors(a -> a.param("trusted-scope", "session-a")).call().content());
            assertEquals(3, round.get());
            assertEquals(1, tools.reads.get());
        }
    }

    @Test void regexIndexKeepsSessionCatalogsSeparateAndSupportsExplicitEviction() throws Exception {
        try (RegexToolIndex index = new RegexToolIndex()) {
            index.indexTool("a", new ToolReference("lookup", null, "lookup catalog"));
            index.indexTool("b", new ToolReference("lookupPrivate", null, "lookup private"));
            assertEquals(List.of("lookup"), index.search(new ToolSearchRequest("a", "lookup", 5, null))
                    .toolReferences().stream().map(ToolReference::toolName).toList());
            assertTrue(index.search(new ToolSearchRequest("unknown", "lookup", 5, null)).toolReferences().isEmpty());
            index.clearIndex("a");
            assertEquals(0, index.size("a"));
            assertEquals(1, index.size("b"));
        }
    }

    @Test void actualDecisionIndexCanAbstainAndEmptySessionNeverCallsModel() {
        AtomicInteger calls = new AtomicInteger();
        DecisionModel model = prompt -> {
            calls.incrementAndGet();
            return DecisionResponse.builder(prompt).answer(DecisionToolIndex.APPLICABILITY_QUESTION,
                    YesNoAnswer.builder().probability(.2).build()).build();
        };
        DecisionToolIndex index = DecisionToolIndex.builder(model).applicabilityThreshold(.7).build();
        assertTrue(index.search(new ToolSearchRequest("missing", "fixture", 5, null)).toolReferences().isEmpty());
        assertEquals(0, calls.get());
        index.indexTool("a", new ToolReference("lookup", null, "lookup price"));
        assertTrue(index.search(new ToolSearchRequest("a", "unrelated request", 5, null)).toolReferences().isEmpty());
        assertEquals(1, calls.get());
    }
}
