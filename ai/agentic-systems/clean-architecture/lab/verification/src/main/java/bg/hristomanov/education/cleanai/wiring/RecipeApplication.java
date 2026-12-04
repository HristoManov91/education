package bg.hristomanov.education.cleanai.wiring;

import bg.hristomanov.education.cleanai.adapterjdbc.TransactionalRecipePublisher;
import bg.hristomanov.education.cleanai.application.ImportRecipeUseCase;
import bg.hristomanov.education.cleanai.application.PublishRecipeUseCase;
import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.in.RecipePublisher;
import bg.hristomanov.education.cleanai.port.out.RecipeCatalogPort;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort;
import java.util.UUID;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Composition root: outside callers must not hold an ambient Spring transaction.
 * Authentication and explicit human approval are provided by the caller.
 */
public final class RecipeApplication {
    private final ImportRecipeUseCase importer;
    private final RecipePublisher publisher;

    public RecipeApplication(RecipeExtractionPort extraction, RecipeCatalogPort catalog,
                             TransactionTemplate transactions) {
        this.importer = new ImportRecipeUseCase(extraction);
        this.publisher = new TransactionalRecipePublisher(new PublishRecipeUseCase(catalog), transactions);
    }

    public Recipe preview(RecipeDocument document) {
        requireNoAmbientTransaction();
        return importer.preview(document);
    }

    public void publish(UUID id, Recipe reviewed) {
        requireNoAmbientTransaction();
        publisher.publish(id, reviewed);
    }

    private static void requireNoAmbientTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Start recipe operation outside an ambient Spring transaction");
    }
}
