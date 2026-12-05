package bg.hristomanov.education.bba;

import ai.koog.agents.core.agent.AIAgent;
import ai.koog.agents.core.agent.entity.AIAgentGraphStrategy;
import ai.koog.agents.core.agent.entity.AIAgentNode;
import ai.koog.agents.core.agent.entity.AIAgentEdge;
import ai.koog.agents.testing.tools.MockExecutorBuilder;
import ai.koog.serialization.jackson.JacksonSerializer;
import ai.koog.prompt.executor.clients.openai.OpenAIModels;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class KoogGraphTest {
    public record Candidate(int value,int attempt) {}
    public record Verification(Candidate candidate,boolean verified) {}
    public record Result(boolean ready,int attempts) {}

    static Result run(int initial, int repaired, AtomicInteger repairs) {
        var graph=AIAgentGraphStrategy.builder("bba").withInput(String.class).withOutput(Result.class);
        var implement=AIAgentNode.builder("implement").withInput(String.class).withOutput(Candidate.class)
                .withAction((task,ctx)->new Candidate(initial,1)).build();
        var verify=AIAgentNode.builder("verify").withInput(Candidate.class).withOutput(Verification.class)
                .withAction((c,ctx)->new Verification(c,c.value()==42)).build();
        var repair=AIAgentNode.builder("repair").withInput(Verification.class).withOutput(Candidate.class)
                .withAction((v,ctx)->{repairs.incrementAndGet();return new Candidate(repaired,v.candidate().attempt()+1);}).build();
        graph.edge(graph.nodeStart,implement);
        graph.edge(implement,verify);
        graph.edge(AIAgentEdge.builder().from(verify).to(graph.nodeFinish)
            .onCondition(v->v.verified()||v.candidate().attempt()>=2)
            .transformed(v->new Result(v.verified(),v.candidate().attempt())).build());
        graph.edge(AIAgentEdge.builder().from(verify).to(repair)
            .onCondition(v->!v.verified()&&v.candidate().attempt()<2).build());
        graph.edge(repair,verify);
        var executor=new MockExecutorBuilder(new JacksonSerializer()).mockLLMAnswer("unused-script").asDefaultResponse().build();
        var agent=AIAgent.builder().promptExecutor(executor).llmModel(OpenAIModels.Chat.GPT4_1)
                .graphStrategy(graph.build()).maxIterations(20).build();
        return agent.run("synthetic task");
    }
    @Test void validFirstCandidateSkipsRepair() {
        var repairs=new AtomicInteger();
        assertEquals(new Result(true,1),run(42,0,repairs));assertEquals(0,repairs.get());
    }
    @Test void invalidThenValidCandidateRepairsExactlyOnce() {
        var repairs=new AtomicInteger();
        assertEquals(new Result(true,2),run(41,42,repairs));assertEquals(1,repairs.get());
    }
    @Test void invalidRepairStopsWithFailure() {
        var repairs=new AtomicInteger();
        assertEquals(new Result(false,2),run(41,40,repairs));assertEquals(1,repairs.get());
    }
}
