package bg.hristomanov.education.sdd;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.sdd.domain.StayPolicy.*;
class StayPolicyTest {
    @Test void strictDateAndGuestBoundary(){
        assertThrows(Violation.class,()->validate("2027-01-10","2027-01-10",1));
        assertThrows(Violation.class,()->validate("2027-02-30","2027-03-01",1));
        assertThrows(Violation.class,()->validate("2027-01-10","2027-01-11",0));
        assertEquals(4,validate("2027-01-10","2027-01-11",4).guests());
    }
}
