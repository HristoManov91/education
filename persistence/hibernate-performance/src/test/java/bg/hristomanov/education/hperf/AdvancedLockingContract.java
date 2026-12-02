package bg.hristomanov.education.hperf;

import bg.hristomanov.education.lockaudit.JpaOptimisticRetry;
import bg.hristomanov.education.lockaudit.LockedBudgetRepository;
import bg.hristomanov.education.lockaudit.LockingExamples.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.StaleObjectStateException;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.dialect.lock.OptimisticEntityLockException;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Deterministically ordered overlapping transactions; no timing-based correctness assertions. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AdvancedLockingContract {
    protected SessionFactory factory;
    private final List<String> sql = new ArrayList<>();
    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config = new Configuration()
                .addAnnotatedClass(Budget.class).addAnnotatedClass(BudgetLine.class)
                .addAnnotatedClass(AllProfile.class).addAnnotatedClass(DirtyProfile.class)
                .addAnnotatedClass(CollectionOwner.class).addAnnotatedClass(CollectionChild.class);
        config.setProperty("hibernate.connection.url", jdbcUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.connection.pool_size", "4");
        config.setProperty("hibernate.connection.isolation", "2"); // READ COMMITTED
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setProperty("hibernate.jdbc.batch_size", "0");
        config.getProperties().put("hibernate.session_factory.statement_inspector",
                (StatementInspector) statement -> {
                    sql.add(statement.toLowerCase(Locale.ROOT));
                    return statement;
                });
        factory = config.buildSessionFactory();
    }

    @AfterAll void close() {
        if (factory != null) factory.close();
    }

    @Test void optimisticValidatesUnchangedReadWhileOrdinaryFindDoesNot() {
        seed(1);
        seed(2);
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                assertThat(a.find(Budget.class, 1L).getVersion()).isZero();
                renameInAnotherTransaction(1, "winner");
                ta.commit(); // ordinary read has no requested commit-time version validation
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                Budget root = a.find(Budget.class, 2L, LockModeType.OPTIMISTIC);
                assertThat(root.getVersion()).isZero();
                renameInAnotherTransaction(2, "winner");
                assertOptimisticFailure(ta::commit);
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        assertThat(version(1)).isEqualTo(1);
        assertThat(version(2)).isEqualTo(1);
    }

    @Test void forceIncrementTimingAndRollbackAreObservable() {
        seed(3);
        seed(4);
        try (Session s = factory.openSession()) {
            Transaction t = s.beginTransaction();
            try {
                var root = s.find(Budget.class, 3L);
                sql.clear();
                s.lock(root, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
                assertThat(root.getVersion()).isZero();
                assertThat(sql).noneMatch(AdvancedLockingContract::rootUpdate);
                t.commit();
                assertThat(sql).anyMatch(AdvancedLockingContract::rootUpdate);
            } finally { if (t.isActive()) t.rollback(); }
        }
        assertThat(version(3)).isEqualTo(1);
        try (Session s = factory.openSession()) {
            Transaction t = s.beginTransaction();
            try {
                var root = s.find(Budget.class, 4L);
                sql.clear();
                s.lock(root, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
                assertThat(root.getVersion()).isEqualTo(1);
                assertThat(sql).anyMatch(AdvancedLockingContract::rootUpdate);
                t.rollback(); // immediate SQL is still transactional
            } finally { if (t.isActive()) t.rollback(); }
        }
        assertThat(version(4)).isZero();
        tx(s -> { s.find(Budget.class, 4L, LockModeType.PESSIMISTIC_FORCE_INCREMENT); return null; });
        assertThat(version(4)).isEqualTo(1);
    }

    @Test void independentChildVersionsDoNotProtectAggregateLimit() {
        seed(10);
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                Budget root = a.find(Budget.class, 10L);
                assertThat(total(a, 10) + 20).isEqualTo(root.getCapacity());
                var line = a.find(BudgetLine.class, 101L);
                tx(b -> {
                    Budget other = b.find(Budget.class, 10L);
                    assertThat(total(b, 10) + 20).isEqualTo(other.getCapacity());
                    b.find(BudgetLine.class, 102L).allocate(60);
                    return null;
                });
                line.allocate(60);
                ta.commit();
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        long finalTotal = tx(s -> total(s, 10));
        assertThat(finalTotal).isEqualTo(120);
        assertThat(version(10)).isZero();
    }

    @Test void commonRootForceIncrementRejectsOneWriterAndRollsBackItsChildDml() {
        seed(11);
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                Budget root = a.find(Budget.class, 11L, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
                assertThat(total(a, 11) + 20).isEqualTo(root.getCapacity());
                var line = a.find(BudgetLine.class, 111L);
                tx(b -> {
                    Budget other = b.find(Budget.class, 11L, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
                    assertThat(total(b, 11) + 20).isEqualTo(other.getCapacity());
                    b.find(BudgetLine.class, 112L).allocate(60);
                    return null;
                });
                line.allocate(60);
                a.flush(); // child UPDATE succeeds; root validation is deferred until commit
                assertThat(line.getUnits()).isEqualTo(60);
                assertOptimisticFailure(ta::commit);
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        long finalTotal = tx(s -> total(s, 11));
        int loserUnits = tx(s -> s.find(BudgetLine.class, 111L).getUnits());
        int winnerUnits = tx(s -> s.find(BudgetLine.class, 112L).getUnits());
        assertThat(finalTotal).isEqualTo(100);
        assertThat(loserUnits).isEqualTo(40);
        assertThat(winnerUnits).isEqualTo(60);
        assertThat(version(11)).isEqualTo(1);
    }

    @Test void versionlessAllRejectsDisjointChangesWhileDirtyAllowsThem() {
        tx(s -> { s.persist(new AllProfile(1)); s.persist(new DirtyProfile(1)); return null; });
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                var row = a.find(AllProfile.class, 1L);
                tx(b -> { b.find(AllProfile.class, 1L).annotate("note-winner"); return null; });
                row.rename("title-loser");
                assertOptimisticFailure(a::flush);
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                var row = a.find(DirtyProfile.class, 1L);
                tx(b -> { b.find(DirtyProfile.class, 1L).annotate("note-winner"); return null; });
                row.rename("title-other");
                sql.clear();
                a.flush();
                String update = sql.stream().filter(q -> q.startsWith("update lock_audit_dirty"))
                        .findFirst().orElseThrow();
                assertThat(update).contains("title").doesNotContain("note");
                ta.commit();
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        var all = tx(s -> s.find(AllProfile.class, 1L));
        var dirty = tx(s -> s.find(DirtyProfile.class, 1L));
        assertThat(all.getTitle()).isEqualTo("title-0");
        assertThat(all.getNote()).isEqualTo("note-winner");
        assertThat(dirty.getTitle()).isEqualTo("title-other");
        assertThat(dirty.getNote()).isEqualTo("note-winner");
    }

    @Test void versionlessDirtyRejectsSameFieldButDetachedMergeLosesOriginalSnapshot() {
        tx(s -> { s.persist(new DirtyProfile(2)); s.persist(new DirtyProfile(3)); return null; });
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                var row = a.find(DirtyProfile.class, 2L);
                tx(b -> { b.find(DirtyProfile.class, 2L).rename("winner"); return null; });
                row.rename("loser");
                assertOptimisticFailure(a::flush);
            } finally { if (ta.isActive()) ta.rollback(); }
        }
        var detached = tx(s -> s.find(DirtyProfile.class, 3L));
        tx(s -> { s.find(DirtyProfile.class, 3L).annotate("new note"); return null; });
        detached.rename("detached edit");
        tx(s -> { s.merge(detached); return null; }); // stale fields copied onto fresh snapshot
        var overwritten = tx(s -> s.find(DirtyProfile.class, 3L));
        assertThat(overwritten.getTitle()).isEqualTo("detached edit");
        assertThat(overwritten.getNote()).isEqualTo("note-0"); // intentionally reproduced lost update
        var winner = tx(s -> s.find(DirtyProfile.class, 2L));
        assertThat(winner.getTitle()).isEqualTo("winner");
    }

    @Test void springDataLockMetadataAppliesToQueriesInsideExplicitTransaction() {
        seed(12);
        tx(s -> {
            var repository = new JpaRepositoryFactory(s).getRepository(LockedBudgetRepository.class);
            Budget root = repository.findForWrite(12);
            assertThat(s.getLockMode(root)).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
            return null;
        });
        assertThat(version(12)).isZero();
        tx(s -> {
            var repository = new JpaRepositoryFactory(s).getRepository(LockedBudgetRepository.class);
            Budget root = repository.findForAggregateChange(12);
            assertThat(s.getLockMode(root)).isEqualTo(LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            return null;
        });
        assertThat(version(12)).isEqualTo(1);
    }

    @Test void retryReloadsInFreshPersistenceContextAndReturnsOnlyCommittedResult() {
        seed(20);
        var attempts = new ArrayList<EntityManager>();
        var conflicts = new ArrayList<Integer>();
        String result = JpaOptimisticRetry.execute(factory, 2, em -> {
            attempts.add(em);
            Budget root = em.find(Budget.class, 20L);
            if (attempts.size() == 1) renameInAnotherTransaction(20, "winner");
            root.rename(root.getLabel() + "+command");
            em.flush(); // actual stale update on attempt one
            return root.getLabel();
        }, attempt -> {
            assertThat(attempts.getLast().isOpen()).isFalse();
            conflicts.add(attempt);
        });
        assertThat(result).isEqualTo("winner+command");
        assertThat(attempts).hasSize(2);
        assertThat(attempts.get(0)).isNotSameAs(attempts.get(1));
        assertThat(attempts).allMatch(em -> !em.isOpen());
        assertThat(conflicts).containsExactly(1);
        var finalRoot = tx(s -> s.find(Budget.class, 20L));
        assertThat(finalRoot.getLabel()).isEqualTo(result);
        assertThat(finalRoot.getVersion()).isEqualTo(2);
    }

    @Test void retryIsBoundedAndDoesNotRetryBusinessErrors() {
        seed(21);
        var attempts = new AtomicInteger();
        var conflicts = new AtomicInteger();
        assertThatThrownBy(() -> JpaOptimisticRetry.execute(factory, 2, em -> {
            Budget root = em.find(Budget.class, 21L);
            int attempt = attempts.incrementAndGet();
            renameInAnotherTransaction(21, "winner-" + attempt);
            root.rename("loser");
            em.flush();
            return null;
        }, attempt -> conflicts.incrementAndGet())).isInstanceOf(OptimisticLockException.class);
        assertThat(attempts.get()).isEqualTo(2);
        assertThat(conflicts.get()).isEqualTo(1);
        var calls = new AtomicInteger();
        assertThatThrownBy(() -> JpaOptimisticRetry.execute(factory, 3, em -> {
            calls.incrementAndGet();
            throw new IllegalArgumentException("invalid command");
        }, attempt -> { throw new AssertionError("unexpected retry"); }))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(calls.get()).isEqualTo(1);
        var finalRoot = tx(s -> s.find(Budget.class, 21L));
        assertThat(finalRoot.getLabel()).isEqualTo("winner-2");
    }

    @Test void versionedDetachedMergeRejectsStaleRevisionAndRollsBackEarlierWork() {
        seed(40);
        seed(41);
        Budget detached = tx(s -> s.find(Budget.class, 40L));
        assertThat(detached.getVersion()).isZero();
        renameInAnotherTransaction(40, "winner");
        detached.rename("stale-client-edit");

        assertOptimisticFailure(() -> tx(s -> {
            // A real, unrelated UPDATE was flushed before the stale merge.
            var witness = s.find(Budget.class, 41L);
            witness.rename("must-roll-back");
            s.flush();
            assertThat(witness.getVersion()).isEqualTo(1L);
            s.merge(detached);
            s.flush();
            return null;
        }));
        tx(s -> {
            var committed = s.find(Budget.class, 40L);
            assertThat(committed.getLabel()).isEqualTo("winner");
            assertThat(committed.getVersion()).isEqualTo(1L);
            var witness = s.find(Budget.class, 41L);
            assertThat(witness.getLabel()).isEqualTo("initial");
            assertThat(witness.getVersion()).isZero();
            return null;
        });

        Budget fresh = tx(s -> s.find(Budget.class, 40L));
        fresh.rename("reviewed-edit");
        tx(s -> {
            Budget managed = s.merge(fresh);
            assertThat(managed).isNotSameAs(fresh);
            assertThat(s.contains(fresh)).isFalse();
            assertThat(s.contains(managed)).isTrue();
            s.flush();
            assertThat(managed.getVersion()).isEqualTo(2L);
            return null;
        });
        tx(s -> {
            var committed = s.find(Budget.class, 40L);
            assertThat(committed.getLabel()).isEqualTo("reviewed-edit");
            assertThat(committed.getVersion()).isEqualTo(2L);
            return null;
        });
    }

    @Test void identityMapIsNotDatabaseRepeatableReadAndRefreshUsesNewCommittedState() {
        seed(42);
        try (Session a = factory.openSession()) {
            Transaction ta = a.beginTransaction();
            try {
                int isolation = a.doReturningWork(c -> c.getTransactionIsolation());
                assertThat(isolation).isEqualTo(java.sql.Connection.TRANSACTION_READ_COMMITTED);
                Budget old = a.find(Budget.class, 42L);
                assertThat(old.getLabel()).isEqualTo("initial");
                assertThat(old.getVersion()).isZero();

                renameInAnotherTransaction(42, "winner");
                assertThat(a.find(Budget.class, 42L)).isSameAs(old);
                // The SQL predicate sees the newly committed row, but an entity result
                // resolves to the already-managed instance without overwriting its state.
                var matching = a.createSelectionQuery(
                        "from LockAuditRoot b where b.id=:id and b.label=:label", Budget.class)
                        .setParameter("id",42L).setParameter("label","winner").getSingleResult();
                assertThat(matching).isSameAs(old);
                assertThat(matching.getLabel()).isEqualTo("initial");
                assertThat(matching.getVersion()).isZero();
                assertThat(a.createSelectionQuery(
                        "select b.label from LockAuditRoot b where b.id=:id",String.class)
                        .setParameter("id",42L).getSingleResult()).isEqualTo("winner");

                a.refresh(old);
                assertThat(old.getLabel()).isEqualTo("winner");
                assertThat(old.getVersion()).isEqualTo(1L);
                a.clear();
                assertThat(a.find(Budget.class,42L)).isNotSameAs(old);
                ta.commit();
            } finally { if (ta.isActive()) ta.rollback(); }
        }
    }

    @Test void ownedValuesIncrementOwnerVersionButInverseMembershipAndChildStateDoNot() {
        tx(s -> {
            s.persist(new CollectionOwner(1L));
            return null;
        });
        tx(s -> {
            var owner = s.find(CollectionOwner.class,1L);
            assertThat(owner.getVersion()).isZero();
            owner.getTags().add("owned-value");
            s.flush();
            assertThat(owner.getVersion()).isEqualTo(1L);
            return null;
        });
        tx(s -> {
            var owner = s.find(CollectionOwner.class,1L);
            assertThat(owner.getTags()).containsExactly("owned-value");
            assertThat(owner.getVersion()).isEqualTo(1L);
            s.persist(owner.addChild(101L,"child"));
            s.flush();
            assertThat(owner.getVersion()).isEqualTo(1L);
            return null;
        });
        tx(s -> {
            var owner = s.find(CollectionOwner.class,1L);
            assertThat(owner.getChildren()).extracting(CollectionChild::getId).containsExactly(101L);
            var child = owner.getChildren().getFirst();
            assertThat(child.getVersion()).isZero();
            child.rename("changed-child");
            s.flush();
            assertThat(child.getVersion()).isEqualTo(1L);
            assertThat(owner.getVersion()).isEqualTo(1L);
            return null;
        });
        tx(s -> {
            var owner = s.find(CollectionOwner.class,1L);
            assertThat(owner.getChildren().getFirst().getLabel()).isEqualTo("changed-child");
            assertThat(owner.getChildren().getFirst().getVersion()).isEqualTo(1L);
            assertThat(owner.getVersion()).isEqualTo(1L);
            assertThat(owner.getTags().remove("owned-value")).isTrue();
            s.flush();
            assertThat(owner.getVersion()).isEqualTo(2L);
            return null;
        });
        tx(s -> {
            var owner = s.find(CollectionOwner.class,1L);
            assertThat(owner.getTags()).isEmpty();
            assertThat(owner.getChildren()).hasSize(1);
            assertThat(owner.getVersion()).isEqualTo(2L);
            return null;
        });
    }

    protected void seed(long id) {
        tx(s -> {
            var root = new Budget(id,100);
            s.persist(root);
            s.persist(new BudgetLine(id*10+1,root,40));
            s.persist(new BudgetLine(id*10+2,root,40));
            return null;
        });
    }

    private static long total(Session session, long id) {
        return session.createQuery("select sum(l.units) from LockAuditLine l where l.root.id=:id", Long.class)
                .setParameter("id",id).getSingleResult();
    }

    private long version(long id) { return tx(s -> s.find(Budget.class,id).getVersion()); }
    private void renameInAnotherTransaction(long id, String label) {
        tx(s -> { s.find(Budget.class,id).rename(label); return null; });
    }
    private static boolean rootUpdate(String q) { return q.startsWith("update lock_audit_root"); }

    private static void assertOptimisticFailure(Runnable action) {
        assertThatThrownBy(action::run).satisfies(e -> {
            boolean known = false;
            for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                if (cause instanceof OptimisticLockException || cause instanceof StaleObjectStateException
                        || cause instanceof OptimisticEntityLockException) {
                    known = true;
                    break;
                }
            }
            assertThat(known).as("actual optimistic failure: %s", e).isTrue();
        });
    }

    protected <T> T tx(Function<Session,T> action) {
        try (Session s = factory.openSession()) {
            Transaction t = s.beginTransaction();
            try {
                T result = action.apply(s);
                t.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                if (t.isActive()) t.rollback();
                throw failure;
            }
        }
    }
}
