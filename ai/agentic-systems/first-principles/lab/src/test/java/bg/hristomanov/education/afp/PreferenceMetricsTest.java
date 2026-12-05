package bg.hristomanov.education.afp;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.afp.Fixtures.*;
import static bg.hristomanov.education.afp.AcceptanceMetrics.*;

class PreferenceMetricsTest {
    @Test void explicitRememberForgetIsUserAndTenantScoped(){
        var p=new PreferenceStore(workflow().catalogIds());p.remember(ALICE,"R1");
        assertEquals(List.of("R1"),p.favorites(ALICE));assertTrue(p.favorites(BOB).isEmpty());assertTrue(p.favorites(OTHER).isEmpty());
        p.forget(BOB,"R1");assertEquals(List.of("R1"),p.favorites(ALICE));p.forget(ALICE,"R1");assertTrue(p.favorites(ALICE).isEmpty());
        assertThrows(IllegalArgumentException.class,()->p.remember(ALICE,"unknown"));
    }
    @Test void selectionAndBookingNeverRememberAutomatically(){
        var w=workflow();var p=new PreferenceStore(w.catalogIds());var s=exploring(w,ALICE,"s","R1");
        var selected=w.select(ALICE,"s",s.revision(),s.generation(),"R1");
        assertEquals(bg.hristomanov.education.afp.MealWorkflow.BookingOutcome.APPLIED,w.book(ALICE,"s",approval(selected,"R1","e")));
        assertTrue(p.favorites(ALICE).isEmpty());
    }
    @Test void firstAcceptanceIncludesUnknownInDenominatorAndReportsViolations(){
        var tasks=new ArrayList<Task>();
        for(int i=0;i<8;i++)tasks.add(new Task("a"+i,Outcome.ACCEPTED_FIRST,i==0));
        tasks.add(new Task("r",Outcome.REWORK,false));tasks.add(new Task("u",Outcome.UNKNOWN,false));
        var result=summarize(tasks);
        assertEquals(.8,result.acceptanceRate().orElseThrow(),1e-12);assertEquals(1,result.violations());assertEquals(1,result.unknown());
    }
    @Test void duplicateTaskRejectedAndEmptyRateUndefined(){
        assertThrows(IllegalArgumentException.class,()->summarize(List.of(new Task("x",Outcome.UNKNOWN,false),new Task("x",Outcome.ACCEPTED_FIRST,false))));
        assertTrue(summarize(List.of()).acceptanceRate().isEmpty());
    }
}
