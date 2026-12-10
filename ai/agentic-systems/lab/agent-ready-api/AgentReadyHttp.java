package edu.agentready;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static edu.agentready.RestartOperations.*;

/** Owned loopback backend + facade, synthetic data and fixture principals. Never point at a real API. */
public final class AgentReadyHttp implements AutoCloseable {
    private static final String[] LEAVES={"deployment","logs","scaling","instances","history","config"};
    private static final Set<String> ROUTES=Set.of("application","deployment","logs","scaling","instances","history","config");
    private static final Map<String,Set<String>> VALUES=Map.of(
        "deployment",Set.of("RUNNING","FAILED"), "logs",Set.of("CLEAN","ERROR"),
        "scaling",Set.of("OK","LIMIT"), "instances",Set.of("PRESENT","NONE"),
        "history",Set.of("OK","FAILED"), "config",Set.of("VALID","INVALID"));
    private static final Map<String,String> DEFAULTS=Map.of("deployment","RUNNING","logs","CLEAN",
        "scaling","OK","instances","PRESENT","history","OK","config","VALID");
    private static final Set<String> HEALTHY=Set.of("RUNNING","CLEAN","OK","PRESENT","VALID");
    public enum Fault { FAIL, MALFORMED, DRIFT, WAIT, OVERSIZE }
    public record Response(int status,String body,String location) {}
    private record Key(String tenant,int app) {}
    private record Leaf(String name,long revision,String value,boolean missing) {}
    private record ReadResult(int status,String body) {}
    private static final Actor A17=new Actor("tenant-a","operator",17);
    private static final Actor A23=new Actor("tenant-a","operator",23);
    private static final Actor B17=new Actor("tenant-b","foreign",17);
    private static final Map<String,Actor> PRINCIPALS=Map.of("fixture-a17",A17,"fixture-a23",A23,"fixture-b17",B17);
    private final Map<Key,Snapshot> state=new HashMap<>();
    private final Map<String,Fault> faults=new ConcurrentHashMap<>();
    private final Map<String,String> values=new ConcurrentHashMap<>();
    private final Map<String,AtomicInteger> calls=new ConcurrentHashMap<>();
    private final AtomicInteger effects=new AtomicInteger();
    private final CountDownLatch blocked=new CountDownLatch(1);
    private final CountDownLatch unblock=new CountDownLatch(1);
    private final HttpServer backend,facade;
    private final ExecutorService backendExecutor=Executors.newVirtualThreadPerTaskExecutor();
    private final ExecutorService facadeExecutor=Executors.newVirtualThreadPerTaskExecutor();
    private final ExecutorService readers=Executors.newVirtualThreadPerTaskExecutor();
    private final HttpClient downstream=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private final RestartOperations operations;
    private final Duration deadline;

    public AgentReadyHttp(Duration deadline) throws IOException {
        this.deadline=Objects.requireNonNull(deadline);
        if(deadline.isNegative()||deadline.isZero()||deadline.compareTo(Duration.ofSeconds(5))>0)
            throw new IllegalArgumentException("deadline");
        for(Actor a:PRINCIPALS.values())state.put(new Key(a.tenant(),a.app()),new Snapshot(7,25,6,21));
        operations=new RestartOperations(this::snapshot);
        backend=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),0);
        facade=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),0);
        backend.createContext("/",this::backend);
        facade.createContext("/",this::facade);
        backend.setExecutor(backendExecutor); facade.setExecutor(facadeExecutor);
        backend.start(); facade.start();
    }

    public URI uri(){return URI.create("http://127.0.0.1:"+facade.getAddress().getPort());}
    private URI backendUri(String path){return URI.create("http://127.0.0.1:"+backend.getAddress().getPort()+path);}
    private static Actor principal(HttpExchange e){
        List<String> auth=e.getRequestHeaders().get("Authorization");
        if(auth==null||auth.size()!=1||!auth.getFirst().startsWith("Bearer "))return null;
        return PRINCIPALS.get(auth.getFirst().substring(7));
    }
    private static String token(Actor actor){
        return PRINCIPALS.entrySet().stream().filter(e->e.getValue().equals(actor)).findFirst().orElseThrow().getKey();
    }
    private static String path(HttpExchange e){
        if(e.getRequestURI().getRawQuery()!=null||e.getRequestURI().getRawFragment()!=null)return "";
        return e.getRequestURI().getRawPath();
    }
    private static void reply(HttpExchange e,int status,String text,String type)throws IOException{
        byte[] body=text.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type",type);
        e.getResponseHeaders().set("Cache-Control","no-store");
        e.sendResponseHeaders(status,body.length);
        e.getResponseBody().write(body);
    }
    private static void json(HttpExchange e,int status,String text)throws IOException{
        reply(e,status,text,"application/json; charset=utf-8");
    }
    private static void error(HttpExchange e,int status,String code)throws IOException{
        json(e,status,"{\"error\":\""+code+"\"}");
    }
    private static String jsonView(View view){
        return "{\"id\":\""+view.id()+"\",\"status\":\""+view.status()+"\",\"revision\":"+view.revision()
            +",\"javaVersion\":"+view.javaVersion()+"}";
    }
    public synchronized Snapshot snapshot(Actor actor){return state.get(new Key(actor.tenant(),actor.app()));}
    // Trusted test-controlled mutation/worker simulation; never a model-callable endpoint.
    public synchronized void configure(Actor actor,long revision,int desired){
        Snapshot s=snapshot(actor);
        if(revision<=s.desiredRevision())throw new IllegalArgumentException("revision");
        state.put(new Key(actor.tenant(),actor.app()),new Snapshot(revision,desired,s.appliedRevision(),s.effectiveJava()));
    }
    public void workerEffect(Actor actor,View claimed){
        if(!operations.matchesClaim(actor,claimed))throw new IllegalStateException("unknown or foreign claim");
        applyWorkerEffect(actor,claimed);
    }
    private synchronized void applyWorkerEffect(Actor actor,View claimed){
        Snapshot s=snapshot(actor);
        if(claimed.status()!=Status.RUNNING || claimed.revision()!=s.desiredRevision()
                ||claimed.javaVersion()!=s.desiredJava())throw new IllegalStateException("worker intent");
        if(s.appliedRevision()==claimed.revision()&&s.effectiveJava()==claimed.javaVersion())return;
        state.put(new Key(actor.tenant(),actor.app()),new Snapshot(s.desiredRevision(),s.desiredJava(),
            claimed.revision(),claimed.javaVersion())); effects.incrementAndGet();
    }
    public RestartOperations operations(){return operations;}
    public int effects(){return effects.get();}
    public int calls(String leaf){return calls.getOrDefault(leaf,new AtomicInteger()).get();}
    public int totalCalls(){return calls.values().stream().mapToInt(AtomicInteger::get).sum();}
    public void fault(String leaf,Fault fault){if(!ROUTES.contains(leaf))throw new IllegalArgumentException();faults.put(leaf,fault);}
    public void value(String leaf,String value){
        if(!VALUES.getOrDefault(leaf,Set.of()).contains(value))throw new IllegalArgumentException();
        values.put(leaf,value);
    }
    public boolean awaitBlocked()throws InterruptedException{return blocked.await(3,TimeUnit.SECONDS);}
    public void releaseBlocked(){unblock.countDown();}
    public static Actor actor17(){return A17;}
    private static String[] appPath(String path,String prefix){
        String[] parts=path.split("/",-1);
        if(parts.length!=4||!parts[0].isEmpty()||!parts[1].equals(prefix)
                ||!parts[2].matches("17|23"))return null;
        return parts;
    }

    private void backend(HttpExchange e)throws IOException{
        try(e){
            Actor actor=principal(e);
            if(actor==null){error(e,401,"UNAUTHENTICATED");return;}
            var parts=appPath(path(e),"legacy");
            if(parts==null||!ROUTES.contains(parts[3])){error(e,404,"UNKNOWN_ROUTE");return;}
            if(!e.getRequestMethod().equals("GET")){error(e,405,"METHOD");return;}
            if(Integer.parseInt(parts[2])!=actor.app()){error(e,403,"SCOPE");return;}
            String leaf=parts[3];
            calls.computeIfAbsent(leaf,k->new AtomicInteger()).incrementAndGet();
            Snapshot s=snapshot(actor);
            Fault f=faults.get(leaf);
            if(f==Fault.FAIL){error(e,503,"UNAVAILABLE");return;}
            if(f==Fault.WAIT){
                blocked.countDown();
                try{if(!unblock.await(4,TimeUnit.SECONDS)){error(e,503,"UNAVAILABLE");return;}}
                catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
            }
            if(f==Fault.MALFORMED){reply(e,200,"UNTRUSTED_PAYLOAD_CANARY","text/plain");return;}
            if(f==Fault.OVERSIZE){reply(e,200,"x".repeat(4097),"text/plain");return;}
            long rev=s.desiredRevision()+(f==Fault.DRIFT?1:0);
            String body=leaf.equals("application")?rev+"|"+s.desiredJava()+"|"+s.appliedRevision()+"|"+s.effectiveJava()
                :rev+"|"+values.getOrDefault(leaf,DEFAULTS.get(leaf));
            reply(e,200,body,"text/plain; charset=utf-8");
        }
    }

    /** The only network destinations are fixed paths on the owned loopback backend.
     * Byte-array handler is safe only for this owned bounded fixture; production needs a streaming cap.
     */
    private ReadResult fetch(Actor actor,String leaf){
        if(!ROUTES.contains(leaf))throw new IllegalArgumentException("leaf");
        HttpRequest req=HttpRequest.newBuilder(backendUri("/legacy/"+actor.app()+"/"+leaf))
            .header("Authorization","Bearer "+token(actor)).timeout(deadline).GET().build();
        var future=downstream.sendAsync(req,HttpResponse.BodyHandlers.ofByteArray());
        try{
            var response=future.get(deadline.toNanos(),TimeUnit.NANOSECONDS);
            if(response.statusCode()!=200||response.body().length>4096)return new ReadResult(0,"");
            if(!response.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"))
                return new ReadResult(0,"");
            return new ReadResult(200,new String(response.body(),StandardCharsets.UTF_8));
        }catch(InterruptedException ex){Thread.currentThread().interrupt();future.cancel(true);return new ReadResult(0,"");}
        catch(ExecutionException|TimeoutException ex){future.cancel(true);return new ReadResult(0,"");}
    }
    private Snapshot readApplication(Actor actor){
        ReadResult result=fetch(actor,"application");
        if(result.status()!=200||!result.body().matches("[1-9][0-9]{0,8}\\|[1-9][0-9]?\\|[1-9][0-9]{0,8}\\|[1-9][0-9]?"))
            return null;
        String[] p=result.body().split("\\|");
        return new Snapshot(Long.parseLong(p[0]),Integer.parseInt(p[1]),Long.parseLong(p[2]),Integer.parseInt(p[3]));
    }
    private Leaf readLeaf(Actor actor,String name){
        ReadResult result=fetch(actor,name);
        if(result.status()!=200||!result.body().matches("[1-9][0-9]{0,8}\\|[A-Z_]{1,16}"))
            return new Leaf(name,0,"",true);
        String[] p=result.body().split("\\|");
        return VALUES.get(name).contains(p[1])?new Leaf(name,Long.parseLong(p[0]),p[1],false)
            :new Leaf(name,0,"",true);
    }
    private static String array(Collection<String> items){
        return "["+String.join(",",items.stream().map(x->"\""+x+"\"").toList())+"]";
    }
    private String diagnose(Actor actor){
        Snapshot app=readApplication(actor);
        if(app==null)return "{\"status\":\"UNAVAILABLE\",\"missing\":[\"application\"],\"stale\":[],\"issues\":[]}";
        var fs=new LinkedHashMap<String,Future<Leaf>>();
        for(String name:LEAVES)fs.put(name,readers.submit(()->readLeaf(actor,name)));
        List<String> missing=new ArrayList<>(),stale=new ArrayList<>(),issues=new ArrayList<>();
        Map<String,String> observed=new HashMap<>();
        long end=System.nanoTime()+deadline.toNanos()+TimeUnit.MILLISECONDS.toNanos(100);
        for(var entry:fs.entrySet()){
            Leaf leaf;
            try{leaf=entry.getValue().get(Math.max(1,end-System.nanoTime()),TimeUnit.NANOSECONDS);}
            catch(InterruptedException ex){
                Thread.currentThread().interrupt();fs.values().forEach(f->f.cancel(true));leaf=new Leaf(entry.getKey(),0,"",true);
            }catch(ExecutionException|TimeoutException ex){entry.getValue().cancel(true);leaf=new Leaf(entry.getKey(),0,"",true);}
            if(leaf.missing()){missing.add(leaf.name());continue;}
            if(leaf.revision()!=app.desiredRevision()){stale.add(leaf.name());continue;}
            observed.put(leaf.name(),leaf.value());
            if(!HEALTHY.contains(leaf.value()))issues.add(leaf.name());
        }
        // Fixture invariant: a RUNNING deployment has at least one PRESENT instance.
        if("RUNNING".equals(observed.get("deployment"))&&"NONE".equals(observed.get("instances")))
            stale.add("deployment_instances_conflict");
        if(app.appliedRevision()!=app.desiredRevision()||app.effectiveJava()!=app.desiredJava())issues.add("runtime_not_applied");
        String status=!stale.isEmpty()?"INCONSISTENT":!missing.isEmpty()?"PARTIAL":issues.isEmpty()?"COMPLETE_HEALTHY":"COMPLETE_ISSUE";
        return "{\"status\":\""+status+"\",\"revision\":"+app.desiredRevision()+",\"missing\":"+array(missing)
            +",\"stale\":"+array(stale)+",\"issues\":"+array(issues)+"}";
    }

    private void facade(HttpExchange e)throws IOException{
        try(e){
            Actor actor=principal(e);
            if(actor==null){error(e,401,"UNAUTHENTICATED");return;}
            String path=path(e),method=e.getRequestMethod();
            if(path.matches("/operations/[0-9a-f-]{36}")){
                if(!method.equals("GET")){error(e,405,"METHOD");return;}
                try{json(e,200,jsonView(operations.get(actor,UUID.fromString(path.substring(12)))));}
                catch(NoSuchElementException|IllegalArgumentException ex){error(e,404,"NOT_FOUND");}
                return;
            }
            String[] parts=appPath(path,"applications");
            if(parts==null){error(e,404,"UNKNOWN_ROUTE");return;}
            if(Integer.parseInt(parts[2])!=actor.app()){error(e,403,"SCOPE");return;}
            switch(parts[3]){
                case "status" -> {
                    if(!method.equals("GET")){error(e,405,"METHOD");return;}
                    Snapshot s=readApplication(actor);
                    if(s==null){error(e,503,"UNAVAILABLE");return;}
                    json(e,200,"{\"desiredRevision\":"+s.desiredRevision()+",\"desiredJava\":"+s.desiredJava()
                        +",\"appliedRevision\":"+s.appliedRevision()+",\"effectiveJava\":"+s.effectiveJava()+"}");
                }
                case "diagnose" -> {
                    if(!method.equals("GET")){error(e,405,"METHOD");return;}
                    json(e,200,diagnose(actor));
                }
                case "restart" -> {
                    if(!method.equals("POST")){error(e,405,"METHOD");return;}
                    byte[] body=e.getRequestBody().readNBytes(65);
                    String raw=new String(body,StandardCharsets.US_ASCII);
                    if(body.length>64||!raw.matches("[1-9][0-9]{0,8}")){error(e,400,"INVALID_REVISION");return;}
                    List<String> keys=e.getRequestHeaders().get("Idempotency-Key");
                    if(keys==null||keys.size()!=1){error(e,400,"IDEMPOTENCY_KEY");return;}
                    try{
                        View view=operations.request(actor,Long.parseLong(raw),keys.getFirst());
                        e.getResponseHeaders().set("Location","/operations/"+view.id());
                        json(e,view.status()==Status.QUEUED||view.status()==Status.RUNNING||view.status()==Status.VERIFYING||view.status()==Status.UNKNOWN?202:200,jsonView(view));
                    }catch(IllegalArgumentException ex){error(e,400,"INVALID_REQUEST");}
                    catch(RestartOperations.Conflict ex){error(e,409,"CONFLICT");}
                }
                default -> error(e,404,"UNKNOWN_ROUTE");
            }
        }
    }
    public Response request(String token,String method,String path,String body,String key)throws Exception{
        var b=HttpRequest.newBuilder(uri().resolve(path)).timeout(Duration.ofSeconds(8))
            .method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body));
        if(token!=null)b.header("Authorization","Bearer "+token);
        if(key!=null)b.header("Idempotency-Key",key);
        var r=downstream.send(b.build(),HttpResponse.BodyHandlers.ofString());
        return new Response(r.statusCode(),r.body(),r.headers().firstValue("Location").orElse(null));
    }
    @Override public void close(){
        unblock.countDown();facade.stop(0);backend.stop(0);
        readers.shutdownNow();facadeExecutor.shutdownNow();backendExecutor.shutdownNow();
        downstream.close();
    }

    /** Manual reShapr fixture: read-only surface is isolated from model/prod credentials. */
    public static void main(String[] args)throws Exception{
        try(var fixture=new AgentReadyHttp(Duration.ofSeconds(2))){
            System.out.println("FIXTURE "+fixture.uri());System.out.flush();
            new CountDownLatch(1).await();
        }
    }
}
