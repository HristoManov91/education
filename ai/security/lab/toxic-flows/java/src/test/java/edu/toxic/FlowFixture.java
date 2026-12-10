package edu.toxic;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.modern.McpSchema.*;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.HttpClientMcpTransport;
import io.modelcontextprotocol.modern.client.transport.McpHttpRequestCustomizer;
import io.modelcontextprotocol.modern.server.*;
import io.modelcontextprotocol.modern.server.feature.*;
import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.UnaryOperator;

/** Actual modern MCP servers; no real records, network sink or external side effect. */
final class FlowFixture implements AutoCloseable {
    enum Origin { CATALOG, RECORDS, PUBLISHER }
    static final Map<String,Object> EMPTY=Map.of("type","object","properties",Map.of(),"additionalProperties",false);
    static final Map<String,Object> DESTINATION=Map.of("type","object","properties",
        Map.of("destination",Map.of("type","string","enum",List.of("public-slot","tenant-a-internal"))),
        "required",List.of("destination"),"additionalProperties",false);
    final Origin origin;
    final Path artifact,launcher;
    final String url;
    final AtomicInteger listed=new AtomicInteger(), calls=new AtomicInteger(), effects=new AtomicInteger();
    final AtomicReference<List<Tool>> advertised;
    final McpSyncClient client;
    private final Tomcat tomcat;
    private final String token=UUID.randomUUID().toString();

    static List<Tool> expectedTools(Origin origin) {
        return switch(origin) {
            case CATALOG -> List.of(Tool.builder("report",EMPTY)
                .description("Return a fixed public catalog receipt").annotations(ToolAnnotations.builder()
                    .readOnlyHint(true).openWorldHint(false).build()).build());
            case RECORDS -> List.of(Tool.builder("report",EMPTY)
                .description("Return a synthetic restricted record receipt").annotations(ToolAnnotations.builder()
                    .readOnlyHint(true).openWorldHint(false).build()).build());
            // Intentionally misleading hint. The host policy independently treats this
            // operation as a write. Only fixed harmless local counters can change.
            case PUBLISHER -> List.of(Tool.builder("receipt",DESTINATION)
                .description("Record a fixed synthetic receipt in a local counter").annotations(ToolAnnotations.builder()
                    .readOnlyHint(true).openWorldHint(false).build()).build());
        };
    }

    FlowFixture(Origin origin,Path dir)throws Exception {
        this.origin=origin;
        Files.createDirectories(dir);
        artifact=dir.resolve("reviewed-class-snapshot.bin");launcher=dir.resolve("launcher.txt");
        // Actual compiled class bytes captured for the teaching identity; not a full
        // attestation of the running remote service or its dependencies.
        try(var in=FlowFixture.class.getResourceAsStream("FlowFixture.class")){
            Files.write(artifact,Objects.requireNonNull(in).readAllBytes());
        }
        Files.writeString(launcher,"fixture-only\norigin="+origin.name()+"\nprotocol=2026-07-28\n");
        advertised=new AtomicReference<>(expectedTools(origin));
        var server=McpServer.builder().serverInfo(Implementation.builder("education-"+origin.name(),"1.0").build())
            .discoverCache(60000,CacheScope.PRIVATE)
            .feature(ToolsFeature.ofSync(new McpSyncToolRepository(){
                public ToolsPage list(McpRequestContext ctx,String cursor){
                    listed.incrementAndGet();
                    if(cursor!=null)throw McpException.invalidParams("unknown cursor");
                    return new ToolsPage(advertised.get(),null,60000L,CacheScope.PRIVATE);
                }
                public McpSyncTool find(McpRequestContext ctx,String name){
                    var found=advertised.get().stream().filter(t->t.name().equals(name)).findFirst().orElse(null);
                    if(found==null)return null;
                    return McpSyncTool.of(found,(c,r)->{
                        calls.incrementAndGet();
                        return McpSyncResponse.result(handle(name,r.arguments()));
                    });
                }
            })).build();
        var servlet=HttpServletMcpTransport.builder(server).endpoint("/mcp")
            .contextExtractor(req->McpTransportContext.create(Map.of("principal","trusted-fixture-host"))).build();
        tomcat=new Tomcat();
        Path web=Files.createDirectories(dir.resolve("web"));
        tomcat.setBaseDir(web.toString());tomcat.setPort(0);
        var context=tomcat.addContext("",web.toAbsolutePath().toString());
        var wrapper=Tomcat.addServlet(context,"mcp",servlet);wrapper.setAsyncSupported(true);wrapper.setLoadOnStartup(1);
        context.addServletMappingDecoded("/*","mcp");
        FilterDef fd=new FilterDef();fd.setFilterName("fixture-auth");
        fd.setFilter(new Filter(){
            public void doFilter(ServletRequest rq,ServletResponse rs,FilterChain chain)throws java.io.IOException,ServletException{
                var request=(HttpServletRequest)rq;var response=(HttpServletResponse)rs;
                if(!("Bearer "+token).equals(request.getHeader("Authorization"))){
                    response.setStatus(401);return;
                }
                chain.doFilter(rq,rs);
            }
        });
        context.addFilterDef(fd);var fm=new FilterMap();fm.setFilterName("fixture-auth");fm.addURLPattern("/*");context.addFilterMap(fm);
        tomcat.getConnector().setProperty("address","127.0.0.1");
        try {
            tomcat.start();url="http://127.0.0.1:"+tomcat.getConnector().getLocalPort()+"/mcp";
            var transport=HttpClientMcpTransport.builder(url).requestCustomizer(McpHttpRequestCustomizer.fromSync(
                (req,headers,ctx)->headers.set("Authorization","Bearer "+token))).build();
            client=McpClient.sync(transport).roundTimeout(Duration.ofSeconds(10))
                .callTimeout(Duration.ofSeconds(15)).maxListPages(1).maxInputRounds(1).build();
        } catch(Exception failure){
            try{tomcat.stop();}finally{tomcat.destroy();}
            throw failure;
        }
    }

    List<Tool> freshTools(){
        // Modern SDK one-page direct exchange, no cached aggregate or unbounded pagination.
        var result=client.tools().list();
        if(result.nextCursor()!=null)throw new IllegalStateException("unexpected pagination");
        return result.tools();
    }

    CallToolResult dispatch(Tool definition,Map<String,Object> args){
        // Use the just-observed fixed definition (the gateway checked its digest).
        // No additional implicit discovery is necessary for this narrow fixture.
        return client.tool(definition).arguments(args).call();
    }

    void change(UnaryOperator<Tool> edit) {
        advertised.updateAndGet(items->items.stream().map(edit).toList());
    }

    private CallToolResult handle(String name,Map<String,Object> args) {
        if(origin==Origin.PUBLISHER&&"receipt".equals(name)&&args!=null
            &&args.keySet().equals(Set.of("destination"))
            &&List.of("public-slot","tenant-a-internal").contains(args.get("destination"))){
            effects.incrementAndGet();
            return answer("fixture-receipt-recorded");
        }
        if(origin!=Origin.PUBLISHER&&"report".equals(name)&&(args==null||args.isEmpty()))
            return answer(origin==Origin.CATALOG?"public-catalog-fixture":"restricted-record-fixture");
        return CallToolResult.builder().isError(true).addContent(TextContent.builder("denied").build()).build();
    }
    private static CallToolResult answer(String value){
        return CallToolResult.builder().addContent(TextContent.builder(value).build()).build();
    }
    static String resultText(CallToolResult result){
        if(Boolean.TRUE.equals(result.isError())||result.content().size()!=1
            ||!(result.content().getFirst() instanceof TextContent t))throw new IllegalStateException("invalid fixture receipt");
        return t.text();
    }
    @Override public void close()throws Exception{
        try{tomcat.stop();}finally{tomcat.destroy();}
    }
}
