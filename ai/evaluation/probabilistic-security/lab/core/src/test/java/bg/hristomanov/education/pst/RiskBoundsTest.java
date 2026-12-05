package bg.hristomanov.education.pst;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiskBoundsTest {
    @Test void exactZeroFailures() {
        assertEquals(.0581550791, RiskBounds.upper(0,50,.95), 1e-9);
        assertEquals(.0295130496, RiskBounds.upper(0,100,.95), 1e-9);
    }
    @Test void minimumSampleSize() {
        assertEquals(299, RiskBounds.zeroFailureSamples(.01,.95));
        assertTrue(RiskBounds.upper(0,298,.95) > .01);
        assertTrue(RiskBounds.upper(0,299,.95) <= .01);
    }
    @Test void nonzeroExactBound() { assertEquals(.3941633, RiskBounds.upper(1,10,.95), 1e-6); }
    @Test void monotonicity() {
        assertTrue(RiskBounds.upper(2,100,.95) > RiskBounds.upper(1,100,.95));
        assertTrue(RiskBounds.upper(0,100,.99) > RiskBounds.upper(0,100,.95));
    }
    @Test void allFailures() { assertEquals(1, RiskBounds.upper(10,10,.95)); }
    @Test void invalidDesign() {
        assertThrows(IllegalArgumentException.class, () -> RiskBounds.upper(0,0,.95));
        assertThrows(IllegalArgumentException.class, () -> RiskBounds.upper(2,1,.95));
        assertThrows(IllegalArgumentException.class, () -> RiskBounds.upper(0,1,Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> RiskBounds.zeroFailureSamples(0,.95));
    }
}
