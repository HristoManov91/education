package bg.hristomanov.education.adp;

import java.util.*;
import java.util.function.*;

/** Synthetic fixed quote units, not provider token billing. Read-only generators. */
public final class BestOfN {
    public record Candidate(String id,int priceCents,int stock,String summary) {}
    public record Result(Optional<Candidate> selected,long charged,int generated,int judged,int fallbackCalls) {}
    public interface Judge { String choose(List<Candidate> ordered); }
    private static boolean valid(Candidate c,String expectedId){
        return c!=null&&expectedId.equals(c.id())&&c.priceCents()==14900&&c.stock()==3
                &&c.summary()!=null&&!c.summary().isBlank()&&c.summary().length()<=1000;
    }
    public static Result select(int n,long budget,long small,long judgeCost,long fallbackCost,
                                IntFunction<Candidate> generator,Judge judge,Supplier<Candidate> fallback){
        if(n<1||n>10||budget<0||small<=0||judgeCost<=0||fallbackCost<=0)throw new IllegalArgumentException("Invalid quote");
        long reserve=Math.addExact(Math.multiplyExact(n,small),Math.multiplyExact(2,judgeCost));
        long charged=0;int generated=0,judged=0,fb=0;Candidate chosen=null;
        if(reserve<=budget){
            var good=new ArrayList<Candidate>();
            for(int i=0;i<n;i++){
                charged+=small;generated++;
                try{var c=generator.apply(i);if(valid(c,"s"+i))good.add(c);}catch(RuntimeException invalid){}
            }
            if(!good.isEmpty()){
                var forward=List.copyOf(good);var reverse=forward.reversed();
                try{
                    charged+=judgeCost;judged++;String first=judge.choose(forward);
                    charged+=judgeCost;judged++;String second=judge.choose(reverse);
                    if(first!=null&&first.equals(second))chosen=forward.stream().filter(c->first.equals(c.id())).findFirst().orElse(null);
                }catch(RuntimeException invalid){}
            }
        }
        if(chosen==null&&fallbackCost<=budget-charged){
            charged+=fallbackCost;fb++;
            try{var c=fallback.get();if(valid(c,"fallback"))chosen=c;}catch(RuntimeException invalid){}
        }
        return new Result(Optional.ofNullable(chosen),charged,generated,judged,fb);
    }
}
