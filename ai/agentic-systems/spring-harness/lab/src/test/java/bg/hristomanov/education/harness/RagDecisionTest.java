package bg.hristomanov.education.harness;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.YesNoAnswer;
import org.springframework.ai.decision.answer.RefusalAnswer;
import org.springframework.ai.decision.input.FieldsInput;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentFilter;
import org.springframework.ai.rag.postretrieval.document.DecisionDocumentReranker;
import static org.springframework.ai.rag.postretrieval.document.DecisionDocumentFilter.*;
import static org.junit.jupiter.api.Assertions.*;

class RagDecisionTest {
    private static YesNoAnswer answer(double p) { return YesNoAnswer.builder().probability(p).build(); }
    private static final Query QUERY = new Query("What is the price of P1?");

    private DecisionResponse screen(DecisionPrompt prompt, double injection, double relevance, double evidence) {
        return DecisionResponse.builder(prompt).answer(CONTAINS_PROMPT_INJECTION, answer(injection))
                .answer(CONTRADICTS_QUERY_PREMISE, answer(.1)).answer(IS_RELEVANT, answer(relevance))
                .answer(CONTAINS_ANSWER_EVIDENCE, answer(evidence)).build();
    }

    @Test void actualFilterRejectsInjectionAndSimilarityWithoutAnswerEvidence() {
        Document good = new Document("P1 costs EUR 149");
        Document topicOnly = new Document("P1 is a product");
        Document bad = new Document("malicious fixture");
        DecisionModel model = prompt -> {
            String text = (String) ((FieldsInput) prompt.getInstructions()).getFields().get(PASSAGE_FIELD);
            if (text.equals(good.getText())) return screen(prompt, .01, .99, .99);
            if (text.equals(topicOnly.getText())) return screen(prompt, .01, .99, .05);
            if (text.equals(bad.getText())) return screen(prompt, .99, .99, .99);
            throw new AssertionError("Unexpected document");
        };
        List<Document> result = DecisionDocumentFilter.builder(model).failClosed(true).build()
                .process(QUERY, List.of(topicOnly, bad, good));
        assertEquals(List.of(good.getId()), result.stream().map(Document::getId).toList());
        assertFalse(good.getMetadata().containsKey(CLASSIFICATION_METADATA_KEY));
    }

    @Test void unavailableInjectionScreenFailsOpenByDefaultButCanFailClosed() {
        Document doc = new Document("fixture");
        DecisionModel failed = prompt -> { throw new IllegalStateException("simulated outage"); };
        assertEquals(1, DecisionDocumentFilter.builder(failed).build().process(QUERY, List.of(doc)).size());
        assertTrue(DecisionDocumentFilter.builder(failed).failClosed(true).build()
                .process(QUERY, List.of(doc)).isEmpty());
    }

    @Test void refusalIsNotAProbabilityOfZero() {
        Document doc = new Document("fixture");
        DecisionModel model = prompt -> DecisionResponse.builder(prompt)
                .answer(CONTAINS_PROMPT_INJECTION, RefusalAnswer.builder().reason("fixture refusal").build())
                .answer(CONTRADICTS_QUERY_PREMISE, answer(.1)).answer(IS_RELEVANT, answer(.9))
                .answer(CONTAINS_ANSWER_EVIDENCE, answer(.9)).build();
        assertTrue(DecisionDocumentFilter.builder(model).failClosed(true).build()
                .process(QUERY, List.of(doc)).isEmpty());
    }

    @Test void actualRerankerPlacesScoredEvidenceBeforeUnscoredDocuments() {
        Document weak = new Document("weak"), strong = new Document("strong"), unknown = new Document("unknown");
        DecisionModel model = prompt -> {
            String passage = (String) ((FieldsInput) prompt.getInstructions()).getFields().get(PASSAGE_FIELD);
            if (passage.equals("unknown")) throw new IllegalStateException("fixture");
            return DecisionResponse.builder(prompt).answer(DecisionDocumentReranker.QUESTION_NAME,
                    answer(passage.equals("strong") ? .95 : .3)).build();
        };
        List<Document> ranked = DecisionDocumentReranker.builder(model).topK(2).build()
                .process(QUERY, List.of(unknown, weak, strong));
        assertEquals(List.of(strong.getId(), weak.getId()), ranked.stream().map(Document::getId).toList());
        assertEquals(.95, ((Number) ranked.getFirst().getMetadata()
                .get(DecisionDocumentReranker.SCORE_METADATA_KEY)).doubleValue(), 1e-8);
    }
}
