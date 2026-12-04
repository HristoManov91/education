package bg.hristomanov.education.cleanai.verification;

import bg.hristomanov.education.cleanai.adapterai.SpringAiRecipeExtractor;
import bg.hristomanov.education.cleanai.adapterjdbc.JdbcRecipeCatalog;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort.ExtractionFailed;
import bg.hristomanov.education.cleanai.wiring.RecipeApplication;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static bg.hristomanov.education.cleanai.verification.RecipeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class PostgresRecipePublicationIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private DriverManagerDataSource source;
    private JdbcTemplate db;
    private TransactionTemplate tx;

    @BeforeEach void schema() {
        source = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        db = new JdbcTemplate(source);
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        Flyway flyway = Flyway.configure().dataSource(source).locations("classpath:db/aca").load();
        flyway.migrate();
        assertTrue(flyway.validateWithResult().validationSuccessful);
        db.execute("ALTER TABLE aca_ingredient DROP CONSTRAINT IF EXISTS fixture_failure");
        db.update("DELETE FROM aca_ingredient");
        db.update("DELETE FROM aca_recipe");
    }

    @Test void actualAiPreviewOutsideDatabaseTransactionAndReviewedPublicationInsideOne() {
        AtomicInteger modelCalls = new AtomicInteger(), saves = new AtomicInteger();
        SpringAiRecipeExtractor extraction = new SpringAiRecipeExtractor(ChatClient.create(prompt -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertFalse(TransactionSynchronizationManager.hasResource(source));
            modelCalls.incrementAndGet();
            return new ChatResponse(List.of(new Generation(new AssistantMessage(PASTA_JSON))));
        }));
        JdbcRecipeCatalog catalog = new JdbcRecipeCatalog(db);
        RecipeApplication app = new RecipeApplication(extraction, (id, recipe) -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(TransactionSynchronizationManager.hasResource(source));
            saves.incrementAndGet();
            catalog.save(id, recipe);
        }, tx);
        Recipe candidate = app.preview(image("Tomato pasta | pasta, tomato | Boil pasta. Add tomato."));
        assertEquals(PASTA, candidate);
        assertEquals(1, modelCalls.get());
        assertEquals(0, saves.get());
        assertCounts(0, 0);
        UUID id = UUID.randomUUID();
        app.publish(id, candidate); // synthetic explicit review, separate trusted call
        assertEquals(1, saves.get());
        assertEquals(1, modelCalls.get());
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertCounts(1, 2);
        assertEquals("Tomato pasta", db.queryForObject("SELECT title FROM aca_recipe WHERE id=?", String.class, id));
        assertEquals(List.of("pasta", "tomato"), db.queryForList(
                "SELECT ingredient FROM aca_ingredient WHERE recipe_id=? ORDER BY position", String.class, id));
    }

    @Test void laterIngredientConstraintFailureRollsBackRecipeAndAllPriorIngredients() {
        db.execute("ALTER TABLE aca_ingredient ADD CONSTRAINT fixture_failure CHECK (ingredient <> 'rollback-fixture')");
        Recipe candidate = new Recipe("Test", Recipe.Kind.OTHER, List.of("first", "rollback-fixture"), "Mix");
        RecipeApplication app = new RecipeApplication(input -> candidate, new JdbcRecipeCatalog(db), tx);
        assertThrows(DataIntegrityViolationException.class, () -> app.publish(UUID.randomUUID(), candidate));
        assertCounts(0, 0);
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        app.publish(UUID.randomUUID(), PASTA);
        assertCounts(1, 2);
    }

    @Test void ambientTransactionIsRejectedBeforeExternalInferenceOrPublication() {
        RecipeApplication app = new RecipeApplication(input -> { throw new AssertionError("Unexpected model"); },
                (id, recipe) -> { throw new AssertionError("Unexpected persistence"); }, tx);
        tx.executeWithoutResult(status -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertThrows(IllegalStateException.class, () -> app.preview(image("fixture")));
            assertThrows(IllegalStateException.class, () -> app.publish(UUID.randomUUID(), PASTA));
        });
        assertCounts(0, 0);
    }

    @Test void persistenceAdapterCannotWriteWithoutItsOwnDatabaseTransaction() {
        assertThrows(IllegalStateException.class, () -> new JdbcRecipeCatalog(db).save(UUID.randomUUID(), PASTA));
        assertCounts(0, 0);
    }

    @Test void malformedExtractionCannotProduceProposalAndHasNoDatabaseEffect() {
        RecipeApplication app = new RecipeApplication(new SpringAiRecipeExtractor(ChatClient.create(prompt ->
                new ChatResponse(List.of(new Generation(new AssistantMessage("not json")))))),
                new JdbcRecipeCatalog(db), tx);
        assertThrows(ExtractionFailed.class, () -> app.preview(image("fixture")));
        assertCounts(0, 0);
    }

    private void assertCounts(long recipes, long ingredients) {
        assertEquals(recipes, db.queryForObject("SELECT count(*) FROM aca_recipe", Long.class));
        assertEquals(ingredients, db.queryForObject("SELECT count(*) FROM aca_ingredient", Long.class));
    }
}
