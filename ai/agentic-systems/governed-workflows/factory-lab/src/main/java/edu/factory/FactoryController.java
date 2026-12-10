package edu.factory;

import java.sql.SQLException;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static edu.factory.Readiness.*;
import static edu.factory.PolicyClient.*;

/** Host composition root: management decisions before queue claims and scoped read-only runtime.
 * All inputs named trusted snapshots/reviews/actors/observations are supplied by fixture host,
 * not by a model. No real Git, execution sender or credentials. OPA calls occur outside JDBC tx.
 */
public final class FactoryController {
    private final SpecQueue queue;
    private final PolicyClient policy;
    public record RuntimeGrant(UUID token){}
    private record BoundRuntime(Actor actor,SpecQueue.Lease lease,String runId){}
    private final Map<UUID,BoundRuntime> grants=new ConcurrentHashMap<>();
    public FactoryController(SpecQueue queue,PolicyClient policy){this.queue=queue;this.policy=policy;}

    public void submit(List<Spec> proposed,Facts facts,String actualConfig,Map<String,Review> reviews,Actor actor)throws SQLException{
        List<Approved> plan=approvePlan(proposed,facts,actualConfig,reviews);
        for(Approved a:plan){
            need(actor.id().equals(a.reviewer()),"REVIEW_ACTOR");
            policy.require(input("spec.approve",actor,a.project(),a.item(),a.specDigest(),a.configDigest(),
                a.risk(),a.creator(),true,true,false,"",false,false,false));
        }
        // All policy calls completed before the database transaction.
        queue.enqueue(plan);
    }
    public Optional<SpecQueue.Lease> dispatch(Actor actor,Integration.Current current,Instant now,Duration ttl)throws SQLException{
        var next=queue.peek(current.project());
        if(next.isEmpty())return Optional.empty();
        var c=next.get();
        if(!current.matches(c))throw new Held("CURRENT_DRIFT");
        policy.require(input("queue.dispatch",actor,c.project(),c.item(),c.spec(),c.config(),c.risk(),
            c.creator(),true,true,false,"",false,false,false));
        // Rechecks the exact candidate under project lock; the policy result is not transferable.
        return queue.claim(c,current.specs().get(c.item()),current.config(),now,ttl);
    }

    // Trusted management-only issuance, not an external agent endpoint.
    RuntimeGrant bindRuntime(Actor runtime,SpecQueue.Lease lease,String runId)throws SQLException{
        need("runtime".equals(runtime.role())&&runtime.permitted(lease.project())&&queue.running(lease,runId),"RUN_SCOPE");
        UUID token=UUID.randomUUID();
        grants.put(token,new BoundRuntime(runtime,lease,runId));
        return new RuntimeGrant(token);
    }
    void revokeRuntime(RuntimeGrant grant){grants.remove(grant.token());}

    /** Scoped inert spec read. The fixture models trusted runtime grant issuance; this
     * is not a network token, authentication system or sandbox. Recheck after the PDP call.
     */
    public String readSpec(Actor runtime,RuntimeGrant grant,Integration.Current current,Spec spec)throws SQLException{
        var bound=grant==null||grant.token()==null?null:grants.get(grant.token());
        need(bound!=null&&bound.actor().equals(runtime),"RUN_SCOPE");
        var lease=bound.lease();String runId=bound.runId();
        need(current.matches(lease)&&spec.id().equals(lease.item())&&spec.digest().equals(lease.spec())
            &&queue.running(lease,runId),"RUN_SCOPE");
        // Current risk is retrieved from the queue, not supplied by the runtime.
        var risk=queue.riskFor(lease,runId).orElseThrow(()->new Held("RUN_SCOPE"));
        policy.require(input("tool.read",runtime,lease.project(),lease.item(),lease.spec(),lease.config(),
            risk,spec.creator(),true,true,true,"read-reviewed-spec",false,false,false));
        need(bound.equals(grants.get(grant.token()))&&queue.running(lease,runId),"RUN_SCOPE");
        return spec.body();
    }

    public Integration.Eligibility eligible(Actor reviewer,Integration.Current current,String item,
                                            Integration.Evidence evidence,Integration.OptIn flags)throws SQLException{
        var waiting=queue.awaiting(current.project(),item).orElse(null);
        if(flags==null||!Integration.exact(waiting,current,reviewer,evidence)
            ||!queue.current(waiting.lease()))return Integration.Eligibility.HELD;
        var l=waiting.lease();
        var d=policy.decide(input("integration.eligible",reviewer,l.project(),l.item(),l.spec(),l.config(),
            waiting.risk(),waiting.creator(),true,true,false,"",flags.project(),flags.task(),true));
        return d==Decision.ALLOW&&queue.current(l)&&queue.awaiting(l.project(),l.item()).filter(waiting::equals).isPresent()
            ?Integration.Eligibility.ELIGIBLE:Integration.Eligibility.HELD;
    }

    /** Record independently observed exact-head human integration only. Opt-in flags are
     * for eligibility, not permission to change Git. Manual medium-risk review may integrate.
     */
    public boolean observeIntegrated(Actor reviewer,Integration.Current prior,String item,
                                     Integration.Evidence evidence,Integration.Receipt receipt)throws SQLException{
        var waiting=queue.awaiting(prior.project(),item).orElse(null);
        if(!Integration.exact(waiting,prior,reviewer,evidence)||!Integration.matches(waiting,receipt))return false;
        var l=waiting.lease();
        policy.require(input("integration.record",reviewer,l.project(),l.item(),l.spec(),l.config(),
            waiting.risk(),waiting.creator(),true,true,false,"",false,false,true));
        return queue.integrated(waiting,receipt);
    }
}
