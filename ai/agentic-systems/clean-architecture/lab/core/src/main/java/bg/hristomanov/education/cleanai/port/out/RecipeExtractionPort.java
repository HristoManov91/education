package bg.hristomanov.education.cleanai.port.out;

import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;

/** No ChatClient, ChatModel, provider SDK, JSON or persistence types in this contract. */
@FunctionalInterface
public interface RecipeExtractionPort {
    Recipe extract(RecipeDocument document);

    final class ExtractionFailed extends RuntimeException {
        public ExtractionFailed() { super("Recipe extraction unavailable or invalid"); }
    }
}
