package bg.hristomanov.education.cleanai.application;

import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.in.RecipePublisher;
import bg.hristomanov.education.cleanai.port.out.RecipeCatalogPort;
import java.util.Objects;
import java.util.UUID;

/** Separate use case, only for a trusted, independently reviewed recipe. */
public final class PublishRecipeUseCase implements RecipePublisher {
    private final RecipeCatalogPort catalog;

    public PublishRecipeUseCase(RecipeCatalogPort catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    @Override public void publish(UUID id, Recipe reviewed) {
        catalog.save(Objects.requireNonNull(id), Objects.requireNonNull(reviewed));
    }
}
