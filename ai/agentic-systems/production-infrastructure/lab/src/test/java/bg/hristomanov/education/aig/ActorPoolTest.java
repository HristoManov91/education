package bg.hristomanov.education.aig;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.aig.ActorPool.*;
class ActorPoolTest {
    static final Actor A=new Actor("tenant-a","same"),B=new Actor("tenant-b","same");
    @Test void checkpointRestoresLogicalActorAcrossWorkerReuse(){
        var p=new ActorPool(List.of("w"),2);p.enqueue(A);
        var first=p.claim().orElseThrow();assertEquals(0,first.restoredCounter());p.suspend(A,first,7);
        p.enqueue(B);var b=p.claim().orElseThrow();assertEquals(0,b.restoredCounter());p.suspend(B,b,2);
        p.enqueue(A);var resumed=p.claim().orElseThrow();assertEquals(7,resumed.restoredCounter());assertTrue(resumed.epoch()>first.epoch());
    }
    @Test void staleEpochAndCrossTenantCannotWrite(){
        var p=new ActorPool(List.of("w"),2);p.enqueue(A);var old=p.claim().orElseThrow();p.suspend(A,old,1);
        p.enqueue(A);var now=p.claim().orElseThrow();
        assertThrows(SecurityException.class,()->p.suspend(A,old,99));assertThrows(SecurityException.class,()->p.suspend(B,now,99));
        p.suspend(A,now,2);p.enqueue(A);assertEquals(2,p.claim().orElseThrow().restoredCounter());
    }
    @Test void boundedQueueAndOneWorkerDoNotOversubscribe(){
        var p=new ActorPool(List.of("w"),1);p.enqueue(A);
        assertThrows(IllegalStateException.class,()->p.enqueue(B));
        var a=p.claim().orElseThrow();p.enqueue(B);assertTrue(p.claim().isEmpty());
        assertThrows(IllegalStateException.class,()->p.enqueue(A));
        p.suspend(A,a,0);assertEquals(B,p.claim().orElseThrow().actor());
    }
    @Test void lostLeaseQuarantinedUntilConfirmedCleanup(){
        var p=new ActorPool(List.of("w"),2);p.enqueue(A);var a=p.claim().orElseThrow();p.suspend(A,a,3);
        p.enqueue(A);var lost=p.claim().orElseThrow();p.lost(A,lost);p.enqueue(B);
        assertEquals(State.QUARANTINED,p.state("w"));assertTrue(p.claim().isEmpty());
        assertThrows(SecurityException.class,()->p.suspend(A,lost,99));
        assertThrows(SecurityException.class,()->p.confirmedCleanup(a));
        p.confirmedCleanup(lost);assertEquals(B,p.claim().orElseThrow().actor());
    }
    @Test void invalidCheckpointDoesNotReleaseWorker(){
        var p=new ActorPool(List.of("w"),2);p.enqueue(A);var a=p.claim().orElseThrow();
        assertThrows(IllegalArgumentException.class,()->p.suspend(A,a,-1));assertEquals(State.LEASED,p.state("w"));
    }
}
