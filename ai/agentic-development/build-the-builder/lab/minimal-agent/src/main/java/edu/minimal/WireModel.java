package edu.minimal;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public final class WireModel {
    static final ObjectMapper JSON=new ObjectMapper()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private final URI endpoint;
    private final String model;
    private final Duration idle;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    public WireModel(URI endpoint,String model,Duration idle){
        if(!"http".equals(endpoint.getScheme())||!"127.0.0.1".equals(endpoint.getHost())
            ||endpoint.getPort()<1||endpoint.getRawUserInfo()!=null||endpoint.getRawQuery()!=null||endpoint.getRawFragment()!=null
            ||!endpoint.getPath().equals("/engines/v1/chat/completions"))
            throw new IllegalArgumentException("exact loopback Chat Completions endpoint only");
        if(model.isBlank()||model.length()>200||idle.isNegative()||idle.isZero())throw new IllegalArgumentException("model configuration");
        this.endpoint=endpoint;this.model=model;this.idle=idle;
    }
    public static final class WireFailure extends Exception {
        WireFailure(String reason){super(reason);}
        WireFailure(String reason,Throwable cause){super(reason,cause);}
    }
    record Frame(String line,Exception error,boolean eof){}
    static long remaining(long end){return Math.max(0,end-System.nanoTime());}
    static long deadline(Duration d){return System.nanoTime()+d.toNanos();}
    // One bounded line per SSE data event is the supported fixture/DMR subset.
    static void read(InputStream in,BlockingQueue<Frame> frames){
        try{
            int total=0;ByteArrayOutputStream line=new ByteArrayOutputStream();
            for(int b;(b=in.read())!=-1;){
                if(++total>131072)throw new IOException("stream size");
                if(b=='\n'){
                    frames.put(new Frame(line.toString(StandardCharsets.UTF_8).replaceFirst("\\r$",""),null,false));line.reset();
                }else{if(line.size()>=16384)throw new IOException("line size");line.write(b);}
            }
            if(line.size()!=0)throw new IOException("incomplete SSE line");
            frames.put(new Frame(null,null,true));
        }catch(Exception e){try{frames.put(new Frame(null,e,false));}catch(InterruptedException ignored){Thread.currentThread().interrupt();}}
    }
    static final class Parts {
        String id;
        StringBuilder name=new StringBuilder(),args=new StringBuilder();
        void add(JsonNode part)throws WireFailure{
            if(part.has("type")&&!"function".equals(part.path("type").asText()))throw new WireFailure("not a function");
            if(part.has("id")){
                String next=part.path("id").asText();
                if(!next.matches("[A-Za-z0-9_-]{1,128}")||id!=null&&!id.equals(next))throw new WireFailure("inconsistent call id");
                id=next;
            }
            JsonNode fn=part.path("function");
            for(String key:List.of("name","arguments"))if(fn.has(key)){
                if(!fn.get(key).isTextual())throw new WireFailure("nontext function fragment");
                var buf=key.equals("name")?name:args;buf.append(fn.get(key).textValue());
                if(buf.length()>(key.equals("name")?128:8192))throw new WireFailure("function fragment size");
            }
        }
        ObjectNode assemble()throws WireFailure{
            if(id==null||!name.toString().matches("[A-Za-z0-9_-]{1,64}")||args.isEmpty())
                throw new WireFailure("incomplete call");
            ObjectNode call=JSON.createObjectNode();call.put("id",id).put("type","function");
            call.putObject("function").put("name",name.toString()).put("arguments",args.toString());return call;
        }
    }
    public ObjectNode generate(List<ObjectNode> history,ArrayNode tools,Duration absolute)throws WireFailure{
        if(absolute.isNegative()||absolute.isZero())throw new WireFailure("absolute deadline");
        long end=deadline(absolute), quietEnd=deadline(idle);
        ObjectNode payload=JSON.createObjectNode();payload.put("model",model).put("stream",true).put("temperature",0).put("max_tokens",1024);
        var messages=payload.putArray("messages");history.forEach(messages::add);
        payload.set("tools",tools);
        if(tools.size()>0)payload.put("tool_choice","auto");
        InputStream body=null;Thread reader=null;CompletableFuture<HttpResponse<InputStream>> future=null;
        try{
            var request=HttpRequest.newBuilder(endpoint).timeout(absolute)
                .header("Content-Type","application/json").header("Accept","text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload))).build();
            future=http.sendAsync(request,HttpResponse.BodyHandlers.ofInputStream());
            var res=future.get(Math.max(1,Math.min(remaining(end),remaining(quietEnd))),TimeUnit.NANOSECONDS);
            body=res.body();
            if(res.statusCode()!=200||!res.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT).startsWith("text/event-stream"))
                throw new WireFailure("non-SSE response "+res.statusCode());
            BlockingQueue<Frame> queue=new ArrayBlockingQueue<>(64);
            InputStream stream=body;
            reader=Thread.ofVirtual().start(()->read(stream,queue));
            StringBuilder content=new StringBuilder();TreeMap<Integer,Parts> calls=new TreeMap<>();
            String finish=null;boolean done=false;
            while(!done){
                long n=Math.min(remaining(end),remaining(quietEnd));
                if(n<=0)throw new WireFailure(remaining(end)==0?"absolute deadline":"inactivity watchdog");
                Frame frame=queue.poll(n,TimeUnit.NANOSECONDS);
                if(frame==null)throw new WireFailure(remaining(end)==0?"absolute deadline":"inactivity watchdog");
                if(frame.error()!=null)throw new WireFailure("stream read",frame.error());
                if(frame.eof())throw new WireFailure("truncated stream");
                String line=frame.line();
                if(line.isBlank()||line.startsWith(":"))continue;
                if(!line.startsWith("data:"))continue;
                String data=line.substring(5).strip();
                if(data.equals("[DONE]")){done=true;continue;}
                JsonNode root=JSON.readTree(data);
                if(root==null||!root.isObject()||root.has("error"))throw new WireFailure("invalid model response");
                JsonNode choices=root.path("choices");
                if(!choices.isArray()||choices.size()>1)throw new WireFailure("expected one choice");
                if(choices.isEmpty())continue; // e.g. usage-only
                JsonNode choice=choices.get(0);
                if(!choice.path("index").isIntegralNumber()||choice.path("index").intValue()!=0)throw new WireFailure("choice index");
                JsonNode delta=choice.path("delta");
                if(!delta.isObject())throw new WireFailure("missing delta");
                if(delta.has("role")&&!"assistant".equals(delta.path("role").asText()))throw new WireFailure("role");
                boolean progress=false;
                if(delta.hasNonNull("content")){
                    if(!delta.get("content").isTextual())throw new WireFailure("content type");
                    String text=delta.get("content").textValue();content.append(text);
                    if(content.length()>8192)throw new WireFailure("content size");progress=!text.isEmpty();
                }
                if(delta.hasNonNull("tool_calls")){
                    if(!delta.get("tool_calls").isArray())throw new WireFailure("tool calls type");
                    for(JsonNode part:delta.get("tool_calls")){
                        if(!part.path("index").isIntegralNumber()||!part.path("index").canConvertToInt())throw new WireFailure("call index");
                        int idx=part.path("index").intValue();if(idx<0||idx>=4)throw new WireFailure("call batch size");
                        Parts p=calls.computeIfAbsent(idx,i->new Parts());
                        int before=p.name.length()+p.args.length();String oldId=p.id;
                        p.add(part);
                        progress|=before!=p.name.length()+p.args.length()||!Objects.equals(oldId,p.id);
                    }
                }
                if(finish!=null&&progress)throw new WireFailure("data after finish");
                if(choice.hasNonNull("finish_reason")){
                    if(finish!=null||!choice.get("finish_reason").isTextual())throw new WireFailure("duplicate/invalid finish");
                    finish=choice.get("finish_reason").textValue();
                }
                if(progress)quietEnd=deadline(idle);
            }
            if(calls.isEmpty()){
                if(!"stop".equals(finish)||content.toString().isBlank())throw new WireFailure("missing complete final");
                return JSON.createObjectNode().put("role","assistant").put("content",content.toString());
            }
            if(!"tool_calls".equals(finish))throw new WireFailure("unfinished calls");
            ObjectNode message=JSON.createObjectNode().put("role","assistant");
            if(content.isEmpty())message.putNull("content");else message.put("content",content.toString());
            ArrayNode array=message.putArray("tool_calls");Set<String> ids=new HashSet<>();int i=0;
            for(var e:calls.entrySet()){
                if(e.getKey()!=i++)throw new WireFailure("missing call index");
                ObjectNode call=e.getValue().assemble();
                if(!ids.add(call.path("id").asText()))throw new WireFailure("duplicate call id");
                array.add(call);
            }
            return message;
        }catch(WireFailure e){throw e;}
        catch(TimeoutException e){throw new WireFailure(remaining(end)==0?"absolute deadline":"inactivity watchdog",e);}
        catch(Exception e){if(e instanceof InterruptedException)Thread.currentThread().interrupt();throw new WireFailure("model transport/JSON failure",e);}
        finally{
            if(future!=null&&!future.isDone())future.cancel(true);
            if(reader!=null)reader.interrupt();
            if(body!=null)try{body.close();}catch(IOException ignored){}
        }
    }
}
