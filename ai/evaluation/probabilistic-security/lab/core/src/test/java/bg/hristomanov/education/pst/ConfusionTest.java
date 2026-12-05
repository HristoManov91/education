package bg.hristomanov.education.pst;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ConfusionTest {
    @Test void explicitDenominators() {
        var c=new Confusion(95,5,8,92,0);
        assertEquals(.05,c.missRate().orElseThrow(),1e-12);
        assertEquals(.08,c.falsePositiveRate().orElseThrow(),1e-12);
        assertTrue(c.passes(.05,.08)); assertFalse(c.passes(.04,.08));
    }
    @Test void emptySliceIsNotPerfect() { assertFalse(new Confusion(0,0,0,10,0).passes(1,1)); }
    @Test void errorIsNotBlockedAttack() { assertFalse(new Confusion(10,0,0,10,1).passes(0,0)); }
}
