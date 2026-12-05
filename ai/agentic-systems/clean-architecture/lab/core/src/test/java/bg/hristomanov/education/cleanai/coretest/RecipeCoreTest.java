package bg.hristomanov.education.cleanai.coretest;

import bg.hristomanov.education.cleanai.application.ImportRecipeUseCase;
import bg.hristomanov.education.cleanai.application.PublishRecipeUseCase;
import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort.ExtractionFailed;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeCoreTest {
    private static Recipe recipe() {
        return new Recipe("Pasta", Recipe.Kind.PASTA, List.of("tomato", "pasta"), "Mix");
    }

    @Test void pureCorePreviewUsesOnlyExtractionPort() {
        AtomicInteger calls = new AtomicInteger();
        RecipeDocument document = new RecipeDocument(new byte[]{1}, "image/png");
        ImportRecipeUseCase useCase = new ImportRecipeUseCase(input -> {
            assertSame(document, input);
            calls.incrementAndGet();
            return recipe();
        });
        assertEquals(recipe(), useCase.preview(document));
        assertEquals(1, calls.get());
    }

    @Test void separatePublicationUseCaseAcceptsOnlyReviewedDomainValue() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        Recipe reviewed = recipe();
        AtomicInteger writes = new AtomicInteger();
        PublishRecipeUseCase publish = new PublishRecipeUseCase((key, value) -> {
            assertEquals(id, key);
            assertEquals(reviewed, value);
            writes.incrementAndGet();
        });
        ImportRecipeUseCase preview = new ImportRecipeUseCase(input -> reviewed);
        assertEquals(reviewed, preview.preview(new RecipeDocument(new byte[]{1}, "image/png")));
        assertEquals(0, writes.get());
        publish.publish(id, reviewed);
        assertEquals(1, writes.get());
    }

    @Test void nullExtractionDoesNotBecomeAValidProposal() {
        assertThrows(ExtractionFailed.class, () -> new ImportRecipeUseCase(input -> null)
                .preview(new RecipeDocument(new byte[]{1}, "image/png")));
    }

    @Test void domainRejectsPizzaWithForbiddenIngredientIndependentOfModel() {
        assertThrows(IllegalArgumentException.class, () ->
                new Recipe("Pizza", Recipe.Kind.PIZZA, List.of("tomato", " PINEAPPLE "), "Bake"));
        assertEquals(List.of("pineapple"), new Recipe("Fruit", Recipe.Kind.OTHER,
                List.of("pineapple"), "Serve").ingredients());
    }

    @Test void recipeValidationAndDefensiveCopiesKeepDomainInvariants() {
        List<String> mutable = new ArrayList<>(List.of(" tomato "));
        Recipe value = new Recipe(" Pasta ", Recipe.Kind.PASTA, mutable, " Mix ");
        mutable.clear();
        assertEquals("Pasta", value.title());
        assertEquals(List.of("tomato"), value.ingredients());
        assertThrows(UnsupportedOperationException.class, () -> value.ingredients().add("other"));
        assertThrows(IllegalArgumentException.class, () ->
                new Recipe("", Recipe.Kind.PASTA, List.of("tomato"), "Mix"));
        assertThrows(IllegalArgumentException.class, () ->
                new Recipe("Pasta", Recipe.Kind.PASTA, List.of(), "Mix"));
        assertThrows(IllegalArgumentException.class, () ->
                new Recipe("Pasta", Recipe.Kind.PASTA, List.of("tomato"), "x".repeat(2001)));
    }

    @Test void documentDefensivelyCopiesAndRejectsUnsupportedOrOversizedInput() {
        byte[] source = {1, 2};
        RecipeDocument document = new RecipeDocument(source, "image/png");
        source[0] = 9;
        document.bytes()[1] = 9;
        assertArrayEquals(new byte[]{1, 2}, document.bytes());
        assertThrows(IllegalArgumentException.class, () -> new RecipeDocument(new byte[0], "image/png"));
        assertThrows(IllegalArgumentException.class, () -> new RecipeDocument(new byte[]{1}, "image/jpeg"));
        assertThrows(IllegalArgumentException.class, () ->
                new RecipeDocument(new byte[RecipeDocument.MAX_BYTES + 1], "image/png"));
    }
}
