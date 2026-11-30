package bg.hristomanov.education.springaudit;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

/** Isolated fixture, not part of the existing Spring Boot entity scan. */
@Entity(name = "AuditCatalog")
@Table(name = "spring_audit_catalog")
public class AuditCatalogItem {
    @Id private Long id;
    @Version private Long version;
    @Column(nullable = false, unique = true, length = 80) private String code;
    @Column(nullable = false, length = 80) private String category;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
    @Column(name = "large_payload", nullable = false, length = 2000) private String payload;

    protected AuditCatalogItem() {}

    public AuditCatalogItem(long id, String code, String category, LocalDateTime createdAt, String payload) {
        this.id = id;
        this.code = Objects.requireNonNull(code);
        this.category = Objects.requireNonNull(category);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.payload = Objects.requireNonNull(payload);
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public String getCode() { return code; }
    public String getCategory() { return category; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getPayload() { return payload; }
    public void changePayload(String value) { this.payload = Objects.requireNonNull(value); }
}
