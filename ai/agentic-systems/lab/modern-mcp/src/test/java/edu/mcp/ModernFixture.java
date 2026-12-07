package edu.mcp;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.McpSchema.*;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.server.*;
import io.modelcontextprotocol.modern.server.feature.*;
import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.charset.StandardCharsets;

final class ModernFixture implements AutoCloseable {
    static final String UI="ui://education/report";
    static final String MIME="text/html;profile=mcp-app";
    static final Map<String,Object> EMPTY_SCHEMA=Map.of("type","object","properties",Map.of(),"additionalProperties",false);
    static final Map<String,Object> QUOTE_SCHEMA=Map.of("type","object","properties",Map.of(
        "destination",Map.of("type","string","enum",List.of("Sofia","Varna"))),
        "required",List.of("destination"),"additionalProperties",false);
    static final Map<String,Object> HANDLE_SCHEMA=Map.of("type","object","properties",Map.of(
        "handle",Map.of("type","string")),"required",List.of("handle"),"additionalProperties",false);
    static final ClientCapabilities FORM=ClientCapabilities.builder()
        .elicitation(new ClientCapabilities.Elicitation(new ClientCapabilities.Elicitation.Form(),null)).build();
    record Handle(String actor,String value){}
    static final class State {
        final Map<String,Handle> handles=new ConcurrentHashMap<>();
        final Set<String> receipts=ConcurrentHashMap.newKeySet();
        final AtomicInteger effects=new AtomicInteger();
    }
    final AtomicInteger listed=new AtomicInteger(), calls=new AtomicInteger();
    final Tomcat tomcat;
    final HttpServletMcpTransport servlet;
    final String url;
    final String instance;
    final State state;

    ModernFixture(String instance,State state,byte[] key,Clock clock,Path dir)throws Exception{
        this.instance=instance;this.state=state;
        var server=McpServer.builder().serverInfo(Implementation.builder("education-mcp","1.0").build())
            .discoverCache(60000,CacheScope.PUBLIC)
            .requestStateCodec(HmacRequestStateCodec.builder().key(key).clock(clock)
                .ttl(Duration.ofMinutes(5)).principalExtractor(c->(String)c.get("actor")).build())
            .feature(ToolsFeature.ofSync(tools()))
            .feature(ResourcesFeature.ofSync(resources())).build();
        servlet=HttpServletMcpTransport.builder(server).endpoint("/mcp")
            .contextExtractor(req->McpTransportContext.create(Map.of("actor",req.getAttribute("actor"))))
            .build();
        Files.createDirectories(dir);
        tomcat=new Tomcat();tomcat.setBaseDir(dir.toString());tomcat.setPort(0);
        var context=tomcat.addContext("",dir.toAbsolutePath().toString());
        var wrapper=Tomcat.addServlet(context,"mcp",servlet);wrapper.setAsyncSupported(true);wrapper.setLoadOnStartup(1);
        context.addServletMappingDecoded("/*","mcp");
        // Test-only bearer mapping. Never trust a client-supplied actor or a model argument.
        FilterDef fd=new FilterDef();fd.setFilterName("fixture-auth");
        fd.setFilter(new Filter(){
            public void doFilter(ServletRequest rq,ServletResponse rs,FilterChain chain)throws java.io.IOException,ServletException{
                var request=(HttpServletRequest)rq;var response=(HttpServletResponse)rs;
                String token=request.getHeader("Authorization");
                if(!Set.of("Bearer alice","Bearer bob").contains(Objects.toString(token,""))){
                    response.setStatus(401);return;
                }
                request.setAttribute("actor",token.substring(7));chain.doFilter(rq,rs);
            }
        });
        context.addFilterDef(fd);var fm=new FilterMap();fm.setFilterName("fixture-auth");fm.addURLPattern("/*");context.addFilterMap(fm);
        tomcat.getConnector().setProperty("address","127.0.0.1");
        tomcat.start();url="http://127.0.0.1:"+tomcat.getConnector().getLocalPort()+"/mcp";
    }
    static String actor(McpRequestContext ctx){return (String)ctx.transportContext().get("actor");}
    static CallToolResult text(String value){return CallToolResult.builder().addContent(TextContent.builder(value).build()).build();}
    static CallToolResult denied(){return CallToolResult.builder().isError(true).addContent(TextContent.builder("denied").build()).build();}
    private McpSyncToolRepository tools(){
        Map<String,McpSyncTool> all=new TreeMap<>();
        all.put("instance",McpSyncTool.of(Tool.builder("instance",EMPTY_SCHEMA).build(),(c,r)->{
            calls.incrementAndGet();return McpSyncResponse.result(text(instance));}));
        all.put("create_handle",McpSyncTool.of(Tool.builder("create_handle",EMPTY_SCHEMA).build(),(c,r)->{
            String id=UUID.randomUUID().toString();state.handles.put(id,new Handle(actor(c),"approved-report"));
            return McpSyncResponse.result(text(id));}));
        all.put("read_handle",McpSyncTool.of(Tool.builder("read_handle",HANDLE_SCHEMA).build(),(c,r)->{
            var h=state.handles.get(r.arguments().get("handle"));
            return McpSyncResponse.result(h==null||!h.actor.equals(actor(c))?denied():text(h.value));}));
        all.put("confirm_quote",McpSyncTool.of(Tool.builder("confirm_quote",QUOTE_SCHEMA).build(),FORM,(c,r)->{
            String dest=(String)r.arguments().get("destination");
            if(r.requestState()==null){
                if(c.isRetry())return McpSyncResponse.result(denied());
                String pending=dest+":"+UUID.randomUUID();
                return McpSyncResponse.result(InputRequiredResult.builder().requestState(pending)
                    .elicit("confirm",ElicitFormRequest.builder("Confirm synthetic quote to "+dest+"?",
                        Map.of("type","object","properties",Map.of("confirm",Map.of("type","boolean")),"required",List.of("confirm"))).build()).build());
            }
            // Codec binds principal/method/tool/expiry. Bind exact arguments and dedup business effect separately.
            if(!r.requestState().startsWith(dest+":"))return McpSyncResponse.result(denied());
            var answer=InputResponses.get(r.inputResponses(),"confirm",ElicitResult.class,McpJsonDefaults.getMapper());
            if(answer==null||answer.action()!=ElicitResult.Action.ACCEPT||answer.content()==null||
                !Boolean.TRUE.equals(answer.content().get("confirm")))return McpSyncResponse.result(denied());
            // Shared in-memory fixture only; not durable, not atomic with an external side effect.
            if(state.receipts.add(actor(c)+":"+r.requestState()))state.effects.incrementAndGet();
            return McpSyncResponse.result(text("confirmed:"+dest));
        }));
        all.put("report",McpSyncTool.of(Tool.builder("report",EMPTY_SCHEMA)
            .meta(Map.of("ui",Map.of("resourceUri",UI))).build(),(c,r)->McpSyncResponse.result(text("Report: 2 synthetic records"))));
        all.put("alice_report",McpSyncTool.of(Tool.builder("alice_report",EMPTY_SCHEMA).build(),(c,r)->McpSyncResponse.result(text("alice-only"))));
        return new McpSyncToolRepository(){
            public ToolsPage list(McpRequestContext c,String cursor){
                listed.incrementAndGet();
                if(cursor!=null)throw McpException.invalidParams("unknown cursor");
                var items=all.values().stream().filter(t->!t.definition().name().equals("alice_report")||actor(c).equals("alice"))
                    .map(McpSyncTool::definition).toList();
                return new ToolsPage(items,null,60000L,CacheScope.PRIVATE);
            }
            public McpSyncTool find(McpRequestContext c,String name){
                return name.equals("alice_report")&&!actor(c).equals("alice")?null:all.get(name);
            }
        };
    }
    private McpSyncResourceRepository resources(){
        return new McpSyncResourceRepository(){
            public ResourcesPage list(McpRequestContext c,String cursor){
                if(cursor!=null)throw McpException.invalidParams("unknown cursor");
                return ResourcesPage.of(List.of(Resource.builder(UI,"synthetic report").mimeType(MIME)
                    .meta(Map.of("ui",Map.of("csp",Map.of("connectDomains",List.of(),"resourceDomains",List.of())))).build()));
            }
            public McpSyncResource find(McpRequestContext c,String uri){
                if(!UI.equals(uri))return null;
                return McpSyncResource.of((ctx,req)->{
                    String html;
                    try(var input=ModernFixture.class.getResourceAsStream("/report.html")){
                        html=new String(Objects.requireNonNull(input).readAllBytes(),StandardCharsets.UTF_8);
                    }catch(java.io.IOException e){throw new IllegalStateException(e);}
                    return McpSyncResponse.result(ReadResourceResult.builder(List.of(
                        TextResourceContents.builder(UI,html).mimeType(MIME)
                            .meta(Map.of("ui",Map.of("csp",Map.of("connectDomains",List.of(),"resourceDomains",List.of())))).build()))
                        .ttlMs(0L).cacheScope(CacheScope.PRIVATE).build());
                });
            }
        };
    }
    @Override public void close()throws Exception{
        try{tomcat.stop();}finally{tomcat.destroy();}
    }
}
