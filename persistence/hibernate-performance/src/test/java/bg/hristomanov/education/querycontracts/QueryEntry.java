package bg.hristomanov.education.querycontracts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Isolated synthetic entity; deliberately has a primitive probe property. */
@Entity
@Table(name="edu_ab_entry")
public class QueryEntry {
    @Id private Long id;
    @Column(name="tenant_id",nullable=false) private Long tenantId;
    @Column(nullable=false,length=20) private String status;
    @Column(nullable=false,length=100) private String title;
    @Column(nullable=false) private int priority;
    @Column(name="large_payload",nullable=false,length=500) private String payload;
    @Version private Long version;

    protected QueryEntry() {}

    QueryEntry(Long id,Long tenantId,String status,String title,int priority,String payload) {
        this.id=id;this.tenantId=tenantId;this.status=status;this.title=title;
        this.priority=priority;this.payload=payload;
    }

    static QueryEntry probe(long tenant,String title) {
        return new QueryEntry(null,tenant,null,title,0,null);
    }

    public Long getId() { return id; }
    public Long getTenantId() { return tenantId; }
    public String getStatus() { return status; }
    public String getTitle() { return title; }
    public int getPriority() { return priority; }
    public String getPayload() { return payload; }
    public Long getVersion() { return version; }

    void rename(String value) { title=value; }
}
