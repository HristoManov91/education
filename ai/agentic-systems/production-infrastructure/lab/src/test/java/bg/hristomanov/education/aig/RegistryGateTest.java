package bg.hristomanov.education.aig;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.aig.RegistryGate.*;
class RegistryGateTest {
    static String digest(char c){return "sha256:"+String.valueOf(c).repeat(64);}
    static final String IMAGE="registry.example.test/agent@"+digest('a');
    static Revision rev(){return new Revision("v1",IMAGE,digest('b'),digest('c'),digest('d'));}
    @Test void exactApprovedRevisionIsBoundAndEligible(){
        var gate=new RegistryGate(Set.of(IMAGE));gate.approve(rev());
        var bound=gate.start("v1",digest('d'));assertEquals(rev(),bound);assertTrue(gate.eligible(bound,digest('d')));
    }
    @Test void mutableTagAndUnknownDigestCannotBeApproved(){
        var gate=new RegistryGate(Set.of(IMAGE));
        assertThrows(SecurityException.class,()->gate.approve(new Revision("v1","registry.example.test/agent:latest",digest('b'),digest('c'),digest('d'))));
        assertThrows(SecurityException.class,()->new RegistryGate(Set.of()).approve(rev()));
    }
    @Test void driftRevocationAndRevisionReuseDenied(){
        var gate=new RegistryGate(Set.of(IMAGE));gate.approve(rev());var bound=gate.start("v1",digest('d'));
        assertThrows(SecurityException.class,()->gate.approve(rev()));
        assertFalse(gate.eligible(bound,digest('e')));assertThrows(SecurityException.class,()->gate.start("v1",digest('e')));
        gate.revoke("v1");assertFalse(gate.eligible(bound,digest('d')));
        assertThrows(SecurityException.class,()->gate.approve(rev()));
    }
}
