package bg.hristomanov.education.afp;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.afp.Fixtures.*;
import static bg.hristomanov.education.afp.MealWorkflow.*;

class MealWorkflowTest {
    @Test void partialPatchPreservesFieldsAndNeedsConfirmation(){
        var w=workflow();var s=w.open(ALICE,"s");
        s=w.edit(ALICE,"s",s.revision(),new Patch("2027-01-15",null,2,null,null,null,null,null,null));
        assertEquals(Phase.GATHERING,s.phase());
        s=w.edit(ALICE,"s",s.revision(),new Patch(null,"18:00",null,6000,1,20,true,null,null));
        assertEquals(DATE,s.requirements().date());assertEquals(2,s.requirements().partySize());
        assertEquals(Phase.CONFIRMING,s.phase());
    }
    @Test void unchangedPatchIsNotConsent(){
        var w=workflow();var s=draft(w,ALICE,"s");
        assertEquals(s,w.edit(ALICE,"s",s.revision(),empty()));
        assertEquals(s,w.edit(ALICE,"s",s.revision(),full()));
        assertThrows(IllegalStateException.class,()->w.beginPlan(ALICE,"s",s.revision()));
    }
    @Test void explicitConfirmationRequiresCompleteAndOwnedRevision(){
        var w=workflow();var s=w.open(ALICE,"s");
        assertThrows(IllegalStateException.class,()->w.confirm(ALICE,"s",s.revision()));
        var d=w.edit(ALICE,"s",s.revision(),full());
        assertThrows(SecurityException.class,()->w.confirm(BOB,"s",d.revision()));
        assertThrows(IllegalStateException.class,()->w.confirm(ALICE,"s",s.revision()));
        assertEquals(Phase.CONFIRMED,w.confirm(ALICE,"s",d.revision()).phase());
    }
    @Test void invalidPatchAndStaleWriteHaveNoEffect(){
        var w=workflow();var s=draft(w,ALICE,"s");
        assertThrows(IllegalArgumentException.class,()->w.edit(ALICE,"s",s.revision(),budget(-1)));
        assertThrows(IllegalStateException.class,()->w.edit(ALICE,"s",s.revision()-1,budget(9000)));
        assertEquals(s,w.snapshot(ALICE,"s"));
    }
    @Test void pastDateRejected(){
        var w=workflow();var s=w.open(ALICE,"s");
        assertThrows(IllegalArgumentException.class,()->w.edit(ALICE,"s",s.revision(),new Patch("2026-01-01",null,null,null,null,null,null,null,null)));
        assertEquals(s,w.snapshot(ALICE,"s"));
    }
    @Test void editingRevokesConfirmationAndSelection(){
        var w=workflow();var s=exploring(w,ALICE,"s","R1");
        w.select(ALICE,"s",s.revision(),s.generation(),"R1");
        var changed=w.edit(ALICE,"s",s.revision(),budget(10000));
        assertEquals(Phase.CONFIRMING,changed.phase());assertTrue(changed.shortlist().isEmpty());assertNull(changed.selected());
        assertEquals(BookingOutcome.STALE,w.book(ALICE,"s",approval(s,"R1","e")));
        assertThrows(IllegalStateException.class,()->w.confirm(ALICE,"s",s.revision()));
    }
    @Test void olderPlanGenerationCannotPublish(){
        var w=workflow();var s=confirmed(w,ALICE,"s");
        var first=w.beginPlan(ALICE,"s",s.revision());var second=w.beginPlan(ALICE,"s",s.revision());
        assertFalse(w.publish(ALICE,first,List.of("R1"),Set.of("R1")));
        assertTrue(w.publish(ALICE,second,List.of("R1"),Set.of("R1")));
    }
    @Test void allHardConstraintsAndObservedIdsRequired(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var t=w.beginPlan(ALICE,"s",s.revision());
        assertFalse(w.publish(ALICE,t,List.of("R1"),Set.of()));
        for(String id:List.of("R2","R3","R4","R5","R99")) assertFalse(w.publish(ALICE,t,List.of(id),Set.of(id)));
        assertFalse(w.publish(ALICE,t,List.of("R1","R1"),Set.of("R1")));
        assertTrue(w.publish(ALICE,t,List.of("R1","R6"),Set.of("R1","R6")));
    }
    @Test void compareAndSelectDoNotBook(){
        var w=workflow();var s=exploring(w,ALICE,"s","R1");
        assertEquals("R1",w.compare(ALICE,"s",s.revision(),s.generation()).getFirst().id());
        assertThrows(IllegalStateException.class,()->w.select(ALICE,"s",s.revision(),s.generation(),"R6"));
        assertEquals(BookingOutcome.STALE,w.book(ALICE,"s",approval(s,"R1","e")));
        w.select(ALICE,"s",s.revision(),s.generation(),"R1");
        assertTrue(w.bookings(ALICE,"s").isEmpty());assertEquals(4,w.remaining("R1"));
    }
    @Test void exactApprovalAppliesOnceAndReplayDoesNotConsumeCapacity(){
        var w=workflow();var s=exploring(w,ALICE,"s","R1");s=w.select(ALICE,"s",s.revision(),s.generation(),"R1");
        var a=approval(s,"R1","e");
        assertEquals(BookingOutcome.APPLIED,w.book(ALICE,"s",a));
        assertEquals(BookingOutcome.REPLAY,w.book(ALICE,"s",a));
        assertEquals(BookingOutcome.DENIED,w.book(ALICE,"s",approval(s,"R6","e")));
        assertEquals(BookingOutcome.STALE,w.book(ALICE,"s",approval(s,"R1","other")));
        assertEquals(1,w.bookings(ALICE,"s").size());assertEquals(2,w.remaining("R1"));
    }
    @Test void ownerTenantAndSessionAreNotModelArguments(){
        var w=workflow();var s=exploring(w,ALICE,"s","R1");
        for(var actor:List.of(BOB,OTHER)){
            assertThrows(SecurityException.class,()->w.snapshot(actor,"s"));
            assertThrows(SecurityException.class,()->w.book(actor,"s",approval(s,"R1","e")));
        }
        assertTrue(w.bookings(ALICE,"s").isEmpty());
    }
    @Test void capacityRecheckedAcrossSessions(){
        var w=workflow();var a=exploring(w,ALICE,"a","R1");var b=exploring(w,BOB,"b","R1");
        var c=exploring(w,OTHER,"c","R1");
        a=w.select(ALICE,"a",a.revision(),a.generation(),"R1");b=w.select(BOB,"b",b.revision(),b.generation(),"R1");
        c=w.select(OTHER,"c",c.revision(),c.generation(),"R1");
        assertEquals(BookingOutcome.APPLIED,w.book(ALICE,"a",approval(a,"R1","ea")));
        assertEquals(BookingOutcome.APPLIED,w.book(BOB,"b",approval(b,"R1","eb")));
        assertEquals(BookingOutcome.UNAVAILABLE,w.book(OTHER,"c",approval(c,"R1","ec")));
        assertEquals(0,w.remaining("R1"));assertTrue(w.bookings(OTHER,"c").isEmpty());
    }
    @Test void competingApprovalsDoNotOversellWithinOneJvm() throws Exception {
        var w=workflow();
        var a=draft(w,ALICE,"a");a=w.edit(ALICE,"a",a.revision(),new Patch(null,null,3,null,null,null,null,null,null));
        var b=draft(w,BOB,"b");b=w.edit(BOB,"b",b.revision(),new Patch(null,null,3,null,null,null,null,null,null));
        var ta=w.beginPlan(ALICE,"a",w.confirm(ALICE,"a",a.revision()).revision());
        var tb=w.beginPlan(BOB,"b",w.confirm(BOB,"b",b.revision()).revision());
        assertTrue(w.publish(ALICE,ta,List.of("R1"),Set.of("R1")));
        assertTrue(w.publish(BOB,tb,List.of("R1"),Set.of("R1")));
        var sa=w.select(ALICE,"a",ta.revision(),ta.generation(),"R1");
        var sb=w.select(BOB,"b",tb.revision(),tb.generation(),"R1");
        var start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            var x=pool.submit(()->{start.await();return w.book(ALICE,"a",approval(sa,"R1","a"));});
            var y=pool.submit(()->{start.await();return w.book(BOB,"b",approval(sb,"R1","b"));});
            start.countDown();
            assertEquals(Set.of(BookingOutcome.APPLIED,BookingOutcome.UNAVAILABLE),Set.of(x.get(5,TimeUnit.SECONDS),y.get(5,TimeUnit.SECONDS)));
        }
        assertEquals(1,w.remaining("R1"));
    }
    @Test void selectingAnotherOptionRevokesPriorApprovalEvenAfterReselectingOriginal(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var ticket=w.beginPlan(ALICE,"s",s.revision());
        assertTrue(w.publish(ALICE,ticket,List.of("R1","R6"),Set.of("R1","R6")));
        var first=w.select(ALICE,"s",ticket.revision(),ticket.generation(),"R1");
        var old=approval(first,"R1","old");
        w.select(ALICE,"s",ticket.revision(),ticket.generation(),"R6");
        var again=w.select(ALICE,"s",ticket.revision(),ticket.generation(),"R1");
        assertNotEquals(first.selectionRevision(),again.selectionRevision());
        assertEquals(BookingOutcome.STALE,w.book(ALICE,"s",old));
        assertEquals(BookingOutcome.APPLIED,w.book(ALICE,"s",approval(again,"R1","new")));
        assertEquals(1,w.bookings(ALICE,"s").size());
    }
}
