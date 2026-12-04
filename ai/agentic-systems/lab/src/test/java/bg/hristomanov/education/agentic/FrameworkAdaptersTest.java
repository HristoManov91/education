package bg.hristomanov.education.agentic;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.agentic.AgenticServices;
import dev.langchain4j.agentic.patterns.decisionrouter.DecisionRouterPlanner;
import dev.langchain4j.agentic.planner.Action;
import dev.langchain4j.agentic.planner.AgentInstance;
import dev.langchain4j.agentic.planner.InitPlanningContext;
import dev.langchain4j.agentic.planner.Planner;
import dev.langchain4j.agentic.planner.PlanningContext;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.decision.DecisionModel;
import dev.langchain4j.model.decision.response.DecisionResponse;
import dev.langchain4j.model.decision.response.YesNoAnswer;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.Generation;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

public class FrameworkAdaptersTest {
    public interface Price {
        @UserMessage("Find price for {{product}}")
        @Agent(name="price", outputKey="price")
        String price(@V("product") String product);
    }
    public interface Quote {
        @UserMessage("Format quote for {{price}}")
        @Agent(name="quote", outputKey="quote")
        String quote(@V("price") String price);
    }
    public interface QuoteFlow {
        @Agent(name="quoteFlow", outputKey="quote")
        String quote(@V("product") String product);
    }
    public interface Billing {
        @UserMessage("Billing: {{request}}")
        @Agent(name="billing", description="Payments and invoices", outputKey="billing")
        String billing(@V("request") String request);
    }
    public interface Support {
        @UserMessage("Support: {{request}}")
        @Agent(name="support", description="Order problems", outputKey="support")
        String support(@V("request") String request);
    }
    public interface Router {
        @Agent
        Map<String, String> route(@V("request") String request);
    }

    private ChatModel scripted(String expected, String answer, AtomicInteger calls) {
        return new ChatModel() {
            @Override public ChatResponse doChat(ChatRequest request) {
                assertTrue(request.messages().stream().anyMatch(m -> m.toString().contains(expected)));
                calls.incrementAndGet();
                return ChatResponse.builder().aiMessage(AiMessage.from(answer)).build();
            }
        };
    }

    private QuoteFlow flow(boolean custom, AtomicInteger factories, AtomicInteger priceCalls, AtomicInteger quoteCalls) {
        Price price = AgenticServices.agentBuilder(Price.class).chatModel(scripted("P1", "14900", priceCalls)).build();
        Quote quote = AgenticServices.agentBuilder(Quote.class).chatModel(scripted("14900", "EUR 149.00", quoteCalls)).build();
        if (!custom) return AgenticServices.sequenceBuilder(QuoteFlow.class).subAgents(price, quote).build();
        return AgenticServices.plannerBuilder(QuoteFlow.class)
                .planner(() -> {
                    factories.incrementAndGet();
                    return new Planner() {
                        private List<AgentInstance> children;
                        private int cursor;
                        @Override public void init(InitPlanningContext context) { children = context.subagents(); }
                        @Override public Action nextAction(PlanningContext context) {
                            return cursor < children.size() ? call(children.get(cursor++)) : done();
                        }
                    };
                }).subAgents(price, quote).build();
    }

    @Test void realLangChain4jSequencePassesAgenticScopeOutputToNextAgent() {
        AtomicInteger p = new AtomicInteger(), q = new AtomicInteger();
        assertEquals("EUR 149.00", flow(false, new AtomicInteger(), p, q).quote("P1"));
        assertEquals(1, p.get());
        assertEquals(1, q.get());
    }

    @Test void actualPlannerSpiUsesFreshStateForEachExecution() {
        AtomicInteger factories = new AtomicInteger(), p = new AtomicInteger(), q = new AtomicInteger();
        QuoteFlow flow = flow(true, factories, p, q);
        assertEquals("EUR 149.00", flow.quote("P1"));
        assertEquals("EUR 149.00", flow.quote("P1"));
        assertTrue(factories.get() >= 2);
        assertEquals(2, p.get());
        assertEquals(2, q.get());
    }

    @Test void realDecisionRouterSelectsBothSpecialistsAtThreshold() {
        AtomicInteger b = new AtomicInteger(), s = new AtomicInteger();
        Billing billing = AgenticServices.agentBuilder(Billing.class).chatModel(scripted("fixture", "billing-result", b)).build();
        Support support = AgenticServices.agentBuilder(Support.class).chatModel(scripted("fixture", "support-result", s)).build();
        DecisionModel model = request -> {
            assertEquals(Set.of("billing", "support"), request.questions().keySet());
            return DecisionResponse.builder().answer("billing", YesNoAnswer.of(.81))
                    .answer("support", YesNoAnswer.of(.74)).build();
        };
        Router router = AgenticServices.plannerBuilder(Router.class)
                .planner(() -> new DecisionRouterPlanner(model, .74)).subAgents(billing, support).build();
        assertEquals(Map.of("billing", "billing-result", "support", "support-result"), router.route("fixture"));
        assertEquals(1, b.get());
        assertEquals(1, s.get());
    }

    @Test void realDecisionRouterAbstainsWhenNoScoreReachesThreshold() {
        AtomicInteger calls = new AtomicInteger();
        Billing billing = AgenticServices.agentBuilder(Billing.class).chatModel(scripted("fixture", "unused", calls)).build();
        DecisionModel model = request -> DecisionResponse.builder().answer("billing", YesNoAnswer.of(.2)).build();
        Router router = AgenticServices.plannerBuilder(Router.class)
                .planner(() -> new DecisionRouterPlanner(model, .5)).subAgents(billing).build();
        assertTrue(router.route("fixture").isEmpty());
        assertEquals(0, calls.get());
    }

    @Test void springAiChatClientUsesScriptedChatModelWithoutProvider() {
        AtomicInteger calls = new AtomicInteger();
        org.springframework.ai.chat.model.ChatModel model = prompt -> {
            assertTrue(prompt.getContents().contains("P1"));
            calls.incrementAndGet();
            return new org.springframework.ai.chat.model.ChatResponse(
                    List.of(new Generation(new AssistantMessage("14900"))));
        };
        String output = ChatClient.create(model).prompt("Find price for P1").call().content();
        assertEquals("14900", output);
        assertEquals(1, calls.get());
    }
}
