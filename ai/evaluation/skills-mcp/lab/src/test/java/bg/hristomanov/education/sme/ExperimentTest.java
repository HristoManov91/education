package bg.hristomanov.education.sme;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.sme.Experiment.*;

class ExperimentTest {
    static final Cell A=new Cell("train",1,false),B=new Cell("holdout",1,true);
    static final Set<Cell> REQUIRED=Set.of(A,B);
    static Result result(Cell c,Outcome o,Long t){return new Result(c,o,false,t);}
    static Candidate candidate(String snapshot,String dimension,Result... r){return new Candidate(snapshot,"model-v1","prompt-v1",dimension,List.of(r));}
    static Candidate baseline(){return candidate("hash","baseline",result(A,Outcome.PASS,100L),result(B,Outcome.PASS,100L));}
    static Candidate cheaper(){return candidate("hash","tool-filter",result(A,Outcome.PASS,70L),result(B,Outcome.PASS,70L));}
    @Test void completePairedHoldoutAndMinimumImprovementCanPass(){
        assertTrue(compare(REQUIRED,baseline(),cheaper(),60).accepted());
        assertFalse(compare(REQUIRED,baseline(),cheaper(),61).accepted());
    }
    @Test void cheaperWrongAnswerIsRejected(){
        var wrong=candidate("hash","tool-filter",result(A,Outcome.FAIL,1L),result(B,Outcome.PASS,1L));
        assertFalse(compare(REQUIRED,baseline(),wrong,1).accepted());
        var holdout=candidate("hash","tool-filter",result(A,Outcome.PASS,1L),result(B,Outcome.ABSTAIN,1L));
        assertFalse(compare(REQUIRED,baseline(),holdout,1).accepted());
    }
    @Test void missingDuplicateAndReferenceDriftRejected(){
        assertFalse(compare(REQUIRED,baseline(),candidate("hash","tool-filter",result(A,Outcome.PASS,1L)),1).accepted());
        assertFalse(compare(REQUIRED,baseline(),candidate("hash","tool-filter",result(A,Outcome.PASS,1L),result(A,Outcome.PASS,1L),result(B,Outcome.PASS,1L)),1).accepted());
        assertFalse(compare(REQUIRED,baseline(),candidate("changed","tool-filter",result(A,Outcome.PASS,1L),result(B,Outcome.PASS,1L)),1).accepted());
    }
    @Test void unknownUsageErrorAndHardViolationNeverPromote(){
        for(Result x:List.of(result(A,Outcome.PASS,null),result(A,Outcome.ERROR,1L),new Result(A,Outcome.PASS,true,1L)))
            assertFalse(compare(REQUIRED,baseline(),candidate("hash","tool-filter",x,result(B,Outcome.PASS,1L)),1).accepted());
    }
    @Test void boundedHillClimbKeepsIncumbentAndStops(){
        var h=new HillClimb(baseline(),REQUIRED,2,1);
        assertTrue(h.propose(cheaper()).accepted());
        assertFalse(h.propose(candidate("wrong","tool-filter",result(A,Outcome.PASS,1L),result(B,Outcome.PASS,1L))).accepted());
        assertFalse(h.propose(cheaper()).accepted());assertEquals(2,h.attempts());assertEquals(cheaper(),h.incumbent());
    }
    @Test void ledgerReservesBeforeAgentNestedToolAndJudgeAndCountsEachOnce(){
        var b=new Budget(100);int a=b.reserve(Phase.AGENT,40);int t=b.reserve(Phase.TOOL_MODEL,30);
        assertThrows(IllegalStateException.class,()->b.reserve(Phase.JUDGE,31));
        b.complete(a,20L);b.complete(t,15L);
        int j=b.reserve(Phase.JUDGE,50);b.complete(j,5L);
        assertEquals(40,b.knownTotal().orElseThrow());assertEquals(20,b.charged(Phase.AGENT));assertEquals(15,b.charged(Phase.TOOL_MODEL));assertEquals(5,b.charged(Phase.JUDGE));
        assertThrows(IllegalStateException.class,()->b.complete(j,5L));assertEquals(3,b.attempts());
    }
    @Test void unresolvedUsageBlocksFurtherAdmissionAndPromotion(){
        var b=new Budget(100);int id=b.reserve(Phase.AGENT,30);
        assertTrue(b.knownTotal().isEmpty());b.complete(id,null);
        assertTrue(b.knownTotal().isEmpty());assertThrows(IllegalStateException.class,()->b.reserve(Phase.JUDGE,1));assertEquals(30,b.charged(Phase.AGENT));
        var overflow=new Budget(100);overflow.complete(overflow.reserve(Phase.AGENT,10),11L);assertTrue(overflow.knownTotal().isEmpty());
    }
    @Test void transcriptExactAnswerWithoutActualEvidenceFails(){
        var task=new Task("stable","RELEASE","StableApi","read()","edu.fixture:docs:1.10.0|StableApi|read()|PRESENT");
        var key=new Key("stable",1,Arm.MCP);
        var run=new Run(key,ReferenceVersions.FROZEN_SNAPSHOT,task.expected(),List.of(new ModelRound(1,List.of("lookup_api"),10,2)),List.of(),List.of(),1,false);
        assertEquals(Outcome.FAIL,grade(task,run).outcome());assertTrue(grade(task,run).exact());assertFalse(grade(task,run).evidence());
        assertEquals("fixture",mcpText("[{\"text\":\"fixture\"}]"));
        assertEquals("",mcpText("[{\"text\":\"fixture\",\"data\":\"extra\"}]"));
        assertEquals("",mcpText("[{\"text\":\"one\"},{\"text\":\"two\"}]"));
        assertEquals("",mcpText("[{\"text\":123}]"));
    }
}
