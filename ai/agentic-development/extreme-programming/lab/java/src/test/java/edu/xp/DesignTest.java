package edu.xp;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DesignTest {
    @Test void directAndSpeculativeRegistryHaveSameBehavior() {
        var registry = new Shipping.Registry();
        for (int n : new int[]{0,999,1000,1001,5000})
            assertEquals(Shipping.direct(n),registry.fee(n));
        assertEquals(100,Shipping.direct(999));
        assertEquals(0,Shipping.direct(1000));
        assertThrows(IllegalArgumentException.class,()->registry.fee(-1));
    }
    @Test void realPickupRequirementDoesNotRequireSpeculativeRegistry() {
        for(int n:new int[]{0,999,1000,5000}) {
            assertEquals(Shipping.direct(n),Shipping.evolved(n,Shipping.Mode.DELIVERY));
            assertEquals(0,Shipping.evolved(n,Shipping.Mode.PICKUP));
        }
        assertThrows(IllegalArgumentException.class,()->Shipping.evolved(-1,Shipping.Mode.PICKUP));
        assertThrows(IllegalArgumentException.class,()->Shipping.evolved(100,null));
    }
}
