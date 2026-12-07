package bg.hristomanov.education.sdd;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
@TestCase(id="TC-002",path={"search"},useCases={"UC-001"})
class TC002UnavailableJourneyIT extends ApiFixture {
    @Test void actualUnavailablePathDoesNotReserve()throws Exception{
        long id=seed("hotel-a","bob","A102",START,END,"CONFIRMED");
        rooms(search(ALICE,START,END,4));assertEquals(1,count());assertEquals("CONFIRMED",status(id));
        System.out.println("SDD_JOURNEY_TC002_PASS");
    }
}
