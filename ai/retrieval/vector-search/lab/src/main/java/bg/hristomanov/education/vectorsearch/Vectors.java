package bg.hristomanov.education.vectorsearch;

import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

public final class Vectors {
    private Vectors(){}
    public static float[] checked(float[] values){
        if(values==null||values.length!=3)throw new IllegalArgumentException("Expected 3 dimensions");
        float[] copy=values.clone();double norm=0;
        for(float x:copy){if(!Float.isFinite(x))throw new IllegalArgumentException("Nonfinite vector");norm+=(double)x*x;}
        if(norm==0)throw new IllegalArgumentException("Zero cosine vector");
        return copy;
    }
    public static double cosine(float[] a,float[] b){
        a=checked(a);b=checked(b);double dot=0,aa=0,bb=0;
        for(int i=0;i<3;i++){dot+=(double)a[i]*b[i];aa+=(double)a[i]*a[i];bb+=(double)b[i]*b[i];}
        return 1-Math.max(-1,Math.min(1,dot/Math.sqrt(aa*bb)));
    }
    public static double l2(float[] a,float[] b){
        a=checked(a);b=checked(b);double sum=0;
        for(int i=0;i<3;i++){double d=(double)a[i]-b[i];sum+=d*d;}
        return Math.sqrt(sum);
    }
    public static double negativeInner(float[] a,float[] b){
        a=checked(a);b=checked(b);double sum=0;for(int i=0;i<3;i++)sum+=(double)a[i]*b[i];return -sum;
    }
    public static String literal(float[] input){
        var a=checked(input);return "["+a[0]+","+a[1]+","+a[2]+"]";
    }
    /** Length prefixes avoid ambiguous concatenation; field ordering/version is fixed. */
    public static String hash(String... fields){
        try{
            var digest=MessageDigest.getInstance("SHA-256");
            for(String field:fields){
                byte[] bytes=Objects.requireNonNull(field).getBytes(StandardCharsets.UTF_8);
                digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        }catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public record Metrics(int exactCount,int returned,int overlap,OptionalDouble recall,OptionalDouble precision){}
    public static Metrics metrics(List<Long> expected,List<Long> returned){
        var e=new HashSet<>(expected);var r=new HashSet<>(returned);
        if(e.size()!=expected.size()||r.size()!=returned.size()||e.contains(null)||r.contains(null))
            throw new IllegalArgumentException("Invalid IDs");
        int overlap=(int)r.stream().filter(e::contains).count();
        return new Metrics(e.size(),r.size(),overlap,e.isEmpty()?OptionalDouble.empty():OptionalDouble.of((double)overlap/e.size()),
                r.isEmpty()?OptionalDouble.empty():OptionalDouble.of((double)overlap/r.size()));
    }
}
