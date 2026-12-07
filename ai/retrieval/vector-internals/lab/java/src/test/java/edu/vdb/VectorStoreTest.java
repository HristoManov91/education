package edu.vdb;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static edu.vdb.VectorStore.Metric.*;

class VectorStoreTest {
    @Test void fourMetricsAndZeroNorm() {
        var s=new VectorStore(2); float[] a={3,0},b={3,4};
        assertEquals(4,s.cost(a,b,L1),1e-12);
        assertEquals(4,s.cost(a,b,L2),1e-12);
        assertEquals(-9,s.cost(a,b,NEGATIVE_DOT),1e-12);
        assertEquals(.4,s.cost(a,b,COSINE_DISTANCE),1e-12);
        assertEquals(0,s.cost(a,new float[]{6,0},COSINE_DISTANCE),1e-12);
        assertEquals(2,s.cost(a,new float[]{-3,0},COSINE_DISTANCE),1e-12);
        assertThrows(IllegalArgumentException.class,()->s.cost(a,new float[]{0,0},COSINE_DISTANCE));
        assertEquals(3,s.cost(a,new float[]{0,0},L2),1e-12);
    }
    @Test void stableIdentityAndDefensiveCopies() {
        var s=new VectorStore(1);float[] v={5};s.insert("a",v);s.insert("b",v);
        v[0]=100;s.select("a").orElseThrow()[0]=200;
        assertEquals(5,s.select("a").orElseThrow()[0]);
        assertEquals(List.of("a","b"),ids(s.topK(new float[]{5},2,L2)));
        assertThrows(IllegalArgumentException.class,()->s.insert("a",v));
        s.update("a",new float[]{9});
        assertEquals(List.of("b"),ids(s.topK(new float[]{5},1,L2)));
        assertTrue(s.delete("b"));assertFalse(s.delete("b"));assertTrue(s.select("b").isEmpty());
        assertThrows(IllegalArgumentException.class,()->s.update("b",v));
    }
    @Test void grayscaleAndIndependentFullSortParity() {
        var s=new VectorStore(1);
        for(int i=9;i>=0;i--)s.insert(""+i,new float[]{i});
        assertEquals(List.of("5","4","6"),ids(s.topK(new float[]{5},3,L2)));
        for(int q=0;q<10;q++){
            final int query=q;
            var expected=java.util.stream.IntStream.range(0,10).boxed()
                .sorted(Comparator.comparingInt((Integer i)->Math.abs(i-query)).thenComparingInt(i->i))
                .limit(4).map(String::valueOf).toList();
            assertEquals(expected,ids(s.topK(new float[]{q},4,L1)));
        }
        assertEquals(10,s.topK(new float[]{5},100,L2).size());
    }
    @Test void rgbDirectionAndSimdActualCanonicalKernel() {
        var rgb=new VectorStore(3);
        assertEquals(0,rgb.cost(new float[]{10,20,30},new float[]{20,40,60},COSINE_DISTANCE),1e-12);
        assertThrows(IllegalArgumentException.class,()->rgb.cost(new float[]{0,0,0},new float[]{1,2,3},COSINE_DISTANCE));
        int d=131;var s=new VectorStore(d);float[] q=new float[d];
        Arrays.fill(q,1f);
        for(int n=0;n<10;n++){float[] v=q.clone();v[0]=1+4*n;v[d-1]=1-2*n;s.insert("id"+n,v);}
        var scalar=s.topK(q,10,COSINE_DISTANCE);var simd=s.topKSimdCosine(q,10);
        assertEquals(ids(scalar),ids(simd));
        for(int i=0;i<10;i++)assertEquals(scalar.get(i).cost(),simd.get(i).cost(),2e-6);
    }
    @Test void invalidInputsFailAndEmptyStoreIsEmpty() {
        var s=new VectorStore(2);
        assertThrows(IllegalArgumentException.class,()->s.insert("a",new float[]{1}));
        assertThrows(IllegalArgumentException.class,()->s.insert("a",new float[]{Float.NaN,1}));
        assertThrows(IllegalArgumentException.class,()->s.insert("a",new float[]{Float.POSITIVE_INFINITY,1}));
        assertThrows(IllegalArgumentException.class,()->s.topK(new float[]{1,2},0,L2));
        assertTrue(s.topK(new float[]{1,2},2,L2).isEmpty());
        s.insert("zero",new float[]{0,0});
        assertThrows(IllegalArgumentException.class,()->s.topK(new float[]{1,2},1,COSINE_DISTANCE));
        assertThrows(IllegalArgumentException.class,()->s.topKSimdCosine(new float[]{1,2},1));
    }
    static List<String> ids(List<VectorStore.Hit> hits){return hits.stream().map(VectorStore.Hit::id).toList();}
}
