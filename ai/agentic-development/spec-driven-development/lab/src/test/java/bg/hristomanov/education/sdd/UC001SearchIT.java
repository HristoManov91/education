package bg.hristomanov.education.sdd;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UC001SearchIT extends ApiFixture {
    @UseCase(id="UC-001",scenario="MSS",businessRules={"UC-001 BR-002","UC-001 BR-003"})
    @Test void scopedOrderedAvailabilityAndCheckoutBoundary()throws Exception{
        seed("hotel-a","alice","A101","2027-01-08",START,"CONFIRMED");
        seed("hotel-a","bob","A102",START,END,"CANCELLED");
        rooms(search(ALICE,START,END,2),"A101","A102");rooms(search(EVE,START,END,2),"B101");
        rooms(search(ALICE,START,END,4),"A102");assertEquals(2,count());assertEquals(1,confirmed());
    }
    @UseCase(id="UC-001",scenario="A1",businessRules={"UC-001 BR-001"})
    @Test void invalidDatesAndGuestsAreRejectedWithoutWrite()throws Exception{
        failure(search(ALICE,START,START,2),400,"INVALID");failure(search(ALICE,END,START,2),400,"INVALID");
        failure(search(ALICE,"2027-02-30",END,2),400,"INVALID");failure(search(ALICE,START,END,0),400,"INVALID");
        failure(search(ALICE,START,END,5),400,"INVALID");assertEquals(0,count());
    }
    @UseCase(id="UC-001",scenario="A2",businessRules={"UC-001 BR-002","UC-001 BR-003"})
    @Test void noAvailabilityReturnsEmptyAndSearchIsReadOnly()throws Exception{
        seed("hotel-a","bob","A102",START,END,"CONFIRMED");rooms(search(ALICE,START,END,4));
        assertEquals(1,count());assertEquals(1,confirmed());
    }
    @UseCase(id="UC-001",scenario="A3",businessRules={"UC-001 BR-003"})
    @Test void unknownAndMissingIdentityCannotReadRooms()throws Exception{
        failure(search("wrong",START,END,2),401,"UNAUTHENTICATED");failure(search(null,START,END,2),401,"UNAUTHENTICATED");assertEquals(0,count());
    }
}
