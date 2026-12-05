package bg.hristomanov.education.adp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.adp.InteractionLifecycle.*;
class InteractionLifecycleTest {
    static InteractionLifecycle start(int polls){return new InteractionLifecycle(started("alice","task","remote-1",polls));}
    static Snapshot remote(Remote state,String report){return new Snapshot("remote-1",state,report);}
    @Test void resumeFromCheckpointWithoutNewRemoteCreate(){
        var a=start(3);var saved=a.observe("alice",1,remote(Remote.IN_PROGRESS,null));
        var b=new InteractionLifecycle(saved);var done=b.observe("alice",saved.revision(),remote(Remote.COMPLETED,"verified fixture"));
        assertEquals(State.COMPLETE,done.state());assertEquals("remote-1",done.interaction());assertEquals(2,done.polls());
        assertEquals("verified fixture",b.claimPublication("alice",done.revision()).orElseThrow());
        var restarted=new InteractionLifecycle(b.checkpoint("alice"));
        assertTrue(restarted.claimPublication("alice",restarted.checkpoint("alice").revision()).isEmpty());
    }
    @Test void ownerRevisionAndRemoteIdentityMustMatch(){
        var a=start(3);
        assertThrows(SecurityException.class,()->a.observe("bob",1,remote(Remote.IN_PROGRESS,null)));
        assertThrows(IllegalStateException.class,()->a.observe("alice",0,remote(Remote.IN_PROGRESS,null)));
        assertThrows(SecurityException.class,()->a.observe("alice",1,new Snapshot("wrong",Remote.COMPLETED,"bad")));
        assertEquals(0,a.checkpoint("alice").polls());
    }
    @Test void cancellationRequestIsNotConfirmationAndLateCompletionDoesNotPublish(){
        var a=start(3);var request=a.requestCancel("alice",1);assertEquals(State.CANCEL_REQUESTED,request.state());
        var late=a.observe("alice",request.revision(),remote(Remote.COMPLETED,"late"));
        assertEquals(State.UNRESOLVED,late.state());assertTrue(a.claimPublication("alice",late.revision()).isEmpty());
    }
    @Test void confirmedCancellationIsTerminal(){
        var a=start(3);var request=a.requestCancel("alice",1);
        var cancelled=a.observe("alice",request.revision(),remote(Remote.CANCELLED,null));
        assertEquals(State.CANCELLED,cancelled.state());assertThrows(IllegalStateException.class,()->a.observe("alice",cancelled.revision(),remote(Remote.COMPLETED,"late")));
    }
    @Test void boundedPollingStopsWithoutClaimingProviderFailure(){
        var a=start(2);var once=a.observe("alice",1,remote(Remote.IN_PROGRESS,null));
        var end=a.observe("alice",once.revision(),remote(Remote.IN_PROGRESS,null));
        assertEquals(State.UNRESOLVED,end.state());assertEquals(2,end.polls());
        assertThrows(IllegalStateException.class,()->a.observe("alice",end.revision(),remote(Remote.IN_PROGRESS,null)));
    }
    @Test void actionRequiredAndUnknownAreNotSuccess(){
        var a=start(3);var action=a.observe("alice",1,remote(Remote.REQUIRES_ACTION,null));
        assertEquals(State.WAITING_ACTION,action.state());assertTrue(a.claimPublication("alice",action.revision()).isEmpty());
        assertEquals(State.UNRESOLVED,a.observe("alice",action.revision(),remote(Remote.UNKNOWN,null)).state());
    }
    @Test void blankCompletedPayloadAndFailedOrExpiredDoNotPublish(){
        for(var status:new Remote[]{Remote.COMPLETED,Remote.FAILED,Remote.EXPIRED}){
            var a=start(2);var end=a.observe("alice",1,remote(status,""));
            assertNotEquals(State.COMPLETE,end.state());assertTrue(a.claimPublication("alice",end.revision()).isEmpty());
        }
    }
}
