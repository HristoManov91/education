package bg.hristomanov.education.cleanai.adapterjdbc;

import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.port.out.RecipeCatalogPort;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** PostgreSQL fixture mapping. No AI or HTTP dependency. */
public final class JdbcRecipeCatalog implements RecipeCatalogPort {
    private final JdbcTemplate db;

    public JdbcRecipeCatalog(JdbcTemplate db) { this.db = Objects.requireNonNull(db); }

    @Override public void save(UUID id, Recipe recipe) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.hasResource(Objects.requireNonNull(db.getDataSource())))
            throw new IllegalStateException("Recipe publication requires its database transaction");
        db.update("INSERT INTO aca_recipe(id,title,kind,directions) VALUES (?,?,?,?)",
                id, recipe.title(), recipe.kind().name(), recipe.directions());
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            db.update("INSERT INTO aca_ingredient(recipe_id,position,ingredient) VALUES (?,?,?)",
                    id, i, recipe.ingredients().get(i));
        }
    }
}
