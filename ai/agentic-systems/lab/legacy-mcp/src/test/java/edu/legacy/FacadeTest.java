package edu.legacy;

import com.sun.net.httpserver.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FacadeTest {
    static final JsonMapper JSON=JsonMapper.builder().build();
    static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    final AtomicInteger rest=new AtomicInteger(), soap=new AtomicInteger(), proxyCalls=new AtomicInteger();
    final AtomicReference<String> soapRequest=new AtomicReference<>("");
    final AtomicReference<String> proxyDocument=new AtomicReference<>("");
    final AtomicBoolean fault=new AtomicBoolean();
    HttpServer legacy;
    ExecutorService executor;
    ConfigurableApplicationContext app;
    String url;
    final AtomicReference<String> graph=new AtomicReference<>();

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Config {
        @Bean ClinicFacade clinic(Environment e){return new ClinicFacade(URI.create(e.getRequiredProperty("fixture.legacy")));}
    }
    @BeforeAll void setup() throws Exception {
        legacy=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        executor=Executors.newCachedThreadPool();legacy.setExecutor(executor);
        legacy.createContext("/owners",x->{rest.incrementAndGet();respond(x,200,"application/json","[{\"id\":\"a\",\"name\":\"Ana\"},{\"id\":\"b\",\"name\":\"Boris\"}]");});
        legacy.createContext("/zones",x->{
            soap.incrementAndGet();soapRequest.set(new String(x.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            if(fault.get())respond(x,200,"text/xml","<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><s:Fault><faultstring>unavailable</faultstring></s:Fault></s:Body></s:Envelope>");
            else respond(x,200,"text/xml","<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><zones><zone id=\"a\">North park</zone><zone id=\"b\">South park</zone></zones></s:Body></s:Envelope>");
        });
        legacy.createContext("/proxy",x->{
            try {
                byte[] body=x.getRequestBody().readAllBytes();proxyCalls.incrementAndGet();
                proxyDocument.set(JSON.readTree(body).path("query").asText());
                var result=HTTP.send(HttpRequest.newBuilder(URI.create(graph.get())).timeout(Duration.ofSeconds(10))
                    .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(),HttpResponse.BodyHandlers.ofString());
                respond(x,result.statusCode(),"application/json",result.body());
            }catch(Exception e){respond(x,502,"application/json","{\"errors\":[{\"message\":\"fixture proxy failed\"}]}");}
        });
        legacy.start();
        String root="http://127.0.0.1:"+legacy.getAddress().getPort();
        try{
            app=start(root,false);
            url=base(app);graph.set(url+"/graphql");
        }catch(Throwable e){close();throw e;}
    }
    static ConfigurableApplicationContext start(String root,boolean dynamic) {
        var args=new ArrayList<>(List.of("--server.port=0","--server.address=127.0.0.1","--spring.main.banner-mode=off","--spring.threads.virtual.enabled=true",
            "--fixture.legacy="+root,"--gatool.api.url="+root+"/proxy","--gatool.api.schema.location=classpath:graphql/clinic.graphqls",
            "--gatool.mcp.security.unsafe.allow-mcp-calls-without-authentication=true",
            "--spring.ai.mcp.server.protocol=STATELESS","--spring.ai.mcp.server.type=SYNC",
            "--spring.ai.mcp.server.name=legacy-education","--spring.ai.mcp.server.version=1"));
        if(dynamic){args.add("--gatool.dev.experimental.generate-tools=dynamic-three-step");args.add("--gatool.dev.experimental.dynamic-operations.validate-only=true");args.add("--gatool.dev.experimental.dynamic-operations.allow-mutations=false");}
        return new SpringApplicationBuilder(Config.class).run(args.toArray(String[]::new));
    }
    static String base(ConfigurableApplicationContext c){return "http://127.0.0.1:"+((WebServerApplicationContext)c).getWebServer().getPort();}
    @AfterAll void close(){if(app!=null)app.close();if(legacy!=null)legacy.stop(0);if(executor!=null)executor.shutdownNow();}
    @BeforeEach void reset(){rest.set(0);soap.set(0);proxyCalls.set(0);fault.set(false);soapRequest.set("");proxyDocument.set("");}
    static void respond(HttpExchange x,int status,String type,String body)throws java.io.IOException{
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);x.getResponseHeaders().set("Content-Type",type);
        x.sendResponseHeaders(status,bytes.length);try(var out=x.getResponseBody()){out.write(bytes);}finally{x.close();}
    }
    static JsonNode post(String url,Map<String,Object> body,boolean mcp)throws Exception{
        var req=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("Content-Type","application/json")
            .header("Accept",mcp?"application/json, text/event-stream":"application/json");
        if(mcp)req.header("MCP-Protocol-Version","2025-11-25");
        var r=HTTP.send(req.POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,r.statusCode(),r.body());
        String text=r.body();
        if(r.headers().firstValue("Content-Type").orElse("").contains("text/event-stream"))
            text=text.lines().filter(line->line.startsWith("data:")).map(line->line.substring(5).strip()).findFirst().orElseThrow();
        return JSON.readTree(text);
    }
    JsonNode gql(String query)throws Exception{return post(url+"/graphql",Map.of("query",query),false);}
    static JsonNode rpc(String base,String method,Map<String,Object> params)throws Exception{
        return post(base+"/mcp",Map.of("jsonrpc","2.0","id",7,"method",method,"params",params),true);
    }
    static void initialize(String base)throws Exception{
        var reply=rpc(base,"initialize",Map.of("protocolVersion","2025-11-25","capabilities",Map.of(),"clientInfo",Map.of("name","education","version","1")));
        assertEquals("2025-11-25",reply.path("result").path("protocolVersion").asText(),reply.toString());
    }
    static Set<String> names(JsonNode list){
        Set<String> result=new TreeSet<>();list.path("result").path("tools").forEach(t->result.add(t.path("name").asText()));return result;
    }
    static JsonNode tool(String base,String name,Map<String,Object> args)throws Exception{
        return rpc(base,"tools/call",Map.of("name",name,"arguments",args));
    }
    static boolean rejected(JsonNode node){return node.has("error")||node.path("result").path("isError").asBoolean();}
    static String text(JsonNode node){return node.path("result").path("content").path(0).path("text").asText();}
    @Test void selectedNamesDoNotCallSoap()throws Exception{
        var result=gql("{owners{id name}}");
        assertFalse(result.has("errors"),result.toString());
        assertEquals(JSON.readTree("[{\"id\":\"a\",\"name\":\"Ana\"},{\"id\":\"b\",\"name\":\"Boris\"}]"),result.path("data").path("owners"));
        assertEquals(1,rest.get());assertEquals(0,soap.get());
    }
    @Test void batchedZonesCallSoapExactlyOnce()throws Exception{
        var result=gql("{owners{id zone}}");
        assertFalse(result.has("errors"),result.toString());
        assertEquals(JSON.readTree("[{\"id\":\"a\",\"zone\":\"North park\"},{\"id\":\"b\",\"zone\":\"South park\"}]"),result.path("data").path("owners"));
        assertEquals(1,rest.get());assertEquals(1,soap.get());
        assertTrue(soapRequest.get().contains("<id>a</id>")&&soapRequest.get().contains("<id>b</id>"));
    }
    @Test void schemaValidationAndSoapFaultDoNotInventValues()throws Exception{
        assertTrue(gql("{owners{unknown}}").has("errors"));
        assertEquals(0,rest.get());assertEquals(0,soap.get());
        fault.set(true);
        var result=gql("{owners{id zone}}");
        assertTrue(result.has("errors"),result.toString());assertTrue(result.path("data").path("owners").path(0).path("zone").isNull());
        assertEquals(1,soap.get());
    }
    @Test void actualCuratedMcpListAndCall()throws Exception{
        initialize(url);
        var listed=rpc(url,"tools/list",Map.of());
        assertEquals(Set.of("findOwner","listOwners","listOwnerZones"),names(listed),listed.toString());
        var find=new AtomicReference<JsonNode>();listed.path("result").path("tools").forEach(t->{if(t.path("name").asText().equals("findOwner"))find.set(t);});
        assertNotNull(find.get());assertTrue(find.get().path("inputSchema").path("required").toString().contains("\"id\""));
        var result=tool(url,"listOwnerZones",Map.of());
        assertFalse(rejected(result),result.toString());
        assertEquals(JSON.readTree("[{\"id\":\"a\",\"zone\":\"North park\"},{\"id\":\"b\",\"zone\":\"South park\"}]"),JSON.readTree(text(result)).path("data").path("owners"));
        assertEquals(1,proxyCalls.get());assertEquals(1,rest.get());assertEquals(1,soap.get());
        assertTrue(proxyDocument.get().contains("ListOwnerZones"));
        var owner=tool(url,"findOwner",Map.of("id","a"));
        assertFalse(rejected(owner),owner.toString());
        assertEquals("Ana",JSON.readTree(text(owner)).path("data").path("owner").path("name").asText());
    }
    @Test void invalidArgumentsAndUnpublishedMutationNeverDispatch()throws Exception{
        initialize(url);
        for(var bad:List.of(tool(url,"findOwner",Map.of()),tool(url,"listOwners",Map.of("query","mutation { addPet(ownerId:\"a\",name:\"x\",birthDate:\"2024-01-01\") }")),tool(url,"addPet",Map.of("ownerId","a","name","x","birthDate","2024-01-01"))))
            assertTrue(rejected(bad),bad.toString());
        assertEquals(0,proxyCalls.get());assertEquals(0,rest.get());assertEquals(0,soap.get());
        assertTrue(gql("mutation {addPet(ownerId:\"a\",name:\"x\",birthDate:\"2024-01-01\")}").has("errors"));
    }
    @Test void actualExperimentalDynamicToolsAreDiscoverableWithoutDispatch()throws Exception{
        String root="http://127.0.0.1:"+legacy.getAddress().getPort();
        try(var dynamic=start(root,true)){
            String d=base(dynamic);initialize(d);
            var list=rpc(d,"tools/list",Map.of());
            assertTrue(names(list).containsAll(Set.of("searchSchema","introspectType","executeGraphql")),list.toString());
            assertEquals(0,proxyCalls.get());assertEquals(0,rest.get());
        }
    }
}
