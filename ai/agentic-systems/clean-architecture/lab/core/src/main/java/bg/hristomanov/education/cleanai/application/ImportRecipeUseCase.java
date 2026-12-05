package bg.hristomanov.education.cleanai.application;

import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort;
import java.util.Objects;

/** Prepare a validated proposal. No persistence port or transaction. */
public final class ImportRecipeUseCase {
    private final RecipeExtractionPort extraction;

    public ImportRecipeUseCase(RecipeExtractionPort extraction) {
        this.extraction = Objects.requireNonNull(extraction);
    }

    public Recipe preview(RecipeDocument document) {
        Recipe candidate = extraction.extract(Objects.requireNonNull(document));
        if (candidate == null) throw new RecipeExtractionPort.ExtractionFailed();
        return candidate;
    }
}
