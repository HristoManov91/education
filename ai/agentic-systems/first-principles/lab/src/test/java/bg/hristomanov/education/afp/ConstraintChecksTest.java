package bg.hristomanov.education.afp;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.afp.Fixtures.*;
import static bg.hristomanov.education.afp.ConstraintChecks.*;

class ConstraintChecksTest {
    @Test void exactBudgetRangeSemantics(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var t=w.beginPlan(ALICE,"s",s.revision());
        assertEquals(Status.PASS,w.check(ALICE,t,"R1").budget());
        assertEquals(Status.MAYBE,w.check(ALICE,t,"R2").budget());
        assertEquals(Status.FAIL,w.check(ALICE,t,"R4").budget());
        assertFalse(w.check(ALICE,t,"R2").eligible());
    }
    @Test void missingDietEvidenceAndCapacityAreNotPass(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var t=w.beginPlan(ALICE,"s",s.revision());
        assertEquals(Status.UNSURE,w.check(ALICE,t,"R3").diet());
        assertEquals(Status.FAIL,w.check(ALICE,t,"R5").availability());
    }
    @Test void softJudgeOnlyReceivesMainCourseEvidence(){
        var r=restaurant("R1",4000,5500,4,VEGETARIAN);
        assertEquals(Status.PASS,advisoryFit(r,"client dinner",(names,purpose)->{
            assertEquals(List.of("Lentils"),names);assertEquals("client dinner",purpose);return Status.PASS;
        }));
    }
    @Test void absentMainCourseDoesNotInvokeJudge(){
        var r=restaurant("R1",4000,5500,4,List.of(new MenuItem("DESSERT","Cake",true)));
        assertEquals(Status.UNSURE,advisoryFit(r,"client dinner",(names,purpose)->{throw new AssertionError("No evidence");}));
    }
    @Test void positiveSoftJudgmentCannotOverrideHardFailure(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var t=w.beginPlan(ALICE,"s",s.revision());
        var expensive=restaurant("R4",7000,8000,4,VEGETARIAN);
        assertEquals(Status.PASS,advisoryFit(expensive,"client dinner",(n,p)->Status.PASS));
        assertFalse(w.check(ALICE,t,"R4").eligible());
    }
    @Test void currentExclusionIsHardEvenWithAvailableCapacity(){
        var w=workflow();var s=draft(w,ALICE,"s");s=w.edit(ALICE,"s",s.revision(),avoid("R1"));
        var t=w.beginPlan(ALICE,"s",w.confirm(ALICE,"s",s.revision()).revision());
        assertEquals(Status.FAIL,w.check(ALICE,t,"R1").exclusion());
        assertTrue(w.check(ALICE,t,"R6").eligible());
    }
}
