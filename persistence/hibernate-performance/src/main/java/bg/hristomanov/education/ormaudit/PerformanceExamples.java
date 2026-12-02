package bg.hristomanov.education.ormaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.LazyGroup;
import java.util.ArrayList;
import java.util.List;

/** Explicitly registered in the isolated audit SessionFactory; not scanned by Spring. */
public final class PerformanceExamples {
    private PerformanceExamples() {}

    // Deliberately identical basic-lazy mapping without build-time enhancement.
    @Entity(name = "PlainDocument")
    @Table(name = "perf_plain_doc")
    public static class PlainDocument {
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
        protected PlainDocument() {}
        public PlainDocument(long id, String title, String body, String notes) {
            this.id=id; this.title=title; this.body=body; this.notes=notes;
        }
        public String getTitle() { return title; }
        public String getBody() { return body; }
        public String getNotes() { return notes; }
    }

    @Entity(name = "AuditFolder")
    @Table(name = "perf_audit_folder")
    public static class Folder {
        @Id private Long id;
        @OneToMany(mappedBy="folder", cascade=CascadeType.PERSIST)
        @OrderBy("id ASC")
        private List<FileRow> files = new ArrayList<>();
        protected Folder() {}
        public Folder(long id) { this.id=id; }
        public void addFile(long id) { files.add(new FileRow(id,this)); }
        public List<FileRow> getFiles() { return files; }
        public Long getId() { return id; }
    }

    @Entity(name = "AuditFileRow")
    @Table(name = "perf_audit_file")
    public static class FileRow {
        @Id private Long id;
        @ManyToOne(fetch=FetchType.LAZY, optional=false)
        @JoinColumn(name="folder_id", nullable=false)
        private Folder folder;
        protected FileRow() {}
        public FileRow(long id, Folder folder) { this.id=id; this.folder=folder; }
        public Long getId() { return id; }
    }

    @Entity(name="AuditTaskRow")
    @Table(name="perf_audit_task")
    public static class TaskRow {
        @Id private Long id;
        @Version private long version;
        @Column(nullable=false) private String title;
        @Column(name="task_status",nullable=false) private String status;
        protected TaskRow() {}
        public TaskRow(long id, String title, String status) {
            this.id=id; this.title=title; this.status=status;
        }
        public String getTitle() { return title; }
        public String getStatus() { return status; }
        public long getVersion() { return version; }
        public void rename(String title) { this.title=title; }
    }

    // Deliberately EAGER legacy association versus explicit LAZY association.
    @Entity(name = "AuditGraphRow")
    @Table(name = "perf_audit_graph_row")
    public static class GraphRow {
        @Id private Long id;
        @ManyToOne(fetch = FetchType.EAGER, optional = false)
        @JoinColumn(name = "primary_folder_id", nullable = false)
        private Folder primaryFolder;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "secondary_folder_id", nullable = false)
        private Folder secondaryFolder;
        protected GraphRow() {}
        public GraphRow(long id, Folder primaryFolder, Folder secondaryFolder) {
            this.id = id;
            this.primaryFolder = primaryFolder;
            this.secondaryFolder = secondaryFolder;
        }
        public Folder getPrimaryFolder() { return primaryFolder; }
        public Folder getSecondaryFolder() { return secondaryFolder; }
    }

    // Teaching negative control: implicit to-one fetch defaults to EAGER in JPA 3.2.
    @Entity(name = "AuditDefaultGraphRow")
    @Table(name = "perf_audit_default_graph_row")
    public static class DefaultGraphRow {
        @Id private Long id;
        @ManyToOne(optional = false)
        @JoinColumn(name = "folder_id", nullable = false)
        private Folder folder;
        protected DefaultGraphRow() {}
        public DefaultGraphRow(long id, Folder folder) {
            this.id=id; this.folder=folder;
        }
    }

    @Entity(name = "AuditKeyRow")
    @Table(name = "perf_audit_key_row")
    public static class KeyRow {
        @Id private Long id;
        @Column(name = "scope_name", nullable = false) private String scope;
        @Column(name = "priority_no", nullable = false) private int priority;
        protected KeyRow() {}
        public KeyRow(long id, String scope, int priority) {
            this.id=id; this.scope=scope; this.priority=priority;
        }
        public Long getId() { return id; }
    }

    public static Class<?>[] entityClasses() {
        return new Class<?>[]{ EnhancedDocument.class, PlainDocument.class, Folder.class,
                FileRow.class, TaskRow.class, GraphRow.class, DefaultGraphRow.class, KeyRow.class };
    }
}
