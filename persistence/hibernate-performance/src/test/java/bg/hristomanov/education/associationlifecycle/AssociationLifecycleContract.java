package bg.hristomanov.education.associationlifecycle;

import jakarta.persistence.*;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.StaleStateException;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.cfg.Configuration;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.spi.DeleteContext;
import org.hibernate.event.spi.DeleteEvent;
import org.hibernate.event.spi.DeleteEventListener;
import org.hibernate.event.spi.EventType;
import org.hibernate.event.spi.PostDeleteEventListener;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Isolated Hibernate 7.4 teaching fixture: no production scan, Spring configuration,
 * global listener, external event delivery, or latency claim. Same H2/PG17 contracts.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
abstract class AssociationLifecycleContract {
    private SessionFactory factory;
    private final List<String> sql=new ArrayList<>();
    private final List<String> deleted=new ArrayList<>();

    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config=new Configuration();
        for (Class<?> type : List.of(SyncParent.class, SyncChild.class, Root.class, Child.class,
                Vote.class, DbParent.class, DbChild.class, BatchRow.class)) {
            config.addAnnotatedClass(type);
        }
        config.setProperty("hibernate.connection.url",jdbcUrl());
        config.setProperty("hibernate.connection.username",username());
        config.setProperty("hibernate.connection.password",password());
        config.setProperty("hibernate.hbm2ddl.auto","create-drop");
        config.setProperty("hibernate.connection.pool_size","4");
        config.setProperty("hibernate.cache.use_second_level_cache","false");
        config.setProperty("hibernate.cache.use_query_cache","false");
        // Predictable individual versioned DELETEs; batching has its own existing evidence.
        config.setProperty("hibernate.jdbc.batch_size","0");
        config.getProperties().put("hibernate.session_factory.statement_inspector",
                (StatementInspector) statement -> {
                    sql.add(statement.toLowerCase(Locale.ROOT));
                    return statement;
                });
        factory=config.buildSessionFactory();
        var registry=factory.unwrap(SessionFactoryImplementor.class).getEventListenerRegistry();
        registry.prependListeners(EventType.DELETE,new ScopedRootDeleteListener());
        registry.appendListeners(EventType.POST_DELETE,(PostDeleteEventListener) event -> {
            Object entity=event.getEntity();
            if (entity instanceof Root) deleted.add("root:"+event.getId());
            else if (entity instanceof Child) deleted.add("child:"+event.getId());
            else if (entity instanceof Vote) deleted.add("vote:"+event.getId());
            else if (entity instanceof DbChild) deleted.add("db-child:"+event.getId());
        });
    }

    @AfterAll void close() {
        if(factory!=null) factory.close();
    }

    @Test void existingParentReferenceCanInsertChildWithoutFetchingParent() {
        tx(s -> s.persist(new SyncParent(10)));
        tx(s -> {
            sql.clear();
            var ref=s.getReference(SyncParent.class,10L);
            assertThat(Hibernate.isInitialized(ref)).isFalse();
            s.persist(new SyncChild(11,ref));
            s.flush();
            assertThat(Hibernate.isInitialized(ref)).isFalse();
            assertThat(sql).anyMatch(q -> q.contains("insert into edu_aa_sync_child"));
            assertThat(sql).noneMatch(q -> q.contains("select") && q.contains("edu_aa_sync_parent"));
        });
        tx(s -> assertThat(s.find(SyncParent.class,10L).children)
                .extracting(child -> child.id).containsExactly(11L));
    }

    @Test void owningSideAloneLeavesInitializedInverseCollectionStaleAndHelperSynchronizesIt() {
        tx(s -> {
            var parent=new SyncParent(20);
            parent.add(new SyncChild(21));
            s.persist(parent);
        });
        tx(s -> {
            var parent=s.find(SyncParent.class,20L);
            assertThat(parent.children).hasSize(1);
            // Owning-side only write: valid FK, but no Java collection update.
            s.persist(new SyncChild(22,parent));
            s.flush();
            assertThat(parent.children).extracting(child -> child.id).containsExactly(21L);
        });
        tx(s -> {
            var parent=s.find(SyncParent.class,20L);
            assertThat(parent.children).extracting(child -> child.id)
                    .containsExactlyInAnyOrder(21L,22L);
            var added=new SyncChild(23);
            parent.add(added);
            assertThat(added.parent).isSameAs(parent);
            var removed=parent.children.stream().filter(child -> child.id==21L).findFirst().orElseThrow();
            parent.remove(removed);
            assertThat(removed.parent).isNull();
            s.flush();
        });
        tx(s -> {
            assertThat(s.find(SyncChild.class,21L)).isNull();
            assertThat(s.find(SyncParent.class,20L).children).extracting(child -> child.id)
                    .containsExactlyInAnyOrder(22L,23L);
        });
    }

    @Test void parentOnlyBulkDeleteViolatesRestrictiveForeignKeyAndWholeUnitRollsBack() {
        seed(30);
        assertThatThrownBy(() -> tx(s -> {
            // Bulk HQL bypasses the entity remove listener.
            s.createMutationQuery("delete from LifecycleRoot r where r.id=:id")
                    .setParameter("id",30L).executeUpdate();
        })).isInstanceOf(ConstraintViolationException.class);
        assertTreeExists(30);
    }

    @Test void orderedBulkDeletesBypassEntityEventsAndLeaveLoadedChildStale() {
        seed(40);
        tx(s -> {
            var loaded=s.find(Child.class,41L);
            deleted.clear();
            assertThat(s.createMutationQuery("""
                    delete from LifecycleVote v where v.child.id in
                    (select c.id from LifecycleChild c where c.root.id=:root)
                    """).setParameter("root",40L).executeUpdate()).isEqualTo(1);
            assertThat(s.createMutationQuery("delete from LifecycleChild c where c.root.id=:root")
                    .setParameter("root",40L).executeUpdate()).isEqualTo(1);
            assertThat(s.createMutationQuery("delete from LifecycleRoot r where r.id=:root")
                    .setParameter("root",40L).executeUpdate()).isEqualTo(1);
            assertThat(deleted).isEmpty();
            assertThat(s.contains(loaded)).isTrue();
            assertThat(s.find(Child.class,41L)).isSameAs(loaded);
            s.clear();
            assertThat(s.find(Child.class,41L)).isNull();
        });
        assertTreeMissing(40);
    }

    @Test void scopedDeleteListenerRetainsVersionPredicatesAndPostDeleteIsNotCommit() {
        seed(50);
        seed(60);
        tx(s -> {
            deleted.clear();
            sql.clear();
            s.remove(s.find(Root.class,50L));
            s.flush();
            assertThat(deleted).containsExactly("vote:52","child:51","root:50");
            assertThat(sql.stream().filter(q -> q.contains("delete from edu_aa_")
                    && !q.contains("sync_") && !q.contains("db_")).toList())
                    .hasSize(3).allMatch(q -> q.contains("version_no"));
        });
        assertTreeMissing(50);
        try(var s=factory.openSession()) {
            var t=s.beginTransaction();
            try {
                deleted.clear();
                s.remove(s.find(Root.class,60L));
                s.flush();
                assertThat(deleted).containsExactly("vote:62","child:61","root:60");
                t.rollback(); // POST_DELETE notifications were already observed.
            } finally { if(t.isActive()) t.rollback(); }
        }
        assertTreeExists(60);
    }

    @Test void staleVersionedChildDeletionFailsAndRestoresEarlierGrandchildDelete() {
        seed(70);
        try(var a=factory.openSession()) {
            var t=a.beginTransaction();
            try {
                var old=a.find(Child.class,71L);
                assertThat(old.version).isZero();
                tx(b -> b.find(Child.class,71L).label="changed elsewhere");
                // The listener's query reuses the already managed stale Child in A.
                assertThatThrownBy(() -> {
                    a.remove(a.find(Root.class,70L));
                    a.flush();
                }).isInstanceOfAny(OptimisticLockException.class, StaleStateException.class);
                t.rollback();
            } finally { if(t.isActive()) t.rollback(); }
        }
        assertTreeExists(70);
        tx(s -> {
            var child=s.find(Child.class,71L);
            assertThat(child.label).isEqualTo("changed elsewhere");
            assertThat(child.version).isEqualTo(1L);
        });
    }

    @Test void databaseCascadeRemovesChildButDoesNotEmitItsOrmDeleteEvent() {
        tx(s -> {
            var parent=new DbParent(80);
            s.persist(parent);
            s.persist(new DbChild(81,parent));
        });
        tx(s -> {
            var loaded=s.find(DbChild.class,81L);
            deleted.clear();
            // The FK has ON DELETE CASCADE; there is no parent-side ORM association.
            assertThat(s.createMutationQuery("delete from LifecycleDbParent p where p.id=:id")
                    .setParameter("id",80L).executeUpdate()).isEqualTo(1);
            assertThat(deleted).isEmpty();
            assertThat(s.find(DbChild.class,81L)).isSameAs(loaded);
            s.clear();
            assertThat(s.find(DbChild.class,81L)).isNull();
        });
        tx(s -> {
            assertThat(s.find(DbParent.class,80L)).isNull();
            assertThat(s.find(DbChild.class,81L)).isNull();
        });
    }

    @Test void statelessExplicitMultipleInsertsRespectCommitAndRollbackWithoutDirtyChecking() {
        try(var s=factory.openStatelessSession()) {
            var t=s.beginTransaction();
            try {
                var a=new BatchRow(90,"a");
                s.insertMultiple(List.of(a,new BatchRow(91,"b")));
                a.label="not automatically updated";
                t.commit();
            } finally { if(t.isActive()) t.rollback(); }
        }
        try(var s=factory.openStatelessSession()) {
            var t=s.beginTransaction();
            try {
                s.insertMultiple(List.of(new BatchRow(92,"rollback"),new BatchRow(93,"rollback")));
                t.rollback();
            } finally { if(t.isActive()) t.rollback(); }
        }
        tx(s -> {
            assertThat(s.find(BatchRow.class,90L).label).isEqualTo("a");
            assertThat(s.find(BatchRow.class,91L).label).isEqualTo("b");
            assertThat(s.find(BatchRow.class,92L)).isNull();
            assertThat(s.find(BatchRow.class,93L)).isNull();
        });
    }


    /** Complete replacement command: IDs for new entries are assigned by the trusted service. */
    private record ChildEdit(long id, String label, boolean newChild) {}

    private static void reconcile(SyncParent parent, List<ChildEdit> requested) {
        Map<Long, SyncChild> current = new LinkedHashMap<>();
        for (SyncChild child : parent.children) current.put(child.id, child);
        Set<Long> seen = new HashSet<>();
        // Validate the entire command before mutating managed state.
        for (ChildEdit edit : requested) {
            Objects.requireNonNull(edit.label());
            if (!seen.add(edit.id())) throw new IllegalArgumentException("Duplicate child ID");
            if (edit.newChild() == current.containsKey(edit.id())) {
                throw new IllegalArgumentException("Existing ID must belong to this parent; new ID must not");
            }
        }
        for (SyncChild child : new ArrayList<>(parent.children)) {
            if (!seen.contains(child.id)) parent.remove(child);
        }
        for (ChildEdit edit : requested) {
            if (edit.newChild()) {
                SyncChild child = new SyncChild(edit.id());
                child.label = edit.label();
                parent.add(child);
            } else {
                current.get(edit.id()).label = edit.label();
            }
        }
    }

    @Test void reconcileManagedCollectionPreservesUnchangedChildAndRejectsForeignId() {
        tx(s -> {
            SyncParent parent = new SyncParent(1600L);
            parent.add(new SyncChild(1601L));
            parent.add(new SyncChild(1602L));
            parent.add(new SyncChild(1603L));
            s.persist(parent);
            SyncParent foreign = new SyncParent(1610L);
            foreign.add(new SyncChild(1611L));
            s.persist(foreign);
        });
        tx(s -> {
            SyncParent parent = s.createSelectionQuery("""
                    select p from LifecycleSyncParent p join fetch p.children where p.id=:id
                    """, SyncParent.class).setParameter("id",1600L).getSingleResult();
            SyncChild kept = parent.children.stream().filter(c -> c.id.equals(1603L))
                    .findFirst().orElseThrow();
            List<ChildEdit> requested = List.of(
                    new ChildEdit(1601L, "edited", false),
                    new ChildEdit(1603L, "initial", false),
                    new ChildEdit(1604L, "new", true));
            sql.clear();
            assertThatThrownBy(() -> reconcile(parent, List.of(
                    new ChildEdit(1601L, "must not mutate", false),
                    new ChildEdit(1611L, "foreign", false))))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> reconcile(parent, List.of(
                    new ChildEdit(1601L, "first", false), new ChildEdit(1601L, "duplicate", false))))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(parent.children).hasSize(3).allMatch(c -> c.label.equals("initial"));
            reconcile(parent, requested);
            assertThat(parent.children).contains(kept);
            assertThat(parent.children).allMatch(c -> c.parent == parent);
            s.flush();
            List<String> dml = sql.stream().filter(statement ->
                    statement.contains("edu_aa_sync_child")
                            && (statement.startsWith("insert ") || statement.startsWith("update ")
                            || statement.startsWith("delete "))).toList();
            assertThat(dml).hasSize(3);
            assertThat(dml).anyMatch(statement -> statement.startsWith("insert "));
            assertThat(dml).anyMatch(statement -> statement.startsWith("update "));
            assertThat(dml).anyMatch(statement -> statement.startsWith("delete "));
        });
        tx(s -> {
            SyncParent parent = s.find(SyncParent.class, 1600L);
            assertThat(parent.children).extracting(c -> c.id).containsExactlyInAnyOrder(1601L,1603L,1604L);
            assertThat(s.find(SyncChild.class,1601L).label).isEqualTo("edited");
            assertThat(s.find(SyncChild.class,1602L)).isNull();
            assertThat(s.find(SyncChild.class,1603L).label).isEqualTo("initial");
            assertThat(s.find(SyncChild.class,1604L).label).isEqualTo("new");
            SyncChild other = s.find(SyncChild.class,1611L);
            // A lazy association can be a proxy whose backing fields are not populated.
            assertThat(other).isNotNull();
            assertThat(factory.getPersistenceUnitUtil().getIdentifier(other.parent)).isEqualTo(1610L);
            assertThat(other.label).isEqualTo("initial");
        });
    }

    private void seed(long id) {
        tx(s -> {
            var root=new Root(id);
            var child=new Child(id+1,root);
            s.persist(root);
            s.persist(child);
            s.persist(new Vote(id+2,child));
        });
    }
    private void assertTreeExists(long id) {
        tx(s -> {
            assertThat(s.find(Root.class,id)).isNotNull();
            assertThat(s.find(Child.class,id+1)).isNotNull();
            assertThat(s.find(Vote.class,id+2)).isNotNull();
        });
    }
    private void assertTreeMissing(long id) {
        tx(s -> {
            assertThat(s.find(Root.class,id)).isNull();
            assertThat(s.find(Child.class,id+1)).isNull();
            assertThat(s.find(Vote.class,id+2)).isNull();
        });
    }
    private void tx(Consumer<Session> action) {
        try(var s=factory.openSession()) {
            var t=s.beginTransaction();
            try { action.accept(s); t.commit(); }
            finally { if(t.isActive()) t.rollback(); }
        }
    }

    /**
     * Provider-specific demonstration, not a portable lifecycle callback or general
     * production cascade. Only the explicit, loaded Root remove entry point is in scope.
     * Gather children before scheduling deletes, do not recursively query during flush.
     * Preserve Hibernate's default listener and avoid external side effects.
     */
    private static final class ScopedRootDeleteListener implements DeleteEventListener {
        @Override public void onDelete(DeleteEvent event) {
            if (!(event.getObject() instanceof Root root)) return;
            var s=event.getSession();
            long id=root.getId();
            var votes=s.createQuery("""
                    select v from LifecycleVote v where v.child.id in
                    (select c.id from LifecycleChild c where c.root.id=:root) order by v.id
                    """,Vote.class).setParameter("root",id).getResultList();
            var children=s.createQuery("select c from LifecycleChild c where c.root.id=:root order by c.id",
                    Child.class).setParameter("root",id).getResultList();
            votes.forEach(s::remove);
            children.forEach(s::remove);
            // Default listener will schedule deletion of the root.
        }
        @Override public void onDelete(DeleteEvent event,DeleteContext context) { onDelete(event); }
    }

    @Entity(name="LifecycleSyncParent") @Table(name="edu_aa_sync_parent")
    public static class SyncParent {
        @Id Long id;
        @OneToMany(mappedBy="parent",cascade=CascadeType.ALL,orphanRemoval=true)
        List<SyncChild> children=new ArrayList<>();
        protected SyncParent() {}
        SyncParent(long id) { this.id=id; }
        void add(SyncChild child) {
            if(child.parent!=null || children.contains(child)) throw new IllegalArgumentException("Child already owned");
            children.add(child);child.parent=this;
        }
        void remove(SyncChild child) {
            if(children.remove(child)) child.parent=null;
        }
    }
    @Entity(name="LifecycleSyncChild") @Table(name="edu_aa_sync_child")
    public static class SyncChild {
        @Id Long id;
        @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="parent_id",nullable=false)
        SyncParent parent;
        @Column(nullable=false) String label="initial";
        protected SyncChild() {}
        SyncChild(long id) { this.id=id; }
        SyncChild(long id,SyncParent parent) { this.id=id;this.parent=parent; }
    }
    @Entity(name="LifecycleRoot") @Table(name="edu_aa_root")
    public static class Root {
        @Id Long id;
        @Version @Column(name="version_no",nullable=false) long version;
        protected Root() {}
        Root(long id) { this.id=id; }
        public Long getId() { return id; }
    }
    @Entity(name="LifecycleChild") @Table(name="edu_aa_child")
    public static class Child {
        @Id Long id;
        @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="root_id",nullable=false)
        Root root;
        @Column(nullable=false) String label="initial";
        @Version @Column(name="version_no",nullable=false) long version;
        protected Child() {}
        Child(long id,Root root) { this.id=id;this.root=root; }
    }
    @Entity(name="LifecycleVote") @Table(name="edu_aa_vote")
    public static class Vote {
        @Id Long id;
        @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="child_id",nullable=false)
        Child child;
        @Version @Column(name="version_no",nullable=false) long version;
        protected Vote() {}
        Vote(long id,Child child) { this.id=id;this.child=child; }
    }
    @Entity(name="LifecycleDbParent") @Table(name="edu_aa_db_parent")
    public static class DbParent {
        @Id Long id;
        protected DbParent() {}
        DbParent(long id) { this.id=id; }
    }
    @Entity(name="LifecycleDbChild") @Table(name="edu_aa_db_child")
    public static class DbChild {
        @Id Long id;
        @ManyToOne(fetch=FetchType.LAZY,optional=false)
        @JoinColumn(name="parent_id",nullable=false)
        @OnDelete(action=OnDeleteAction.CASCADE)
        DbParent parent;
        protected DbChild() {}
        DbChild(long id,DbParent parent) { this.id=id;this.parent=parent; }
    }
    @Entity(name="LifecycleBatchRow") @Table(name="edu_aa_batch")
    public static class BatchRow {
        @Id Long id;
        @Column(nullable=false) String label;
        protected BatchRow() {}
        BatchRow(long id,String label) { this.id=id;this.label=label; }
    }
}
