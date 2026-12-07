package bg.hristomanov.education.sdd;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
@TestCase(id="TC-001",path={"search","book","cancel","search_again"},useCases={"UC-001","UC-002","UC-003","UC-001"})
class TC001ReservationJourneyIT extends ApiFixture {
    @Test void actualSearchBookCancelSearchJourney()throws Exception{
        rooms(search(ALICE,START,END,4),"A102");
        long id=created(book(ALICE,"A102",START,END,4));
        var r=cancel(ALICE,id);assertEquals(200,r.status());assertEquals("CANCELLED",r.json().path("status").asText());
        rooms(search(ALICE,START,END,4),"A102");assertEquals(1,count());assertEquals(0,confirmed());
        assertEquals("CANCELLED",status(id));System.out.println("SDD_JOURNEY_TC001_PASS");
    }
}
