package edu.factory;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static edu.factory.Fixtures.*;
import static edu.factory.PolicyClient.*;
import static edu.factory.Readiness.Risk;
import static org.junit.jupiter.api.Assertions.*;

class PolicyClientTest {
    static Input request(String action,Actor actor,Risk risk,boolean ready,boolean review,boolean scope,
                         String tool,boolean projectOptIn,boolean taskOptIn,boolean evidence){
        return input(action,actor,"demo","A",spec("A").digest(),CONFIG,risk,"author-a",
            ready,review,scope,tool,projectOptIn,taskOptIn,evidence);
    }
    static Input dispatch(){return request("queue.dispatch",operator("demo"),Risk.LOW,true,true,false,"",false,false,false);}
    @Test void actualOpaAllowsReviewedDispatchAndDeniesForeignActorOrUnknownAction(){
        var client=livePolicy();
        assertEquals(Decision.ALLOW,client.decide(dispatch()));
        assertEquals(Decision.DENY,client.decide(request("queue.dispatch",operator("other"),Risk.LOW,true,true,false,"",false,false,false)));
        assertEquals(Decision.DENY,client.decide(request("unknown",operator("demo"),Risk.LOW,true,true,false,"",false,false,false)));
    }
    @Test void actualOpaFourEyesAndExactScopedToolPolicy(){
        var client=livePolicy();
        assertEquals(Decision.ALLOW,client.decide(request("spec.approve",reviewer("demo"),Risk.LOW,true,true,false,"",false,false,false)));
        var author=new Actor("author-a","approver",Set.of("demo"));
        assertEquals(Decision.DENY,client.decide(request("spec.approve",author,Risk.LOW,true,true,false,"",false,false,false)));
        assertEquals(Decision.ALLOW,client.decide(request("tool.read",runtime("demo"),Risk.LOW,true,true,true,"read-reviewed-spec",false,false,false)));
        assertEquals(Decision.DENY,client.decide(request("tool.read",runtime("demo"),Risk.LOW,true,true,false,"read-reviewed-spec",false,false,false)));
        assertEquals(Decision.DENY,client.decide(request("tool.read",runtime("demo"),Risk.LOW,true,true,true,"unknown",false,false,false)));
    }
    @Test void actualOpaEligibilityRequiresExactEvidenceRiskAndBothOptIns(){
        var client=livePolicy();var actor=reviewer("demo");
        assertEquals(Decision.ALLOW,client.decide(request("integration.eligible",actor,Risk.LOW,true,true,false,"",true,true,true)));
        for(var request:List.of(
            request("integration.eligible",actor,Risk.MEDIUM,true,true,false,"",true,true,true),
            request("integration.eligible",actor,Risk.LOW,true,true,false,"",false,true,true),
            request("integration.eligible",actor,Risk.LOW,true,true,false,"",true,false,true),
            request("integration.eligible",actor,Risk.LOW,true,true,false,"",true,true,false),
            request("integration.eligible",actor,Risk.LOW,true,false,false,"",true,true,true)))
            assertEquals(Decision.DENY,client.decide(request));
        assertEquals(Decision.ALLOW,client.decide(request("integration.record",actor,Risk.MEDIUM,true,true,false,"",false,false,true)));
    }
    private static final class Reply implements AutoCloseable {
        final HttpServer server;
        final AtomicInteger calls=new AtomicInteger();
        Reply(int status,String body,Duration delay,String location)throws Exception{
            server=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),0);
            server.createContext("/v1/data/education/factory/decision",exchange->{
                calls.incrementAndGet();
                try(exchange){
                    exchange.getRequestBody().readNBytes(8192);
                    if(!delay.isZero())try{Thread.sleep(delay.toMillis());}
                    catch(InterruptedException e){Thread.currentThread().interrupt();return;}
                    if(location!=null)exchange.getResponseHeaders().set("Location",location);
                    exchange.getResponseHeaders().set("Content-Type","application/json");
                    byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);
                }
            });
            server.start();
        }
        int port(){return server.getAddress().getPort();}
        PolicyClient client(Duration timeout){return new PolicyClient(port(),timeout);}
        @Override public void close(){server.stop(0);}
    }
    @Test void undefinedMalformedDuplicateOrWrongRevisionIsNeverAllow()throws Exception{
        for(String body:List.of("{}","not-json","{\"result\":null}",
            "{\"result\":{\"allowed\":\"true\",\"code\":\"ALLOW\",\"policyRevision\":\"factory-v1\"}}",
            "{\"result\":{\"allowed\":true,\"code\":\"ALLOW\",\"policyRevision\":\"old\"}}",
            "{\"result\":{\"allowed\":true,\"allowed\":true,\"code\":\"ALLOW\",\"policyRevision\":\"factory-v1\"}}",
            "{\"result\":{\"allowed\":true,\"code\":\"DENY\",\"policyRevision\":\"factory-v1\"}}",
            "{\"result\":{\"allowed\":true,\"code\":\"ALLOW\",\"policyRevision\":\"factory-v1\"}} {}")){
            try(var server=new Reply(200,body,Duration.ZERO,null)){
                assertEquals(Decision.UNAVAILABLE,server.client(Duration.ofSeconds(2)).decide(dispatch()));
                assertEquals(1,server.calls.get());
            }
        }
    }
    @Test void unavailableOrTimeoutFailsClosedWithoutRetry()throws Exception{
        try(var server=new Reply(503,"{}",Duration.ZERO,null)){
            assertEquals(Decision.UNAVAILABLE,server.client(Duration.ofSeconds(2)).decide(dispatch()));
            assertEquals(1,server.calls.get());
        }
        try(var server=new Reply(200,"{}",Duration.ofSeconds(2),null)){
            assertEquals(Decision.UNAVAILABLE,server.client(Duration.ofMillis(500)).decide(dispatch()));
            assertTrue(server.calls.get()<=1,"no retry");
        }
    }
    @Test void redirectNeverSendsPolicyInputToAnotherReceiver()throws Exception{
        try(var receiver=new Reply(200,"{\"result\":{\"allowed\":true,\"code\":\"ALLOW\",\"policyRevision\":\"factory-v1\"}}",Duration.ZERO,null);
            var redirect=new Reply(307,"{}",Duration.ZERO,"http://127.0.0.1:"+receiver.port()+"/v1/data/education/factory/decision")){
            assertEquals(Decision.UNAVAILABLE,redirect.client(Duration.ofSeconds(2)).decide(dispatch()));
            assertEquals(1,redirect.calls.get());assertEquals(0,receiver.calls.get());
        }
    }
}
