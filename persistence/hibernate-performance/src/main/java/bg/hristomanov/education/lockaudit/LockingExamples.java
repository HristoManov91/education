package bg.hristomanov.education.lockaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OptimisticLockType;
import org.hibernate.annotations.OptimisticLocking;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Explicitly registered in the isolated locking lab, outside the application entity scan. */
public final class LockingExamples {
    private LockingExamples() {}

    @Entity(name = "LockAuditRoot")
    @Table(name = "lock_audit_root")
    public static class Budget {
        @Id private Long id;
        @Version private long version;
        @Column(nullable = false) private int capacity;
        @Column(nullable = false) private String label;

        protected Budget() {}
        public Budget(long id, int capacity) {
            this.id = id;
            this.capacity = capacity;
            this.label = "initial";
        }
        public long getVersion() { return version; }
        public int getCapacity() { return capacity; }
        public String getLabel() { return label; }
        public void rename(String label) { this.label = label; }
    }

    @Entity(name = "LockAuditLine")
    @Table(name = "lock_audit_line")
    public static class BudgetLine {
        @Id private Long id;
        @Version private long version;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "root_id", nullable = false)
        private Budget root;
        @Column(nullable = false) private int units;

        protected BudgetLine() {}
        public BudgetLine(long id, Budget root, int units) {
            this.id = id;
            this.root = root;
            this.units = units;
        }
        public int getUnits() { return units; }
        public void allocate(int units) { this.units = units; }
    }

    // Separate fixture: do not change the original aggregate's child-only mapping.
    @Entity(name = "LockAuditCollectionOwner")
    @Table(name = "lock_audit_collection_owner")
    public static class CollectionOwner {
        @Id private Long id;
        @Version private long version;

        @ElementCollection
        @CollectionTable(name = "lock_audit_owner_tags", joinColumns = @JoinColumn(name = "owner_id"))
        @Column(name = "tag_value", nullable = false)
        private Set<String> tags = new LinkedHashSet<>();

        @OneToMany(mappedBy = "owner", cascade = CascadeType.PERSIST)
        private List<CollectionChild> children = new ArrayList<>();

        protected CollectionOwner() {}
        public CollectionOwner(long id) { this.id = id; }
        public long getVersion() { return version; }
        public Set<String> getTags() { return tags; }
        public List<CollectionChild> getChildren() { return children; }

        public CollectionChild addChild(long id, String label) {
            var child = new CollectionChild(id, this, label);
            children.add(child);
            return child;
        }
    }

    @Entity(name = "LockAuditCollectionChild")
    @Table(name = "lock_audit_collection_child")
    public static class CollectionChild {
        @Id private Long id;
        @Version private long version;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "owner_id", nullable = false)
        private CollectionOwner owner;
        @Column(nullable = false) private String label;

        protected CollectionChild() {}
        CollectionChild(long id, CollectionOwner owner, String label) {
            this.id = id;
            this.owner = owner;
            this.label = label;
        }
        public Long getId() { return id; }
        public long getVersion() { return version; }
        public String getLabel() { return label; }
        public void rename(String label) { this.label = label; }
    }

    @MappedSuperclass
    public abstract static class LegacyProfile {
        @Id private Long id;
        @Column(nullable = false) private String title;
        @Column(nullable = false) private String note;

        protected LegacyProfile() {}
        protected LegacyProfile(long id) { this.id = id; title = "title-0"; note = "note-0"; }
        public String getTitle() { return title; }
        public String getNote() { return note; }
        public void rename(String title) { this.title = title; }
        public void annotate(String note) { this.note = note; }
    }

    @Entity(name = "LockAuditAll")
    @Table(name = "lock_audit_all")
    @DynamicUpdate
    @OptimisticLocking(type = OptimisticLockType.ALL)
    public static class AllProfile extends LegacyProfile {
        protected AllProfile() {}
        public AllProfile(long id) { super(id); }
    }

    @Entity(name = "LockAuditDirty")
    @Table(name = "lock_audit_dirty")
    @DynamicUpdate
    @OptimisticLocking(type = OptimisticLockType.DIRTY)
    public static class DirtyProfile extends LegacyProfile {
        protected DirtyProfile() {}
        public DirtyProfile(long id) { super(id); }
    }
}
