package edu.wif;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.util.JSONObjectUtils;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.prompt.Prompt;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
import static edu.wif.Federation.*;
import static edu.wif.LocalHttp.Denied;

class FederationTest {
    @TempDir Path temp;
    static final Instant START=Instant.parse("2026-12-09T08:00:00Z");
    static final String ISSUER="https://issuer.example.test", SUBJECT="spiffe://example.test/agent",
        AUD="llm-federation.example.test", SCOPE="fixture:chat";
    static final RSAKey K1=key("first"), K2=key("second"), FOREIGN=key("first");
    static RSAKey key(String id){
        try{return new RSAKeyGenerator(2048).keyID(id).algorithm(JWSAlgorithm.RS256).generate();}
        catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    static class TestClock extends Clock {
        private final AtomicReference<Instant> now=new AtomicReference<>(START);
        @Override public Instant instant(){return now.get();}
        @Override public ZoneId getZone(){return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone){if(!ZoneOffset.UTC.equals(zone))throw new UnsupportedOperationException();return this;}
        void advance(long seconds){now.updateAndGet(t->t.plusSeconds(seconds));}
    }
    static String jwt(RSAKey key,String issuer,String subject,List<String> audiences,Instant issue,Instant expiry,Instant notBefore)throws Exception{
        var builder=new JWTClaimsSet.Builder().issuer(issuer).subject(subject).audience(audiences)
            .issueTime(Date.from(issue)).expirationTime(Date.from(expiry));
        if(notBefore!=null)builder.notBeforeTime(Date.from(notBefore));
        SignedJWT token=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),builder.build());
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }
    static String good(RSAKey key,TestClock clock)throws Exception{
        return jwt(key,ISSUER,SUBJECT,List.of(AUD),clock.instant(),clock.instant().plusSeconds(1200),null);
    }

    // The local provider owns its configured mapping and independently checks the wire shape.
    static final class Server implements AutoCloseable {
        final TestClock clock=new TestClock();
        final AtomicInteger jwksCalls=new AtomicInteger(),exchanges=new AtomicInteger(),modelCalls=new AtomicInteger(),acceptedModels=new AtomicInteger();
        final AtomicInteger nextId=new AtomicInteger();
        final AtomicReference<List<RSAKey>> jwks=new AtomicReference<>(List.of(K1));
        final AtomicReference<String> mode=new AtomicReference<>("normal");
        final AtomicBoolean enabled=new AtomicBoolean(true);
        final AtomicBoolean denyModel=new AtomicBoolean(false);
        final Map<String,Instant> issued=new ConcurrentHashMap<>();
        final List<Map<String,Object>> observed=Collections.synchronizedList(new ArrayList<>());
        final List<String> bearerSeen=Collections.synchronizedList(new ArrayList<>());
        final List<String> modelBodies=Collections.synchronizedList(new ArrayList<>());
        final List<Boolean> apiKeySeen=Collections.synchronizedList(new ArrayList<>());
        final HttpServer server;
        final ExecutorService executor=Executors.newVirtualThreadPerTaskExecutor();
        final Federation.Verifier verifier;
        Server()throws IOException {
            server=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),0);
            verifier=new Federation.Verifier(uri("/jwks"),clock,Duration.ofSeconds(30),Duration.ofSeconds(5));
            server.setExecutor(executor);
            server.createContext("/jwks",x->{
                jwksCalls.incrementAndGet();
                var keys=jwks.get().stream().map(k->k.toPublicJWK().toJSONObject()).toList();
                send(x,200,Map.of("keys",keys));
            });
            server.createContext("/oauth/token",x->exchange(x,Provider.OPENAI));
            server.createContext("/v1/oauth/token",x->exchange(x,Provider.ANTHROPIC));
            server.createContext("/v1/chat/completions",this::chat);
            server.start();
        }
        URI uri(String path){return URI.create("http://127.0.0.1:"+server.getAddress().getPort()+path);}
        Binding binding(Provider p,String account){
            return new Binding(p,uri(p==Provider.OPENAI?"/oauth/token":"/v1/oauth/token"),ISSUER,SUBJECT,AUD,
                p==Provider.OPENAI?"idp-local":"fdrl-local","org-local",account,uri("/v1/chat/completions").toString(),SCOPE);
        }
        Binding binding(Provider p){return binding(p,"sa-local");}
        void exchange(HttpExchange x,Provider p)throws IOException{
            exchanges.incrementAndGet();
            try{
                if(!"POST".equals(x.getRequestMethod())||!"application/json".equals(x.getRequestHeaders().getFirst("Content-Type"))
                    ||x.getRequestHeaders().getFirst("Authorization")!=null)throw new Denied("invalid request");
                var body=JSONObjectUtils.parse(new String(x.getRequestBody().readNBytes(65537),StandardCharsets.UTF_8));
                observed.add(Map.copyOf(body)); // test assertions only, never emitted to logs/artifacts
                String account=(String)body.get("service_account_id");
                if(!enabled.get()||!Set.of("sa-local","sa-other").contains(account))throw new Denied("mapping denied");
                Binding b=binding(p,account);
                String assertion=(String)body.get(p==Provider.OPENAI?"subject_token":"assertion");
                // Independent explicit expected keys and constants, not client request() reuse.
                if(p==Provider.OPENAI){
                    if(!body.keySet().equals(Set.of("grant_type","subject_token_type","subject_token","identity_provider_id","service_account_id"))
                        ||!"urn:ietf:params:oauth:grant-type:token-exchange".equals(body.get("grant_type"))
                        ||!"urn:ietf:params:oauth:token-type:jwt".equals(body.get("subject_token_type"))
                        ||!"idp-local".equals(body.get("identity_provider_id")))throw new Denied("wrong grant");
                }else if(!body.keySet().equals(Set.of("grant_type","assertion","federation_rule_id","organization_id","service_account_id"))
                    ||!"urn:ietf:params:oauth:grant-type:jwt-bearer".equals(body.get("grant_type"))
                    ||!"fdrl-local".equals(body.get("federation_rule_id"))
                    ||!"org-local".equals(body.get("organization_id")))throw new Denied("wrong grant");
                Instant inputExpiry=verifier.verify(assertion,b);
                switch(mode.get()){
                    case "unavailable" -> {send(x,503,Map.of("error","fixture-rejected"));return;}
                    case "timeout" -> {Thread.sleep(1500);send(x,503,Map.of("error","fixture-timeout"));return;}
                    case "malformed" -> {send(x,200,Map.of("access_token","synthetic-not-for-use"));return;}
                    case "wrong_scope" -> {send(x,200,Map.of("access_token","synthetic-not-for-use","token_type","Bearer","expires_in",60,"scope","admin"));return;}
                }
                Instant expires=clock.instant().plusSeconds(60);
                if(inputExpiry.isBefore(expires))expires=inputExpiry;
                if(mode.get().equals("absolute_short"))expires=clock.instant().plusSeconds(20);
                String access="fixture-"+p.name().toLowerCase(Locale.ROOT)+"-"+account+"-"+nextId.incrementAndGet();
                issued.put(access,expires);
                send(x,200,Map.of("access_token",access,"token_type","Bearer","expires_in",60,"expires_at",expires.getEpochSecond(),"scope",SCOPE));
            }catch(InterruptedException e){Thread.currentThread().interrupt();x.close();}
            catch(Exception e){send(x,400,Map.of("error","fixture-denied"));}
        }
        void chat(HttpExchange x)throws IOException {
            modelCalls.incrementAndGet();
            String auth=x.getRequestHeaders().getFirst("Authorization");
            bearerSeen.add(auth==null?"missing":auth);
            apiKeySeen.add(x.getRequestHeaders().getFirst("x-api-key")!=null);
            modelBodies.add(new String(x.getRequestBody().readNBytes(65537),StandardCharsets.UTF_8));
            String token=auth!=null&&auth.startsWith("Bearer ")?auth.substring(7):"";
            Instant expiry=issued.get(token);
            if(denyModel.get()||!token.startsWith("fixture-openai-sa-local-")||expiry==null||!clock.instant().isBefore(expiry)){
                send(x,401,Map.of("error",Map.of("message","fixture unauthorized","type","invalid_request_error","code","invalid_api_key")));
                return;
            }
            acceptedModels.incrementAndGet();
            send(x,200,Map.of("id","chatcmpl-fixture","object","chat.completion","created",START.getEpochSecond(),
                "model","fixture-model","choices",List.of(Map.of("index",0,"message",Map.of("role","assistant","content","local fixture answer"),"finish_reason","stop")),
                "usage",Map.of("prompt_tokens",3,"completion_tokens",3,"total_tokens",6)));
        }
        static void send(HttpExchange x,int status,Map<String,?> body)throws IOException{
            byte[] data=JSONObjectUtils.toJSONString(body).getBytes(StandardCharsets.UTF_8);
            x.getResponseHeaders().set("Content-Type","application/json");
            try{x.sendResponseHeaders(status,data.length);try(var stream=x.getResponseBody()){stream.write(data);}}
            finally{x.close();}
        }
        @Override public void close(){server.stop(0);executor.shutdownNow();}
    }

    Cache cache(Server s,Provider provider,Source source){
        return new Cache(s.binding(provider),source,s.clock,Duration.ofSeconds(10),Duration.ofSeconds(5),Duration.ofSeconds(3));
    }

    @Test void distinctProviderGrantShapesAndNoStaticCredential()throws Exception{
        try(var s=new Server()){
            String identity=good(K1,s.clock);
            Access a=cache(s,Provider.ANTHROPIC,()->identity).get();
            Access o=cache(s,Provider.OPENAI,()->identity).get();
            assertNotEquals(a.value(),o.value());
            assertEquals(2,s.exchanges.get());
            assertEquals(1,s.jwksCalls.get());
            assertEquals(identity,s.observed.get(0).get("assertion"));
            assertFalse(s.observed.get(0).containsKey("subject_token"));
            assertEquals(identity,s.observed.get(1).get("subject_token"));
            assertFalse(s.observed.get(1).containsKey("assertion"));
        }
    }

    @Test void rejectsWrongIssuerSubjectAudienceSignatureExpiryAndTimeClaims()throws Exception{
        try(var s=new Server()){
            Instant now=s.clock.instant(), exp=now.plusSeconds(600);
            List<String> invalid=List.of(
                jwt(K1,"https://wrong.example.test",SUBJECT,List.of(AUD),now,exp,null),
                jwt(K1,ISSUER,SUBJECT+"/other",List.of(AUD),now,exp,null),
                jwt(K1,ISSUER,SUBJECT,List.of("wrong-audience"),now,exp,null),
                jwt(K1,ISSUER,SUBJECT,List.of(AUD,"extra"),now,exp,null),
                jwt(FOREIGN,ISSUER,SUBJECT,List.of(AUD),now,exp,null),
                jwt(K1,ISSUER,SUBJECT,List.of(AUD),now.minusSeconds(100),now,null),
                jwt(K1,ISSUER,SUBJECT,List.of(AUD),now.plusSeconds(5),exp,null),
                jwt(K1,ISSUER,SUBJECT,List.of(AUD),now,exp,now.plusSeconds(10)),
                "not-a-jwt");
            for(String token:invalid)assertThrows(Denied.class,()->cache(s,Provider.OPENAI,()->token).get());
            assertEquals(invalid.size(),s.exchanges.get());
            assertTrue(s.issued.isEmpty());
            assertNotNull(cache(s,Provider.OPENAI,()->goodUnchecked(K1,s.clock)).get());
        }
    }
    static String goodUnchecked(RSAKey k,TestClock c){try{return good(k,c);}catch(Exception e){throw new IllegalStateException("fixture signing");}}

    @Test void wrongGrantMappingAndAccountCannotMint()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            var h=new LocalHttp(Duration.ofSeconds(3));
            var body=new HashMap<>(s.binding(Provider.OPENAI).request(token));
            body.put("grant_type",JWT_GRANT);
            assertThrows(Denied.class,()->h.json(s.uri("/oauth/token"),body));
            body.put("grant_type",EXCHANGE_GRANT);body.put("identity_provider_id","wrong");
            assertThrows(Denied.class,()->h.json(s.uri("/oauth/token"),body));
            body.put("identity_provider_id","idp-local");body.put("service_account_id","unmapped");
            assertThrows(Denied.class,()->h.json(s.uri("/oauth/token"),body));
            assertTrue(s.issued.isEmpty());
        }
    }

    @Test void unknownKidRefreshBoundedAndRetiredKeyRejectedAfterTtl()throws Exception{
        try(var s=new Server()){
            String old=good(K1,s.clock);
            s.verifier.verify(old,s.binding(Provider.OPENAI));
            assertEquals(1,s.jwksCalls.get());
            s.jwks.set(List.of(K1,K2));
            s.clock.advance(6);
            String fresh=good(K2,s.clock);
            s.verifier.verify(fresh,s.binding(Provider.OPENAI));
            assertEquals(2,s.jwksCalls.get());
            // A signed but unknown kid cannot trigger one fetch per rejected request.
            String unknown=jwt(FOREIGN,ISSUER,SUBJECT,List.of(AUD),s.clock.instant(),s.clock.instant().plusSeconds(600),null);
            // FOREIGN uses first kid and wrong signature; also try a truly unrecognized kid.
            RSAKey alien=key("alien");
            String alienJwt=good(alien,s.clock);
            assertThrows(Denied.class,()->s.verifier.verify(unknown,s.binding(Provider.OPENAI)));
            for(int i=0;i<10;i++)assertThrows(Denied.class,()->s.verifier.verify(alienJwt,s.binding(Provider.OPENAI)));
            assertEquals(2,s.jwksCalls.get());
            s.jwks.set(List.of(K2));s.clock.advance(31);
            s.verifier.verify(fresh,s.binding(Provider.OPENAI));
            assertThrows(Denied.class,()->s.verifier.verify(old,s.binding(Provider.OPENAI)));
            assertEquals(3,s.jwksCalls.get());
        }
    }

    @Test void fileIsRereadAtRenewalAndAbsoluteExpiryHonored()throws Exception{
        try(var s=new Server()){
            Path path=temp.resolve("identity");
            String old=good(K1,s.clock);Files.writeString(path,old);
            Cache c=cache(s,Provider.OPENAI,Federation.file(path));
            Access first=c.get();assertSame(first,c.get());
            s.clock.advance(6);
            String next=good(K2,s.clock);s.jwks.set(List.of(K1,K2));
            Path replacement=temp.resolve("replacement");Files.writeString(replacement,next);
            Files.move(replacement,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            s.clock.advance(45);
            s.mode.set("absolute_short");
            Access second=c.get();
            assertNotEquals(first.value(),second.value());
            assertEquals(next,s.observed.getLast().get("subject_token"));
            assertEquals(s.clock.instant().plusSeconds(20),second.expiry());
        }
    }

    static Set<String> wave(Cache cache)throws Exception{
        var gate=new CountDownLatch(1);
        try(var pool=Executors.newVirtualThreadPerTaskExecutor()){
            List<Future<String>> requests=new ArrayList<>();
            for(int i=0;i<100;i++)requests.add(pool.submit(()->{gate.await();return cache.get().value();}));
            gate.countDown();
            Set<String> tokens=new HashSet<>();
            for(var request:requests)tokens.add(request.get(15,TimeUnit.SECONDS));
            return tokens;
        }
    }
    @Test void hundredConcurrentCallersSingleExchangePerWave()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            Cache c=cache(s,Provider.OPENAI,()->token);
            Set<String> first=wave(c);
            assertEquals(1,first.size());assertEquals(1,s.exchanges.get());
            s.clock.advance(51);
            Set<String> second=wave(c);
            assertEquals(1,second.size());assertNotEquals(first,second);assertEquals(2,s.exchanges.get());
        }
    }

    @Test void refreshFailureIsFailClosedAndCooldownPreventsStorm()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            Cache c=cache(s,Provider.OPENAI,()->token);
            Access old=c.get();
            s.clock.advance(51);s.mode.set("unavailable");
            for(int i=0;i<20;i++)assertThrows(Denied.class,c::get);
            assertEquals(2,s.exchanges.get());assertTrue(s.clock.instant().isBefore(old.expiry()));
            s.mode.set("normal");s.clock.advance(5);
            assertNotEquals(old.value(),c.get().value());assertEquals(3,s.exchanges.get());
        }
    }

    @Test void timeoutMalformedWrongScopeAndMissingFileCannotFallback()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            // Warm verifier to isolate token-endpoint deadline from first JWKS request.
            s.verifier.verify(token,s.binding(Provider.OPENAI));
            s.mode.set("timeout");
            Cache shortCache=new Cache(s.binding(Provider.OPENAI),()->token,s.clock,Duration.ofSeconds(10),Duration.ofSeconds(5),Duration.ofMillis(200));
            assertThrows(Denied.class,shortCache::get);
            assertThrows(Denied.class,shortCache::get);
            s.mode.set("malformed");assertThrows(Denied.class,()->cache(s,Provider.OPENAI,()->token).get());
            s.mode.set("wrong_scope");assertThrows(Denied.class,()->cache(s,Provider.OPENAI,()->token).get());
            int before=s.exchanges.get();
            assertThrows(Denied.class,()->cache(s,Provider.OPENAI,Federation.file(temp.resolve("missing"))).get());
            assertEquals(before,s.exchanges.get());
        }
    }

    @Test void cacheBindingSeparatesAccountsAndProviderAndRejectsOtherRoute()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            Cache a=cache(s,Provider.OPENAI,()->token);
            Cache b=new Cache(s.binding(Provider.OPENAI,"sa-other"),()->token,s.clock,Duration.ofSeconds(10),Duration.ofSeconds(5),Duration.ofSeconds(3));
            Cache c=cache(s,Provider.ANTHROPIC,()->token);
            assertEquals(3,Set.of(a.get().value(),b.get().value(),c.get().value()).size());
            assertEquals(3,s.exchanges.get());
            assertThrows(IllegalArgumentException.class,()->SpringKeylessModel.create(s.uri("/other"),a));
            assertThrows(IllegalArgumentException.class,()->SpringKeylessModel.create(s.uri("/v1/chat/completions"),c));
        }
    }

    @Test void actualSpringAiCallsWithFreshBearerWithoutIdentityOrApiKey()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            Cache c=cache(s,Provider.OPENAI,()->token);
            var model=SpringKeylessModel.create(s.uri("/v1/chat/completions"),c);
            assertEquals("local fixture answer",model.call(new Prompt("synthetic prompt")).getResult().getOutput().getText());
            assertEquals(1,s.exchanges.get());
            assertEquals("local fixture answer",model.call(new Prompt("second")).getResult().getOutput().getText());
            assertEquals(1,s.exchanges.get());
            s.clock.advance(51);
            assertEquals("local fixture answer",model.call(new Prompt("third")).getResult().getOutput().getText());
            assertEquals(2,s.exchanges.get());assertEquals(3,s.acceptedModels.get());
            assertEquals(s.bearerSeen.get(0),s.bearerSeen.get(1));
            assertNotEquals(s.bearerSeen.get(1),s.bearerSeen.get(2));
            assertTrue(s.bearerSeen.stream().allMatch(v->v.startsWith("Bearer fixture-openai-sa-local-")));
            assertTrue(s.apiKeySeen.stream().noneMatch(Boolean::booleanValue));
            assertTrue(s.modelBodies.stream().noneMatch(b->b.contains(token)||b.contains("fixture-openai-sa-local-")));
        }
    }

    @Test void resource401InvalidatesObservedTokenWithoutExplicitReplay()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            Cache c=cache(s,Provider.OPENAI,()->token);
            var model=SpringKeylessModel.create(s.uri("/v1/chat/completions"),c);
            s.denyModel.set(true);
            assertThrows(RuntimeException.class,()->model.call(new Prompt("fixture")));
            assertEquals(1,s.modelCalls.get());assertEquals(1,s.exchanges.get());
            s.denyModel.set(false);
            assertEquals("local fixture answer",model.call(new Prompt("next independent request")).getResult().getOutput().getText());
            assertEquals(2,s.exchanges.get());assertEquals(2,s.modelCalls.get());
        }
    }

    @Test void disabledMappingBlocksRenewalAndAuditAndErrorsAreRedacted()throws Exception{
        try(var s=new Server()){
            String token=good(K1,s.clock);
            Cache c=cache(s,Provider.OPENAI,()->token);
            Access access=c.get();
            s.enabled.set(false);
            assertSame(access,c.get()); // already minted token may remain valid
            s.clock.advance(51);
            Denied error=assertThrows(Denied.class,c::get);
            String observed=c.audit().toString()+access+c+error;
            assertFalse(observed.contains(token));assertFalse(observed.contains(access.value()));
            assertNull(error.getCause());
            assertEquals(List.of("allowed","denied"),c.audit().stream().map(Audit::outcome).toList());
        }
    }
}
