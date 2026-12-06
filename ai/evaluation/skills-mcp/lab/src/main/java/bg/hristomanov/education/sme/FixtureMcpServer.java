package bg.hristomanov.education.sme;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.*;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;

/** Read-only synthetic catalog. Stdout reserved for SDK protocol; no external access. */
public final class FixtureMcpServer {
    private static JsonSchema schema(Map<String,Object> fields,List<String> required){
        return JsonSchema.builder().type("object").properties(fields).required(required).additionalProperties(false).build();
    }
    private static CallToolResult answer(String value){
        return CallToolResult.builder().addTextContent(value).build();
    }
    private static CallToolResult error(){
        return CallToolResult.builder().isError(true).addTextContent("Invalid fixture request").build();
    }
    public static void main(String[] args)throws Exception{
        var transport=new StdioServerTransportProvider(McpJsonDefaults.getMapper());
        var lookup=SyncToolSpecification.builder().tool(Tool.builder("lookup_api",schema(
            Map.of("symbol",Map.of("type","string","maxLength",41),"channel",Map.of("type","string","enum",List.of("RELEASE","ANY")),
                   "member",Map.of("type","string","maxLength",43)),List.of("symbol","channel","member")))
            .description("Lookup fixture API with explicit version channel and member").build())
            .callHandler((exchange,request)->{
                try{
                    var a=request.arguments();
                    if(!a.keySet().equals(Set.of("symbol","channel","member")))return error();
                    return answer(FixtureCatalog.lookup((String)a.get("symbol"),(String)a.get("channel"),(String)a.get("member")));
                }catch(RuntimeException invalid){return error();}
            }).build();
        var list=SyncToolSpecification.builder().tool(Tool.builder("list_symbols",schema(Map.of("filter",Map.of("type","string","maxLength",40)),List.of("filter")))
                .description("List fixture symbols; optional content reduction via filter value").build())
                .callHandler((exchange,request)->{
                    try{return answer(FixtureCatalog.listSymbols((String)request.arguments().get("filter")));}catch(RuntimeException e){return error();}
                }).build();
        var server=McpServer.sync(transport).serverInfo("sme-fixture","1.0.0")
            .capabilities(ServerCapabilities.builder().tools(false).build()).tools(lookup,list).build();
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        new CountDownLatch(1).await();
    }
}
