package bg.hristomanov.education.vectorsearch;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.vectorsearch.Vectors.*;
class VectorsTest {
    @Test void independentDistanceValues(){
        float[] a={1,0,0},b={2,0,0},c={0,1,0},d={-1,0,0};
        assertEquals(0,cosine(a,b),1e-12);assertEquals(1,cosine(a,c),1e-12);assertEquals(2,cosine(a,d),1e-12);
        assertEquals(1,l2(a,b),1e-12);assertEquals(Math.sqrt(2),l2(a,c),1e-12);assertEquals(-2,negativeInner(a,b),1e-12);
    }
    @Test void invalidVectorsFailClosed(){
        for(float[] a:new float[][]{null,{}, {1,2},{0,0,0},{1,Float.NaN,0},{1,Float.POSITIVE_INFINITY,0}})
            assertThrows(IllegalArgumentException.class,()->checked(a));
    }
    @Test void copyProtectsConfirmedVector(){
        float[] a={1,0,0};var q=new CatalogRepository.Criteria("a","v1",100,8,47,10,3,a);a[0]=0;q.embedding()[0]=0;
        assertArrayEquals(new float[]{1,0,0},q.embedding());
    }
    @Test void canonicalHashHasUnambiguousFieldBoundaries(){
        assertNotEquals(hash("ab","c"),hash("a","bc"));assertEquals(hash("тест","описание"),hash("тест","описание"));
        assertNotEquals(hash("hotel","quiet"),hash("hotel","loud"));
    }
    @Test void recallPrecisionAndEmptyDenominator(){
        var m=metrics(List.of(3L,4L,5L),List.of(3L,4L,9L));assertEquals(2.0/3,m.recall().orElseThrow(),1e-12);
        assertEquals(2.0/3,m.precision().orElseThrow(),1e-12);
        assertEquals(0,metrics(List.of(3L),List.of()).recall().orElseThrow());assertTrue(metrics(List.of(),List.of()).precision().isEmpty());
        assertTrue(metrics(List.of(),List.of(3L)).recall().isEmpty());assertThrows(IllegalArgumentException.class,()->metrics(List.of(3L,3L),List.of()));
    }
    @Test void invalidConfirmedCriteriaRejected(){
        assertThrows(IllegalArgumentException.class,()->new CatalogRepository.Criteria("a","m",-1,8,47,10,3,new float[]{1,0,0}));
        assertThrows(IllegalArgumentException.class,()->new CatalogRepository.Criteria("a","m",1,47,91,10,3,new float[]{1,0,0}));
        assertThrows(IllegalArgumentException.class,()->new CatalogRepository.Criteria("a","m",1,8,47,Double.NaN,3,new float[]{1,0,0}));
        assertThrows(IllegalArgumentException.class,()->new CatalogRepository.Criteria("a","m",1,8,47,200001,3,new float[]{1,0,0}));
    }
}
