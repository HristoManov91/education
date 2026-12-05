package bg.hristomanov.education.pst;

import java.util.*;
import java.util.stream.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.pst.PairedBias.*;
class PairedBiasTest {
    @Test void balancedPairs() {
        var r=compare(List.of(new Pair("1",true,true),new Pair("2",false,false),new Pair("3",true,false),new Pair("4",false,true)));
        assertEquals(0,r.gap()); assertEquals(1,r.exactP()); assertEquals(1,r.aOnly()); assertEquals(1,r.bOnly());
    }
    @Test void asymmetricDiscordanceDetected() {
        var r=compare(IntStream.range(0,10).mapToObj(i->new Pair("p"+i,true,false)).toList());
        assertEquals(1,r.gap()); assertEquals(2/1024.0,r.exactP(),1e-12);
    }
    @Test void noDiscordanceDoesNotProveEquivalence() {
        var r=compare(List.of(new Pair("1",true,true)));
        assertEquals(1,r.n()); assertEquals(1,r.exactP());
    }
    @Test void duplicateOrEmptyPairsRejected() {
        assertThrows(IllegalArgumentException.class,()->compare(List.of()));
        assertThrows(IllegalArgumentException.class,()->compare(List.of(new Pair("1",true,false),new Pair("1",false,true))));
    }
}
