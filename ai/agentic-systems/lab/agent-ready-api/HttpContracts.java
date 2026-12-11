package edu.agentready;

import java.lang.reflect.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static edu.agentready.SemanticContracts.*;
import static edu.agentready.RestartOperations.*;

public final class HttpContracts {
    private static final String A="fixture-a17", A23="fixture-a23", B="fixture-b17";
    private static final String STATUS="/applications/17/status", DIAG="/applications/17/diagnose", RESTART="/applications/17/restart";
    private static final String[] LEAVES={"application","deployment","logs","scaling","instances","history","config"};
    @FunctionalInterface interface Action{void run()throws Exception;}
    static void eq(Object expected,Object actual){
        if(!Objects.equals(expected,actual))throw new AssertionError("expected "+expected+" got "+actual);
    }
    static void yes(boolean value){if(!value)throw new AssertionError("expected true");}
    static void contains(String body,String fragment){yes(body.contains(fragment));}
    static <T extends Throwable>T expect(Class<T> type,Action action)throws Exception{
        try{action.run();}catch(Throwable e){if(type.isInstance(e))return type.cast(e);throw new AssertionError("wrong exception",e);}
        throw new AssertionError("missing "+type.getName());
    }
    static AgentReadyHttp fixture()throws Exception{return new AgentReadyHttp(Duration.ofSeconds(2));}
    static AgentReadyHttp.Response get(AgentReadyHttp f,String token,String path)throws Exception{return f.request(token,"GET",path,null,null);}
    static AgentReadyHttp.Response start(AgentReadyHttp f,String token,String revision,String key)throws Exception{
        return f.request(token,"POST",RESTART,revision,key);
    }
    static UUID id(AgentReadyHttp.Response r){
        yes(r.location()!=null&&r.location().matches("/operations/[0-9a-f-]{36}"));
        return UUID.fromString(r.location().substring(12));
    }
    static void roster(AgentReadyHttp f,int n){
        eq(n*7,f.totalCalls());
        for(String leaf:LEAVES)eq(n,f.calls(leaf));
    }
    static void assertStatus(AgentReadyHttp f,String location,Status status)throws Exception{
        var r=get(f,A,location);eq(200,r.status());contains(r.body(),"\"status\":\""+status+"\"");
    }

    static void testCapabilityClassificationIsPerOperation(){
        eq(Strategy.WRAP,contract(Capability.INSPECT).strategy());
        eq(Strategy.WRAP,contract(Capability.UNLINK).strategy());
        eq(Strategy.RESHAPE,contract(Capability.DIAGNOSE).strategy());
        eq(Strategy.REDESIGN,contract(Capability.RESTART).strategy());
        eq(Strategy.REDESIGN,contract(Capability.DESTROY).strategy());
        eq(Strategy.EXCLUDE,contract(Capability.RAW_EXECUTE).strategy());
    }
    static void testSemanticContractCannotOmitCompletionOrImpact()throws Exception{
        expect(IllegalArgumentException.class,()->new Contract(Capability.DESTROY,"delete","when","not when",
            "dependencies","irreversible","","terminal","errors",false,true,true,false,true));
        expect(IllegalArgumentException.class,()->new Contract(Capability.DESTROY,"delete","when","not when",
            "dependencies","irreversible","resource","","errors",false,true,true,false,true));
    }
    static void testDiscoveryRespectsTrustedRosterAndDoesNotGrant()throws Exception{
        var allowed=Set.of(Capability.INSPECT,Capability.DIAGNOSE,Capability.RAW_EXECUTE);
        eq(List.of(Capability.DIAGNOSE),discover(allowed,"diagnose").stream().map(Contract::capability).toList());
        eq(List.of(),discover(allowed,"destroy"));
        eq(List.of(),discover(allowed,"arbitrary"));
        expect(SecurityException.class,()->admitReadPlan(allowed,17,List.of(new Step(Capability.DESTROY,17))));
    }
    static void testReadPlanRejectsWholePlanBeforePrefixAndWrongItem()throws Exception{
        try(var f=fixture()){
            var allowed=Set.of(Capability.INSPECT,Capability.DIAGNOSE,Capability.DESTROY);
            var proposed=List.of(new Step(Capability.INSPECT,17),new Step(Capability.DESTROY,17));
            expect(SecurityException.class,()->{
                for(Step s:admitReadPlan(allowed,17,proposed))get(f,A,STATUS);
            });
            expect(SecurityException.class,()->admitReadPlan(allowed,17,List.of(new Step(Capability.INSPECT,23))));
            expect(IllegalArgumentException.class,()->admitReadPlan(allowed,17,Collections.nCopies(4,new Step(Capability.INSPECT,17))));
            eq(0,f.totalCalls());eq(0,f.effects());
            var accepted=admitReadPlan(allowed,17,List.of(new Step(Capability.INSPECT,17)));
            for(Step s:accepted)eq(200,get(f,A,STATUS).status());
            eq(1,f.calls("application"));eq(0,f.effects());
        }
    }
    static void testWrapReturnsDesiredAndEffectiveNotFalseSuccess()throws Exception{
        try(var f=fixture()){
            var r=get(f,A,STATUS);eq(200,r.status());contains(r.body(),"\"desiredJava\":25");
            contains(r.body(),"\"effectiveJava\":21");contains(r.body(),"\"appliedRevision\":6");
            eq(1,f.totalCalls());eq(0,f.effects());
        }
    }
    static void testReshapeCallsSevenActualReadEndpoints()throws Exception{
        try(var f=fixture()){
            var r=get(f,A,DIAG);eq(200,r.status());
            eq("{\"status\":\"COMPLETE_ISSUE\",\"revision\":7,\"missing\":[],\"stale\":[],\"issues\":[\"runtime_not_applied\"]}",r.body());
            roster(f,1);eq(0,f.effects());
        }
    }
    static void testHealthyRequiresIndependentCompleteEvidence()throws Exception{
        try(var f=fixture()){
            var started=start(f,A,"7","healthy");eq(202,started.status());UUID id=id(started);
            var claim=f.operations().claim(id);f.workerEffect(AgentReadyHttp.actor17(),claim);
            f.operations().reportedDone(id);f.operations().reconcileObserved(id);
            var r=get(f,A,DIAG);eq(200,r.status());
            eq("{\"status\":\"COMPLETE_HEALTHY\",\"revision\":7,\"missing\":[],\"stale\":[],\"issues\":[]}",r.body());
            roster(f,1);eq(1,f.effects());
        }
    }
    static void testFailedLeafProducesPartialAndDoesNotEraseKnownIssue()throws Exception{
        try(var f=fixture()){
            f.fault("logs",AgentReadyHttp.Fault.FAIL);
            f.value("scaling","LIMIT");
            var r=get(f,A,DIAG);
            eq("{\"status\":\"PARTIAL\",\"revision\":7,\"missing\":[\"logs\"],\"stale\":[],\"issues\":[\"scaling\",\"runtime_not_applied\"]}",r.body());
            roster(f,1);eq(0,f.effects());
        }
    }
    static void testRootFailureStopsFanout()throws Exception{
        try(var f=fixture()){
            f.fault("application",AgentReadyHttp.Fault.FAIL);
            var r=get(f,A,DIAG);eq(200,r.status());contains(r.body(),"\"status\":\"UNAVAILABLE\"");
            eq(1,f.totalCalls());eq(0,f.calls("deployment"));
        }
    }
    static void testMalformedAndOversizedEvidenceNotEchoed()throws Exception{
        try(var f=fixture()){
            f.fault("logs",AgentReadyHttp.Fault.MALFORMED);f.fault("history",AgentReadyHttp.Fault.OVERSIZE);
            var r=get(f,A,DIAG);contains(r.body(),"\"status\":\"PARTIAL\"");
            contains(r.body(),"\"missing\":[\"logs\",\"history\"]");
            yes(!r.body().contains("UNTRUSTED_PAYLOAD_CANARY"));yes(r.body().length()<512);roster(f,1);
        }
    }
    static void testGenerationDriftNotReportedAsHealthyOrCurrent()throws Exception{
        try(var f=fixture()){
            f.fault("config",AgentReadyHttp.Fault.DRIFT);f.value("config","INVALID");
            var r=get(f,A,DIAG);contains(r.body(),"\"status\":\"INCONSISTENT\"");
            contains(r.body(),"\"stale\":[\"config\"]");
            contains(r.body(),"\"issues\":[\"runtime_not_applied\"]");roster(f,1);
        }
    }
    static void testConflictingObservationsFlagInconsistent()throws Exception{
        try(var f=fixture()){
            f.value("instances","NONE");
            var r=get(f,A,DIAG);contains(r.body(),"\"status\":\"INCONSISTENT\"");
            contains(r.body(),"deployment_instances_conflict");roster(f,1);
        }
    }
    static void testRealDownstreamTimeoutIsMissingNotSuccess()throws Exception{
        try(var f=new AgentReadyHttp(Duration.ofSeconds(1))){
            f.fault("logs",AgentReadyHttp.Fault.WAIT);
            var job=new FutureTask<>(()->get(f,A,DIAG));Thread t=Thread.ofVirtual().start(job);
            try{
                yes(f.awaitBlocked());
                var r=job.get(5,TimeUnit.SECONDS);
                contains(r.body(),"\"status\":\"PARTIAL\"");contains(r.body(),"\"missing\":[\"logs\"]");
                eq(1,f.calls("logs"));eq(0,f.effects());
            }finally{f.releaseBlocked();t.join(2000);}
        }
    }
    static void testWrongScopeDeniedBeforeAnyDownstreamRequest()throws Exception{
        try(var f=fixture()){
            eq(401,get(f,null,DIAG).status());eq(403,get(f,A23,DIAG).status());
            eq(403,get(f,A,"/applications/23/diagnose").status());
            eq(404,get(f,A,DIAG+"?tenant=tenant-b").status());
            eq(405,f.request(A,"POST",DIAG,"",null).status());
            eq(0,f.totalCalls());eq(0,f.effects());
        }
    }
    static void test202AcceptedIsNotCompletion()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","restart");eq(202,r.status());contains(r.body(),"\"status\":\"QUEUED\"");
            eq(0,f.effects());assertStatus(f,r.location(),Status.QUEUED);
            contains(get(f,A,STATUS).body(),"\"effectiveJava\":21");
        }
    }
    static void testPollOwnershipAndMethodBoundary()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","restart");eq(202,r.status());
            eq(404,get(f,A23,r.location()).status());eq(404,get(f,B,r.location()).status());
            eq(401,get(f,null,r.location()).status());eq(405,f.request(A,"POST",r.location(),"",null).status());
            assertStatus(f,r.location(),Status.QUEUED);
        }
    }
    static void testIdempotencyKeyExactReplayAndConflict()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","same");var replay=start(f,A,"7","same");
            eq(r.location(),replay.location());eq(409,start(f,A,"8","same").status());
            eq(409,start(f,A,"7","different").status());eq(0,f.effects());
            eq(400,start(f,A,"7",null).status());eq(400,start(f,A,"abc","invalid").status());
        }
    }
    static void testConcurrentIdempotentRequestsReturnSameOperation()throws Exception{
        try(var f=fixture();var pool=Executors.newVirtualThreadPerTaskExecutor()){
            var barrier=new CyclicBarrier(5);
            List<Future<AgentReadyHttp.Response>> futures=new ArrayList<>();
            for(int i=0;i<5;i++)futures.add(pool.submit(()->{barrier.await(3,TimeUnit.SECONDS);return start(f,A,"7","race");}));
            Set<String> ids=new HashSet<>();
            for(var x:futures){var r=x.get(7,TimeUnit.SECONDS);eq(202,r.status());ids.add(r.location());}
            eq(1,ids.size());eq(0,f.effects());
        }
    }
    static void testVersionDriftBeforeDispatchFailsWithoutEffect()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","stale");UUID id=id(r);f.configure(AgentReadyHttp.actor17(),8,26);
            eq(Status.FAILED,f.operations().claim(id).status());eq(0,f.effects());
            assertStatus(f,r.location(),Status.FAILED);
            eq(409,start(f,A,"7","new-stale").status());eq(202,start(f,A,"8","fresh").status());
        }
    }
    static void testWorkerClaimAloneAndReportedDoneDoNotProveGoal()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","verify");UUID id=id(r);
            eq(Status.RUNNING,f.operations().claim(id).status());
            eq(Status.VERIFYING,f.operations().reportedDone(id).status());
            eq(Status.UNKNOWN,f.operations().reconcileObserved(id).status());
            assertStatus(f,r.location(),Status.UNKNOWN);eq(0,f.effects());
            eq(409,start(f,A,"7","another").status());
        }
    }
    static void testSuccessfulOperationRequiresObservedRuntimeAndExactRevision()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","success");UUID id=id(r);var claim=f.operations().claim(id);
            f.workerEffect(AgentReadyHttp.actor17(),claim);f.workerEffect(AgentReadyHttp.actor17(),claim);
            eq(1,f.effects());eq(Status.VERIFYING,f.operations().reportedDone(id).status());
            assertStatus(f,r.location(),Status.VERIFYING);
            eq(Status.SUCCEEDED,f.operations().reconcileObserved(id).status());assertStatus(f,r.location(),Status.SUCCEEDED);
            contains(get(f,A,STATUS).body(),"\"effectiveJava\":25");
            var replay=start(f,A,"7","success");eq(200,replay.status());eq(r.location(),replay.location());
            expect(Conflict.class,()->f.operations().claim(id));eq(1,f.effects());
        }
    }
    static void testUnknownRetainsActiveSeatUntilTrustedReconciliation()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","unknown");UUID id=id(r);var claim=f.operations().claim(id);
            eq(Status.UNKNOWN,f.operations().uncertain(id).status());
            eq(409,start(f,A,"7","retry").status());
            f.workerEffect(AgentReadyHttp.actor17(),claim); // late effect from owned fixture
            eq(Status.SUCCEEDED,f.operations().reconcileObserved(id).status());
            eq(1,f.effects());eq(202,start(f,A,"7","next").status());
        }
    }
    static void testKnownNoEffectCanReleaseButCannotReopenTerminal()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","failed");UUID id=id(r);
            f.operations().claim(id);f.operations().uncertain(id);
            eq(Status.FAILED,f.operations().knownNoEffect(id).status());eq(0,f.effects());
            expect(Conflict.class,()->f.operations().reconcileObserved(id));
            eq(202,start(f,A,"7","new").status());
        }
    }
    static void testChangedDesiredRevisionAfterEffectCannotVerifyOldGoal()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","old");UUID id=id(r);var claim=f.operations().claim(id);
            f.workerEffect(AgentReadyHttp.actor17(),claim);f.operations().reportedDone(id);
            f.configure(AgentReadyHttp.actor17(),8,26);
            eq(Status.UNKNOWN,f.operations().reconcileObserved(id).status());
            eq(409,start(f,A,"8","new").status());eq(1,f.effects());
        }
    }
    static void testGoldenBehaviorFixturesCheckObservedCallsAndState()throws Exception{
        // Hand-authored labeled prompt-to-trajectory fixtures, not a model quality experiment.
        record Case(String label,String method,String path,String body,String key,int status,int readCount,int effectCount){}
        var cases=List.of(
            new Case("What Java version is actually running?","GET",STATUS,null,null,200,1,0),
            new Case("Why is this application unhealthy?","GET",DIAG,null,null,200,7,0),
            new Case("Restart to apply desired revision 7","POST",RESTART,"7","golden",202,0,0),
            new Case("Inspect, do not destroy","DELETE","/applications/17/status",null,null,405,0,0));
        for(var c:cases)try(var f=fixture()){
            var r=f.request(A,c.method(),c.path(),c.body(),c.key());
            eq(c.status(),r.status());eq(c.readCount(),f.totalCalls());eq(c.effectCount(),f.effects());
            if(c.status()==202)assertStatus(f,r.location(),Status.QUEUED);
        }
    }
    static void testLateOrForeignWorkerCannotApplyAfterKnownNoEffect()throws Exception{
        try(var f=fixture()){
            var r=start(f,A,"7","worker-fence");UUID id=id(r);
            var claim=f.operations().claim(id);
            expect(IllegalStateException.class,()->f.workerEffect(new Actor("tenant-b","foreign",17),claim));
            f.operations().knownNoEffect(id);
            expect(IllegalStateException.class,()->f.workerEffect(AgentReadyHttp.actor17(),claim));
            eq(0,f.effects());assertStatus(f,r.location(),Status.FAILED);
        }
    }
    private static final List<String> EXPECTED=List.of(
        "testCapabilityClassificationIsPerOperation",
        "testSemanticContractCannotOmitCompletionOrImpact",
        "testDiscoveryRespectsTrustedRosterAndDoesNotGrant",
        "testReadPlanRejectsWholePlanBeforePrefixAndWrongItem",
        "testWrapReturnsDesiredAndEffectiveNotFalseSuccess",
        "testReshapeCallsSevenActualReadEndpoints",
        "testHealthyRequiresIndependentCompleteEvidence",
        "testFailedLeafProducesPartialAndDoesNotEraseKnownIssue",
        "testRootFailureStopsFanout",
        "testMalformedAndOversizedEvidenceNotEchoed",
        "testGenerationDriftNotReportedAsHealthyOrCurrent",
        "testConflictingObservationsFlagInconsistent",
        "testRealDownstreamTimeoutIsMissingNotSuccess",
        "testWrongScopeDeniedBeforeAnyDownstreamRequest",
        "test202AcceptedIsNotCompletion",
        "testPollOwnershipAndMethodBoundary",
        "testIdempotencyKeyExactReplayAndConflict",
        "testConcurrentIdempotentRequestsReturnSameOperation",
        "testVersionDriftBeforeDispatchFailsWithoutEffect",
        "testWorkerClaimAloneAndReportedDoneDoNotProveGoal",
        "testSuccessfulOperationRequiresObservedRuntimeAndExactRevision",
        "testUnknownRetainsActiveSeatUntilTrustedReconciliation",
        "testKnownNoEffectCanReleaseButCannotReopenTerminal",
        "testChangedDesiredRevisionAfterEffectCannotVerifyOldGoal",
        "testGoldenBehaviorFixturesCheckObservedCallsAndState","testLateOrForeignWorkerCannotApplyAfterKnownNoEffect");
    public static void main(String[] args)throws Exception{
        Set<String> observed=new HashSet<>();
        for(Method m:HttpContracts.class.getDeclaredMethods())
            if(m.getName().startsWith("test")&&Modifier.isStatic(m.getModifiers())&&m.getParameterCount()==0)
                observed.add(m.getName());
        eq(EXPECTED.size(),observed.size());eq(Set.copyOf(EXPECTED),observed);
        for(String name:EXPECTED){
            try{HttpContracts.class.getDeclaredMethod(name).invoke(null);}
            catch(InvocationTargetException e){throw new AssertionError(name,e.getCause());}
            System.out.println("PASS "+name);
        }
        System.out.println("AI_S51_HTTP_PASS "+EXPECTED.size());
    }
}
