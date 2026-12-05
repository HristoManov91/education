package bg.hristomanov.education.adp;

import dev.langchain4j.agentic.*;
import dev.langchain4j.agentic.patterns.goap.GoalOrientedPlanner;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(25)
class Lc4jPatternsTest {
    public interface Price {
        @UserMessage("price {{product}}") @Agent(name="price",outputKey="price") String price(@V("product") String product);
    }
    public interface Stock {
        @UserMessage("stock {{product}}") @Agent(name="stock",outputKey="stock") String stock(@V("product") String product);
    }
    public interface Quote {
        @UserMessage("quote {{product}} {{price}} {{stock}}") @Agent(name="quote",outputKey="quote")
        String quote(@V("product") String product,@V("price") String price,@V("stock") String stock);
    }
    static ChatResponse text(String answer){return ChatResponse.builder().aiMessage(AiMessage.from(answer)).build();}
    static ChatModel model(String expected,String answer,AtomicInteger calls){
        return new ChatModel(){@Override public ChatResponse doChat(ChatRequest request){
            assertTrue(request.messages().stream().anyMatch(m->m.toString().contains(expected)));
            calls.incrementAndGet();return text(answer);
        }};
    }
    static UntypedAgent goal(String key,AtomicInteger p,AtomicInteger s,AtomicInteger q){
        var price=AgenticServices.agentBuilder(Price.class).chatModel(model("P1","14900",p)).build();
        var stock=AgenticServices.agentBuilder(Stock.class).chatModel(model("P1","3",s)).build();
        var quote=AgenticServices.agentBuilder(Quote.class).chatModel(model("P1 14900 3","P1:14900:3",q)).build();
        return AgenticServices.plannerBuilder().subAgents(price,stock,quote).outputKey(key).planner(GoalOrientedPlanner::new).build();
    }
    @Test void realGoapRoutesByInitialFactsAndGoal(){
        var p=new AtomicInteger();var s=new AtomicInteger();var q=new AtomicInteger();
        var flow=goal("quote",p,s,q);
        assertEquals("P1:14900:3",flow.invoke(Map.of("product","P1")));
        assertEquals("P1:14900:3",flow.invoke(Map.of("product","P1","price","14900")));
        assertEquals(1,p.get());assertEquals(2,s.get());assertEquals(2,q.get());
        assertEquals("14900",goal("price",p,s,q).invoke(Map.of("product","P1")));
        assertEquals(2,p.get());assertEquals(2,s.get());assertEquals(2,q.get());
    }
    @Test void impossibleGoalDoesNotCallAnyModel(){
        var p=new AtomicInteger();var s=new AtomicInteger();var q=new AtomicInteger();
        assertThrows(RuntimeException.class,()->goal("quote",p,s,q).invoke(Map.of("unrelated","P1")));
        assertEquals(0,p.get()+s.get()+q.get());
    }
    public interface Summarizer {
        @UserMessage("summarize {{article}}") @Agent(name="summarize",outputKey="summary") String summarize(@V("article") String article);
    }
    public interface Batch {
        @Agent List<String> summarize(@V("articles") List<String> articles);
    }
    @Test void actualParallelMapperIndependentRepeatedArticleCallsOverlap(){
        var entered=new CountDownLatch(3);var calls=new AtomicInteger();
        ChatModel model=new ChatModel(){@Override public ChatResponse doChat(ChatRequest r){
            assertTrue(r.messages().stream().anyMatch(m->m.toString().contains("same-article")));
            int n=calls.incrementAndGet();entered.countDown();
            try{assertTrue(entered.await(5,TimeUnit.SECONDS));}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
            return text("candidate-"+n);
        }};
        try(var pool=Executors.newFixedThreadPool(3)){
            var worker=AgenticServices.agentBuilder(Summarizer.class).chatModel(model).build();
            var batch=AgenticServices.parallelMapperBuilder(Batch.class).subAgents(worker).itemsProvider("articles").executor(pool).build();
            var result=batch.summarize(List.of("same-article","same-article","same-article"));
            assertEquals(3,result.size());assertEquals(Set.of("candidate-1","candidate-2","candidate-3"),Set.copyOf(result));assertEquals(3,calls.get());
        }
    }
    @Test void actualParallelMapperPreservesInputAssociation(){
        ChatModel model=new ChatModel(){@Override public ChatResponse doChat(ChatRequest r){
            String message=r.messages().stream().map(Object::toString).reduce("",String::concat);
            for(String token:List.of("alpha","beta","gamma"))if(message.contains(token))return text("summary-"+token);
            throw new AssertionError("Unexpected input");
        }};
        try(var pool=Executors.newFixedThreadPool(2)){
            var worker=AgenticServices.agentBuilder(Summarizer.class).chatModel(model).build();
            var batch=AgenticServices.parallelMapperBuilder(Batch.class).subAgents(worker).itemsProvider("articles").executor(pool).build();
            assertEquals(List.of("summary-alpha","summary-beta","summary-gamma"),batch.summarize(List.of("alpha","beta","gamma")));
        }
    }
}
