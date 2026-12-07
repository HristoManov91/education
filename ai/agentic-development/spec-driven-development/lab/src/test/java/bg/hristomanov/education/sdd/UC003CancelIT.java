package bg.hristomanov.education.sdd;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UC003CancelIT extends ApiFixture {
    @UseCase(id="UC-003",scenario="MSS",businessRules={"UC-003 BR-001","UC-003 BR-002"})
    @Test void ownerCancellationReopensRoom()throws Exception{
        long id=seed("hotel-a","alice","A102",START,END,"CONFIRMED");
        var r=cancel(ALICE,id);assertEquals(200,r.status());assertEquals("CANCELLED",r.json().path("status").asText());
        assertEquals("CANCELLED",status(id));assertEquals(1,count());rooms(search(ALICE,START,END,4),"A102");
    }
    @UseCase(id="UC-003",scenario="A1",businessRules={"UC-003 BR-001"})
    @Test void foreignOwnerTenantAndMissingIdLeaveBookingUntouched()throws Exception{
        long id=seed("hotel-a","alice","A102",START,END,"CONFIRMED");
        failure(cancel(BOB,id),404,"NOT_FOUND");failure(cancel(EVE,id),404,"NOT_FOUND");failure(cancel(ALICE,id+1000),404,"NOT_FOUND");
        assertEquals("CONFIRMED",status(id));assertEquals(1,count());
    }
    @UseCase(id="UC-003",scenario="A2",businessRules={"UC-003 BR-002"})
    @Test void repeatCancellationIsIdempotent()throws Exception{
        long id=seed("hotel-a","alice","A102",START,END,"CONFIRMED");
        assertEquals(200,cancel(ALICE,id).status());var r=cancel(ALICE,id);
        assertEquals(200,r.status());assertEquals(id,r.json().path("id").asLong());assertEquals("CANCELLED",r.json().path("status").asText());
        assertEquals(1,count());assertEquals(0,confirmed());
    }
    @UseCase(id="UC-003",scenario="A3",businessRules={"UC-003 BR-001"})
    @Test void missingIdentityCannotCancel()throws Exception{
        long id=seed("hotel-a","alice","A102",START,END,"CONFIRMED");
        failure(cancel(null,id),401,"UNAUTHENTICATED");assertEquals("CONFIRMED",status(id));
    }
}
