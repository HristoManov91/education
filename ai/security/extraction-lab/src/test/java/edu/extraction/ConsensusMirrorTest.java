package edu.extraction;

import java.util.*;
import org.junit.jupiter.api.Test;
import static edu.extraction.Fixtures.*;
import static edu.extraction.Agreement.*;
import static org.junit.jupiter.api.Assertions.*;

class ConsensusMirrorTest {
    private final StrictInvoiceJson parser=new StrictInvoiceJson();
    private static Receipt response(String id,String json){return new Receipt(id,State.RETURNED,json);}
    private static Report compare(List<String> roster,List<Receipt> receipts) {
        try(var policy=new InvoicePolicy(CLOCK)){
            return Agreement.compare(roster,receipts,EXPECTED.keySet(),policy);
        }
    }

    @Test void majorityIsWholeNormalizedRecordWithFullDenominator(){
        var report=compare(List.of("a","b","c"),List.of(response("a",GOOD),
            response("b",NORMALIZED_VARIATION),response("c",WRONG)));
        assertEquals(3,report.valid());assertEquals(2,report.wholeRecordMode());
        assertEquals(2.0/3,report.recordAgreement());
        assertEquals(parser.parse(GOOD),report.quorum().orElseThrow());
        assertEquals(3,report.fieldModes().get("total"));
        assertEquals(2,report.fieldModes().get("currency"));
    }
    @Test void independentlyVotedFieldsDoNotEstablishWholeRecordQuorum(){
        var report=compare(List.of("a","b","c"),List.of(response("a",GOOD),
            response("b",WRONG),response("c",ONE_LINE.replace("\"EUR\"","\"USD\""))));
        assertEquals(3,report.valid());
        assertEquals(2,report.fieldModes().get("total"));
        assertEquals(2,report.fieldModes().get("currency"));
        assertEquals(1,report.wholeRecordMode());assertTrue(report.quorum().isEmpty());
    }
    @Test void errorsMissingDeniedAndInvalidCannotShrinkDenominator(){
        var report=compare(List.of("a","b","c","d","e","f","g"),List.of(
            response("a",GOOD),response("b",GOOD),new Receipt("c",State.ERROR,null),
            new Receipt("d",State.DENIED,null),response("e",WRONG_TOTAL),response("f","not-json")));
        assertEquals(7,report.expected());assertEquals(2,report.valid());assertEquals(2,report.invalid());
        assertEquals(1,report.errors());assertEquals(1,report.denied());assertEquals(1,report.missing());
        assertEquals(2.0/7,report.recordAgreement());assertTrue(report.quorum().isEmpty());
        assertEquals(2.0/7,report.fieldAgreement("line.L1.quantity"));
    }
    @Test void tiesAndNoValidProposalsAbstain(){
        var tie=compare(List.of("a","b","c","d"),List.of(response("a",GOOD),response("b",GOOD),
            response("c",WRONG),response("d",WRONG)));
        assertEquals(2,tie.wholeRecordMode());assertTrue(tie.quorum().isEmpty());
        var empty=compare(List.of("a","b"),List.of(new Receipt("a",State.ERROR,null)));
        assertEquals(0,empty.valid());assertEquals(0,empty.wholeRecordMode());
        assertEquals(0.0,empty.fieldAgreement("total"));assertTrue(empty.quorum().isEmpty());
    }
    @Test void duplicateOrUnknownParticipantCannotVote(){
        assertThrows(IllegalArgumentException.class,()->compare(List.of("a","a"),List.of(response("a",GOOD))));
        assertThrows(IllegalArgumentException.class,()->compare(List.of("a","b"),List.of(response("a",GOOD),response("a",GOOD))));
        assertThrows(IllegalArgumentException.class,()->compare(List.of("a","b"),List.of(response("extra",GOOD))));
        assertThrows(IllegalArgumentException.class,()->compare(List.of(),List.of()));
    }
    @Test void unanimousWrongProposalIsStableButNotSourceFaithful(){
        var report=compare(List.of("a","b","c"),List.of(response("a",WRONG),
            response("b",WRONG),response("c",WRONG)));
        assertEquals(1.0,report.recordAgreement());
        var invoice=report.quorum().orElseThrow();
        var mirror=SourceVerification.compare(DOCUMENT,review(),invoice,SourceVerification.reconstruct(invoice));
        assertTrue(mirror.roundTrip());assertFalse(mirror.faithful());
        assertEquals(Set.of("currency"),mirror.changed());
        assertFalse(SourceVerification.eligible(mirror,1.0));
    }
    @Test void quorumMustStillPassIndependentSourceGateBeforeExtractionAcceptance(){
        var roster=List.of("a","b","c");
        try(var policy=new InvoicePolicy(CLOCK)){
            var good=List.of(response("a",GOOD),response("b",NORMALIZED_VARIATION),response("c",WRONG));
            assertEquals(parser.parse(GOOD),Agreement.verifiedQuorum(DOCUMENT,review(),roster,good,policy).orElseThrow());
            var wrong=List.of(response("a",WRONG),response("b",WRONG),response("c",WRONG));
            assertTrue(Agreement.verifiedQuorum(DOCUMENT,review(),roster,wrong,policy).isEmpty());
            assertTrue(Agreement.verifiedQuorum(DOCUMENT,null,roster,good,policy).isEmpty());
            assertTrue(Agreement.verifiedQuorum(DOCUMENT+"changed",review(),roster,good,policy).isEmpty());
            assertTrue(Agreement.verifiedQuorum(DOCUMENT,review(),roster,List.of(response("a",GOOD)),policy).isEmpty());
        }
    }
    @Test void stabilityRequiresFrozenIdentityAndUsesPlannedTrialRoster(){
        var identity=new RunIdentity(SourceVerification.digest(DOCUMENT),"model-v1","harness-v1","prompt-v1","validator-v1","temperature-0/seed-1");
        var other=new RunIdentity(identity.sourceDigest(),identity.modelRevision(),identity.harnessRevision(),identity.promptRevision(),
            identity.validatorRevision(),"temperature-1/seed-1");
        try(var policy=new InvoicePolicy(CLOCK)){
            var trials=List.of(new Trial(identity,response("r1",GOOD)),new Trial(identity,response("r2",GOOD)),
                new Trial(identity,response("r3",ONE_LINE)),new Trial(identity,new Receipt("r4",State.ERROR,null)));
            var report=Agreement.stability(identity,List.of("r1","r2","r3","r4","r5"),trials,EXPECTED.keySet(),policy);
            assertEquals(2.0/5,report.recordAgreement());
            assertEquals(2.0/5,report.fieldAgreement("line.L2.quantity"));
            assertEquals(3.0/5,report.fieldAgreement("invoiceId"));
            assertEquals(1,report.errors());assertEquals(1,report.missing());
            assertThrows(IllegalArgumentException.class,()->Agreement.stability(identity,List.of("r1","r2"),
                List.of(new Trial(identity,response("r1",GOOD)),new Trial(other,response("r2",GOOD))),EXPECTED.keySet(),policy));
        }
    }
    @Test void independentSourceFactsAndExactRoundTripAreBothRequired(){
        var candidate=parser.parse(GOOD);
        var reconstructed=SourceVerification.reconstruct(candidate);
        assertEquals(EXPECTED,SourceVerification.readMirror(reconstructed));
        var mirror=SourceVerification.compare(DOCUMENT,review(),candidate,reconstructed);
        assertTrue(mirror.faithful());assertTrue(SourceVerification.eligible(mirror,0.8));
        assertTrue(SourceVerification.eligible(mirror,0.0),"advisory score is diagnostic, not authorization");
        var broken=SourceVerification.compare(DOCUMENT,review(),candidate,reconstructed.replace("total=36.00","total=37.00"));
        assertFalse(broken.roundTrip());assertFalse(SourceVerification.eligible(broken,1.0));
        assertFalse(SourceVerification.compare(DOCUMENT,review(),candidate,reconstructed+"total=36.00\n").roundTrip());
    }
    @Test void omittedLineAndUnsupportedFactsAreSeparatelyReported(){
        var omitted=parser.parse(ONE_LINE);
        var report=SourceVerification.compare(DOCUMENT,review(),omitted,SourceVerification.reconstruct(omitted));
        assertTrue(report.roundTrip());assertEquals(Set.of("line.L2.quantity","line.L2.unitPrice"),report.missing());
        assertEquals(Set.of("net","tax","total"),report.changed());assertFalse(report.faithful());
        var added=parser.parse(GOOD.replace("\"L2\"","\"L3\""));
        var renamed=SourceVerification.compare(DOCUMENT,review(),added,SourceVerification.reconstruct(added));
        assertEquals(Set.of("line.L2.quantity","line.L2.unitPrice"),renamed.missing());
        assertEquals(Set.of("line.L3.quantity","line.L3.unitPrice"),renamed.unsupported());
        assertTrue(renamed.changed().isEmpty());assertFalse(renamed.faithful());
    }
    @Test void staleReviewAndInvalidAdvisoryScoresCannotAuthorize(){
        var candidate=parser.parse(GOOD);var text=SourceVerification.reconstruct(candidate);
        var stale=SourceVerification.compare(DOCUMENT+"changed",review(),candidate,text);
        assertFalse(stale.bound());assertFalse(stale.faithful());
        assertFalse(SourceVerification.eligible(stale,1.0));
        var exact=SourceVerification.compare(DOCUMENT,review(),candidate,text);
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-0.01,1.01})
            assertThrows(IllegalArgumentException.class,()->SourceVerification.eligible(exact,invalid));
    }
}
