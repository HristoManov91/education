package bg.hristomanov.education.governed;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static bg.hristomanov.education.governed.TrajectoryKnowledge.*;
import static org.junit.jupiter.api.Assertions.*;

class TrajectoryKnowledgeTest {
    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    private static final Context V2 = new Context("tenant-a", "exposure", "v2", "policy-2");
    private static final List<String> SHORT = List.of("filter", "search");
    private static final List<String> LONG = List.of("search", "retry", "filter", "search");

    private Trial trial(String id, List<String> operations, Outcome outcome, long tokens) {
        return new Trial(id, "case-" + id, V2, operations, outcome, tokens, "evidence-" + id);
    }

    private List<Trial> discovery() {
        return List.of(trial("d1", SHORT, Outcome.VERIFIED_SUCCESS, 50),
                trial("d2", SHORT, Outcome.VERIFIED_SUCCESS, 60),
                trial("d3", LONG, Outcome.VERIFIED_SUCCESS, 150),
                trial("d4", LONG, Outcome.VERIFIED_SUCCESS, 200),
                trial("d5", LONG, Outcome.VERIFIED_FAILURE, 210));
    }

    @Test void moreSimilarObsoleteCrossTenantAndUnverifiedMemoriesCannotWin() {
        List<Memory> memories = List.of(
                new Memory("v1", new Context("tenant-a", "exposure", "v1", "policy-2"), NOW.plusSeconds(60), true, "e1", .98),
                new Memory("other-tenant", new Context("tenant-b", "exposure", "v2", "policy-2"), NOW.plusSeconds(60), true, "e2", .99),
                new Memory("old-policy", new Context("tenant-a", "exposure", "v2", "policy-1"), NOW.plusSeconds(60), true, "e3", .97),
                new Memory("unverified", V2, NOW.plusSeconds(60), false, "e4", 1),
                new Memory("expired", V2, NOW, true, "e5", 1),
                new Memory("right", V2, NOW.plusSeconds(60), true, "e6", .91));
        assertEquals("right", recall(V2, memories, NOW).orElseThrow().id());
        assertTrue(recall(V2, memories.subList(0, 5), NOW).isEmpty());
    }

    @Test void candidateIsBasedOnVerifiedOutcomesNotPopularityOrSuccessOnlyLogs() {
        Candidate candidate = discover(V2, discovery(), 2).orElseThrow();
        assertEquals(SHORT, candidate.operations());
        assertEquals(List.of("d1", "d2"), candidate.discoveryRuns());
        assertEquals(110, candidate.totalTokens());
        assertTrue(discover(V2, List.of(trial("a", SHORT, Outcome.VERIFIED_SUCCESS, 10),
                trial("b", SHORT, Outcome.UNKNOWN, 10)), 2).isEmpty());
    }

    @Test void independentHeldOutReplayIsRequiredBeforeCandidateReview() {
        List<Trial> discovery = discovery();
        Candidate candidate = discover(V2, discovery, 2).orElseThrow();
        assertTrue(validate(V2, discovery, List.of(trial("h1", SHORT, Outcome.VERIFIED_SUCCESS, 55),
                trial("h2", SHORT, Outcome.VERIFIED_SUCCESS, 45)), candidate, 2, 2).eligibleForReview());
        assertFalse(validate(V2, discovery, List.of(trial("h1", SHORT, Outcome.VERIFIED_SUCCESS, 55),
                trial("h2", SHORT, Outcome.VERIFIED_FAILURE, 45)), candidate, 2, 2).eligibleForReview());
        assertFalse(validate(V2, discovery, List.of(trial("h1", SHORT, Outcome.VERIFIED_SUCCESS, 55)),
                candidate, 2, 2).eligibleForReview());
    }

    @Test void reusedCaseOrRunCannotLeakIntoIndependentValidation() {
        List<Trial> discovery = discovery();
        Candidate candidate = discover(V2, discovery, 2).orElseThrow();
        Trial sameCase = new Trial("new-id", "case-d1", V2, SHORT, Outcome.VERIFIED_SUCCESS, 50, "evidence");
        assertThrows(IllegalArgumentException.class, () ->
                validate(V2, discovery, List.of(sameCase), candidate, 2, 2));
        assertThrows(IllegalArgumentException.class, () -> discover(V2, List.of(discovery.getFirst(), discovery.getFirst()), 2));
    }

    @Test void cannotPromoteDifferentSequenceOrIncompatibleContextUsingHeldOutResults() {
        List<Trial> discovery = discovery();
        Candidate candidate = discover(V2, discovery, 2).orElseThrow();
        Candidate invented = new Candidate(V2, LONG, candidate.discoveryRuns(), candidate.totalTokens());
        List<Trial> holdout = List.of(trial("h1", SHORT, Outcome.VERIFIED_SUCCESS, 55),
                trial("h2", SHORT, Outcome.VERIFIED_SUCCESS, 45));
        assertThrows(IllegalArgumentException.class, () -> validate(V2, discovery, holdout, invented, 2, 2));
        assertFalse(validate(V2, discovery, List.of(trial("h1", LONG, Outcome.VERIFIED_SUCCESS, 55),
                trial("h2", SHORT, Outcome.VERIFIED_SUCCESS, 45)), candidate, 2, 2).eligibleForReview());
    }
}
