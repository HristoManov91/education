package bg.hristomanov.education.aig;

import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Deliberately simple disposable backend and agent health fixture. No real data or credentials. */
public final class FixtureHttp {
    public static void main(String[] args) throws Exception {
        HttpServer server=HttpServer.create(new InetSocketAddress("0.0.0.0",8080),0);
        AtomicInteger effects=new AtomicInteger();
        server.createContext("/",exchange->{
            String path=exchange.getRequestURI().getPath(),method=exchange.getRequestMethod();
            int status=200;String result;
            if(path.equals("/health")&&method.equals("GET"))result="{\"status\":\"UP\"}";
            else if(path.equals("/read")&&method.equals("GET"))result="{\"value\":42}";
            else if(path.equals("/write")&&method.equals("POST")){effects.incrementAndGet();result="{\"written\":true}";}
            else if(path.equals("/effects")&&method.equals("GET"))result="{\"effects\":"+effects.get()+"}";
            else {status=404;result="{\"error\":\"not-found\"}";}
            try(exchange){
                byte[] bytes=result.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(status,bytes.length);exchange.getResponseBody().write(bytes);
            }
        });
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(()->server.stop(0)));
        new CountDownLatch(1).await();
    }
}
