package bg.hristomanov.education.ormaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.LazyGroup;

@Entity(name = "EnhancedDocument")
@Table(name = "perf_enhanced_doc")
public class EnhancedDocument {
    @Id private Long id;
    @Version private long version;
    @Column(nullable = false) private String title;
    @Basic(fetch = FetchType.LAZY)
    @LazyGroup("body")
    @Column(name = "body_text", nullable = false, length = 2000)
    private String body;
    @Basic(fetch = FetchType.LAZY)
    @LazyGroup("notes")
    @Column(name = "notes_text", nullable = false, length = 2000)
    private String notes;

    protected EnhancedDocument() {}
    public EnhancedDocument(long id, String title, String body, String notes) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.notes = notes;
    }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getNotes() { return notes; }
    public long getVersion() { return version; }
    public void rename(String title) { this.title = title; }
}
