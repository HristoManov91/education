package bg.hristomanov.education.governed;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.ChoiceAnswer;
import org.springframework.ai.decision.question.ChoiceQuestion;
import static bg.hristomanov.education.governed.GovernedRuntime.*;

/** One typed recommendation after evidence retrieval. No tools, no approval, no financial decision. */
public final class DecisionAssessment implements Assessor {
    private final DecisionModel model;
    public DecisionAssessment(DecisionModel model) { this.model = Objects.requireNonNull(model); }

    @Override public Verdict assess(List<Evidence> evidence, List<ApprovedSkill> skills) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("evidence", evidence.stream().map(e -> Map.of("source", e.source().name(),
                "value", e.value(), "revision", e.sourceRevision(), "reference", e.reference())).toList());
        input.put("interpretation", skills.stream().map(s -> Map.of("name", s.metadata().name(),
                "version", s.metadata().version(), "body", s.body())).toList());
        DecisionPrompt prompt = DecisionPrompt.builder().fields(input)
                .question("recommendation", ChoiceQuestion.builder()
                        .text("Which review queue should handle this synthetic evidence?")
                        .option("REVIEW", "Analyst should review")
                        .option("NO_ACTION", "No further review suggested")
                        .option("ESCALATE", "Evidence needs specialist review").build())
                .build();
        try {
            DecisionResponse response = model.call(prompt);
            if (response.getAnswer("recommendation") instanceof ChoiceAnswer choice)
                return Verdict.valueOf(choice.getValue());
        } catch (RuntimeException unavailableOrInvalid) {
            // Explicit escalation, not a successful automated decision. No raw payload in error logs.
        }
        return Verdict.ESCALATE;
    }
}
