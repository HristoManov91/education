package bg.hristomanov.education.repositorydesign;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Isolated teaching entity, outside the existing application scans. */
@Entity
@Table(name="edu_z_document")
public class DesignDocument {
    @Id private Long id;
    @Column(nullable=false) private long tenantId;
    @Column(nullable=false,length=20) private String status;
    @Column(nullable=false,length=100) private String title;
    @Column(nullable=false,length=500) private String payload;
    @Version private Long version;

    protected DesignDocument() {}

    public DesignDocument(long id,long tenantId,String status,String title,String payload) {
        this.id=id;
        this.tenantId=tenantId;
        this.status=status;
        this.title=title;
        this.payload=payload;
    }

    public Long getId() { return id; }
    public long getTenantId() { return tenantId; }
    public String getStatus() { return status; }
    public String getTitle() { return title; }
    public Long getVersion() { return version; }

    public void publish() {
        if (!"OPEN".equals(status)) throw new IllegalStateException("Only open documents can be published");
        status="PUBLISHED";
    }
}
