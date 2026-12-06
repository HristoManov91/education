package bg.hristomanov.education.sme;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springaicommunity.decision.judge.*;
import org.springaicommunity.decision.test.StubDecisionModel;
import org.springframework.ai.decision.question.YesNoQuestion;
import org.springframework.ai.decision.question.ScoreQuestion;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import static org.springaicommunity.decision.test.StubDecisionModel.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springaicommunity.decision.judge.DecisionFinding.Outcome.*;

class JudgeTest {
    static final String EXPECTED="edu.fixture:docs:1.10.0|StableApi|read()|PRESENT";
    static DecisionJudge judge(StubDecisionModel model,boolean failFast){
        return DecisionJudge.builder(model)
            .check("exact",in->Objects.equals(in.expected(),in.answer()),"Reference mismatch")
            .yesNo("grounded",YesNoQuestion.builder().text("Does assistant_answer agree with expected_output?").build(),.7)
            .score("complete",ScoreQuestion.builder().text("How complete is assistant_answer?")
                .level("Missing").level("Partial").level("Complete").build(),2.0)
            .minConfidence(.6).failFast(failFast).failOnInconclusive(false).failOnError(false).build();
    }
    static DecisionJudgeInput input(String answer){
        return DecisionJudgeInput.builder().question("Inspect fixture API").answer(answer).expected(EXPECTED).build();
    }
    static Map<String,org.springframework.ai.decision.answer.DecisionAnswer> pass(){
        return Map.of("grounded",yesNo(.9),"complete",score(2.0,.9,0,0,1));
    }
    static boolean strict(DecisionVerdict v){
        return v.passed()&&v.findings().size()==3&&v.findings().stream().allMatch(x->x.outcome()==PASSED);
    }
    @Test void actualTypedJudgeBatchesQuestionsAndLocalCriterionPasses(){
        var model=new StubDecisionModel();model.respondWith(pass());
        var v=judge(model,false).judge(input(EXPECTED));
        assertTrue(strict(v),v.summary());assertEquals(1,model.prompts().size());model.verify();
        assertNull(v.findings().stream().filter(x->x.name().equals("exact")).findFirst().orElseThrow().answer());
    }
    @Test void actualLocalCheckVetoesPositiveSemanticAnswers(){
        var m=new StubDecisionModel();m.respondWith(pass());var v=judge(m,false).judge(input("invented API"));
        assertFalse(strict(v));assertTrue(v.findings().stream().anyMatch(x->x.name().equals("exact")&&x.outcome()==FAILED));m.verify();
    }
    @Test void actualFailFastSkipsModelAndNotApplicableIsNotPass(){
        var m=new StubDecisionModel();var v=judge(m,true).judge(input("wrong"));
        assertFalse(strict(v));assertTrue(m.prompts().isEmpty());assertFalse(v.notApplicable().isEmpty());m.verify();
    }
    @Test void actualProbabilityBoundaryFailsBelowThreshold(){
        var m=new StubDecisionModel();m.respondWith(Map.of("grounded",yesNo(.69),"complete",score(2.0,.9,0,0,1)));
        var v=judge(m,false).judge(input(EXPECTED));assertFalse(strict(v));assertTrue(v.findings().stream().anyMatch(x->x.name().equals("grounded")&&x.outcome()==FAILED));m.verify();
    }
    @Test void actualInconclusiveAndRefusalAreNotMandatoryPass(){
        var m=new StubDecisionModel();m.respondWith(Map.of("grounded",yesNo(.95),"complete",score(1.5,.51,0,.5,.5)));
        var v=judge(m,false).judge(input(EXPECTED));assertFalse(strict(v));assertTrue(v.findings().stream().anyMatch(x->x.outcome()==INCONCLUSIVE),v.summary());m.verify();
        var refused=new StubDecisionModel();refused.respondWith(Map.of("grounded",refusal("policy"),"complete",score(2.0,.9,0,0,1)));
        var r=judge(refused,false).judge(input(EXPECTED));assertFalse(strict(r));assertTrue(r.findings().stream().anyMatch(x->x.outcome()==ERROR),r.summary());refused.verify();
    }
    public record ChatVerdict(boolean consistent,boolean complete){}
    static ChatModel response(String text,AtomicInteger calls){
        return p->{calls.incrementAndGet();return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));};
    }
    static boolean chatJudge(String answer,String output,AtomicInteger calls){
        // Require explicit hard check; typed JSON verdict is not authorization.
        try{
            var v=ChatClient.builder(response(output,calls)).build().prompt("Reference: "+EXPECTED+"; candidate: "+answer)
                .call().entity(ChatVerdict.class);
            return EXPECTED.equals(answer)&&v!=null&&v.consistent()&&v.complete();
        }catch(RuntimeException e){return false;}
    }
    @Test void actualChatClientStructuredJudgeCannotOverrideHardOracle(){
        var calls=new AtomicInteger();
        assertTrue(chatJudge(EXPECTED,"{\"consistent\":true,\"complete\":true}",calls));
        assertFalse(chatJudge("wrong","{\"consistent\":true,\"complete\":true}",calls));assertEquals(2,calls.get());
    }
    @Test void malformedOrMissingChatVerdictDoesNotPass(){
        var calls=new AtomicInteger();
        assertFalse(chatJudge(EXPECTED,"not json",calls));assertFalse(chatJudge(EXPECTED,"{\"consistent\":true}",calls));assertEquals(2,calls.get());
    }
}
