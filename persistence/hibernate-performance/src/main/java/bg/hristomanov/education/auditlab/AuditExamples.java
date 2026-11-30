package bg.hristomanov.education.auditlab;

import jakarta.persistence.*;
import org.hibernate.annotations.ValueGenerationType;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.envers.*;
import org.hibernate.generator.BeforeExecutionGenerator;
import org.hibernate.generator.EventType;
import org.hibernate.generator.GeneratorCreationContext;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.annotation.ElementType;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;

/** Isolated fixture: no changes to application entity scanning or existing audit tables. */
public final class AuditExamples {
    private AuditExamples() {}

    @Embeddable
    public static class AuditFields {
        @Column(name="created_by", nullable=false, updatable=false, length=64)
        private String createdBy;
        @Column(name="created_at", nullable=false, updatable=false)
        private Instant createdAt;
        @Column(name="modified_by", nullable=false, length=64)
        private String modifiedBy;
        @Column(name="modified_at", nullable=false)
        private Instant modifiedAt;

        public AuditFields() {}
        private void create(AuditScope.Stamp stamp) {
            createdBy=stamp.actor();
            createdAt=stamp.time();
            modify(stamp);
        }
        private void modify(AuditScope.Stamp stamp) {
            modifiedBy=stamp.actor();
            modifiedAt=stamp.time();
        }
        public String getCreatedBy() { return createdBy; }
        public Instant getCreatedAt() { return createdAt; }
        public String getModifiedBy() { return modifiedBy; }
        public Instant getModifiedAt() { return modifiedAt; }
    }

    public static class AuditListener {
        @PrePersist public void create(Note note) {
            note.audit.create(AuditScope.require());
        }
        @PreUpdate public void modify(Note note) {
            note.audit.modify(AuditScope.require());
        }
        @PreRemove public void requireActor(Note note) {
            AuditScope.require();
        }
    }

    @Entity(name="AuditLabNote")
    @Table(name="audit_lab_note")
    @EntityListeners(AuditListener.class)
    @Audited
    @AuditTable(value="audit_lab_note_history")
    public static class Note {
        @Id private Long id;
        @Version private long version;
        @Column(nullable=false, length=120) private String title;
        @Embedded private AuditFields audit=new AuditFields();
        @Transient private boolean postUpdateObserved;

        protected Note() {}
        public Note(long id,String title) {
            this.id=id;
            this.title=Objects.requireNonNull(title);
        }
        public Long getId() { return id; }
        public long getVersion() { return version; }
        public String getTitle() { return title; }
        public AuditFields getAudit() { return audit; }
        public void rename(String title) { this.title=Objects.requireNonNull(title); }
        // In-memory observation only: SQL executed is not a successful commit.
        @PostUpdate void afterUpdate() { postUpdateObserved=true; }
        public boolean isPostUpdateObserved() { return postUpdateObserved; }
    }

    @Entity(name="AuditLabRevision")
    @Table(name="audit_lab_revision")
    @RevisionEntity(ActorRevisionListener.class)
    public static class ActorRevision {
        @Id
        @GeneratedValue(strategy=GenerationType.SEQUENCE,generator="audit_lab_rev_seq")
        @SequenceGenerator(name="audit_lab_rev_seq",sequenceName="audit_lab_rev_seq",allocationSize=1)
        @RevisionNumber private int id;
        @RevisionTimestamp private long timestamp;
        @Column(nullable=false,length=64) private String actor;

        public ActorRevision() {}
        public int getId() { return id; }
        public long getTimestamp() { return timestamp; }
        public String getActor() { return actor; }
    }

    public static class ActorRevisionListener implements RevisionListener {
        @Override public void newRevision(Object revisionEntity) {
            ((ActorRevision)revisionEntity).actor=AuditScope.require().actor();
        }
    }

    @ValueGenerationType(generatedBy=ActorGenerator.class)
    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.FIELD,ElementType.METHOD})
    public @interface GeneratedActor {
        boolean onUpdate() default false;
    }

    public static class ActorGenerator implements BeforeExecutionGenerator {
        private final boolean onUpdate;
        public ActorGenerator(GeneratedActor annotation,GeneratorCreationContext context) {
            onUpdate=annotation.onUpdate();
        }
        @Override public EnumSet<EventType> getEventTypes() {
            return onUpdate?EnumSet.of(EventType.INSERT,EventType.UPDATE):EnumSet.of(EventType.INSERT);
        }
        @Override public Object generate(SharedSessionContractImplementor session,Object owner,
                                         Object currentValue,EventType eventType) {
            return AuditScope.require().actor();
        }
    }

    @Entity(name="AuditLabGeneratedNote")
    @Table(name="audit_lab_generated_note")
    public static class GeneratedNote {
        @Id private Long id;
        @Column(nullable=false,length=120) private String title;
        @GeneratedActor
        @Column(name="created_by",nullable=false,updatable=false,length=64)
        private String createdBy;
        @GeneratedActor(onUpdate=true)
        @Column(name="modified_by",nullable=false,length=64)
        private String modifiedBy;

        protected GeneratedNote() {}
        public GeneratedNote(long id,String title) { this.id=id; this.title=title; }
        public void rename(String title) { this.title=title; }
        public String getTitle() { return title; }
        public String getCreatedBy() { return createdBy; }
        public String getModifiedBy() { return modifiedBy; }
    }
}
