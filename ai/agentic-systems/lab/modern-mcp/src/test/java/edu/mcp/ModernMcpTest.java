package edu.mcp;

import io.modelcontextprotocol.modern.McpSchema.*;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.transport.HttpClientMcpTransport;
import io.modelcontextprotocol.modern.client.transport.McpHttpRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ModernMcpTest {
    @TempDir Path temp;
    final ModernFixture.State state=new ModernFixture.State();
    final byte[] key=new byte[32]; // deterministic fixture key, never deployment secret
    final Clock now=Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"),ZoneOffset.UTC);
    ModernFixture start(String name)throws Exception{return new ModernFixture(name,state,key,now,temp.resolve(name));}
    static String text(CallToolResult r){return ((TextContent)r.content().getFirst()).text();}
    static boolean rejected(Wire.Response r){
        return r.json().containsKey("error")||Boolean.TRUE.equals(r.result().get("isError"));
    }
    @Test void actualModernClientAndPrivateCatalog()throws Exception{
        try(var a=start("A")){
            var transport=HttpClientMcpTransport.builder(a.url).requestCustomizer(McpHttpRequestCustomizer.fromSync(
                (req,headers,ctx)->headers.set("Authorization","Bearer "+ctx.get("actor")))).build();
            var alice=McpClient.sync(transport).transportContextProvider(()->McpTransportContext.create(Map.of("actor","alice"))).build();
            var bob=McpClient.sync(transport).transportContextProvider(()->McpTransportContext.create(Map.of("actor","bob"))).build();
            assertEquals(0,a.listed.get());
            assertTrue(alice.listTools().list().tools().stream().anyMatch(t->t.name().equals("alice_report")));
            assertFalse(bob.listTools().list().tools().stream().anyMatch(t->t.name().equals("alice_report")));
            int before=a.listed.get();alice.listTools().list();assertEquals(before,a.listed.get(),"private listing cached per client");
            alice.listTools().skipCache().list();assertTrue(a.listed.get()>before);
            assertEquals("A",text(alice.tool("instance").arguments(Map.of()).call()));
            var denied=Wire.modern(a.url,"tools/call",Wire.call("alice_report",Map.of()),"bob",false);
            assertTrue(rejected(denied));
        }
    }
    @Test void discoveryHeadersVersionAndLegacyNegative()throws Exception{
        try(var a=start("A")){
            var disc=Wire.modern(a.url,"server/discover",Map.of(),"alice",false);
            assertEquals(200,disc.status());assertEquals("complete",disc.result().get("resultType"));
            assertTrue(((List<?>)disc.result().get("supportedVersions")).contains(Wire.VERSION));
            assertTrue(disc.headers().firstValue("Mcp-Session-Id").isEmpty());
            var list=Wire.modern(a.url,"tools/list",Map.of(),"alice",false);
            assertEquals("private",list.result().get("cacheScope"));assertEquals(60000L,((Number)list.result().get("ttlMs")).longValue());
            var p=Wire.params(Wire.call("instance",Map.of()),false);
            for(var headers:List.of(List.of("tools/list","instance"),List.of("tools/call","other"))){
                var bad=Wire.request(a.url,"tools/call",p,"alice",headers.get(0),headers.get(1),Wire.VERSION);
                assertEquals(400,bad.status());assertEquals(-32020,((Number)bad.error().get("code")).intValue());
            }
            var missing=Wire.request(a.url,"tools/call",p,"alice","tools/call",null,Wire.VERSION);
            assertEquals(400,missing.status());
            var old=Wire.params(Map.of(),false);old.put("_meta",Map.of(Wire.V,"2025-11-25",Wire.C,Map.of()));
            var unsupported=Wire.request(a.url,"tools/list",old,"alice","tools/list",null,"2025-11-25");
            assertEquals(-32022,((Number)unsupported.error().get("code")).intValue());
            var legacy=Wire.request(a.url,"initialize",Map.of("protocolVersion","2025-11-25","capabilities",Map.of(),
                "clientInfo",Map.of("name","legacy","version","1")),"alice","initialize",null,null);
            assertTrue(legacy.json().containsKey("error"));
            assertEquals(401,Wire.modern(a.url,"server/discover",Map.of(),null,false).status());
            assertEquals(0,a.calls.get());
        }
    }
    @Test void explicitHandleAcrossInstancesAndOwnerCheck()throws Exception{
        try(var a=start("A");var b=start("B")){
            String handle=Wire.modern(a.url,"tools/call",Wire.call("create_handle",Map.of()),"alice",false).text();
            assertEquals("approved-report",Wire.modern(b.url,"tools/call",Wire.call("read_handle",Map.of("handle",handle)),"alice",false).text());
            assertTrue(rejected(Wire.modern(b.url,"tools/call",Wire.call("read_handle",Map.of("handle",handle)),"bob",false)));
            assertEquals("B",Wire.modern(b.url,"tools/call",Wire.call("instance",Map.of()),"alice",false).text());
        }
    }
    static Map<String,Object> quote(String destination){return new LinkedHashMap<>(Wire.call("confirm_quote",Map.of("destination",destination)));}
    static Map<String,Object> retry(String destination,String sealed,boolean confirm){
        var p=quote(destination);p.put("requestState",sealed);
        p.put("inputResponses",Map.of("confirm",Map.of("action","accept","content",Map.of("confirm",confirm))));return p;
    }
    @Test void actualMrtrAcrossInstancesTamperingExpiryAndReplay()throws Exception{
        try(var a=start("A");var b=start("B");var expired=new ModernFixture("expired",state,key,Clock.offset(now,Duration.ofMinutes(6)),temp.resolve("expired"))){
            var first=Wire.modern(a.url,"tools/call",quote("Sofia"),"alice",true);
            assertEquals("input_required",first.result().get("resultType"));
            assertTrue(Wire.obj(first.result().get("inputRequests")).containsKey("confirm"));
            String sealed=(String)first.result().get("requestState");
            assertNotNull(sealed);assertEquals(0,state.effects.get());
            assertTrue(rejected(Wire.modern(b.url,"tools/call",retry("Sofia","forged",true),"alice",true)));
            assertTrue(rejected(Wire.modern(b.url,"tools/call",retry("Sofia",sealed,true),"bob",true)));
            assertTrue(rejected(Wire.modern(b.url,"tools/call",retry("Varna",sealed,true),"alice",true)));
            assertTrue(rejected(Wire.modern(expired.url,"tools/call",retry("Sofia",sealed,true),"alice",true)));
            assertTrue(rejected(Wire.modern(b.url,"tools/call",retry("Sofia",sealed,false),"alice",true)));
            assertTrue(rejected(Wire.modern(b.url,"tools/call",quote("Sofia"),"alice",false)));
            assertEquals(0,state.effects.get());
            assertEquals("confirmed:Sofia",Wire.modern(b.url,"tools/call",retry("Sofia",sealed,true),"alice",true).text());
            assertEquals("confirmed:Sofia",Wire.modern(a.url,"tools/call",retry("Sofia",sealed,true),"alice",true).text());
            assertEquals(1,state.effects.get());
        }
    }
    @Test void sdkAutomaticElicitationAndTextFallbackUiResource()throws Exception{
        try(var a=start("A")){
            var transport=HttpClientMcpTransport.builder(a.url).requestCustomizer(McpHttpRequestCustomizer.fromSync(
                (req,headers,ctx)->headers.set("Authorization","Bearer alice"))).build();
            var client=McpClient.sync(transport).formElicitation(r->ElicitResult.accept(Map.of("confirm",true)))
                .maxInputRounds(2).build();
            assertEquals("confirmed:Varna",text(client.tool("confirm_quote").arguments(Map.of("destination","Varna")).call()));
            assertEquals(1,state.effects.get());
            assertEquals("Report: 2 synthetic records",text(client.tool("report").arguments(Map.of()).call()));
            var report=client.listTools().list().tools().stream().filter(t->t.name().equals("report")).findFirst().orElseThrow();
            assertEquals(ModernFixture.UI,Wire.obj(report.meta().get("ui")).get("resourceUri"));
            var resource=Wire.modern(a.url,"resources/read",Map.of("uri",ModernFixture.UI),"alice",false);
            assertEquals("complete",resource.result().get("resultType"));
            var item=Wire.obj(((List<?>)resource.result().get("contents")).getFirst());
            assertEquals(ModernFixture.MIME,item.get("mimeType"));assertTrue(item.get("text").toString().contains("Synthetic report"));
            assertTrue(rejected(Wire.modern(a.url,"resources/read",Map.of("uri","ui://unknown"),"alice",false)));
        }
    }
}
