package bg.hristomanov.education.agentic;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static bg.hristomanov.education.agentic.DecisionPolicies.*;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPoliciesTest {
    private static final Set<Specialist> ALL = Set.of(Specialist.values());
    private static final Map<Specialist, Double> SCORES = Map.of(
            Specialist.BILLING, .81, Specialist.SUPPORT, .74, Specialist.SALES, .19);

    @Test void multiIntentIncludesThresholdAndHonorsIndependentAuthorization() {
        assertEquals(List.of(Specialist.BILLING, Specialist.SUPPORT), route(SCORES, ALL, .74));
        assertEquals(List.of(Specialist.BILLING), route(SCORES, Set.of(Specialist.BILLING), .5));
        assertTrue(route(SCORES, ALL, .9).isEmpty());
    }

    @Test void rejectsMissingScoresInvalidProbabilityAndThreshold() {
        assertThrows(IllegalArgumentException.class, () -> route(Map.of(Specialist.BILLING, .8), ALL, .5));
        assertThrows(IllegalArgumentException.class, () -> route(
                Map.of(Specialist.BILLING, Double.NaN, Specialist.SUPPORT, .7, Specialist.SALES, .2), ALL, .5));
        assertThrows(IllegalArgumentException.class, () -> route(SCORES, ALL, 1.0));
    }

    @Test void thresholdTradeoffIsMeasuredAgainstIndependentLabels() {
        List<Label> labels = List.of(new Label(true, .9), new Label(true, .6),
                new Label(false, .7), new Label(false, .2));
        Confusion low = evaluate(labels, .5);
        assertEquals(new Confusion(2, 1, 0, 1), low);
        assertEquals(2.0 / 3, low.precision(), 1e-10);
        assertEquals(1.0, low.recall());
        assertEquals(new Confusion(1, 0, 1, 2), evaluate(labels, .8));
        assertTrue(Double.isNaN(evaluate(labels, .95).precision()));
    }

    @Test void votingRequiresAllNamedCriticsAndValidRange() {
        assertEquals(255, sumScores(Map.of("style", 80, "originality", 85, "engagement", 90)));
        assertThrows(IllegalArgumentException.class, () -> sumScores(Map.of("style", 80)));
        assertThrows(IllegalArgumentException.class, () ->
                sumScores(Map.of("style", 101, "originality", 85, "engagement", 90)));
    }

    @Test void adaptiveEditingEscalatesAtExactThresholdAndStopsAtVerifiedGoal() {
        EditingResult r = revise(new Review(233, false), 3, 10, 2, 5,
                (model, iteration) -> iteration == 1 ? new Review(234, true) : new Review(255, true));
        assertEquals(List.of(Model.BASE, Model.ENHANCED), r.edits());
        assertEquals(7, r.spent());
        assertEquals(Stop.QUALITY_REACHED, r.stop());
    }

    @Test void highScoreWithoutIndependentVerificationCannotEndSuccessfully() {
        EditingResult r = revise(new Review(270, false), 1, 5, 2, 5,
                (model, iteration) -> new Review(280, false));
        assertEquals(Stop.ITERATIONS, r.stop());
        assertEquals(List.of(Model.ENHANCED), r.edits());
    }

    @Test void totalBudgetPreventsEscalationBeforeEditorInvocation() {
        EditingResult r = revise(new Review(234, true), 3, 4, 2, 5, (model, iteration) -> {
            fail("No budget for enhanced round"); return new Review(255, true);
        });
        assertEquals(Stop.BUDGET, r.stop());
        assertEquals(0, r.spent());
    }

    @Test void verifiedInitialGoalAvoidsUnnecessaryModelCall() {
        EditingResult r = revise(new Review(255, true), 0, 0, 2, 5, (model, iteration) -> {
            fail("Already satisfied"); return new Review(0, false);
        });
        assertEquals(Stop.QUALITY_REACHED, r.stop());
        assertTrue(r.edits().isEmpty());
    }
}
