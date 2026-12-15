package edu.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import java.util.stream.Collectors;
import org.springframework.security.web.SecurityFilterChain;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SpringMigrationTest {
    static final String ISSUER="https://issuer.example.test";
    // Trusted canonical resource identifier, independent of the test listener/Host header.
    static final String RESOURCE="https://reports.example.test/mcp";
    static final KeyPair KEYS=keys();
    static KeyPair keys(){try{var k=KeyPairGenerator.getInstance("RSA");k.initialize(2048);return k.generateKeyPair();}catch(Exception e){throw new IllegalStateException(e);}}
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Config {
        @Bean public ReportTools reportTools(){return new ReportTools();}
        @Bean public DocumentService documentService(){return new DocumentService();}
        @Bean public DocumentTools documentTools(DocumentService service){return new DocumentTools(service);}
        @Bean JwtDecoder jwtDecoder(){
            var decoder=NimbusJwtDecoder.withPublicKey((RSAPublicKey)KEYS.getPublic()).build();
            OAuth2TokenValidator<Jwt> audience=jwt->jwt.getAudience()!=null&&jwt.getAudience().contains(RESOURCE)?
                OAuth2TokenValidatorResult.success():OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","wrong audience",null));
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(ISSUER),audience));
            return decoder;
        }
        @Bean SecurityFilterChain filter(HttpSecurity http)throws Exception{
            return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a->a.requestMatchers("/.well-known/oauth-protected-resource/mcp").permitAll()
                    .anyRequest().hasAuthority("SCOPE_reports.read"))
                .oauth2ResourceServer(o->o.jwt(j->{})
                    .protectedResourceMetadata(m->m.protectedResourceMetadataCustomizer(metadata->metadata
                        .resource(RESOURCE).authorizationServer(ISSUER).scope("reports.read").scope("reports.write")
                        .tlsClientCertificateBoundAccessTokens(false)))
                    .authenticationEntryPoint((req,res,ex)->{
                    res.setStatus(401);
                    res.setHeader("WWW-Authenticate","Bearer resource_metadata=\"http://127.0.0.1:"+req.getLocalPort()+"/.well-known/oauth-protected-resource/mcp\", scope=\"reports.read\"");
                })).build();
        }
    }
    public static class ReportTools {
        @McpTool(name="whoami",description="Returns the verified fixture principal")
        public String whoami(){return SecurityContextHolder.getContext().getAuthentication().getName();}
        @McpTool(name="add",description="Adds two integers")
        public int add(int a,int b){return Math.addExact(a,b);}
    }
    // Адаптерът приема само проверен JWT контекст от синхронния HTTP request.
    public static class DocumentTools {
        private final DocumentService service;
        DocumentTools(DocumentService service) { this.service = service; }

        private DocumentService.Actor actor() {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) {
                throw new SecurityException("Authentication required");
            }
            return new DocumentService.Actor(jwt.getToken().getSubject(), jwt.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority).collect(Collectors.toUnmodifiableSet()));
        }

        @McpTool(name="list_my_documents", description="List summaries of the authenticated user's documents")
        public String list(@McpToolParam(description="Maximum number of summaries, from 1 to 5") int limit) {
            return service.list(actor(), limit).stream()
                    .map(summary -> summary.id() + ": " + summary.title())
                    .collect(Collectors.joining("; "));
        }

        @McpTool(name="rename_my_document", description="Rename an owned document; requires write permission")
        public String rename(@McpToolParam(description="Document identifier") String documentId,
                             @McpToolParam(description="New title, 1 to 80 characters") String title) {
            return service.rename(actor(), documentId, title).name();
        }
    }

    static ConfigurableApplicationContext start(String protocol){
        return new SpringApplicationBuilder(Config.class).run("--server.port=0","--server.address=127.0.0.1",
            "--spring.main.banner-mode=off","--spring.ai.mcp.server.protocol="+protocol,
            "--spring.ai.mcp.server.name=education-migration","--spring.ai.mcp.server.version=1",
            "--spring.ai.mcp.server.type=SYNC","--spring.ai.mcp.server.annotation-scanner.enabled=true",
            "--spring.ai.mcp.server.modern.mcp-endpoint=/mcp",
            "--spring.ai.mcp.server.stateless.mcp-endpoint=/mcp");
    }
    static String endpoint(ConfigurableApplicationContext c){
        return "http://127.0.0.1:"+((WebServerApplicationContext)c).getWebServer().getPort()+"/mcp";
    }
    static String b64(byte[] bytes){return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    static String json64(Map<String,Object> m)throws Exception{return b64(McpJsonDefaults.getMapper().writeValueAsString(m).getBytes(StandardCharsets.UTF_8));}
    static String token(String issuer,String aud,String scope,long expires,KeyPair pair)throws Exception{
        var claims=new HashMap<String,Object>();claims.put("iss",issuer);claims.put("sub","alice");claims.put("aud",List.of(aud));
        claims.put("iat",Instant.now().minusSeconds(10).getEpochSecond());claims.put("exp",expires);claims.put("scope",scope);
        String payload=json64(Map.of("alg","RS256","typ","JWT"))+"."+json64(claims);
        var signature=Signature.getInstance("SHA256withRSA");signature.initSign(pair.getPrivate());
        signature.update(payload.getBytes(StandardCharsets.US_ASCII));return payload+"."+b64(signature.sign());
    }
    static String good()throws Exception{return token(ISSUER,RESOURCE,"reports.read",Instant.now().plusSeconds(120).getEpochSecond(),KEYS);}
    @Test void actualSpringModernAndLegacyStatelessSameAnnotatedTool()throws Exception{
        try(var modern=start("MODERN");var legacy=start("STATELESS")){
            String jwt=good(),m=endpoint(modern),l=endpoint(legacy);
            var discover=Wire.modern(m,"server/discover",Map.of(),jwt,false);
            assertEquals(200,discover.status());assertEquals("complete",discover.result().get("resultType"));
            assertTrue(((List<?>)discover.result().get("supportedVersions")).contains(Wire.VERSION));
            var modernCall=Wire.modern(m,"tools/call",Wire.call("add",Map.of("a",2,"b",3)),jwt,false);
            assertEquals("5",modernCall.text());
            var initialize=Wire.request(l,"initialize",Map.of("protocolVersion","2025-11-25","capabilities",Map.of(),
                "clientInfo",Map.of("name","legacy","version","1")),jwt,null,null,null);
            assertEquals(200,initialize.status());assertEquals("2025-11-25",initialize.result().get("protocolVersion"));
            assertTrue(initialize.headers().firstValue("Mcp-Session-Id").isEmpty());
            var oldCall=Wire.request(l,"tools/call",Wire.call("add",Map.of("a",2,"b",3)),jwt,null,null,null);
            assertEquals("5",oldCall.text());assertFalse(oldCall.result().containsKey("resultType"));
        }
    }
    @Test void actualSignedJwtIssuerAudienceExpiryScopeAndMetadata()throws Exception{
        try(var c=start("MODERN")){
            String url=endpoint(c);long exp=Instant.now().plusSeconds(120).getEpochSecond();
            var unauth=Wire.modern(url,"server/discover",Map.of(),null,false);
            assertEquals(401,unauth.status());
            String metadataUrl=url.replace("/mcp","/.well-known/oauth-protected-resource/mcp");
            assertTrue(unauth.headers().firstValue("WWW-Authenticate").orElse("").contains("resource_metadata=\""+metadataUrl+"\""));
            var meta=Wire.HTTP.send(HttpRequest.newBuilder(URI.create(metadataUrl)).GET().build(),HttpResponse.BodyHandlers.ofString());
            assertEquals(200,meta.statusCode());
            Map<?,?> doc=McpJsonDefaults.getMapper().readValue(meta.body(),Map.class);
            assertEquals(RESOURCE,doc.get("resource"));assertEquals(List.of(ISSUER),doc.get("authorization_servers"));
            assertEquals(Set.of("reports.read", "reports.write"), Set.copyOf((List<?>)doc.get("scopes_supported")));
            assertEquals(Boolean.FALSE,doc.get("tls_client_certificate_bound_access_tokens"));
            // Mint from the discovered resource/issuer only after comparing to trusted config.
            String discovered=token((String)((List<?>)doc.get("authorization_servers")).getFirst(),
                (String)doc.get("resource"),"reports.read",exp,KEYS);
            var accepted=Wire.modern(url,"tools/call",Wire.call("whoami",Map.of()),discovered,false);
            assertEquals(200,accepted.status());assertEquals("alice",accepted.text());
            for(String bad:List.of(token(ISSUER,"https://other.example.test/mcp","reports.read",exp,KEYS),
                token(ISSUER,url,"reports.read",exp,KEYS),
                token("https://wrong.example.test",RESOURCE,"reports.read",exp,KEYS),
                token(ISSUER,RESOURCE,"reports.read",Instant.now().minusSeconds(300).getEpochSecond(),KEYS),
                token(ISSUER,RESOURCE,"reports.read",exp,keys()))){
                assertEquals(401,Wire.modern(url,"tools/call",Wire.call("whoami",Map.of()),bad,false).status());
            }
            assertEquals(403,Wire.modern(url,"tools/call",Wire.call("whoami",Map.of()),token(ISSUER,RESOURCE,"other",exp,KEYS),false).status());
        }
    }
    @Test void securedDocumentToolUsesVerifiedActorAndBusinessPolicy() throws Exception {
        try (ConfigurableApplicationContext context = start("MODERN")) {
            String url = endpoint(context);
            DocumentService service = context.getBean(DocumentService.class);
            String read = good();
            Wire.Response listed = Wire.modern(url, "tools/call",
                    Wire.call("list_my_documents", Map.of("limit", 1)), read, false);
            assertEquals(200, listed.status());
            assertEquals("D-1: Draft", listed.text());

            Wire.Response rejected = Wire.modern(url, "tools/call",
                    Wire.call("rename_my_document", Map.of("documentId", "D-1", "title", "Approved")), read, false);
            assertEquals("DENIED", rejected.text());
            assertTrue(service.audit().isEmpty());

            String write = token(ISSUER, RESOURCE, "reports.read reports.write",
                    Instant.now().plusSeconds(120).getEpochSecond(), KEYS);
            Wire.Response updated = Wire.modern(url, "tools/call",
                    Wire.call("rename_my_document", Map.of("documentId", "D-1", "title", "Approved")), write, false);
            assertEquals("UPDATED", updated.text());
            assertEquals(List.of(new DocumentService.Audit("alice", "D-1", "rename")), service.audit());
            assertEquals(List.of(new DocumentService.Summary("D-1", "Approved")),
                    service.list(new DocumentService.Actor("alice", Set.of("SCOPE_reports.read")), 1));
        }
    }
}
