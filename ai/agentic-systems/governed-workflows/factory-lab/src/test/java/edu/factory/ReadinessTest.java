package edu.factory;

import org.junit.jupiter.api.Test;
import java.util.*;
import static edu.factory.Fixtures.*;
import static edu.factory.Readiness.*;
import static org.junit.jupiter.api.Assertions.*;

class ReadinessTest {
    private static void held(String reason,org.junit.jupiter.api.function.Executable action){
        assertEquals(reason,assertThrows(Held.class,action).getMessage());
    }
    @Test void exactReviewedPlanBindsProjectConfigurationAndSpecDigests(){
        var a=spec("A");var b=spec("B","A");
        var p=reviewed("demo",Risk.LOW,b,a); // order need not be topological
        var approved=p.approved();
        assertEquals(List.of("B","A"),approved.stream().map(Approved::item).toList());
        assertEquals(List.of("A"),approved.getFirst().dependencies());
        assertEquals(b.digest(),approved.getFirst().specDigest());
        assertEquals(CONFIG,approved.getFirst().configDigest());
        assertEquals(BASE,approved.getFirst().baseRevision());
        assertEquals(CONFIG,teamDigest(new TreeMap<>(TEAM)));
        assertNotEquals(CONFIG,NEW_CONFIG);
    }
    @Test void unresolvedQuestionOrExplicitAssumptionStopsReadiness(){
        var good=spec("A");var p=reviewed("demo",Risk.LOW,good);
        for(var bad:List.of(
            new Spec("A",good.creator(),good.body(),Map.of(),List.of(),good.existingServices(),good.criteria(),List.of()),
            new Spec("A",good.creator(),good.body(),Map.of("customer-meaning"," "),List.of(),good.existingServices(),good.criteria(),List.of()),
            new Spec("A",good.creator(),good.body(),good.answers(),List.of("Unresolved rule"),good.existingServices(),good.criteria(),List.of())))
            held("UNRESOLVED_REQUIREMENT",()->approvePlan(List.of(bad),p.facts(),CONFIG,p.reviews()));
    }
    @Test void missingExistingServiceOrAcceptanceCriterionIsNotReady(){
        var good=spec("A");var p=reviewed("demo",Risk.LOW,good);
        var noService=new Spec("A",good.creator(),good.body(),good.answers(),List.of(),Set.of(),good.criteria(),List.of());
        held("SERVICE_REUSE_MISSING",()->approvePlan(List.of(noService),p.facts(),CONFIG,p.reviews()));
        for(var criteria:List.of(List.of("AC-1"),List.of("AC-1","AC-1"))){
            var bad=new Spec("A",good.creator(),good.body(),good.answers(),List.of(),good.existingServices(),criteria,List.of());
            held("ACCEPTANCE_ROSTER",()->approvePlan(List.of(bad),p.facts(),CONFIG,p.reviews()));
        }
    }
    @Test void invalidDependencyGraphsAndDuplicateSpecsAreRejected(){
        var cycle=reviewed("demo",Risk.LOW,spec("A","B"),spec("B","A"));
        held("DEPENDENCY_CYCLE",cycle::approved);
        held("UNKNOWN_DEPENDENCY",reviewed("demo",Risk.LOW,spec("A","missing"))::approved);
        held("DUPLICATE_DEPENDENCY",reviewed("demo",Risk.LOW,spec("A"),spec("B","A","A"))::approved);
        held("DUPLICATE_SPEC",reviewed("demo",Risk.LOW,spec("A"),spec("A"))::approved);
    }
    @Test void planSizeAndExactReviewRosterAreBounded(){
        var p=reviewed("demo",Risk.LOW,spec("A"));
        held("PLAN_SIZE",()->approvePlan(List.of(),p.facts(),CONFIG,p.reviews()));
        var many=reviewed("demo",Risk.LOW,spec("A"),spec("B"),spec("C"),spec("D"),spec("E"),spec("F"),spec("G"));
        held("PLAN_SIZE",many::approved);
        held("REVIEW_ROSTER",()->approvePlan(p.specs(),p.facts(),CONFIG,Map.of()));
    }
    @Test void changedSpecOrAbsentBaseMembershipCannotReuseApproval(){
        var original=spec("A");var p=reviewed("demo",Risk.LOW,original);
        var changed=new Spec("A",original.creator(),"Different behavior",original.answers(),List.of(),
            original.existingServices(),original.criteria(),List.of());
        assertNotEquals(original.digest(),changed.digest());
        held("SPEC_NOT_ON_BASE",()->approvePlan(List.of(changed),p.facts(),CONFIG,p.reviews()));
        var integrated=new Facts("demo",BASE,CONFIG,Map.of("A",changed.digest()),p.facts().required(),p.facts().reviewers());
        held("REVIEW_MISMATCH",()->approvePlan(List.of(changed),integrated,CONFIG,p.reviews()));
        var absent=new Facts("demo",BASE,CONFIG,Map.of(),p.facts().required(),p.facts().reviewers());
        held("SPEC_NOT_ON_BASE",()->approvePlan(p.specs(),absent,CONFIG,p.reviews()));
    }
    @Test void wrongReviewerProjectBaseOrConfigurationCannotApprove(){
        var p=reviewed("demo",Risk.LOW,spec("A"));String d=p.specs().getFirst().digest();
        held("CONFIG_DRIFT",()->approvePlan(p.specs(),p.facts(),NEW_CONFIG,p.reviews()));
        for(var review:List.of(new Review("other",d,CONFIG,BASE,"reviewer-a"),
            new Review("demo",d,CONFIG,OTHER_HEAD,"reviewer-a"),
            new Review("demo",d,NEW_CONFIG,BASE,"reviewer-a"),
            new Review("demo",d,CONFIG,BASE,"stranger"),
            new Review("demo",d,CONFIG,BASE,"author-a"))){
            held("REVIEW_MISMATCH",()->approvePlan(p.specs(),p.facts(),CONFIG,Map.of("A",review)));
        }
        var allowedAuthor=new Facts("demo",BASE,CONFIG,p.facts().integrated(),p.facts().required(),Set.of("author-a"));
        held("REVIEW_MISMATCH",()->approvePlan(p.specs(),allowedAuthor,CONFIG,
            Map.of("A",new Review("demo",d,CONFIG,BASE,"author-a"))));
    }
    @Test void highAndUnknownRiskHoldInsteadOfGuessing(){
        held("RISK_HOLD",reviewed("demo",Risk.HIGH,spec("A"))::approved);
        held("RISK_HOLD",reviewed("demo",Risk.UNKNOWN,spec("A"))::approved);
        assertEquals(Risk.MEDIUM,reviewed("demo",Risk.MEDIUM,spec("A")).approved().getFirst().risk());
    }
}
