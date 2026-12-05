package bg.hristomanov.education.aig;

import java.util.*;

/** In-memory lease policy, not a sandbox/snapshot engine. Trusted cleanup is external. */
public final class ActorPool {
    public record Actor(String tenant,String id){
        public Actor {if(tenant==null||tenant.isBlank()||id==null||id.isBlank())throw new IllegalArgumentException("Invalid actor");}
    }
    public record Lease(String worker,Actor actor,long epoch,int restoredCounter){}
    public enum State { IDLE, LEASED, QUARANTINED }
    private static final class Worker {
        long epoch;State state=State.IDLE;Lease lease;
    }
    private final Map<String,Worker> workers=new LinkedHashMap<>();
    private final Map<Actor,Integer> snapshots=new HashMap<>();
    private final Deque<Actor> queue=new ArrayDeque<>();
    private final int maxQueued;
    public ActorPool(List<String> ids,int maxQueued){
        if(ids.isEmpty()||maxQueued<1)throw new IllegalArgumentException("Invalid capacity");
        for(String id:ids)if(id==null||id.isBlank()||workers.putIfAbsent(id,new Worker())!=null)
            throw new IllegalArgumentException("Duplicate worker");
        this.maxQueued=maxQueued;
    }
    public synchronized void enqueue(Actor actor){
        Objects.requireNonNull(actor);
        if(queue.contains(actor)||workers.values().stream().anyMatch(w->w.lease!=null&&w.lease.actor().equals(actor)))
            throw new IllegalStateException("Actor already scheduled");
        if(queue.size()>=maxQueued)throw new IllegalStateException("Queue full");
        queue.addLast(actor);
    }
    public synchronized Optional<Lease> claim(){
        if(queue.isEmpty())return Optional.empty();
        for(var e:workers.entrySet())if(e.getValue().state==State.IDLE){
            var w=e.getValue();var actor=queue.removeFirst();
            w.lease=new Lease(e.getKey(),actor,++w.epoch,snapshots.getOrDefault(actor,0));w.state=State.LEASED;
            return Optional.of(w.lease);
        }
        return Optional.empty();
    }
    private Worker current(Actor actor,Lease lease,State required){
        if(lease==null||!Objects.equals(actor,lease.actor()))throw new SecurityException("Stale lease");
        var w=workers.get(lease.worker());
        if(w==null||w.state!=required||!lease.equals(w.lease))throw new SecurityException("Stale lease");
        return w;
    }
    /** Atomic local checkpoint and release; real persistent snapshot must commit before releasing. */
    public synchronized void suspend(Actor actor,Lease lease,int counter){
        var w=current(actor,lease,State.LEASED);
        if(counter<lease.restoredCounter())throw new IllegalArgumentException("Invalid counter");
        snapshots.put(actor,counter);w.lease=null;w.state=State.IDLE;
    }
    public synchronized void lost(Actor actor,Lease lease){current(actor,lease,State.LEASED).state=State.QUARANTINED;}
    /** Call only from trusted runtime after confirmed cleanup; timeout is not proof. */
    public synchronized void confirmedCleanup(Lease lease){
        var w=current(lease.actor(),lease,State.QUARANTINED);
        w.lease=null;w.state=State.IDLE;
    }
    public synchronized State state(String worker){return workers.get(worker).state;}
    public synchronized int queued(){return queue.size();}
}
