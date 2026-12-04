package bg.hristomanov.education.quarkusagentic;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.agentic.AgenticServices;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import jakarta.enterprise.context.ApplicationScoped;

/** CDI adapter around ordinary LangChain4j Java API; no provider extension, keys or network. */
@ApplicationScoped
public class QuoteService {
    public interface Price {
        @UserMessage("Find price for {{product}}")
        @Agent(outputKey="price") String price(@V("product") String product);
    }
    public interface Quote {
        @UserMessage("Format quote for {{price}}")
        @Agent(outputKey="quote") String quote(@V("price") String price);
    }
    public interface Flow {
        @Agent(name="quoteFlow", outputKey="quote") String quote(@V("product") String product);
    }

    public String quote(String product) {
        if (!"P1".equals(product)) throw new IllegalArgumentException("Unknown fixture product");
        Price price = AgenticServices.agentBuilder(Price.class).chatModel(fixture("P1", "14900")).build();
        Quote quote = AgenticServices.agentBuilder(Quote.class).chatModel(fixture("14900", "EUR 149.00")).build();
        Flow flow = AgenticServices.sequenceBuilder(Flow.class).subAgents(price, quote).build();
        return flow.quote(product);
    }

    private ChatModel fixture(String expected, String answer) {
        return new ChatModel() {
            @Override public ChatResponse doChat(ChatRequest request) {
                if (request.messages().stream().noneMatch(m -> m.toString().contains(expected))) {
                    throw new IllegalStateException("Unexpected fixture prompt");
                }
                return ChatResponse.builder().aiMessage(AiMessage.from(answer)).build();
            }
        };
    }
}
