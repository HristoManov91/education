package bg.hristomanov.education.afp;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.*;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.afp.Fixtures.*;
import static bg.hristomanov.education.afp.MealWorkflow.*;
import static bg.hristomanov.education.afp.SpringMealAgent.*;

class SpringMealAgentTest {
    static ChatResponse text(String value){return new ChatResponse(List.of(new Generation(new AssistantMessage(value))));}
    static ChatResponse tool(String id,String name,String args){
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(id,"function",name,args))).build())));
    }
    static boolean hasResult(org.springframework.ai.chat.prompt.Prompt p,String id,String fragment){
        return p.getInstructions().stream().filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast).flatMap(m->m.getResponses().stream())
                .anyMatch(r->r.id().equals(id)&&r.responseData().contains(fragment));
    }
    static ChatModel script(String checked,String proposed,AtomicInteger calls){
        return p->{
            int i=calls.incrementAndGet();
            return switch((i-1)%3){
                case 0->tool("search"+i,"findAvailableRestaurants","{}");
                case 1->{
                    assertTrue(hasResult(p,"search"+(i-1),"R1"));
                    yield tool("check"+i,"checkRestaurantCandidate","{\"restaurantId\":\""+checked+"\"}");
                }
                default->{
                    assertTrue(hasResult(p,"check"+(i-1),"budget"));
                    yield text("{\"ids\":[\""+proposed+"\"]}");
                }
            };
        };
    }
    @Test void actualStructuredExtractionMergesButDoesNotConfirm(){
        var w=workflow();w.open(ALICE,"s");var agent=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var a=agent.extract(ALICE,"s","two guests on January 15",p->{
            assertTrue(p.getUserMessage().getText().contains("2027-01-01"));
            return text("{\"date\":\"2027-01-15\",\"partySize\":2}");
        });
        assertEquals(Phase.GATHERING,a.phase());
        var b=agent.extract(ALICE,"s","18:00, vegetarian, 60 budget",p->text("{\"time\":\"18:00\",\"budgetCents\":6000,\"maxNoise\":1,\"maxTravel\":20,\"vegetarian\":true}"));
        assertEquals(DATE,b.requirements().date());assertEquals(Phase.CONFIRMING,b.phase());
        assertEquals(b,agent.extract(ALICE,"s","is this correct?",p->text("{}")));
    }
    @Test void modelPatchCannotOverwriteConcurrentRevision(){
        var w=workflow();var d=draft(w,ALICE,"s");var agent=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        assertThrows(IllegalStateException.class,()->agent.extract(ALICE,"s","change budget",p->{
            w.edit(ALICE,"s",d.revision(),budget(7000));return text("{\"budgetCents\":9000}");
        }));
        assertEquals(7000,w.snapshot(ALICE,"s").requirements().budgetCents());
    }
    @Test void actualToolLoopAndIndependentPlanThenExplicitBooking(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var p=new PreferenceStore(w.catalogIds());
        var agent=new SpringMealAgent(w,p,CLOCK);var calls=new AtomicInteger();
        var r=agent.plan(ALICE,"s",s.revision(),script("R1","R1",calls),2,8,6);
        assertEquals(new PlanResult(PlanStatus.READY,1,3,2,1),r);
        assertEquals(3,calls.get());
        var view=w.snapshot(ALICE,"s");assertEquals(List.of("R1"),view.shortlist());assertTrue(w.bookings(ALICE,"s").isEmpty());
        var selected=w.select(ALICE,"s",view.revision(),view.generation(),"R1");
        assertEquals(BookingOutcome.APPLIED,w.book(ALICE,"s",approval(selected,"R1","approved")));
        assertEquals(1,w.bookings(ALICE,"s").size());assertTrue(p.favorites(ALICE).isEmpty());
    }
    @Test void validJsonWithoutSearchAndCheckEvidenceCannotPublish(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var r=a.plan(ALICE,"s",s.revision(),p->text("{\"ids\":[\"R1\"]}"),2,5,5);
        assertEquals(PlanStatus.NO_VERIFIED_RESULT,r.status());assertEquals(2,r.modelCalls());
        assertEquals(Phase.CONFIRMED,w.snapshot(ALICE,"s").phase());
    }
    @Test void checkedWrongIdDoesNotAuthorizeDifferentRecommendation(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var r=a.plan(ALICE,"s",s.revision(),script("R1","R6",new AtomicInteger()),1,5,5);
        assertEquals(PlanStatus.NO_VERIFIED_RESULT,r.status());assertTrue(w.snapshot(ALICE,"s").shortlist().isEmpty());
    }
    @Test void actualOuterLoopRepairsInvalidFirstAttemptWithinBudget(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var total=new AtomicInteger();var second=new AtomicInteger();
        var scripted=script("R1","R1",second);
        var r=a.plan(ALICE,"s",s.revision(),p->total.incrementAndGet()==1?text("{\"ids\":[\"R4\"]}"):scripted.call(p),2,7,5);
        assertEquals(new PlanResult(PlanStatus.READY,2,4,2,2),r);
    }
    @Test void checkedMaybeAndFailRemainIneligible(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var r=a.plan(ALICE,"s",s.revision(),script("R2","R2",new AtomicInteger()),2,8,5);
        assertEquals(PlanStatus.NO_VERIFIED_RESULT,r.status());assertEquals(6,r.modelCalls());
    }
    @Test void globalModelBudgetStopsRepeatedToolRequests(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var calls=new AtomicInteger();
        var r=a.plan(ALICE,"s",s.revision(),p->tool("r"+calls.incrementAndGet(),"findAvailableRestaurants","{}"),2,2,10);
        assertEquals(PlanStatus.BUDGET_EXHAUSTED,r.status());assertEquals(2,calls.get());assertEquals(2,r.modelCalls());
        assertTrue(w.snapshot(ALICE,"s").shortlist().isEmpty());
    }
    @Test void globalToolBudgetPreventsFurtherActualToolExecution(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var calls=new AtomicInteger();
        var r=a.plan(ALICE,"s",s.revision(),p->tool("r"+calls.incrementAndGet(),"findAvailableRestaurants","{}"),2,6,1);
        assertEquals(PlanStatus.BUDGET_EXHAUSTED,r.status());assertEquals(1,r.toolCalls());
        assertTrue(w.snapshot(ALICE,"s").shortlist().isEmpty());
    }
    @Test void newRevisionDuringModelCallInvalidatesOldPlan(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var r=a.plan(ALICE,"s",s.revision(),p->{w.edit(ALICE,"s",s.revision(),budget(9000));return text("{\"ids\":[\"R1\"]}");},2,6,4);
        assertEquals(PlanStatus.STALE,r.status());assertEquals(Phase.CONFIRMING,w.snapshot(ALICE,"s").phase());
    }
    @Test void actualPreferenceAdvisorLoadsOncePerAttemptAndNeverOverridesExclusion(){
        var w=workflow();var s=draft(w,ALICE,"s");s=w.edit(ALICE,"s",s.revision(),avoid("R1"));
        s=w.confirm(ALICE,"s",s.revision());
        var p=new PreferenceStore(w.catalogIds());p.remember(ALICE,"R1");p.remember(OTHER,"R4");
        var a=new SpringMealAgent(w,p,CLOCK);var calls=new AtomicInteger();var scripted=script("R1","R1",calls);
        var result=a.plan(ALICE,"s",s.revision(),prompt->{
            assertTrue(prompt.getContents().contains("Advisory favorites (never override current constraints): [R1]"));
            assertFalse(prompt.getContents().contains("Advisory favorites (never override current constraints): [R4]"));
            return scripted.call(prompt);
        },1,6,4);
        assertEquals(1,result.preferenceLoads());assertEquals(3,result.modelCalls());
        assertEquals(PlanStatus.NO_VERIFIED_RESULT,result.status());
    }
    @Test void actualHybridModelReceivesOnlyMainNamesAndIsAdvisory(){
        var w=workflow();var a=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var r=restaurant("R1",4000,5500,4,VEGETARIAN);
        assertEquals(ConstraintChecks.Status.PASS,a.advisory(r,"client dinner",p->{
            assertTrue(p.getUserMessage().getText().contains("Lentils"));
            assertFalse(p.getUserMessage().getText().contains("Cake"));return text("{\"status\":\"PASS\"}");
        }));
        assertEquals(ConstraintChecks.Status.UNSURE,a.advisory(r,"client dinner",p->text("not valid json")));
    }
    @Test void toolErrorAfterGoodEvidenceCannotBeHiddenByFinalAnswer(){
        var w=workflow();var s=confirmed(w,ALICE,"s");var agent=new SpringMealAgent(w,new PreferenceStore(w.catalogIds()),CLOCK);
        var calls=new AtomicInteger();
        var result=agent.plan(ALICE,"s",s.revision(),p->switch(calls.incrementAndGet()){
            case 1->tool("s","findAvailableRestaurants","{}");
            case 2->tool("c","checkRestaurantCandidate","{\"restaurantId\":\"R1\"}");
            case 3->tool("bad","checkRestaurantCandidate","{\"restaurantId\":\"R99\"}");
            default->text("{\"ids\":[\"R1\"]}");
        },1,8,6);
        assertEquals(PlanStatus.NO_VERIFIED_RESULT,result.status());
        assertEquals(3,calls.get());
        assertTrue(w.snapshot(ALICE,"s").shortlist().isEmpty());
    }
}
