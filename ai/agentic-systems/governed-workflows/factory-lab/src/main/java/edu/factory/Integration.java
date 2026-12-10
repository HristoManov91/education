package edu.factory;

import java.util.*;

import static edu.factory.Readiness.*;

/** Independent exact-candidate review. Returns eligibility, never calls a Git provider. */
public final class Integration {
    private Integration(){}
    public static final Set<String> REQUIRED_CHECKS=Set.of("compile","contracts","security");
    public enum Eligibility { HELD, ELIGIBLE }
    /** Trusted live repository snapshot in this synthetic fixture. */
    public record Current(String project,String base,String config,Map<String,String> specs) {
        public Current {
            specs=Map.copyOf(specs);
            need(id(project)&&sha1(base)&&digest(config)
                &&specs.entrySet().stream().allMatch(e->id(e.getKey())&&digest(e.getValue())),"CURRENT_SNAPSHOT");
        }
        boolean matches(SpecQueue.Candidate c){
            return project.equals(c.project())&&base.equals(c.base())&&config.equals(c.config())
                &&c.spec().equals(specs.get(c.item()));
        }
        boolean matches(SpecQueue.Lease l){
            return project.equals(l.project())&&base.equals(l.base())&&config.equals(l.config())
                &&l.spec().equals(specs.get(l.item()));
        }
    }
    public record Check(String name,String head,String status){}
    public record Evidence(String project,String item,long epoch,String reviewedBase,String reviewedHead,
                           String specDigest,String configDigest,String implementer,String reviewer,
                           List<Check> checks,boolean mergeable,boolean unresolvedBlockers) {
        public Evidence {checks=List.copyOf(checks);}
    }
    public record OptIn(boolean project,boolean task) {}
    /** Trusted separately observed integration, not a request to merge or a fabricated effect from a model.
     * newBase may be a merge commit rather than the reviewed candidate head.
     */
    public record Receipt(String project,String item,long epoch,String oldBase,String mergedHead,
                          String newBase,String observationId){}

    static boolean exact(SpecQueue.Awaiting waiting,Current current,PolicyClient.Actor actor,Evidence evidence) {
        if(waiting==null||current==null||actor==null||evidence==null)return false;
        var lease=waiting.lease();
        if(!current.matches(lease)||!"approver".equals(actor.role())||!actor.permitted(lease.project())
            ||actor.id().equals(waiting.creator())||!id(evidence.implementer())||actor.id().equals(evidence.implementer())
            ||!actor.id().equals(evidence.reviewer())||!lease.project().equals(evidence.project())
            ||!lease.item().equals(evidence.item())||lease.epoch()!=evidence.epoch()
            ||!lease.base().equals(evidence.reviewedBase())||!waiting.head().equals(evidence.reviewedHead())
            ||!lease.spec().equals(evidence.specDigest())||!lease.config().equals(evidence.configDigest())
            ||!evidence.mergeable()||evidence.unresolvedBlockers())return false;
        Set<String> seen=new HashSet<>();
        for(Check check:evidence.checks()){
            if(check==null||!REQUIRED_CHECKS.contains(check.name())||!seen.add(check.name())
                ||!waiting.head().equals(check.head())||!"SUCCESS".equals(check.status()))return false;
        }
        return seen.equals(REQUIRED_CHECKS);
    }
    static boolean matches(SpecQueue.Awaiting waiting,Receipt receipt){
        if(receipt==null)return false;
        var lease=waiting.lease();
        return lease.project().equals(receipt.project())&&lease.item().equals(receipt.item())
            &&lease.epoch()==receipt.epoch()&&lease.base().equals(receipt.oldBase())
            &&waiting.head().equals(receipt.mergedHead())&&sha1(receipt.newBase())
            &&!lease.base().equals(receipt.newBase())&&id(receipt.observationId());
    }
}
