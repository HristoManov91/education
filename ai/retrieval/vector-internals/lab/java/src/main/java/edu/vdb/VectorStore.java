package edu.vdb;

import bg.hristomanov.education.vector.VectorDotProducts;
import java.util.*;

/** Sequential educational exact store. All ranking costs smaller-is-better. */
public final class VectorStore {
    public enum Metric { L1, L2, NEGATIVE_DOT, COSINE_DISTANCE }
    public record Hit(String id, double cost) {}
    private static final Comparator<Hit> ORDER = Comparator.comparingDouble(Hit::cost).thenComparing(Hit::id);
    private final int dimensions;
    private final Map<String,float[]> rows = new HashMap<>();

    public VectorStore(int dimensions) {
        if (dimensions <= 0) throw new IllegalArgumentException("dimensions");
        this.dimensions = dimensions;
    }
    private static void id(String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("ID");
    }
    private void valid(float[] a) {
        if (a == null || a.length != dimensions) throw new IllegalArgumentException("dimension");
        for (float v : a) if (!Float.isFinite(v)) throw new IllegalArgumentException("nonfinite");
    }
    public void insert(String id, float[] vector) {
        id(id); valid(vector);
        if (rows.putIfAbsent(id, vector.clone()) != null) throw new IllegalArgumentException("duplicate ID");
    }
    public void update(String id, float[] vector) {
        id(id); valid(vector);
        if (rows.replace(id,vector.clone()) == null) throw new IllegalArgumentException("missing ID");
    }
    public boolean delete(String id) { id(id); return rows.remove(id) != null; }
    public Optional<float[]> select(String id) {
        id(id); return Optional.ofNullable(rows.get(id)).map(float[]::clone);
    }
    public int size() { return rows.size(); }
    private static double norm(float[] a) {
        double sum=0;
        for(float x:a) sum+=(double)x*x;
        double result=Math.sqrt(sum);
        if(result==0) throw new IllegalArgumentException("zero norm");
        return result;
    }
    private static float[] unit(float[] a) {
        double norm=norm(a); float[] u=new float[a.length];
        for(int i=0;i<a.length;i++) u[i]=(float)(a[i]/norm);
        return u;
    }
    private static double cosineCost(double sim) { return 1-Math.max(-1,Math.min(1,sim)); }
    public double cost(float[] a,float[] b,Metric metric) {
        valid(a); valid(b); Objects.requireNonNull(metric);
        double dot=0,l1=0,l2=0;
        for(int i=0;i<dimensions;i++){
            double d=(double)a[i]-b[i]; l1+=Math.abs(d); l2+=d*d; dot+=(double)a[i]*b[i];
        }
        return switch(metric){
            case L1 -> l1;
            case L2 -> Math.sqrt(l2);
            case NEGATIVE_DOT -> dot==0?0:-dot;
            case COSINE_DISTANCE -> cosineCost(dot/(norm(a)*norm(b)));
        };
    }
    public List<Hit> topK(float[] query,int k,Metric metric) {
        valid(query); Objects.requireNonNull(metric);
        if(metric==Metric.COSINE_DISTANCE) norm(query);
        return selectTop(k,(row)->cost(query,row,metric));
    }
    public List<Hit> topKSimdCosine(float[] query,int k) {
        valid(query); float[] q=unit(query);
        return selectTop(k,row->cosineCost(VectorDotProducts.multiplyAdd(q,unit(row))));
    }
    private List<Hit> selectTop(int k,java.util.function.ToDoubleFunction<float[]> scorer) {
        if(k<=0) throw new IllegalArgumentException("positive k");
        var heap=new PriorityQueue<Hit>(Math.max(1,Math.min(k,rows.size())),ORDER.reversed());
        for(var e:rows.entrySet()){
            var hit=new Hit(e.getKey(),scorer.applyAsDouble(e.getValue()));
            if(heap.size()<k) heap.add(hit);
            else if(ORDER.compare(hit,heap.peek())<0){heap.poll();heap.add(hit);}
        }
        return heap.stream().sorted(ORDER).toList();
    }
}
