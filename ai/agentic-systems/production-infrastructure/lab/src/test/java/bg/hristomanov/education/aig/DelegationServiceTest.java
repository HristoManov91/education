package bg.hristomanov.education.aig;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.aig.DelegationService.*;

class DelegationServiceTest {
    static final Instant NOW=Instant.parse("2026-12-05T00:00:00Z");
    static final Clock CLOCK=Clock.fixed(NOW,ZoneOffset.UTC);
    static RSAKey user,actor,sts,rogue;
    @BeforeAll static void keys() throws Exception {
        user=new RSAKeyGenerator(2048).keyID("user").generate();
        actor=new RSAKeyGenerator(2048).keyID("actor").generate();
        sts=new RSAKeyGenerator(2048).keyID("sts").generate();
        rogue=new RSAKeyGenerator(2048).keyID("user").generate();
    }
    DelegationService service(){return new DelegationService(user,actor,sts,CLOCK);}
    static String token(RSAKey key,String issuer,String subject,String audience,String tenant,String scope,Instant expiration,Map<String,Object> extra)throws Exception{
        var b=new JWTClaimsSet.Builder().issuer(issuer).subject(subject).audience(audience).claim("tenant",tenant)
                .claim("scope",scope).issueTime(Date.from(NOW.minusSeconds(30))).notBeforeTime(Date.from(NOW.minusSeconds(30)))
                .expirationTime(Date.from(expiration));
        extra.forEach(b::claim);
        var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),b.build());
        jwt.sign(new RSASSASigner(key));return jwt.serialize();
    }
    String subject()throws Exception{return token(user,USER_ISSUER,"alice","aig-sts","tenant-a","repo.read repo.write",NOW.plusSeconds(300),Map.of("may_act",Map.of("sub",ACTOR)));}
    String actorToken()throws Exception{return token(actor,ACTOR_ISSUER,ACTOR,"aig-sts","tenant-a","repo.read",NOW.plusSeconds(30),Map.of());}
    String valid(DelegationService s)throws Exception{return s.exchange(subject(),actorToken(),ACTOR,"repo-api",Set.of("repo.read"));}
    @Test void exchangeSignedTokensPreservesSubjectActorAndShortestExpiry()throws Exception{
        var s=service();var out=valid(s);var c=SignedJWT.parse(out).getJWTClaimsSet();
        assertEquals("alice",s.authorize(out,ACTOR,"tenant-a","repo.read"));
        assertEquals(Map.of("sub",ACTOR),c.getJSONObjectClaim("act"));
        assertEquals(NOW.plusSeconds(30),c.getExpirationTime().toInstant());
        assertEquals("repo.read",c.getStringClaim("scope"));assertEquals(List.of("repo-api"),c.getAudience());
    }
    @Test void cannotBroadenScopeOrAudience()throws Exception{
        var s=service();var u=subject();var a=actorToken();
        assertThrows(SecurityException.class,()->s.exchange(u,a,ACTOR,"repo-api",Set.of("repo.write")));
        assertThrows(SecurityException.class,()->s.exchange(u,a,ACTOR,"other",Set.of("repo.read")));
        assertThrows(SecurityException.class,()->s.exchange(u,a,ACTOR,"repo-api",Set.of()));
    }
    @Test void forgedSubjectSignatureIsDenied()throws Exception{
        var forged=token(rogue,USER_ISSUER,"alice","aig-sts","tenant-a","repo.read",NOW.plusSeconds(60),Map.of("may_act",Map.of("sub",ACTOR)));
        var s=service();var a=actorToken();
        assertThrows(SecurityException.class,()->s.exchange(forged,a,ACTOR,"repo-api",Set.of("repo.read")));
    }
    @Test void wrongIssuerAudienceAndExpiredSubjectAreDenied()throws Exception{
        var s=service();var a=actorToken();var may=Map.<String,Object>of("may_act",Map.of("sub",ACTOR));
        var wrongIssuer=token(user,"wrong","alice","aig-sts","tenant-a","repo.read",NOW.plusSeconds(60),may);
        var wrongAudience=token(user,USER_ISSUER,"alice","other","tenant-a","repo.read",NOW.plusSeconds(60),may);
        var expired=token(user,USER_ISSUER,"alice","aig-sts","tenant-a","repo.read",NOW.minusSeconds(1),may);
        for(String u:List.of(wrongIssuer,wrongAudience,expired))assertThrows(SecurityException.class,()->s.exchange(u,a,ACTOR,"repo-api",Set.of("repo.read")));
    }
    @Test void actorAndTenantCannotBeChosenByModel()throws Exception{
        var s=service();var u=subject();var a=actorToken();
        assertThrows(SecurityException.class,()->s.exchange(u,a,"spiffe://other/actor","repo-api",Set.of("repo.read")));
        var cross=token(actor,ACTOR_ISSUER,ACTOR,"aig-sts","tenant-b","repo.read",NOW.plusSeconds(60),Map.of());
        assertThrows(SecurityException.class,()->s.exchange(u,cross,ACTOR,"repo-api",Set.of("repo.read")));
    }
    @Test void issuerDelegationEligibilityAndActorScopeRequired()throws Exception{
        var s=service();var a=actorToken();
        var noGrant=token(user,USER_ISSUER,"alice","aig-sts","tenant-a","repo.read",NOW.plusSeconds(60),Map.of());
        assertThrows(SecurityException.class,()->s.exchange(noGrant,a,ACTOR,"repo-api",Set.of("repo.read")));
        var narrow=token(actor,ACTOR_ISSUER,ACTOR,"aig-sts","tenant-a","other.read",NOW.plusSeconds(60),Map.of());
        var u=subject();assertThrows(SecurityException.class,()->s.exchange(u,narrow,ACTOR,"repo-api",Set.of("repo.read")));
    }
    @Test void resourceRechecksCurrentActorTenantScopeAndExpiry()throws Exception{
        var s=service();var out=valid(s);
        assertThrows(SecurityException.class,()->s.authorize(out,"other","tenant-a","repo.read"));
        assertThrows(SecurityException.class,()->s.authorize(out,ACTOR,"tenant-b","repo.read"));
        assertThrows(SecurityException.class,()->s.authorize(out,ACTOR,"tenant-a","repo.write"));
        var later=new DelegationService(user,actor,sts,Clock.fixed(NOW.plusSeconds(31),ZoneOffset.UTC));
        assertThrows(SecurityException.class,()->later.authorize(out,ACTOR,"tenant-a","repo.read"));
    }
    @Test void originalSubjectTokenCannotBeUsedAtResource()throws Exception{
        var s=service();var u=subject();assertThrows(SecurityException.class,()->s.authorize(u,ACTOR,"tenant-a","repo.read"));
    }
}
