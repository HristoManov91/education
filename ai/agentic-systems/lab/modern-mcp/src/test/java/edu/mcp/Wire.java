package edu.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

final class Wire {
    static final String VERSION="2026-07-28";
    static final String V="io.modelcontextprotocol/protocolVersion";
    static final String C="io.modelcontextprotocol/clientCapabilities";
    static final String INFO="io.modelcontextprotocol/clientInfo";
    static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    static Map<String,Object> meta(boolean form){
        return Map.of(V,VERSION,C,form?Map.of("elicitation",Map.of("form",Map.of())):Map.of(),
            INFO,Map.of("name","education-wire","version","1"));
    }
    static Map<String,Object> params(Map<String,Object> values, boolean form){
        var m=new LinkedHashMap<String,Object>(values);m.put("_meta",meta(form));return m;
    }
    record Response(int status,HttpHeaders headers,Map<String,Object> json) {
        Map<String,Object> result(){return obj(json.get("result"));}
        Map<String,Object> error(){return obj(json.get("error"));}
        String text(){return (String)obj(((List<?>)result().get("content")).getFirst()).get("text");}
    }
    @SuppressWarnings("unchecked") static Map<String,Object> obj(Object o){return (Map<String,Object>)o;}
    static Response request(String endpoint,String method,Map<String,Object> params,String actor,String methodHeader,String nameHeader,String versionHeader) throws Exception {
        var b=HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(20))
            .header("Accept","application/json, text/event-stream").header("Content-Type","application/json");
        if(actor!=null)b.header("Authorization","Bearer "+actor);
        if(methodHeader!=null)b.header("Mcp-Method",methodHeader);
        if(nameHeader!=null)b.header("Mcp-Name",nameHeader);
        if(versionHeader!=null)b.header("MCP-Protocol-Version",versionHeader);
        String payload=McpJsonDefaults.getMapper().writeValueAsString(Map.of("jsonrpc","2.0","id",7,"method",method,"params",params));
        var r=HTTP.send(b.POST(HttpRequest.BodyPublishers.ofString(payload)).build(),HttpResponse.BodyHandlers.ofString());
        String body=r.body();
        // Legacy transport may use one SSE message even for a nonstreaming response.
        if(r.headers().firstValue("Content-Type").orElse("").contains("text/event-stream"))
            body=body.lines().filter(line->line.startsWith("data:")).map(line->line.substring(5).strip()).findFirst().orElseThrow();
        @SuppressWarnings("unchecked") Map<String,Object> json=body.isBlank()?Map.of():McpJsonDefaults.getMapper().readValue(body,Map.class);
        return new Response(r.statusCode(),r.headers(),json);
    }
    static Response modern(String endpoint,String method,Map<String,Object> values,String actor,boolean form)throws Exception{
        Object name=values.getOrDefault("name",values.get("uri"));
        return request(endpoint,method,params(values,form),actor,method,name==null?null:name.toString(),VERSION);
    }
    static Map<String,Object> call(String name,Map<String,Object> args){
        return Map.of("name",name,"arguments",args);
    }
}
