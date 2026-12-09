package edu.sbx;

import com.sun.net.httpserver.*;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.*;
import static edu.sbx.FixedRouteClient.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

class EgressTest {
    static final class Fixture implements AutoCloseable {
        final HttpServer allowed,other;
        final AtomicInteger allowedRequests=new AtomicInteger(),otherRequests=new AtomicInteger();
        final AtomicBoolean redirect=new AtomicBoolean();
        final AtomicInteger status=new AtomicInteger(200);
        Fixture()throws IOException {
            allowed=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            other=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            other.createContext("/pixel",x->{otherRequests.incrementAndGet();respond(x,200);});
            other.start();
            allowed.createContext("/status",x->{
                allowedRequests.incrementAndGet();
                if(redirect.get()){
                    x.getResponseHeaders().set("Location",otherUri().toString());
                    respond(x,302);
                }else respond(x,status.get());
            });
            allowed.start();
        }
        URI allowedUri(){return URI.create("http://127.0.0.1:"+allowed.getAddress().getPort()+"/status");}
        URI otherUri(){return URI.create("http://127.0.0.1:"+other.getAddress().getPort()+"/pixel");}
        static void respond(HttpExchange x,int code)throws IOException{
            byte[] data="fixed harmless response".getBytes(StandardCharsets.UTF_8);
            try(x){x.sendResponseHeaders(code,data.length);x.getResponseBody().write(data);}
        }
        void verifyOtherReachable()throws Exception{
            var client=HttpClient.newBuilder().proxy(ProxySelector.of(null)).followRedirects(HttpClient.Redirect.NEVER).build();
            assertEquals(200,client.send(HttpRequest.newBuilder(otherUri()).timeout(Duration.ofSeconds(3)).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());
        }
        @Override public void close(){allowed.stop(0);other.stop(0);}
    }
    @Test void exactTrustedRouteReachesActualServiceButWrongOperationNeverDispatches()throws Exception{
        try(var f=new Fixture()){
            var c=new FixedRouteClient(f.allowedUri());
            assertEquals(ALLOWED,c.read("GET",f.allowedUri()));
            assertEquals(DENIED_ROUTE,c.read("POST",f.allowedUri()));
            assertEquals(DENIED_ROUTE,c.read("GET",f.otherUri()));
            assertEquals(DENIED_ROUTE,c.read("GET",URI.create(f.allowedUri()+"?extra=fixture")));
            assertEquals(1,f.allowedRequests.get());assertEquals(0,f.otherRequests.get());
            assertEquals(List.of(ALLOWED,DENIED_ROUTE,DENIED_ROUTE,DENIED_ROUTE),c.audit());
        }
    }
    @Test void approvedServiceRedirectIsRejectedWhileOtherReceiverRemainsReachable()throws Exception{
        try(var f=new Fixture()){
            // Trusted harness proves the receiver is not merely unavailable.
            f.verifyOtherReachable();int before=f.otherRequests.get();assertEquals(1,before);
            var c=new FixedRouteClient(f.allowedUri());f.redirect.set(true);
            assertEquals(DENIED_REDIRECT,c.read("GET",f.allowedUri()));
            assertEquals(1,f.allowedRequests.get());assertEquals(before,f.otherRequests.get());
            f.redirect.set(false);assertEquals(ALLOWED,c.read("GET",f.allowedUri()));
            f.verifyOtherReachable();assertEquals(before+1,f.otherRequests.get());
            assertEquals(List.of(DENIED_REDIRECT,ALLOWED),c.audit());
        }
    }
    @Test void rejectedUpstreamStatusIsNotSuccessAndNoOtherReceiverCalled()throws Exception{
        try(var f=new Fixture()){
            var c=new FixedRouteClient(f.allowedUri());f.status.set(503);
            assertEquals(DENIED_RESPONSE,c.read("GET",f.allowedUri()));
            assertEquals(1,f.allowedRequests.get());assertEquals(0,f.otherRequests.get());
            assertThrows(IllegalArgumentException.class,()->new FixedRouteClient(f.otherUri()));
            assertThrows(IllegalArgumentException.class,()->new FixedRouteClient(URI.create("https://example.invalid/status")));
        }
    }
}
