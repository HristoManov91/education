package bg.hristomanov.education.tenantaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.TenantId;

import java.util.Objects;

/** Separate teaching fixtures; explicitly registered outside Spring's entity scan. */
public final class TenantDocuments {
    private TenantDocuments() {}

    @Entity(name = "SharedTenantDocument")
    @Table(name = "vm32_shared_document", uniqueConstraints = @UniqueConstraint(
            name = "uk_vm32_tenant_key", columnNames = {"tenant_id", "business_key"}))
    public static class SharedDocument {
        @Id private Long id; // globally unique technical identifier
        @TenantId
        @Column(name = "tenant_id", nullable = false, updatable = false, length = 40)
        private String tenantId;
        @Column(name = "business_key", nullable = false, length = 80)
        private String businessKey;
        @Column(nullable = false, length = 200)
        private String title;
        @Version private long version;

        protected SharedDocument() {}
        public SharedDocument(long id, String businessKey, String title) {
            this.id = id;
            this.businessKey = Objects.requireNonNull(businessKey);
            this.title = Objects.requireNonNull(title);
        }
        public Long getId() { return id; }
        public String getTenantId() { return tenantId; }
        public String getBusinessKey() { return businessKey; }
        public String getTitle() { return title; }
        public long getVersion() { return version; }
        public void rename(String value) { title = Objects.requireNonNull(value); }
    }

    /** Same local ID may appear in each physically routed tenant table. */
    @Entity(name = "RoutedTenantDocument")
    @Table(name = "vm32_routed_document")
    public static class RoutedDocument {
        @Id private Long id;
        @Column(nullable = false, length = 200)
        private String title;

        protected RoutedDocument() {}
        public RoutedDocument(long id, String title) { this.id = id; this.title = title; }
        public Long getId() { return id; }
        public String getTitle() { return title; }
        public void rename(String value) { title = Objects.requireNonNull(value); }
    }
}
