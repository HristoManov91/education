package bg.hristomanov.education.sdd;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.sdd.domain.StayPolicy.*;
class LegacyParityTest {
    // Observed old implementation, including unexplained hold and inclusive boundary.
    static boolean legacy(LocalDate a,LocalDate b,LocalDate x,LocalDate y,String status){
        if(!"CONFIRMED".equals(status)&&!"LEGACY_HOLD".equals(status))return false;
        return !a.isAfter(y)&&!b.isBefore(x);
    }
    static boolean parity(LocalDate a,LocalDate b,LocalDate x,LocalDate y,String status){
        return switch(status){case "CONFIRMED","LEGACY_HOLD"->a.compareTo(y)<=0&&b.compareTo(x)>=0;default->false;};
    }
    static boolean approved(LocalDate a,LocalDate b,LocalDate x,LocalDate y,String status){
        return switch(status){case "CONFIRMED"->overlaps(a,b,x,y);case "CANCELLED"->false;
            default->throw new IllegalStateException("Unresolved legacy status");};
    }
    static final LocalDate D=LocalDate.of(2027,1,10);
    @Test void independentlyCharacterizesTouchingBoundaryAndUnexplainedHold(){
        assertTrue(legacy(D,D.plusDays(2),D.plusDays(2),D.plusDays(4),"CONFIRMED"));
        assertTrue(legacy(D,D.plusDays(2),D,D.plusDays(1),"LEGACY_HOLD"));
        assertFalse(legacy(D,D.plusDays(2),D,D.plusDays(1),"CANCELLED"));
    }
    @Test void observedParityAcrossFiniteDateAndStatusMatrix(){
        int cases=0;
        for(int start=-3;start<=5;start++)for(int duration=1;duration<=4;duration++)
            for(String status:new String[]{"CONFIRMED","CANCELLED","LEGACY_HOLD"}){
                var x=D.plusDays(start);var y=x.plusDays(duration);
                assertEquals(legacy(D,D.plusDays(2),x,y,status),parity(D,D.plusDays(2),x,y,status));cases++;
            }
        assertEquals(108,cases);
    }
    @Test void approvedChangeIsExplicitAndUnknownLegacyHoldBlocksCutover(){
        assertFalse(approved(D,D.plusDays(2),D.plusDays(2),D.plusDays(4),"CONFIRMED"));
        assertTrue(approved(D,D.plusDays(2),D.plusDays(1),D.plusDays(3),"CONFIRMED"));
        assertThrows(IllegalStateException.class,()->approved(D,D.plusDays(2),D,D.plusDays(1),"LEGACY_HOLD"));
    }
}
