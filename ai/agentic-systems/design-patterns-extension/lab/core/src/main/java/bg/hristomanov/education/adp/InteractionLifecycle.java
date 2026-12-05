package bg.hristomanov.education.adp;

import java.util.*;

/** Local checkpoint policy only; transport, persistence and authentication are external. */
public final class InteractionLifecycle {
    public enum Remote { IN_PROGRESS, REQUIRES_ACTION, COMPLETED, FAILED, CANCELLED, EXPIRED, UNKNOWN }
    public enum State { RUNNING, WAITING_ACTION, CANCEL_REQUESTED, COMPLETE, FAILED, CANCELLED, EXPIRED, UNRESOLVED }
    public record Checkpoint(String owner,String task,String interaction,long revision,int polls,int maxPolls,State state,boolean published,String report) {
        public Checkpoint {
            if(owner==null||owner.isBlank()||task==null||task.isBlank()||interaction==null||interaction.isBlank()
                    ||revision<1||polls<0||maxPolls<1||maxPolls>1000||polls>maxPolls||state==null
                    ||(state==State.COMPLETE)!=(report!=null)||published&&state!=State.COMPLETE)
                throw new IllegalArgumentException("Invalid checkpoint");
        }
    }
    public record Snapshot(String interaction,Remote status,String report){}
    private Checkpoint c;
    public InteractionLifecycle(Checkpoint checkpoint){c=Objects.requireNonNull(checkpoint);}
    public static Checkpoint started(String owner,String task,String remoteId,int maxPolls){
        return new Checkpoint(owner,task,remoteId,1,0,maxPolls,State.RUNNING,false,null);
    }
    private void authorize(String owner,long revision){
        if(!c.owner().equals(owner))throw new SecurityException("Task unavailable");
        if(c.revision()!=revision)throw new IllegalStateException("Stale revision");
    }
    public synchronized Checkpoint checkpoint(String owner){
        if(!c.owner().equals(owner))throw new SecurityException("Task unavailable");return c;
    }
    private boolean active(){return Set.of(State.RUNNING,State.WAITING_ACTION,State.CANCEL_REQUESTED).contains(c.state());}
    private Checkpoint update(State state,int polls,boolean published,String report){
        c=new Checkpoint(c.owner(),c.task(),c.interaction(),c.revision()+1,polls,c.maxPolls(),state,published,report);return c;
    }
    public synchronized Checkpoint requestCancel(String owner,long revision){
        authorize(owner,revision);
        if(c.state()==State.CANCEL_REQUESTED)return c;
        if(!active())throw new IllegalStateException("Not active");
        return update(State.CANCEL_REQUESTED,c.polls(),false,null);
    }
    public synchronized Checkpoint observe(String owner,long revision,Snapshot remote){
        authorize(owner,revision);
        if(!active())throw new IllegalStateException("Terminal or unresolved");
        if(remote==null||!c.interaction().equals(remote.interaction()))throw new SecurityException("Mismatched interaction");
        int polls=c.polls()+1;
        if(remote.status()==null)return update(State.UNRESOLVED,polls,false,null);
        boolean cancelling=c.state()==State.CANCEL_REQUESTED;
        State next=switch(remote.status()){
            case IN_PROGRESS -> cancelling?State.CANCEL_REQUESTED:State.RUNNING;
            case REQUIRES_ACTION -> cancelling?State.CANCEL_REQUESTED:State.WAITING_ACTION;
            case COMPLETED -> cancelling||remote.report()==null||remote.report().isBlank()?State.UNRESOLVED:State.COMPLETE;
            case FAILED -> State.FAILED;
            case CANCELLED -> State.CANCELLED;
            case EXPIRED -> State.EXPIRED;
            case UNKNOWN -> State.UNRESOLVED;
        };
        if(polls>=c.maxPolls()&&Set.of(State.RUNNING,State.WAITING_ACTION,State.CANCEL_REQUESTED).contains(next))next=State.UNRESOLVED;
        return update(next,polls,false,next==State.COMPLETE?remote.report():null);
    }
    /** Local publication claim only; not an external effect or exactly-once delivery. */
    public synchronized Optional<String> claimPublication(String owner,long revision){
        authorize(owner,revision);
        if(c.state()!=State.COMPLETE||c.published())return Optional.empty();
        String report=c.report();update(State.COMPLETE,c.polls(),true,report);return Optional.of(report);
    }
}
