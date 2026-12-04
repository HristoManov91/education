package bg.hristomanov.education.harness.preview;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.graph.GraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import static org.junit.jupiter.api.Assertions.*;

class AgentPreviewTest {
    @Test void actualPreviewChatClientAgentCallsLocalFixtureOnly() {
        AtomicInteger calls = new AtomicInteger();
        ChatModel model = prompt -> {
            calls.incrementAndGet();
            return new ChatResponse(List.of(new Generation(new AssistantMessage("EUR 149"))));
        };
        Agent<String, String> agent = ChatClientAgent.of(ChatClient.create(model));
        assertEquals("EUR 149", agent.result("Quote fixture").output());
        assertEquals(1, calls.get());
    }

    @Test void actualTypedGraphComposesParsingAndIndependentArithmetic() {
        Node<String, Integer> parse = AgentNodes.builder("parse-price")
                .inputType(String.class).outputType(Integer.class)
                .action((String cents) -> Integer.parseInt(cents)).build();
        Node<Integer, Integer> total = AgentNodes.builder("two-items")
                .inputType(Integer.class).outputType(Integer.class)
                .action(cents -> Math.multiplyExact(cents, 2)).build();
        Graph<String, Integer> graph = Graph.sequence(parse).then(total).build();
        Agent<String, Integer> agent = GraphAgent.builder(graph).build();
        assertEquals(29800, agent.result("14900").output());
        assertEquals(0, agent.result("0").output());
    }
}
