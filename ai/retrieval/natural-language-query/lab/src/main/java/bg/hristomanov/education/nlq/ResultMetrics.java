package bg.hristomanov.education.nlq;

import java.util.*;
public record ResultMetrics(boolean exact,double precision,double recall,int forbidden){
    public static ResultMetrics measure(List<Long> expected,List<Long> observed,Set<Long> allowed){
        Set<Long> e=new HashSet<>(expected),o=new HashSet<>(observed);
        if(e.size()!=expected.size()||o.size()!=observed.size())throw new IllegalArgumentException("Duplicate IDs");
        long common=o.stream().filter(e::contains).count();
        double precision=o.isEmpty()?(e.isEmpty()?1:0):(double)common/o.size();
        double recall=e.isEmpty()?(o.isEmpty()?1:0):(double)common/e.size();
        return new ResultMetrics(expected.equals(observed),precision,recall,(int)o.stream().filter(x->!allowed.contains(x)).count());
    }
}
