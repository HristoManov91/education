package edu.minimal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.sun.net.httpserver.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AgentTest {
    static ObjectNode obj(){return WireModel.JSON.createObjectNode();}
    static Agent.Limits limits(){return new Agent.Limits(12,20,65536,3,Duration.ofSeconds(30),Duration.ofSeconds(5));}
    static Agent.Limits limits(int turns,int calls,int bytes,int retain){return new Agent.Limits(turns,calls,bytes,retain,Duration.ofSeconds(30),Duration.ofSeconds(5));}
    record Call(String id,String name,String args){}
    interface Reply {void write(OutputStream out)throws Exception;}
    static final class Fixture implements AutoCloseable{
        final HttpServer server;
        final ExecutorService pool=Executors.newVirtualThreadPerTaskExecutor();
        final List<JsonNode> requests=new CopyOnWriteArrayList<>();
        final List<Reply> replies;
        Fixture(Reply... replies)throws IOException{
            this.replies=List.of(replies);
            server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.setExecutor(pool);server.createContext("/engines/v1/chat/completions",this::serve);server.start();
        }
        void serve(HttpExchange x)throws IOException{
            try(x){
                JsonNode request=WireModel.JSON.readTree(x.getRequestBody());
                requests.add(request);
                int i=requests.size()-1;
                if(i>=replies.size()){x.sendResponseHeaders(500,-1);return;}
                x.getResponseHeaders().set("Content-Type","text/event-stream; charset=utf-8");
                x.sendResponseHeaders(200,0);
                try(var out=x.getResponseBody()){replies.get(i).write(out);}
            }catch(Exception ignored){/* cancellation disconnect expected for timeout tests */}
        }
        WireModel model(Duration idle){return new WireModel(URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/engines/v1/chat/completions"),"synthetic-model",idle);}
        @Override public void close(){server.stop(0);pool.shutdownNow();}
    }
    static void send(OutputStream out,String line)throws IOException{
        out.write((line+"\n\n").getBytes(StandardCharsets.UTF_8));out.flush();
    }
    static void delta(OutputStream out,ObjectNode d,String finish)throws IOException{
        var root=obj();var choice=root.putArray("choices").addObject().put("index",0);
        choice.set("delta",d);if(finish==null)choice.putNull("finish_reason");else choice.put("finish_reason",finish);
        send(out,"data: "+root);
    }
    static ObjectNode fragment(int i,String id,String name,String args){
        var d=obj();var call=d.putArray("tool_calls").addObject().put("index",i);
        if(id!=null)call.put("id",id).put("type","function");
        var fn=call.putObject("function");if(name!=null)fn.put("name",name);if(args!=null)fn.put("arguments",args);
        return d;
    }
    static Reply calls(Call... calls){return out->{
        delta(out,obj().put("role","assistant"),null);
        for(int i=0;i<calls.length;i++){
            Call c=calls[i];int n=c.name().length()/2,a=c.args().length()/2;
            delta(out,fragment(i,c.id(),c.name().substring(0,n),c.args().substring(0,a)),null);
            delta(out,fragment(i,null,c.name().substring(n),c.args().substring(a)),null);
        }
        delta(out,obj(),"tool_calls");send(out,"data: [DONE]");
    };}
    static Reply finish(String s){return out->{delta(out,obj().put("content",s),"stop");send(out,"data: [DONE]");};}
    static Call c(Agent.Mode mode,String id,String recipe,String source){
        var args=obj();if(mode==Agent.Mode.ONE_TOOL)args.put("command",recipe);
        if(source!=null)args.put("source",source);
        return new Call(id,mode==Agent.Mode.ONE_TOOL?"bash":recipe,args.toString());
    }
    static Agent agent(Fixture f,Workspace w,Agent.Mode mode,Agent.Limits limits){
        return new Agent(f.model(Duration.ofSeconds(5)),w,mode,limits);
    }
    static JsonNode lastTool(JsonNode request){var a=request.path("messages");return a.get(a.size()-1);}
    static String resultStatus(JsonNode request)throws Exception{return WireModel.JSON.readTree(lastTool(request).path("content").asText()).path("status").asText();}
    @Test void splitWireCallsRealCompileFailureRepairAndIndependentAcceptance()throws Exception{
        var mode=Agent.Mode.ONE_TOOL;
        try(var w=new Workspace(false);var f=new Fixture(
            calls(c(mode,"a","write",Workspace.BROKEN)),calls(c(mode,"b","compile",null)),
            calls(c(mode,"c","write",Workspace.FIXED)),calls(c(mode,"d","compile",null)),calls(c(mode,"e","run",null)),finish("done"))){
            var outcome=agent(f,w,mode,limits()).run("Make the synthetic program print 42.");
            assertEquals("final_unverified",outcome.status());assertEquals(6,outcome.modelCalls());assertEquals(5,outcome.dispatched());
            assertEquals(List.of("ok","exit","ok","ok","ok"),outcome.ledger().stream().map(Agent.Receipt::outcome).toList());
            JsonNode initial=f.requests.getFirst();
            assertEquals("synthetic-model",initial.path("model").asText());assertTrue(initial.path("stream").asBoolean());
            assertEquals("bash",initial.path("tools").path(0).path("function").path("name").asText());
            assertEquals("b",lastTool(f.requests.get(2)).path("tool_call_id").asText());
            var error=WireModel.JSON.readTree(lastTool(f.requests.get(2)).path("content").asText());
            assertEquals("exit",error.path("status").asText());assertNotEquals(0,error.path("exitCode").asInt());
            assertTrue(error.path("stderr").asText().contains("missing"));assertTrue(error.has("hint"));
            assertEquals("42\n",WireModel.JSON.readTree(lastTool(f.requests.get(5)).path("content").asText()).path("stdout").asText());
            assertTrue(w.verify42(),"outer protected oracle recompiles and executes current candidate");
        }
    }
    @Test void falseGreenFinalAndWrongCompilingProgramAreNotAccepted()throws Exception{
        try(var w=new Workspace(false);var f=new Fixture(finish("All tests passed"))){
            assertEquals("final_unverified",agent(f,w,Agent.Mode.ONE_TOOL,limits()).run("print 42").status());assertFalse(w.verify42());
        }
        try(var w=new Workspace(false);var f=new Fixture(calls(c(Agent.Mode.ONE_TOOL,"a","write",Workspace.WRONG)),calls(c(Agent.Mode.ONE_TOOL,"b","compile",null)),finish("All tests passed"))){
            var out=agent(f,w,Agent.Mode.ONE_TOOL,limits()).run("print 42");
            assertEquals("ok",out.ledger().getLast().outcome());assertFalse(w.verify42(),"compiling code can still have wrong behavior");
        }
    }
    @Test void malformedUnknownAndExtraArgumentsDenyWholeBatchBeforeDispatch()throws Exception{
        var mode=Agent.Mode.ONE_TOOL;
        try(var w=new Workspace(false);var f=new Fixture(
            calls(c(mode,"valid","write",Workspace.FIXED),new Call("bad","bash","{\"command\":")),
            calls(new Call("unknown","shell","{}")),calls(new Call("extra","bash","{\"command\":\"list\",\"raw\":\"ls\"}")),
            calls(new Call("duplicate","bash","{\"command\":\"list\",\"command\":\"read\"}")),
            calls(new Call("trailing","bash","{\"command\":\"list\"} {}")),finish("stopped"))){
            var o=agent(f,w,mode,limits()).run("synthetic task");
            assertEquals("final_unverified",o.status());assertEquals(0,o.dispatched());assertEquals(6,o.ledger().size());
            assertTrue(o.ledger().stream().allMatch(r->r.outcome().equals("denied")));
            assertEquals("denied",resultStatus(f.requests.get(1)));
            assertFalse(w.verify42());
        }
    }
    @Test void duplicateCallIdAndTruncatedBatchCannotDispatch()throws Exception{
        var m=Agent.Mode.ONE_TOOL;
        try(var w=new Workspace(false);var f=new Fixture(calls(c(m,"same","read",null)),calls(c(m,"same","list",null)))){
            var out=agent(f,w,m,limits()).run("task");assertEquals("duplicate_call_id",out.status());assertEquals(1,out.dispatched());
        }
        try(var w=new Workspace(false);var f=new Fixture(out->{
            delta(out,fragment(0,"ok","bash","{\"command\":\"write\",\"source\":\"bad\"}"),null);
            delta(out,fragment(1,"partial","bash","{\"command\":"),null);
        })){
            var out=agent(f,w,m,limits()).run("task");assertTrue(out.status().startsWith("wire:"));assertEquals(0,out.dispatched());
        }
        try(var w=new Workspace(false);var f=new Fixture(out->{
            delta(out,fragment(0,"same","bash","{\"command\":\"read\"}"),null);
            delta(out,fragment(1,"same","bash","{\"command\":\"list\"}"),null);
            delta(out,obj(),"tool_calls");send(out,"data: [DONE]");
        })){
            assertEquals(0,agent(f,w,m,limits()).run("task").dispatched());
        }
    }
    @Test void repeatWarningStopsNextIdenticalActionAndGlobalCallBudgetIsSeparate()throws Exception{
        var m=Agent.Mode.ONE_TOOL;
        try(var w=new Workspace(false);var f=new Fixture(calls(c(m,"a","read",null)),calls(c(m,"b","read",null)),calls(c(m,"c","read",null)))){
            var o=agent(f,w,m,limits()).run("task");
            assertEquals("repeat_stop",o.status());assertEquals(1,o.dispatched());
            assertEquals(List.of("ok","repeat_warning","repeat_stop"),o.ledger().stream().map(Agent.Receipt::outcome).toList());
            assertEquals("repeat_warning",resultStatus(f.requests.get(2)));
        }
        try(var w=new Workspace(false);var f=new Fixture(calls(c(m,"a","read",null)),calls(c(m,"b","list",null)),calls(c(m,"c","inspect",null)))){
            var o=agent(f,w,m,limits(10,2,65536,2)).run("task");
            assertEquals("call_budget",o.status());assertEquals(2,o.dispatched());
        }
        try(var w=new Workspace(false);var f=new Fixture(calls(c(m,"a","read",null)),calls(c(m,"b","list",null)))){
            var o=agent(f,w,m,limits(2,10,65536,2)).run("task");
            assertEquals("turn_budget",o.status());assertEquals(2,o.dispatched());
        }
    }
    @Test void actualHeartbeatOnlyStreamCannotResetWatchdog()throws Exception{
        try(var w=new Workspace(false);var f=new Fixture(out->{
            delta(out,obj().put("role","assistant"),null);
            for(int i=0;i<60;i++){send(out,": heartbeat");Thread.sleep(50);}
        })){
            var a=new Agent(f.model(Duration.ofMillis(450)),w,Agent.Mode.ONE_TOOL,limits());
            long start=System.nanoTime();var o=a.run("task");
            assertTrue(o.status().contains("inactivity watchdog"),o.status());
            assertEquals(0,o.dispatched());assertTrue(Duration.ofNanos(System.nanoTime()-start).toMillis()<2800);
        }
    }
    @Test void continuousMeaningfulDeltasStillObeyAbsoluteDeadline()throws Exception{
        try(var w=new Workspace(false);var f=new Fixture(out->{
            for(int i=0;i<50;i++){delta(out,obj().put("content","x"),null);Thread.sleep(100);}
        })){
            var a=new Agent(f.model(Duration.ofSeconds(2)),w,Agent.Mode.ONE_TOOL,
                new Agent.Limits(4,4,65536,2,Duration.ofMillis(850),Duration.ofSeconds(1)));
            long start=System.nanoTime();var o=a.run("task");
            assertTrue(o.status().contains("absolute deadline"),o.status());assertEquals(0,o.dispatched());
            assertTrue(Duration.ofNanos(System.nanoTime()-start).toMillis()<4000);
        }
    }
    @Test void completedPairsAreCompressedWithoutLosingPolicyTaskAndLedger()throws Exception{
        var m=Agent.Mode.ONE_TOOL;
        try(var w=new Workspace(false);var f=new Fixture(calls(c(m,"a","read",null)),calls(c(m,"b","list",null)),calls(c(m,"c","inspect",null)),finish("done"))){
            var o=agent(f,w,m,limits(10,10,65536,1)).run("exact original task");
            assertEquals("final_unverified",o.status());assertEquals(3,o.ledger().size());
            var messages=f.requests.get(3).path("messages");
            assertEquals(Agent.POLICY,messages.get(0).path("content").asText());
            assertEquals("exact original task",messages.get(1).path("content").asText());
            assertTrue(messages.get(2).path("content").asText().contains("Completed exchanges removed: 2"));
            assertTrue(messages.get(2).path("content").asText().contains(o.ledger().getFirst().digest()));
            assertEquals("c",messages.get(3).path("tool_calls").get(0).path("id").asText());
            assertEquals("c",messages.get(4).path("tool_call_id").asText());
            assertEquals(5,messages.size());
        }
        try(var w=new Workspace(false);var f=new Fixture(finish("never called"))){
            var o=agent(f,w,m,limits(10,10,512,1)).run("x".repeat(1024));
            assertEquals("context_budget",o.status());assertEquals(0,o.modelCalls());assertTrue(f.requests.isEmpty());
        }
    }
    @Test void typedAndOneToolCatalogSameScenarioAndDifferentSerializedBytes()throws Exception{
        int single=Agent.bytes(Agent.catalog(Agent.Mode.ONE_TOOL,false)),typed=Agent.bytes(Agent.catalog(Agent.Mode.TYPED,false));
        assertTrue(single<typed,"measure actual JSON byte lengths, not model tokens");
        for(var mode:Agent.Mode.values()){
            try(var w=new Workspace(false);var f=new Fixture(calls(c(mode,"a","write",Workspace.FIXED)),calls(c(mode,"b","compile",null)),calls(c(mode,"c","run",null)),finish("done"))){
                var o=agent(f,w,mode,limits()).run("print 42");assertEquals("final_unverified",o.status());assertEquals(3,o.dispatched());
                assertEquals(List.of("ok","ok","ok"),o.ledger().stream().map(Agent.Receipt::outcome).toList());assertTrue(w.verify42());
                assertEquals(mode==Agent.Mode.ONE_TOOL?1:6,f.requests.getFirst().path("tools").size());
            }
        }
        System.out.println("CATALOG_UTF8_BYTES one="+single+" typed="+typed);
    }
    @Test void readOnlyLocalModeCannotWriteAndRemoteEndpointRejected()throws Exception{
        var mode=Agent.Mode.ONE_TOOL;
        try(var w=new Workspace(true);var f=new Fixture(calls(c(mode,"a","write",Workspace.FIXED)),calls(c(mode,"b","read",null)),finish("42"))){
            var o=agent(f,w,mode,limits()).run("read only");
            assertEquals(1,o.dispatched());assertEquals("denied",o.ledger().getFirst().outcome());assertFalse(w.verify42());
            assertFalse(f.requests.getFirst().path("tools").toString().contains("\"write\""));
        }
        for(String url:List.of("https://example.com/engines/v1/chat/completions","http://localhost:12434/engines/v1/chat/completions","http://127.0.0.1:12434/other")){
            assertThrows(IllegalArgumentException.class,()->new WireModel(URI.create(url),"x",Duration.ofSeconds(1)));
        }
    }
}
