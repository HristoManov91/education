package bg.hristomanov.education.aig;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.*;
import java.time.*;
import java.util.*;

/** Narrow RFC 8693-inspired policy, not an OAuth endpoint or SPIRE implementation. */
public final class DelegationService {
    public static final String ACTOR="spiffe://lab.example/ns/aig/sa/reader";
    public static final String USER_ISSUER="https://user-issuer.example.test";
    public static final String ACTOR_ISSUER="https://workload-issuer.example.test";
    public static final String STS_ISSUER="https://sts.example.test";
    private static final String STS="aig-sts", RESOURCE="repo-api";
    private static final Set<String> POLICY=Set.of("repo.read");
    private final RSAKey userKey,actorKey,stsKey;
    private final Clock clock;
    public DelegationService(RSAKey userKey,RSAKey actorKey,RSAKey stsKey,Clock clock){
        this.userKey=userKey.toPublicJWK();this.actorKey=actorKey.toPublicJWK();this.stsKey=stsKey;this.clock=clock;
        if(!stsKey.isPrivate()) throw new IllegalArgumentException("STS signing key required");
    }
    private static SecurityException denied(){return new SecurityException("Delegation denied");}
    private JWTClaimsSet verify(String token,RSAKey key,String issuer,String aud){
        try {
            if(token==null||token.length()>8192)throw denied();
            SignedJWT signed=SignedJWT.parse(token);
            if(!JWSAlgorithm.RS256.equals(signed.getHeader().getAlgorithm())
                    ||!new JOSEObjectType("at+jwt").equals(signed.getHeader().getType())
                    ||!Objects.equals(key.getKeyID(),signed.getHeader().getKeyID())
                    ||!signed.verify(new RSASSAVerifier(key)))throw denied();
            var c=signed.getJWTClaimsSet();var now=clock.instant();
            if(!issuer.equals(c.getIssuer())||!List.of(aud).equals(c.getAudience())
                    ||c.getSubject()==null||c.getSubject().isBlank()
                    ||c.getIssueTime()==null||c.getNotBeforeTime()==null||c.getExpirationTime()==null
                    ||c.getIssueTime().toInstant().isAfter(now)||c.getNotBeforeTime().toInstant().isAfter(now)
                    ||!c.getExpirationTime().toInstant().isAfter(now))throw denied();
            return c;
        }catch(Exception e){throw denied();}
    }
    private static Set<String> scopes(JWTClaimsSet claims){
        Object raw=claims.getClaim("scope");
        if(!(raw instanceof String s)||!s.matches("[a-z.]+( [a-z.]+)*"))throw denied();
        return Set.copyOf(Arrays.asList(s.split(" ")));
    }
    private static String tenant(JWTClaimsSet c){
        Object t=c.getClaim("tenant");
        if(!(t instanceof String s)||s.isBlank())throw denied();return s;
    }
    private static boolean party(Object raw,String actor){
        return raw instanceof Map<?,?> m&&actor.equals(m.get("sub"));
    }
    public String exchange(String subjectToken,String actorToken,String authenticatedActor,String audience,Set<String> requested){
        if(!ACTOR.equals(authenticatedActor)||!RESOURCE.equals(audience)||requested==null||requested.isEmpty()
                ||!POLICY.containsAll(requested))throw denied();
        var subject=verify(subjectToken,userKey,USER_ISSUER,STS);
        var actor=verify(actorToken,actorKey,ACTOR_ISSUER,STS);
        if(!authenticatedActor.equals(actor.getSubject())||!tenant(subject).equals(tenant(actor))
                ||!party(subject.getClaim("may_act"),authenticatedActor)
                ||subject.getClaim("act")!=null||actor.getClaim("act")!=null
                ||!scopes(subject).containsAll(requested)||!scopes(actor).containsAll(requested))throw denied();
        Instant now=clock.instant(), expiry=now.plusSeconds(60);
        if(subject.getExpirationTime().toInstant().isBefore(expiry))expiry=subject.getExpirationTime().toInstant();
        if(actor.getExpirationTime().toInstant().isBefore(expiry))expiry=actor.getExpirationTime().toInstant();
        try {
            var claims=new JWTClaimsSet.Builder().issuer(STS_ISSUER).subject(subject.getSubject()).audience(RESOURCE)
                    .claim("tenant",tenant(subject)).claim("act",Map.of("sub",authenticatedActor))
                    .claim("scope",String.join(" ",new TreeSet<>(requested))).issueTime(Date.from(now))
                    .notBeforeTime(Date.from(now)).expirationTime(Date.from(expiry)).jwtID(UUID.randomUUID().toString()).build();
            var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                    .keyID(stsKey.getKeyID()).build(),claims);
            jwt.sign(new RSASSASigner(stsKey));return jwt.serialize();
        }catch(JOSEException e){throw new IllegalStateException("Signing unavailable");}
    }
    public String authorize(String token,String authenticatedActor,String tenant,String scope){
        var c=verify(token,stsKey.toPublicJWK(),STS_ISSUER,RESOURCE);
        if(!ACTOR.equals(authenticatedActor)||!party(c.getClaim("act"),authenticatedActor)
                ||!tenant(c).equals(tenant)||!POLICY.contains(scope)||!scopes(c).contains(scope))throw denied();
        return c.getSubject();
    }
}
