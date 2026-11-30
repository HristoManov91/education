package bg.hristomanov.education.springaudit;

import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Window;

/** Stable sort keys are non-null and both are present in the returned entity. */
public interface AuditCatalogRepository extends ExplicitRepository<AuditCatalogItem, Long> {
    boolean existsByCategory(String category);
    Window<AuditCatalogItem> findFirst3ByCategoryOrderByCreatedAtDescIdDesc(
            String category, ScrollPosition position);
}
