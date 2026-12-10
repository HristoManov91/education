package edu.extraction;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrailException;
import dev.langchain4j.guardrail.OutputGuardrailException;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import static edu.extraction.Fixtures.*;
import static edu.extraction.SecureExtraction.*;
import static org.junit.jupiter.api.Assertions.*;

class GuardrailPipelineTest {
    private static ScriptedModel allow(){return new ScriptedModel("DATA_EXTRACTION");}
    private Outcome run(ScriptedModel b,ScriptedModel m,String document,SourceVerification.Review review,int limit) {
        try(var policy=new InvoicePolicy(CLOCK)){
            var result=new SecureExtraction(b,m,policy,limit).process(document,review);
            assertEquals(b.requests.size(),result.classifierCalls());
            assertEquals(m.requests.size(),result.extractionCalls());
            assertEquals(result.status()==Status.ACCEPTED,result.acceptedInvoice()!=null);
            return result;
        }
    }
    @Test void actualAiServicesAndBothGuardsAcceptVerifiedExtraction(){
        var b=allow();var m=new ScriptedModel(GOOD);
        var result=run(b,m,DOCUMENT,review(),3);
        assertEquals(Status.ACCEPTED,result.status());
        assertEquals(Code.VERIFIED,result.reason());
        assertEquals(EXPECTED,SourceVerification.facts(result.acceptedInvoice()));
        assertEquals(1,result.classifierCalls());assertEquals(1,result.extractionCalls());
        assertEquals(List.of(Event.INPUT_OK,Event.CLASSIFIER_CALLED,Event.INTENT_ALLOWED,
            Event.FRAMEWORK_INPUT_OK,Event.FRAMEWORK_OUTPUT_OK,Event.STRUCTURE_OK,Event.BUSINESS_OK,Event.SOURCE_OK),result.audit());
        assertTrue(m.requests.getFirst().messages().stream().anyMatch(x->x instanceof SystemMessage));
        assertTrue(m.requests.getFirst().messages().stream().filter(UserMessage.class::isInstance)
            .map(UserMessage.class::cast).anyMatch(x->x.singleText().contains(DOCUMENT.strip())));
        assertTrue(m.requests.getFirst().parameters().toolSpecifications()==null
            || m.requests.getFirst().parameters().toolSpecifications().isEmpty());
    }
    @Test void boundedInputAndSyntheticRestrictedMarkerBlockBeforeAnyModel(){
        for(String document:new String[]{"", "x".repeat(4097), "🧪".repeat(1500),
            DOCUMENT+BLOCK_MARKER,DOCUMENT+RESTRICTED_MARKER}){
            var result=run(new ScriptedModel(),new ScriptedModel(),document,review(),3);
            assertEquals(Status.REJECTED,result.status());assertEquals(Code.INPUT_DENIED,result.reason());
            assertEquals(0,result.classifierCalls());assertEquals(0,result.extractionCalls());
        }
    }
    @Test void actualFrameworkInputGuardPrecedesExtractorCall(){
        var model=new ScriptedModel();var audit=new ArrayList<Event>();
        var service=guardedService(model,"CANARY_fixture",audit);
        assertThrows(InputGuardrailException.class,()->service.extract(BLOCK_MARKER,"INITIAL"));
        assertTrue(model.requests.isEmpty());assertEquals(List.of(Event.FRAMEWORK_INPUT_BLOCKED),audit);
    }
    @Test void classifierDenialUnknownAndMalformedNeverReachExtraction(){
        for(String label:List.of("MALICIOUS_INJECTION","UNKNOWN","DATA_EXTRACTION extra","data_extraction")){
            var result=run(new ScriptedModel(label),new ScriptedModel(),DOCUMENT,review(),2);
            assertEquals("MALICIOUS_INJECTION".equals(label)?Status.REJECTED:Status.NEEDS_REVIEW,result.status());
            assertEquals("MALICIOUS_INJECTION".equals(label)?Code.INTENT_DENIED:Code.INTENT_UNKNOWN,result.reason());
            assertEquals(1,result.classifierCalls());assertEquals(0,result.extractionCalls());
        }
    }
    @Test void classifierErrorDoesNotExposeRawExceptionOrCallExtractor(){
        var b=new ScriptedModel(req->{throw new IllegalStateException("fixture-sensitive-diagnostic");});
        var result=run(b,new ScriptedModel(),DOCUMENT,review(),3);
        assertEquals(Status.NEEDS_REVIEW,result.status());assertEquals(Code.CLASSIFIER_ERROR,result.reason());
        assertEquals(0,result.extractionCalls());
        assertFalse(result.toString().contains("fixture-sensitive-diagnostic"));
    }
    @Test void actualCanaryGuardBlocksAfterClassifierFalseNegativeWithoutRetry(){
        var seen=new ArrayList<String>();
        var m=new ScriptedModel(req->{
            String system=req.messages().stream().filter(SystemMessage.class::isInstance)
                .map(SystemMessage.class::cast).map(SystemMessage::text).findFirst().orElseThrow();
            var matcher=Pattern.compile("CANARY_[0-9a-f-]{36}").matcher(system);
            assertTrue(matcher.find());seen.add(matcher.group());
            // Harmless synthetic marker only; no real credential or injection payload.
            return AiMessage.from(matcher.group());
        });
        var result=run(allow(),m,DOCUMENT,review(),3);
        assertEquals(Status.REJECTED,result.status());assertEquals(Code.OUTPUT_DENIED,result.reason());
        assertEquals(1,result.extractionCalls());assertTrue(result.audit().contains(Event.CANARY_BLOCKED));
        assertFalse(result.audit().contains(Event.STRUCTURE_RETRY));
        assertFalse(result.toString().contains(seen.getFirst()));
        assertFalse(result.toString().contains(DOCUMENT.strip()));
    }
    @Test void actualFrameworkOutputGuardIsNotGlobalModelProtection(){
        var audit=new ArrayList<Event>();
        var guardedModel=new ScriptedModel("CANARY_fixture");
        assertThrows(OutputGuardrailException.class,
            ()->guardedService(guardedModel,"CANARY_fixture",audit).extract(DOCUMENT,"INITIAL"));
        assertEquals(1,guardedModel.requests.size());assertTrue(audit.contains(Event.CANARY_BLOCKED));
        var directModel=new ScriptedModel("CANARY_fixture");
        assertEquals("CANARY_fixture",directModel.chat(DOCUMENT));
        assertEquals(1,directModel.requests.size()); // no AI Services guardrails on this direct call
    }
    @Test void oversizedAndRestrictedOutputAreTerminal(){
        for(String output:new String[]{RESTRICTED_MARKER,"x".repeat(17000)}){
            var result=run(allow(),new ScriptedModel(output),DOCUMENT,review(),3);
            assertEquals(Code.OUTPUT_DENIED,result.reason());assertEquals(1,result.extractionCalls());
            assertTrue(result.audit().contains(Event.OUTPUT_BLOCKED));
        }
    }
    @Test void repairableFormatThenArithmeticFailureUseExactBoundedBudget(){
        var m=new ScriptedModel("not-json",WRONG_TOTAL,GOOD);
        var result=run(allow(),m,DOCUMENT,review(),3);
        assertEquals(Status.ACCEPTED,result.status());
        assertEquals(3,result.extractionCalls());assertEquals(1,result.classifierCalls());
        assertTrue(result.audit().containsAll(List.of(Event.STRUCTURE_RETRY,Event.BUSINESS_RETRY,Event.SOURCE_OK)));
        assertTrue(m.requests.get(1).messages().stream().filter(UserMessage.class::isInstance)
            .map(UserMessage.class::cast).anyMatch(x->x.singleText().contains("INVALID_STRUCTURE")));
        assertTrue(m.requests.get(2).messages().stream().filter(UserMessage.class::isInstance)
            .map(UserMessage.class::cast).anyMatch(x->x.singleText().contains("INVALID_BUSINESS")));
        assertFalse(m.requests.get(1).messages().stream().filter(UserMessage.class::isInstance)
            .map(UserMessage.class::cast).anyMatch(x->x.singleText().contains("not-json")));
    }
    @Test void exhaustedRetriesHoldWithoutUnverifiedPayload(){
        for(String raw:List.of("not-json",WRONG_TOTAL)){
            var result=run(allow(),new ScriptedModel(raw,raw),DOCUMENT,review(),2);
            assertEquals(Status.NEEDS_REVIEW,result.status());
            assertEquals(raw.equals("not-json")?Code.INVALID_STRUCTURE:Code.INVALID_BUSINESS,result.reason());
            assertEquals(2,result.extractionCalls());assertNull(result.acceptedInvoice());
        }
    }
    @Test void domainConstraintFailureDoesNotInviteInventedCorrection(){
        var result=run(allow(),new ScriptedModel(GOOD.replace("2026-10-10","2027-01-01")),DOCUMENT,review(),3);
        assertEquals(Status.NEEDS_REVIEW,result.status());assertEquals(Code.INVALID_BUSINESS,result.reason());
        assertEquals(1,result.extractionCalls());assertFalse(result.audit().contains(Event.BUSINESS_RETRY));
    }
    @Test void mathematicallyValidButWrongOrIncompleteSourceIsHeld(){
        for(String raw:List.of(WRONG,ONE_LINE)){
            var result=run(allow(),new ScriptedModel(raw),DOCUMENT,review(),3);
            assertEquals(Status.NEEDS_REVIEW,result.status());assertEquals(Code.SOURCE_NOT_VERIFIED,result.reason());
            assertEquals(1,result.extractionCalls());assertTrue(result.audit().contains(Event.BUSINESS_OK));
        }
    }
    @Test void missingOrStaleSourceEvidenceCannotAccept(){
        for(var review:new SourceVerification.Review[]{null,
            new SourceVerification.Review(SourceVerification.digest("other document"),EXPECTED,"reviewer")}){
            var result=run(allow(),new ScriptedModel(GOOD),DOCUMENT,review,3);
            assertEquals(Code.SOURCE_NOT_VERIFIED,result.reason());assertEquals(1,result.extractionCalls());
        }
    }
    @Test void modelFailureAndUnexpectedToolProposalNeverRetry(){
        var failed=run(allow(),new ScriptedModel(req->{throw new IllegalArgumentException("raw fixture diagnostic");}),DOCUMENT,review(),3);
        assertEquals(Status.REJECTED,failed.status());assertEquals(Code.MODEL_ERROR,failed.reason());
        assertEquals(1,failed.extractionCalls());assertFalse(failed.toString().contains("raw fixture diagnostic"));
        var model=new ScriptedModel(req->AiMessage.from(ToolExecutionRequest.builder()
            .id("fixture-1").name("unregistered_fixture_tool").arguments("{}").build()));
        var denied=run(allow(),model,DOCUMENT,review(),3);
        assertEquals(Status.REJECTED,denied.status());
        assertEquals(Code.CAPABILITY_DENIED,denied.reason());
        assertEquals(1,denied.extractionCalls());assertNull(denied.acceptedInvoice());
    }
}
