package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.Agent;
import dev.langchain4j.agentic.scope.AgenticScope;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.service.V;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

final class Fixture {
    static final String PRODUCT="P1", PRICE="14900", STOCK="3", QUOTE="P1:14900:3";
    static final String UNKNOWN="UNKNOWN";
    static ChatResponse text(String answer){return ChatResponse.builder().aiMessage(AiMessage.from(answer)).build();}
    static ChatModel scripted(Function<String,String> reply, AtomicInteger calls){
        return new ChatModel(){@Override public ChatResponse doChat(ChatRequest request){
            calls.incrementAndGet();
            String prompt=request.messages().stream().map(Object::toString).reduce("",String::concat);
            return text(reply.apply(prompt));
        }};
    }
    static void trustedProduct(String p){if(!PRODUCT.equals(p))throw new IllegalArgumentException("Unapproved product");}
    static String verified(String p,String price,String stock){
        trustedProduct(p);
        if(!PRICE.equals(price)||!STOCK.equals(stock))throw new IllegalStateException("Unverified facts");
        return QUOTE;
    }
    static String verified(AgenticScope scope){
        return verified(scope.readState("product",""),scope.readState("price",""),scope.readState("stock",""));
    }
    static void overlap(CountDownLatch latch){
        latch.countDown();try{assertTrue(latch.await(5,TimeUnit.SECONDS),"workers did not overlap");}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
    }
    static boolean accepted(Object result, List<String> receipts){
        return QUOTE.equals(result)&&receipts.size()==3&&new HashSet<>(receipts).equals(Set.of("price","stock","quote"));
    }
    public static final class Price {
        final List<String> receipts; final CountDownLatch latch;
        Price(List<String> r){this(r,null);}
        Price(List<String> r,CountDownLatch l){receipts=r;latch=l;}
        @Agent(name="price",description="Read trusted price of P1",outputKey="price")
        public String price(@V("product") String p){trustedProduct(p);if(latch!=null)overlap(latch);receipts.add("price");return PRICE;}
    }
    public static final class Stock {
        final List<String> receipts; final CountDownLatch latch;
        Stock(List<String> r){this(r,null);}
        Stock(List<String> r,CountDownLatch l){receipts=r;latch=l;}
        @Agent(name="stock",description="Read trusted stock of P1",outputKey="stock")
        public String stock(@V("product") String p){trustedProduct(p);if(latch!=null)overlap(latch);receipts.add("stock");return STOCK;}
    }
    public static final class Quote {
        final List<String> receipts;
        Quote(List<String> r){receipts=r;}
        @Agent(name="quote",description="Validate quote using price and stock",outputKey="quote")
        public String quote(@V("product") String p,@V("price") String price,@V("stock") String stock){
            String q=verified(p,price,stock);receipts.add("quote");return q;
        }
    }
}
