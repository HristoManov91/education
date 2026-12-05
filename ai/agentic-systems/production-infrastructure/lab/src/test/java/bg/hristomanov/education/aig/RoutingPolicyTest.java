package bg.hristomanov.education.aig;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.aig.RoutingPolicy.*;

class RoutingPolicyTest {
    static RoutingPolicy fixture(){
        return new RoutingPolicy(List.of(new Route("eu",Region.EU,true,Set.of(Classification.PUBLIC,Classification.INTERNAL,Classification.RESTRICTED)),
                new Route("outside",Region.NON_EU,true,Set.of(Classification.PUBLIC,Classification.INTERNAL)),
                new Route("unapproved",Region.EU,false,Set.of(Classification.PUBLIC))),Map.of("a",10L,"b",10L));
    }
    @Test void classificationAndResidencyPrecedeRouting(){
        var p=fixture();
        assertEquals(Reason.UNKNOWN_CLASS,p.reserve("a",Classification.UNKNOWN,"eu",1).reason());
        assertEquals(Reason.RESIDENCY,p.reserve("a",Classification.INTERNAL,"outside",1).reason());
        assertEquals(Reason.UNAPPROVED_ROUTE,p.reserve("a",Classification.PUBLIC,"unapproved",1).reason());
        assertEquals(Reason.UNAPPROVED_ROUTE,p.reserve("a",Classification.RESTRICTED,"missing",1).reason());
        assertEquals(10,p.remaining("a"));
    }
    @Test void approvedRouteReservesOnlyTenantBudget(){
        var p=fixture();assertTrue(p.reserve("a",Classification.RESTRICTED,"eu",7).allowed());
        assertEquals(3,p.remaining("a"));assertEquals(10,p.remaining("b"));
        assertEquals(Reason.BUDGET,p.reserve("a",Classification.PUBLIC,"eu",4).reason());
        assertEquals(Reason.BUDGET,p.reserve("missing",Classification.PUBLIC,"eu",1).reason());
    }
    @Test void concurrentAdmissionDoesNotOverspendLocalBudget()throws Exception{
        var p=fixture();var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            var a=pool.submit(()->{gate.await();return p.reserve("a",Classification.PUBLIC,"eu",7).allowed();});
            var b=pool.submit(()->{gate.await();return p.reserve("a",Classification.PUBLIC,"eu",7).allowed();});
            gate.countDown();
            assertNotEquals(a.get(5,TimeUnit.SECONDS),b.get(5,TimeUnit.SECONDS));
        }
        assertEquals(3,p.remaining("a"));
    }
    @Test void noNegativeCostCredit(){
        var p=fixture();assertThrows(IllegalArgumentException.class,()->p.reserve("a",Classification.PUBLIC,"eu",-1));
        assertEquals(10,p.remaining("a"));
    }
}
