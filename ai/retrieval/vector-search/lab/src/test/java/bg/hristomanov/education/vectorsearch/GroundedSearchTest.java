package bg.hristomanov.education.vectorsearch;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.vectorsearch.CatalogRepository.Hit;
class GroundedSearchTest {
    static final Hit A=new Hit(3,"Fixture A",23000,.1,1000),B=new Hit(4,"Fixture B",19000,.2,2000);
    @Test void noToolNoEvidenceAndUnknownOrDuplicateRejected(){
        var g=new GroundedSearch(()->List.of(A,B));
        assertTrue(g.select(List.of(3L)).isEmpty());g.retrieve();
        assertTrue(g.select(List.of(3L,99L)).isEmpty());assertTrue(g.select(List.of(3L,3L)).isEmpty());
        assertEquals(List.of(B,A),g.select(List.of(4L,3L)));
    }
    @Test void failedRetryInvalidatesEarlierEvidence(){
        var count=new AtomicInteger();var g=new GroundedSearch(()->{
            if(count.incrementAndGet()==1)return List.of(A);throw new IllegalStateException("fixture");
        });
        g.retrieve();assertEquals(List.of(A),g.select(List.of(3L)));assertThrows(IllegalStateException.class,g::retrieve);
        assertTrue(g.select(List.of(3L)).isEmpty());
    }
    @Test void emptyAndSeparateTurnsCannotReuseEvidence(){
        var g=new GroundedSearch(()->List.of(A));g.retrieve();
        var next=new GroundedSearch(List::of);next.retrieve();assertTrue(next.select(List.of(3L)).isEmpty());
    }
}
