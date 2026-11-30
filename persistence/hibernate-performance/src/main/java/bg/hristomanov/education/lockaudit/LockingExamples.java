package bg.hristomanov.education.lockaudit;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OptimisticLockType;
import org.hibernate.annotations.OptimisticLocking;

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
