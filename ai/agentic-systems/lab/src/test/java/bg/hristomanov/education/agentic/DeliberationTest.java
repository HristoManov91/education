package bg.hristomanov.education.agentic;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import static bg.hristomanov.education.agentic.Deliberation.*;
import static org.junit.jupiter.api.Assertions.*;

class DeliberationTest {
    private static final Desire QUOTE = new Desire("quote", 1, Set.of("product"), Set.of("quoted"), List.of("price", "format"));
    private static final Desire RISK = new Desire("risk", 9, Set.of("risk-flag"), Set.of("risk-resolved"), List.of("review"));
    private static final List<Desire> DESIRES = List.of(QUOTE, RISK);

    @Test void newBeliefPreemptsLowerPriorityAtSafeBoundary() {
        assertEquals(Optional.of(QUOTE), reconsider(new Beliefs(Set.of("product")), DESIRES, Optional.empty()));
        assertEquals(Optional.of(RISK), reconsider(new Beliefs(Set.of("product","risk-flag")), DESIRES, Optional.of(QUOTE)));
        assertEquals(Optional.of(QUOTE), reconsider(new Beliefs(Set.of("product","risk-flag","risk-resolved")), DESIRES, Optional.of(RISK)));
    }

    @Test void noViableDesireIsNotProofOfGlobalGoal() {
        assertTrue(reconsider(new Beliefs(Set.of()), DESIRES, Optional.empty()).isEmpty());
        assertTrue(reconsider(new Beliefs(Set.of("product","quoted")), DESIRES, Optional.of(QUOTE)).isEmpty());
    }

    @Test void debateConvergesButSharedWrongAnswerStillFailsIndependentOracle() {
        DebateResult result = debate(List.of(history -> "wrong", history -> "wrong"), 3,
                history -> "wrong", "right"::equals);
        assertEquals(DebateStop.CONVERGED, result.stop());
        assertEquals(1, result.rounds().size());
        assertFalse(result.verified());
    }

    @Test void debateUsesPriorRoundOnlyAndStopsAtBound() {
        DebateResult result = debate(List.of(history -> {
                    assertTrue(history.size() < 2);
                    return "A" + history.size();
                }, history -> "B" + history.size()), 2,
                history -> "right", "right"::equals);
        assertEquals(DebateStop.ROUND_LIMIT, result.stop());
        assertEquals(List.of(new Round(List.of("A0","B0")), new Round(List.of("A1","B1"))), result.rounds());
        assertTrue(result.verified());
    }
}
