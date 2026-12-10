package edu.debug.fixture;

import edu.debug.lib.CatalogLibrary;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Fixed synthetic debuggee. No data, network, secrets or external effects. */
public final class Target {
    record Offer(String name, BigDecimal price, boolean inStock) {}
    private static final List<String> OFFERS=List.of("keyboard,25.0,true", "keyboard,25.00,true",
        "headphones,50.00,true", "monitor,80.00,false", "mouse,0.00,true");
    static Offer parseOffer(String row, boolean normalize) {
        String[] parts=row.split(",");
        String name=parts[0];
        BigDecimal price=new BigDecimal(parts[1]);
        if(normalize) price=price.setScale(2,RoundingMode.UNNECESSARY);
        return new Offer(name,price,Boolean.parseBoolean(parts[2])); // BP_PRICE
    }
    static void stream(boolean normalize) {
        var result=OFFERS.stream().map(row->parseOffer(row,normalize)).filter(Offer::inStock)
            .filter(o->o.price().signum()>0).distinct().map(Offer::name).toList();
        System.out.println("RESULT stream="+String.join(",",result));
    }
    public interface Quoter { int quote(int units); }
    static int direct(){return CatalogLibrary.quote(2);}
    static int reflective() throws Exception {
        return (int)CatalogLibrary.class.getMethod("quote",int.class).invoke(null,3);
    }
    static int viaProxy(){
        Quoter p=(Quoter)Proxy.newProxyInstance(Quoter.class.getClassLoader(),new Class<?>[]{Quoter.class},
            (proxy,method,args)->CatalogLibrary.quote((int)args[0]));
        return p.quote(4);
    }
    static void calls() throws Exception {
        System.out.println("RESULT calls="+direct()+","+reflective()+","+viaProxy());
    }
    static void output(int id){System.out.println("OUT "+id);}
    static void step3(int id){output(id);}
    static void step4(int id,CountDownLatch entered,CountDownLatch otherDone) throws Exception {
        entered.countDown();
        if(!otherDone.await(5,TimeUnit.SECONDS)) throw new IllegalStateException("fixture timeout");
        output(id);
    }
    interface Job {void run() throws Exception;}
    static Thread worker(String name,AtomicReference<Throwable> error,Job job){
        return Thread.ofPlatform().name(name).unstarted(()->{try{job.run();}catch(Throwable e){error.compareAndSet(null,e);}});
    }
    static void join(AtomicReference<Throwable> error,Thread... threads) throws Exception {
        for(Thread t:threads){t.join(6000);if(t.isAlive())throw new IllegalStateException("fixture timeout");}
        if(error.get()!=null)throw new IllegalStateException("fixture failed",error.get());
    }
    static void dependent() throws Exception {
        step3(10);
        var entered=new CountDownLatch(1);var otherDone=new CountDownLatch(1);
        var error=new AtomicReference<Throwable>();
        var first=worker("path-a",error,()->{step4(40,entered,otherDone);step3(50);});
        var second=worker("path-b",error,()->{
            if(!entered.await(5,TimeUnit.SECONDS))throw new IllegalStateException("fixture timeout");
            try{step3(30);}finally{otherDone.countDown();}
        });
        first.start();second.start();join(error,first,second);
        System.out.println("RESULT dependent=complete");
    }
    static void checkThenAdd(List<String> values,CyclicBarrier barrier) throws Exception {
        boolean missing=!values.contains("item");
        barrier.await(5,TimeUnit.SECONDS); // BP_RACE
        if(missing)values.add("item");
    }
    static void atomicAdd(Set<String> values,CyclicBarrier barrier) throws Exception {
        barrier.await(5,TimeUnit.SECONDS);
        values.add("item");
    }
    static void race(boolean fixed) throws Exception {
        var barrier=new CyclicBarrier(2);var error=new AtomicReference<Throwable>();
        List<String> broken=Collections.synchronizedList(new ArrayList<>());
        Set<String> correct=ConcurrentHashMap.newKeySet();
        Job job=fixed?()->atomicAdd(correct,barrier):()->checkThenAdd(broken,barrier);
        var first=worker("race-a",error,job);var second=worker("race-b",error,job);
        first.start();second.start();join(error,first,second);
        System.out.println("RESULT race="+(fixed?correct.size():broken.size()));
    }
    static int stepExample(){
        int value=2;
        value+=3; // BP_STEP
        return value;
    }
    static void stall() throws Exception {
        System.out.println("STALL_READY");
        new CountDownLatch(1).await();
    }
    static void finish(){System.out.println("DONE");}
    public static void main(String[] args) throws Exception {
        switch(args[0]){
            case "stream-bug"->stream(false);
            case "stream-fixed"->stream(true);
            case "calls","logpoints"->calls();
            case "dependent"->dependent();
            case "race-bug"->race(false);
            case "race-fixed"->race(true);
            case "step"->System.out.println("RESULT step="+stepExample());
            case "stall","budget","policy"->stall();
            default->throw new IllegalArgumentException("unknown fixture");
        }
        finish();
    }
}
