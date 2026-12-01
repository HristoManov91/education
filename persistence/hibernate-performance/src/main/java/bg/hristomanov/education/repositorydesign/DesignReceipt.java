package bg.hristomanov.education.repositorydesign;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One receipt per published document in this synthetic fixture. */
@Entity
@Table(name="edu_z_receipt")
public class DesignReceipt {
    @Id private Long id;
    @Column(nullable=false) private long tenantId;
    protected DesignReceipt() {}
    public DesignReceipt(long id,long tenantId) { this.id=id;this.tenantId=tenantId; }
    public Long getId() { return id; }
    public long getTenantId() { return tenantId; }
}
