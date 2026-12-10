package edu.factory;

import java.time.*;
import java.util.*;
import static edu.factory.Readiness.*;

final class Fixtures {
    private Fixtures(){}
    static final Instant NOW=Instant.parse("2026-12-10T09:00:00Z");
    static final Duration TTL=Duration.ofSeconds(30);
    static final String BASE="1".repeat(40),HEAD="2".repeat(40),NEW_BASE="3".repeat(40),OTHER_HEAD="4".repeat(40);
    static final Map<String,String> TEAM=Map.of("agents","reviewed roles v1","skills","reviewed skills v1",
        "guardrails","read-only fixture v1","workflow","reviewed order v1");
    static final String CONFIG=teamDigest(TEAM);
    static final String NEW_CONFIG=teamDigest(Map.of("agents","reviewed roles v2","skills",TEAM.get("skills"),
        "guardrails",TEAM.get("guardrails"),"workflow",TEAM.get("workflow")));
    static Spec spec(String id,String... dependencies){
        return new Spec(id,"author-a","Reviewed behavior for "+id,Map.of("customer-meaning","Explicit synthetic answer"),
            List.of(),Set.of("employee-directory"),List.of("AC-1","AC-2"),List.of(dependencies));
    }
    static PolicyClient.Actor reviewer(String project){return new PolicyClient.Actor("reviewer-a","approver",Set.of(project));}
    static PolicyClient.Actor operator(String project){return new PolicyClient.Actor("operator-a","operator",Set.of(project));}
    static PolicyClient.Actor runtime(String project){return new PolicyClient.Actor("runtime-a","runtime",Set.of(project));}
    static PolicyClient livePolicy(){
        if(!"true".equals(System.getenv("FACTORY_LAB_ENABLED")))
            throw new IllegalStateException("Start only disposable factory fixtures and opt in with FACTORY_LAB_ENABLED=true");
        return new PolicyClient(Integer.parseInt(System.getenv().getOrDefault("FACTORY_OPA_PORT","18181")),Duration.ofSeconds(3));
    }
    record Plan(List<Spec> specs,Facts facts,Map<String,Review> reviews){
        List<Approved> approved(){return approvePlan(specs,facts,CONFIG,reviews);}
        Integration.Current current(){return current(BASE);}
        Integration.Current current(String base){
            return new Integration.Current(facts.project(),base,CONFIG,facts.integrated());
        }
        Spec find(String id){return specs.stream().filter(s->s.id().equals(id)).findFirst().orElseThrow();}
    }
    /** Test-only independent review of the fixed baseline. Mutant tests retain this
     * expected snapshot instead of regenerating its hashes from modified proposals.
     */
    static Plan reviewed(String project,Risk risk,Spec... specs){
        Map<String,String> integrated=new LinkedHashMap<>();
        Map<String,Required> required=new LinkedHashMap<>();
        Map<String,Review> reviews=new LinkedHashMap<>();
        for(Spec s:specs){
            integrated.put(s.id(),s.digest());
            required.put(s.id(),new Required(Set.of("customer-meaning"),Set.of("employee-directory"),risk));
            reviews.put(s.id(),new Review(project,s.digest(),CONFIG,BASE,"reviewer-a"));
        }
        return new Plan(List.of(specs),new Facts(project,BASE,CONFIG,integrated,required,Set.of("reviewer-a")),Map.copyOf(reviews));
    }
    static Integration.Evidence evidence(SpecQueue.Lease lease,String head){
        return new Integration.Evidence(lease.project(),lease.item(),lease.epoch(),lease.base(),head,lease.spec(),lease.config(),
            "implementer-a","reviewer-a",
            List.of(new Integration.Check("compile",head,"SUCCESS"),new Integration.Check("contracts",head,"SUCCESS"),
                new Integration.Check("security",head,"SUCCESS")),true,false);
    }
    static Integration.Receipt observed(SpecQueue.Lease lease,String head){
        return new Integration.Receipt(lease.project(),lease.item(),lease.epoch(),lease.base(),head,NEW_BASE,"observed-merge-1");
    }
}
