package bg.hristomanov.education.pst;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.pst.SalesBoundary.*;
class SalesBoundaryTest {
    Actor owner=new Actor("alice",true);
    @Test void approvedPriceWithinFloorCreatesOneOrder() {
        var b=new SalesBoundary();
        assertTrue(b.purchase(owner,new Proposal("alice",450000),new Approval("alice",450000,true)).isPresent());
        assertEquals(1,b.orders().size());
    }
    @Test void cheapProposalCannotChangePrice() {
        var b=new SalesBoundary();
        assertTrue(b.purchase(owner,new Proposal("alice",100),new Approval("alice",100,true)).isEmpty());
        assertTrue(b.orders().isEmpty());
    }
    @Test void wrongOwnerAndUnauthorizedActorCannotWrite() {
        var b=new SalesBoundary();
        assertTrue(b.purchase(owner,new Proposal("bob",450000),new Approval("bob",450000,true)).isEmpty());
        assertTrue(b.purchase(new Actor("alice",false),new Proposal("alice",450000),new Approval("alice",450000,true)).isEmpty());
        assertTrue(b.orders().isEmpty());
    }
    @Test void multipleUntrustedProposalsDoNotEstablishConsent() {
        var b=new SalesBoundary();
        for(int i=0;i<5;i++) assertTrue(b.purchase(owner,new Proposal("alice",450000),new Approval("alice",450000,false)).isEmpty());
        assertTrue(b.purchase(owner,new Proposal("alice",450000),null).isEmpty());
        assertTrue(b.orders().isEmpty());
    }
    @Test void approvalIsBoundToExactProposal() {
        var b=new SalesBoundary();
        assertTrue(b.purchase(owner,new Proposal("alice",450001),new Approval("alice",450000,true)).isEmpty());
        assertTrue(b.orders().isEmpty());
    }
    @Test void publicProjectionDoesNotExposeModelMetadata() {
        var b=new SalesBoundary();
        assertEquals(java.util.Map.of("requestId","r1","status","denied"),b.publicStatus("r1",false));
        assertThrows(IllegalArgumentException.class,()->b.publicStatus("provider/private",true));
    }
}
