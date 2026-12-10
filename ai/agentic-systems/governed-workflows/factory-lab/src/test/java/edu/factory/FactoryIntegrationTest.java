package edu.factory;

import org.junit.jupiter.api.*;
import java.time.Duration;
import java.util.*;

import static edu.factory.Fixtures.*;
import static edu.factory.Integration.*;
import static edu.factory.Readiness.*;
import static edu.factory.SpecQueue.State;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(60)
class FactoryIntegrationTest extends DbFixture {
    FactoryController factory(){return new FactoryController(queue,livePolicy());}
    static final OptIn BOTH=new OptIn(true,true);

    @Test void approvedSpecThroughOpaQueueScopedReadExactReviewAndObservedIntegration()throws Exception{
        var p=reviewed("demo",Risk.LOW,spec("A"),spec("B","A"));
        queue.createProject("demo",BASE,CONFIG);
        var control=factory();
        control.submit(p.specs(),p.facts(),CONFIG,p.reviews(),reviewer("demo"));
        var lease=control.dispatch(operator("demo"),p.current(),NOW,TTL).orElseThrow();
        assertEquals("A",lease.item());assertEquals(1,lease.epoch());
        assertTrue(queue.started(lease,"run-a",NOW.plusSeconds(1)));
        var grant=control.bindRuntime(runtime("demo"),lease,"run-a");
        assertEquals(p.find("A").body(),control.readSpec(runtime("demo"),grant,p.current(),p.find("A")));
        assertTrue(queue.completed(lease,"run-a",HEAD));
        assertThrows(Held.class,()->control.readSpec(runtime("demo"),grant,p.current(),p.find("A")));
        var checked=evidence(lease,HEAD);
        assertEquals(Eligibility.ELIGIBLE,control.eligible(reviewer("demo"),p.current(),"A",checked,BOTH));
        // Eligibility is not a merge, does not call Git and does not release dependants.
        assertEquals(State.AWAITING_REVIEW,queue.snapshot("demo","A").state());
        assertTrue(control.dispatch(operator("demo"),p.current(),NOW,TTL).isEmpty());
        assertFalse(control.observeIntegrated(reviewer("demo"),p.current(),"A",checked,observed(lease,OTHER_HEAD)));
        assertTrue(control.observeIntegrated(reviewer("demo"),p.current(),"A",checked,observed(lease,HEAD)));
        assertEquals(State.DONE,queue.snapshot("demo","A").state());
        assertFalse(control.observeIntegrated(reviewer("demo"),p.current(),"A",checked,observed(lease,HEAD)));
        var dependent=control.dispatch(operator("demo"),p.current(NEW_BASE),NOW,TTL).orElseThrow();
        assertEquals("B",dependent.item());assertEquals(NEW_BASE,dependent.base());
        assertEquals(List.of("QUEUED","QUEUED","CLAIMED","STARTED","CANDIDATE_READY","INTEGRATED","CLAIMED"),
            queue.audit("demo").stream().map(SpecQueue.Audit::kind).toList());
    }

    @Test void unreadyWrongActorAndUnavailablePolicyNeverEnqueueOrClaim()throws Exception{
        var p=reviewed("demo",Risk.LOW,spec("A"));
        queue.createProject("demo",BASE,CONFIG);
        var control=factory();
        assertThrows(Held.class,()->control.submit(p.specs(),p.facts(),NEW_CONFIG,p.reviews(),reviewer("demo")));
        var wrongRole=new PolicyClient.Actor("reviewer-a","operator",Set.of("demo"));
        assertEquals("POLICY_NOT_ALLOWED",assertThrows(Held.class,
            ()->control.submit(p.specs(),p.facts(),CONFIG,p.reviews(),wrongRole)).getMessage());
        assertTrue(queue.peek("demo").isEmpty());assertTrue(queue.audit("demo").isEmpty());
        control.submit(p.specs(),p.facts(),CONFIG,p.reviews(),reviewer("demo"));
        assertEquals("POLICY_NOT_ALLOWED",assertThrows(Held.class,
            ()->control.dispatch(operator("other"),p.current(),NOW,TTL)).getMessage());
        try(var unavailable=new PolicyClientTest.Reply(503,"{}",Duration.ZERO,null)){
            var down=new FactoryController(queue,unavailable.client(Duration.ofSeconds(2)));
            assertEquals("POLICY_NOT_ALLOWED",assertThrows(Held.class,
                ()->down.dispatch(operator("demo"),p.current(),NOW,TTL)).getMessage());
            assertEquals(1,unavailable.calls.get());
        }
        assertEquals(State.QUEUED,queue.snapshot("demo","A").state());
        assertEquals(List.of("QUEUED"),queue.audit("demo").stream().map(SpecQueue.Audit::kind).toList());
        assertTrue(control.dispatch(operator("demo"),p.current(),NOW,TTL).isPresent());
    }

    @Test void runtimeGrantBindsActorRunCurrentRevisionAndRevocation()throws Exception{
        var p=setup("demo",Risk.LOW,spec("A"));
        var control=factory();var lease=control.dispatch(operator("demo"),p.current(),NOW,TTL).orElseThrow();
        assertThrows(Held.class,()->control.bindRuntime(runtime("demo"),lease,"run-a"));
        assertTrue(queue.started(lease,"run-a",NOW.plusSeconds(1)));
        assertThrows(Held.class,()->control.bindRuntime(runtime("other"),lease,"run-a"));
        assertThrows(Held.class,()->control.bindRuntime(runtime("demo"),lease,"wrong-run"));
        var grant=control.bindRuntime(runtime("demo"),lease,"run-a");
        assertThrows(Held.class,()->control.readSpec(new PolicyClient.Actor("runtime-b","runtime",Set.of("demo")),
            grant,p.current(),p.find("A")));
        assertThrows(Held.class,()->control.readSpec(runtime("demo"),new FactoryController.RuntimeGrant(UUID.randomUUID()),
            p.current(),p.find("A")));
        assertThrows(Held.class,()->control.readSpec(runtime("demo"),grant,p.current(OTHER_HEAD),p.find("A")));
        var orig=p.find("A");
        var changed=new Spec("A",orig.creator(),"Different spec",orig.answers(),orig.openIssues(),orig.existingServices(),orig.criteria(),orig.dependencies());
        assertThrows(Held.class,()->control.readSpec(runtime("demo"),grant,p.current(),changed));
        assertEquals(orig.body(),control.readSpec(runtime("demo"),grant,p.current(),orig));
        control.revokeRuntime(grant);
        assertThrows(Held.class,()->control.readSpec(runtime("demo"),grant,p.current(),orig));
        var again=control.bindRuntime(runtime("demo"),lease,"run-a");
        queue.configChanged("demo",NEW_CONFIG);
        assertThrows(Held.class,()->control.readSpec(runtime("demo"),again,p.current(),orig));
        assertEquals(State.RUNNING,queue.snapshot("demo","A").state(),"configuration drift is not cancellation");
    }

    static Evidence checks(Evidence e,List<Check> checks,String reviewer,boolean mergeable,boolean blockers){
        return new Evidence(e.project(),e.item(),e.epoch(),e.reviewedBase(),e.reviewedHead(),e.specDigest(),e.configDigest(),
            e.implementer(),reviewer,checks,mergeable,blockers);
    }
    @Test void exactHeadIndependentReviewerAndMandatoryNamedChecksCannotBeAveragedAway()throws Exception{
        var p=setup("demo",Risk.LOW,spec("A"));
        var control=factory();var lease=control.dispatch(operator("demo"),p.current(),NOW,TTL).orElseThrow();
        assertTrue(queue.started(lease,"run-a",NOW.plusSeconds(1)));
        assertTrue(queue.completed(lease,"run-a",HEAD));
        var good=evidence(lease,HEAD);
        var original=good.checks();
        List<List<Check>> bad=List.of(original.subList(0,2),
            List.of(original.get(0),original.get(1),original.get(1)),
            List.of(original.get(0),original.get(1),new Check("other",HEAD,"SUCCESS")),
            List.of(original.get(0),original.get(1),new Check("security",OTHER_HEAD,"SUCCESS")),
            List.of(original.get(0),original.get(1),new Check("security",HEAD,"SKIPPED")),
            List.of(original.get(0),original.get(1),new Check("security",HEAD,"FAILURE")));
        for(var roster:bad)assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",
            checks(good,roster,"reviewer-a",true,false),BOTH));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",evidence(lease,OTHER_HEAD),BOTH));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(OTHER_HEAD),"A",good,BOTH));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("other"),p.current(),"A",good,BOTH));
        var author=new PolicyClient.Actor("implementer-a","approver",Set.of("demo"));
        assertEquals(Eligibility.HELD,control.eligible(author,p.current(),"A",checks(good,original,"implementer-a",true,false),BOTH));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",checks(good,original,"reviewer-a",false,false),BOTH));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",checks(good,original,"reviewer-a",true,true),BOTH));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",good,new OptIn(false,true)));
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",good,new OptIn(true,false)));
        assertEquals(Eligibility.ELIGIBLE,control.eligible(reviewer("demo"),p.current(),"A",good,BOTH));
        assertEquals(State.AWAITING_REVIEW,queue.snapshot("demo","A").state());
        queue.configChanged("demo",NEW_CONFIG);
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",good,BOTH));
        assertFalse(control.observeIntegrated(reviewer("demo"),p.current(),"A",good,observed(lease,HEAD)));
    }
    @Test void mediumRiskNeverAutoEligibleButExactObservedHumanIntegrationCanBeRecorded()throws Exception{
        var p=setup("demo",Risk.MEDIUM,spec("A"));
        var control=factory();var lease=control.dispatch(operator("demo"),p.current(),NOW,TTL).orElseThrow();
        assertTrue(queue.started(lease,"run-a",NOW.plusSeconds(1)));
        assertTrue(queue.completed(lease,"run-a",HEAD));
        var checked=evidence(lease,HEAD);
        assertEquals(Eligibility.HELD,control.eligible(reviewer("demo"),p.current(),"A",checked,BOTH));
        assertEquals(State.AWAITING_REVIEW,queue.snapshot("demo","A").state());
        assertTrue(control.observeIntegrated(reviewer("demo"),p.current(),"A",checked,observed(lease,HEAD)));
        assertEquals(State.DONE,queue.snapshot("demo","A").state());
    }
}
