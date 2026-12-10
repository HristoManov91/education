package edu.responsibility;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Inert local model-serving teaching fixture. No model loading, downloads or OS command execution. */
public final class ModelBoundary {
    private static final int MAX_ARTIFACT=4096, MAX_REQUEST=128;
    private static final String DIGEST="[0-9a-f]{64}";
    private static final String EPOCH="[0-9]{1,9}";
    private final Path root;
    private final Set<String> reviewedRoster;
    private final Map<String,String> roleTokens;
    private long epoch=0, effects=0, activations=0, quarantines=0;
    private String pending=null, active=null;

    private ModelBoundary(Path root,Set<String> roster,Map<String,String> tokens){
        this.root=root.toAbsolutePath().normalize();
        if(!Files.isDirectory(this.root,LinkOption.NOFOLLOW_LINKS)
            ||roster.isEmpty()||roster.stream().anyMatch(d->!d.matches(DIGEST)))
            throw new IllegalArgumentException("Invalid trusted fixture setup");
        reviewedRoster=Set.copyOf(roster);
        roleTokens=Map.copyOf(tokens);
        if(new HashSet<>(tokens.values()).size()!=3||tokens.values().stream().anyMatch(s->!s.matches("[0-9a-f]{32}")))
            throw new IllegalArgumentException("Invalid synthetic role credentials");
    }

    private static String hash(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private boolean intact(String digest){
        if(!reviewedRoster.contains(digest)||!digest.matches(DIGEST))return false;
        // Never take a path, URL, model loader or executable from the request.
        Path file=root.resolve(digest+".fixture");
        try{
            if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS)
                ||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>MAX_ARTIFACT)return false;
            try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
                byte[] bytes=in.readNBytes(MAX_ARTIFACT+1);
                return bytes.length<=MAX_ARTIFACT&&hash(bytes).equals(digest);
            }
        }catch(IOException|RuntimeException e){return false;}
    }
    private boolean authorized(HttpExchange e,String role){
        var headers=e.getRequestHeaders().get("Authorization");
        if(headers==null||headers.size()!=1)return false;
        String expected="Bearer "+roleTokens.get(role);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
            headers.getFirst().getBytes(StandardCharsets.UTF_8));
    }
    private static void reply(HttpExchange e,int status,String text)throws IOException{
        byte[] raw=text.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type","text/plain; charset=utf-8");
        e.getResponseHeaders().set("Cache-Control","no-store");
        e.sendResponseHeaders(status,raw.length);
        e.getResponseBody().write(raw);
    }
    private record Request(long epoch,String digest){}
    private static Request pair(String body){
        if(!body.matches(EPOCH+":"+DIGEST))return null;
        String[] parts=body.split(":",2);
        return new Request(Long.parseLong(parts[0]),parts[1]);
    }
    private void quarantine(){
        active=null;pending=null;epoch++;quarantines++;
    }

    /** Single synchronized fixture state machine. Role tokens supplied by trusted launcher,
     * not authentication/IAM for a production deployment. Only actual fixed effects counted. */
    private synchronized void handle(HttpExchange exchange)throws IOException{
        try(exchange){
            URI uri=exchange.getRequestURI();
            if(uri.getRawQuery()!=null){reply(exchange,400,"INVALID_REQUEST");return;}
            String path=uri.getRawPath();
            String role=switch(path){
                case "/infer"->"reader";
                case "/review","/status"->"reviewer";
                case "/activate","/quarantine"->"manager";
                default->null;
            };
            if(role==null){reply(exchange,404,"UNKNOWN_OPERATION");return;}
            if(!exchange.getRequestMethod().equals(path.equals("/status")?"GET":"POST")){
                reply(exchange,405,"METHOD_DENIED");return;
            }
            if(!authorized(exchange,role)){reply(exchange,403,"DENIED");return;}
            if(path.equals("/status")){
                reply(exchange,200,"epoch="+epoch+"\nactive="+Objects.toString(active,"-")
                    +"\npending="+Objects.toString(pending,"-")+"\neffects="+effects
                    +"\nactivations="+activations+"\nquarantines="+quarantines+"\n");
                return;
            }
            byte[] raw=exchange.getRequestBody().readNBytes(MAX_REQUEST+1);
            if(raw.length>MAX_REQUEST){reply(exchange,413,"TOO_LARGE");return;}
            String body=new String(raw,StandardCharsets.US_ASCII);
            if(path.equals("/quarantine")){
                if(!body.matches(EPOCH)){reply(exchange,400,"INVALID_REQUEST");return;}
                if(Long.parseLong(body)!=epoch){reply(exchange,409,"STALE");return;}
                quarantine();reply(exchange,200,"QUARANTINED");return;
            }
            Request req=pair(body);
            if(req==null){reply(exchange,400,"INVALID_REQUEST");return;}
            if(req.epoch()!=epoch){reply(exchange,409,"STALE");return;}
            if(!reviewedRoster.contains(req.digest())){reply(exchange,403,"NOT_IN_REVIEWED_ROSTER");return;}
            switch(path){
                case "/review"->{
                    if(active!=null){reply(exchange,409,"QUARANTINE_FIRST");return;}
                    if(!intact(req.digest())){pending=null;reply(exchange,422,"ARTIFACT_MISMATCH");return;}
                    pending=req.digest();reply(exchange,200,"REVIEWED");
                }
                case "/activate"->{
                    if(active!=null||!req.digest().equals(pending)){reply(exchange,409,"REVIEW_REQUIRED");return;}
                    if(!intact(req.digest())){quarantine();reply(exchange,422,"ARTIFACT_MISMATCH");return;}
                    active=req.digest();pending=null;epoch++;activations++;
                    reply(exchange,200,"ACTIVATED");
                }
                case "/infer"->{
                    if(!req.digest().equals(active)){reply(exchange,409,"NOT_ACTIVE");return;}
                    if(!intact(req.digest())){quarantine();reply(exchange,422,"ARTIFACT_MISMATCH");return;}
                    // No input prompt, inference engine, arbitrary subprocess or real model.
                    effects++;reply(exchange,200,"SYNTHETIC_RESULT");
                }
                default->throw new IllegalStateException("unreachable");
            }
        }
    }

    public static void main(String[] args)throws Exception{
        if(args.length!=3)throw new IllegalArgumentException("Trusted root and two inert digests required");
        var tokens=Map.of("reader",Objects.requireNonNull(System.getenv("FIXTURE_READER")),
            "manager",Objects.requireNonNull(System.getenv("FIXTURE_MANAGER")),
            "reviewer",Objects.requireNonNull(System.getenv("FIXTURE_REVIEWER")));
        var fixture=new ModelBoundary(Path.of(args[0]),Set.of(args[1],args[2]),tokens);
        HttpServer server=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),0);
        server.createContext("/",fixture::handle);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(()->server.stop(0)));
        System.out.println("READY "+server.getAddress().getPort());System.out.flush();
    }
}
