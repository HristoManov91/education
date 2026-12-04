package bg.hristomanov.education.cleanai.port.in;

import bg.hristomanov.education.cleanai.domain.Recipe;
import java.util.UUID;

/** Called by a trusted application boundary after explicit user review, not exposed to the model. */
@FunctionalInterface
public interface RecipePublisher {
    void publish(UUID id, Recipe reviewed);
}
