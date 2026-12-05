package bg.hristomanov.education.cleanai.port.out;

import bg.hristomanov.education.cleanai.domain.Recipe;
import java.util.UUID;

@FunctionalInterface
public interface RecipeCatalogPort {
    void save(UUID id, Recipe recipe);
}
