package edu.wif;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jwt.*;
import java.net.URI;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static edu.wif.LocalHttp.Denied;

public final class Federation {
    private Federation(){}
    public enum Provider { ANTHROPIC, OPENAI }
    static final String JWT_GRANT="urn:ietf:params:oauth:grant-type:jwt-bearer";
    static final String EXCHANGE_GRANT="urn:ietf:params:oauth:grant-type:token-exchange";
    static final String JWT_TYPE="urn:ietf:params:oauth:token-type:jwt";
    public record Binding(Provider provider,URI endpoint,String issuer,String subject,String audience,
                          String mapping,String organization,String account,String resource,String scope){
        public Binding{
            Objects.requireNonNull(provider);
            LocalHttp.requireLocal(endpoint,provider==Provider.ANTHROPIC?"/v1/oauth/token":"/oauth/token");
            for(String s:List.of(issuer,subject,audience,mapping,organization,account,resource,scope))
                if(s.isBlank())throw new IllegalArgumentException("missing binding");
        }
        Map<String,Object> request(String jwt){
            if(provider==Provider.ANTHROPIC)return Map.of("grant_type",JWT_GRANT,"assertion",jwt,
                "federation_rule_id",mapping,"organization_id",organization,"service_account_id",account);
            return Map.of("grant_type",EXCHANGE_GRANT,"subject_token_type",JWT_TYPE,"subject_token",jwt,
                "identity_provider_id",mapping,"service_account_id",account);
        }
    }
    // Never log or serialize this object as a credential-bearing record.
    public static final class Access {
        private final String secret;
        private final Instant expiry;
        Access(String secret,Instant expiry){this.secret=secret;this.expiry=expiry;}
        String value(){return secret;}
        public Instant expiry(){return expiry;}
        @Override public String toString(){return "Access[redacted]";}
    }
    public record Audit(String provider,String subject,String account,String event,String outcome){}
    public interface Source {String current();}
    public static Source file(Path fixedPath){
        Path trusted=Objects.requireNonNull(fixedPath).toAbsolutePath().normalize();
        return ()->{
            try(var in=Files.newInputStream(trusted)){
                byte[] bytes=in.readNBytes(16385);
                if(bytes.length>16384)throw new Denied("identity file rejected");
                String value=new String(bytes,java.nio.charset.StandardCharsets.UTF_8).strip();
                if(value.isEmpty())throw new Denied("identity file rejected");
                return value;
            }catch(Denied e){throw e;}
            catch(Exception e){throw new Denied("identity file unavailable");}
        };
    }

    // One instance per immutable trusted authorization binding; no model-provided IDs.
    public static final class Cache {
        final Binding binding;
        final Source source;
        final Clock clock;
        final Duration margin,cooldown;
        final LocalHttp http;
        private Access cached;
        private Instant retryAt=Instant.MIN;
        private final List<Audit> audit=new ArrayList<>();
        public Cache(Binding binding,Source source,Clock clock,Duration margin,Duration cooldown,Duration timeout){
            this.binding=Objects.requireNonNull(binding);this.source=Objects.requireNonNull(source);
            this.clock=Objects.requireNonNull(clock);this.margin=margin;this.cooldown=cooldown;
            if(margin.isNegative()||cooldown.isNegative()||cooldown.isZero())throw new IllegalArgumentException("cache policy");
            http=new LocalHttp(timeout);
        }
        public synchronized Access get(){
            Instant now=clock.instant();
            if(cached!=null&&now.plus(margin).isBefore(cached.expiry()))return cached;
            if(now.isBefore(retryAt))throw new Denied("refresh cooldown");
            // Do not fall back to a token in the refresh margin if renewal fails.
            cached=null;
            try{
                String jwt=source.current();
                Instant start=clock.instant();
                var result=http.json(binding.endpoint(),binding.request(jwt));
                Object value=result.get("access_token");
                if(!(value instanceof String secret)||!secret.matches("[A-Za-z0-9._~-]{1,4096}")
                    ||!(result.get("token_type") instanceof String type)||!type.equalsIgnoreCase("Bearer"))
                    throw new Denied("invalid access credential");
                // Fixture requires an explicitly configured least-privilege scope receipt.
                // Real providers may omit scope when mapping is unrestricted; follow their contract.
                if(!binding.scope().equals(result.get("scope")))throw new Denied("unexpected scope");
                long seconds=positiveInteger(result.get("expires_in"));
                if(seconds>3600)throw new Denied("lifetime exceeds fixture policy");
                Instant expiry=start.plusSeconds(seconds);
                if(result.containsKey("expires_at")){
                    Instant absolute=Instant.ofEpochSecond(positiveInteger(result.get("expires_at")));
                    if(absolute.isBefore(expiry))expiry=absolute;
                }
                if(!clock.instant().plus(margin).isBefore(expiry))throw new Denied("insufficient lifetime");
                cached=new Access(secret,expiry);retryAt=Instant.MIN;
                record("refresh","allowed");
                return cached;
            }catch(RuntimeException e){
                retryAt=clock.instant().plus(cooldown);
                record("refresh","denied");
                throw new Denied("credential refresh rejected"); // never include upstream body/cause
            }
        }
        static long positiveInteger(Object o){
            if(!(o instanceof Integer||o instanceof Long)||((Number)o).longValue()<=0)
                throw new Denied("invalid lifetime");
            return ((Number)o).longValue();
        }
        private void record(String event,String outcome){
            if(audit.size()==128)audit.removeFirst();
            audit.add(new Audit(binding.provider().name(),binding.subject(),binding.account(),event,outcome));
        }
        public synchronized List<Audit> audit(){return List.copyOf(audit);}
        public synchronized void invalidate(Access observed){
            if(observed==cached){cached=null;record("invalidate","allowed");}
        }
        @Override public String toString(){return "Cache[bound credential redacted]";}
    }

    // Narrow test RS256 verifier; does not implement full OIDC discovery or arbitrary JWT profiles.
    public static final class Verifier {
        private final URI jwks;
        private final Clock clock;
        private final Duration ttl,unknownCooldown;
        private final LocalHttp http;
        private Map<String,RSAKey> keys=Map.of();
        private Instant until=Instant.MIN,unknownRetry=Instant.MIN;
        public Verifier(URI jwks,Clock clock,Duration ttl,Duration unknownCooldown){
            this.jwks=LocalHttp.requireLocal(jwks,"/jwks");
            this.clock=clock;this.ttl=ttl;this.unknownCooldown=unknownCooldown;this.http=new LocalHttp(Duration.ofSeconds(3));
        }
        private synchronized RSAKey key(String kid){
            Instant now=clock.instant();
            boolean expired=!now.isBefore(until);
            if(expired){keys=Map.of();reload(now);}
            if(!keys.containsKey(kid)&&!expired&&!now.isBefore(unknownRetry))reload(now);
            RSAKey result=keys.get(kid);
            if(result==null)throw new Denied("unknown signing key");
            return result;
        }
        private void reload(Instant now){
            unknownRetry=now.plus(unknownCooldown);
            // Do not use stale keys on failed required refresh.
            try{
                var next=new HashMap<String,RSAKey>();
                for(JWK k:JWKSet.parse(http.json(jwks,null)).getKeys()){
                    if(!(k instanceof RSAKey r)||r.isPrivate()||r.size()<2048||r.getKeyID()==null
                        ||(r.getAlgorithm()!=null&&!JWSAlgorithm.RS256.equals(r.getAlgorithm()))
                        ||(r.getKeyUse()!=null&&!KeyUse.SIGNATURE.equals(r.getKeyUse()))
                        ||next.putIfAbsent(r.getKeyID(),r)!=null)throw new Denied("invalid key set");
                }
                if(next.isEmpty())throw new Denied("empty key set");
                keys=Map.copyOf(next);until=clock.instant().plus(ttl);
            }catch(Exception e){keys=Map.of();until=Instant.MIN;throw new Denied("JWKS unavailable");}
        }
        public Instant verify(String compact,Binding b){
            try{
                if(compact==null||compact.length()>16384)throw new Denied("invalid identity");
                SignedJWT jwt=SignedJWT.parse(compact);
                var header=jwt.getHeader();
                if(!JWSAlgorithm.RS256.equals(header.getAlgorithm())||header.getKeyID()==null
                    ||!header.getKeyID().matches("[A-Za-z0-9_-]{1,128}")
                    ||header.getJWKURL()!=null||header.getJWK()!=null||header.getX509CertURL()!=null
                    ||(header.getCriticalParams()!=null&&!header.getCriticalParams().isEmpty()))
                    throw new Denied("invalid identity header");
                if(!jwt.verify(new RSASSAVerifier(key(header.getKeyID()))))throw new Denied("invalid signature");
                var c=jwt.getJWTClaimsSet();
                Instant now=clock.instant();
                if(!b.issuer().equals(c.getIssuer())||!b.subject().equals(c.getSubject())
                    ||!List.of(b.audience()).equals(c.getAudience())
                    ||c.getExpirationTime()==null||!now.isBefore(c.getExpirationTime().toInstant())
                    ||c.getIssueTime()==null||c.getIssueTime().toInstant().isAfter(now)
                    ||!c.getExpirationTime().after(c.getIssueTime())
                    ||(c.getNotBeforeTime()!=null&&now.isBefore(c.getNotBeforeTime().toInstant())))
                    throw new Denied("identity claims rejected");
                return c.getExpirationTime().toInstant();
            }catch(Denied e){throw e;}
            catch(Exception e){throw new Denied("identity rejected");}
        }
    }
}
