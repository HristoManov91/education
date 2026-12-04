package bg.hristomanov.education.ai.fleet;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static bg.hristomanov.education.ai.fleet.ReviewSynthesis.*;
import static org.junit.jupiter.api.Assertions.*;

class ReviewSynthesisTest {
    private Finding finding(String key, String reviewer, Severity severity) {
        return new Finding(key, reviewer, "head", severity, "source:42");
    }

    @Test void majorityIsNotProofAndSingleVerifiedCriticalIssueBlocks() {
        Summary summary = synthesize("head", List.of(
                finding("false-alarm", "A", Severity.HIGH), finding("false-alarm", "B", Severity.HIGH),
                finding("race", "C", Severity.CRITICAL)),
                Map.of("false-alarm", new Decision("head", Verdict.REJECTED, "negative reproduction"),
                        "race", new Decision("head", Verdict.VERIFIED, "race test")));
        assertEquals(Set.of("false-alarm"), summary.rejected());
        assertEquals(Set.of("race"), summary.blocking());
        assertEquals(2, summary.agreement().get("false-alarm"));
        assertFalse(summary.ready());
    }

    @Test void duplicatesFromSameReviewerDoNotInflateConsensus() {
        Finding a = finding("x", "A", Severity.HIGH);
        Summary summary = synthesize("head", List.of(a, a), Map.of());
        assertEquals(1, summary.agreement().get("x"));
        assertEquals(Set.of("x"), summary.unresolved());
    }

    @Test void staleAdjudicationIsUnresolvedAndStaleFindingRejected() {
        Summary summary = synthesize("head", List.of(finding("x", "A", Severity.LOW)),
                Map.of("x", new Decision("old", Verdict.REJECTED, "old test")));
        assertFalse(summary.ready());
        assertThrows(IllegalArgumentException.class, () -> synthesize("new",
                List.of(finding("x", "A", Severity.LOW)), Map.of()));
    }

    @Test void highestClaimedSeverityUsedUntilEvidenceReconciled() {
        Summary summary = synthesize("head", List.of(finding("x", "A", Severity.LOW),
                finding("x", "B", Severity.HIGH)), Map.of("x", new Decision("head", Verdict.VERIFIED, "repro")));
        assertEquals(Set.of("x"), summary.blocking());
    }

    @Test void verifiedLowFollowUpAndRejectedFindingsDoNotBlock() {
        Summary summary = synthesize("head", List.of(finding("x", "A", Severity.LOW),
                finding("y", "B", Severity.CRITICAL)), Map.of(
                "x", new Decision("head", Verdict.VERIFIED, "minor finding"),
                "y", new Decision("head", Verdict.REJECTED, "independent test")));
        assertEquals(Set.of("x"), summary.followUp());
        assertEquals(Set.of("y"), summary.rejected());
        assertTrue(summary.ready());
    }
}
