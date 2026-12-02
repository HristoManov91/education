package bg.hristomanov.education.hperf;

import bg.hristomanov.education.ormaudit.EnhancedDocument;
import bg.hristomanov.education.ormaudit.PerformanceExamples;
import bg.hristomanov.education.ormaudit.PerformanceExamples.*;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.ManyToMany;
import java.lang.reflect.AnnotatedElement;
import org.hibernate.Hibernate;
import org.hibernate.LazyInitializationException;
import org.hibernate.proxy.HibernateProxy;
import org.hibernate.query.Order;
import org.hibernate.query.Page;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.SessionEventListener;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.engine.spi.SelfDirtinessTracker;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ORM-level evidence on two real dialects (H2 and PostgreSQL), no timing assertions. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class PerformanceAuditContract {
    private final List<String> sql = new ArrayList<>();
    private SessionFactory factory;

    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config = new Configuration();
        for (Class<?> entity : PerformanceExamples.entityClasses()) config.addAnnotatedClass(entity);
        config.setProperty("hibernate.connection.url", jdbcUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.connection.pool_size", "4");
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.generate_statistics", "true");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setProperty("hibernate.cache.use_query_cache", "false");
        config.setProperty("hibernate.query.plan_cache_enabled", "true");
        config.setProperty("hibernate.query.plan_cache_max_size", "128");
        config.setProperty("hibernate.query.in_clause_parameter_padding", "true");
        config.getProperties().put("hibernate.session_factory.statement_inspector",
                (StatementInspector) statement -> {
                    sql.add(statement.toLowerCase(Locale.ROOT));
                    return statement;
                });
        factory = config.buildSessionFactory();
        tx(s -> {
            for (long id=1; id<=5; id++) {
                var folder = new Folder(id);
                folder.addFile(10*id);
                folder.addFile(10*id+1);
                s.persist(folder);
            }
            for (long id=1; id<=8; id++) s.persist(new TaskRow(id,"task-"+id,"PENDING"));
            s.persist(new GraphRow(1L, s.getReference(Folder.class, 1L),
                    s.getReference(Folder.class, 2L)));
            for (long id=1; id<=5; id++) s.persist(new KeyRow(id,"team-a", id<=3 ? 1 : 2));
            s.persist(new KeyRow(6L,"team-b",1));
            return null;
        });
    }

    @AfterAll void close() { if (factory != null) factory.close(); }

    @Test void batchAndSubselectFetchingReduceSecondaryQueriesForSameCollectionData() {
        var naive = loadFolders(0,false,false);
        var batch = loadFolders(3,false,false);
        var subselect = loadFolders(0,true,false);
        var joined = loadFolders(0,false,true);
        assertThat(naive.rows()).containsExactly(10L,11L,20L,21L,30L,31L,40L,41L,50L,51L);
        assertThat(batch.rows()).isEqualTo(naive.rows());
        assertThat(subselect.rows()).isEqualTo(naive.rows());
        assertThat(joined.rows()).isEqualTo(naive.rows());
        assertThat(naive.statements()).isEqualTo(6);
        assertThat(batch.statements()).isBetween(2,5);
        assertThat(subselect.statements()).isEqualTo(2);
        assertThat(joined.statements()).isEqualTo(1);
    }

    private record FetchResult(List<Long> rows, int statements) {}
    private FetchResult loadFolders(int batch, boolean subselect, boolean joined) {
        return tx(s -> {
            s.setFetchBatchSize(batch);
            s.setSubselectFetchingEnabled(subselect);
            sql.clear();
            String hql = joined
                    ? "select f from AuditFolder f left join fetch f.files order by f.id"
                    : "from AuditFolder f order by f.id";
            var parents = s.createQuery(hql,Folder.class).getResultList();
            assertThat(parents).hasSize(5);
            List<Long> result = parents.stream()
                    .flatMap(f -> f.getFiles().stream()).map(FileRow::getId).sorted().toList();
            int selects = (int) sql.stream().filter(q -> q.startsWith("select")).count();
            return new FetchResult(result,selects);
        });
    }

    @Test void fetchGraphCanSuppressLegacyEagerAssociationWhileLoadGraphPreservesIt() {
        tx(s -> {
            sql.clear();
            var row = s.find(GraphRow.class, 1L);
            assertThat(Hibernate.isInitialized(row.getPrimaryFolder())).isTrue();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder())).isFalse();
            assertThat(sql).anyMatch(q -> q.contains("perf_audit_folder"));
            return null;
        });
        tx(s -> {
            sql.clear();
            var row = s.createSelectionQuery("from AuditGraphRow r where r.id = :id", GraphRow.class)
                    .setParameter("id", 1L).getSingleResult();
            assertThat(Hibernate.isInitialized(row.getPrimaryFolder())).isTrue();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder())).isFalse();
            assertThat(sql).anyMatch(q -> q.contains("perf_audit_folder"));
            return null;
        });
        tx(s -> {
            var graph = s.createEntityGraph(GraphRow.class);
            sql.clear();
            var row = s.find(GraphRow.class, 1L, Map.of("jakarta.persistence.fetchgraph", graph));
            assertThat(Hibernate.isInitialized(row.getPrimaryFolder())).isFalse();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder())).isFalse();
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).doesNotContain("perf_audit_folder"));
            return null;
        });
        tx(s -> {
            var graph = s.createEntityGraph(GraphRow.class);
            graph.addAttributeNodes("secondaryFolder");
            sql.clear();
            var row = s.find(GraphRow.class, 1L, Map.of("jakarta.persistence.loadgraph", graph));
            assertThat(Hibernate.isInitialized(row.getPrimaryFolder())).isTrue();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder())).isTrue();
            assertThat(row.getPrimaryFolder().getId()).isEqualTo(1L);
            assertThat(row.getSecondaryFolder().getId()).isEqualTo(2L);
            return null;
        });
        tx(s -> {
            var graph = s.createEntityGraph(GraphRow.class);
            graph.addAttributeNodes("secondaryFolder");
            sql.clear();
            var row = s.createSelectionQuery("from AuditGraphRow r where r.id = :id", GraphRow.class)
                    .setParameter("id", 1L).setHint("jakarta.persistence.fetchgraph", graph).getSingleResult();
            assertThat(Hibernate.isInitialized(row.getPrimaryFolder())).isFalse();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder())).isTrue();
            assertThat(row.getSecondaryFolder().getId()).isEqualTo(2L);
            return null;
        });
    }

    @Test void findMultiplePreservesInputPositionsMissingIdsAndManagedIdentity() {
        List<Long> ids = List.of(3L, 9999L, 1L, 2L, 3L);
        int individualSelects = tx(s -> {
            sql.clear();
            List<Folder> rows = ids.stream().map(id -> s.find(Folder.class, id)).toList();
            assertThat(rows).extracting(row -> row == null ? null : row.getId())
                    .containsExactly(3L, null, 1L, 2L, 3L);
            return (int) sql.stream().filter(q -> q.startsWith("select")).count();
        });
        tx(s -> {
            sql.clear();
            List<Folder> rows = s.findMultiple(Folder.class, ids);
            assertThat(rows).extracting(row -> row == null ? null : row.getId())
                    .containsExactly(3L, null, 1L, 2L, 3L);
            assertThat(rows.get(0)).isSameAs(rows.get(4));
            assertThat(rows.get(0)).isSameAs(s.find(Folder.class, 3L));
            assertThat(rows.stream().filter(java.util.Objects::nonNull))
                    .allMatch(Hibernate::isInitialized);
            assertThat(sql.stream().filter(q -> q.startsWith("select")).count())
                    .isPositive().isLessThan(individualSelects);
            return null;
        });
        tx(s -> {
            Folder alreadyManaged = s.find(Folder.class, 1L);
            assertThat(s.findMultiple(Folder.class, List.of(2L, 1L)).get(1))
                    .isSameAs(alreadyManaged);
            assertThat(s.findMultiple(Folder.class, List.of())).isEmpty();
            return null;
        });
    }

    @Test void referenceAndUnproxyHaveExplicitInitializationAndDetachBoundaries() {
        tx(s -> {
            sql.clear();
            Folder reference = s.getReference(Folder.class, 4L);
            assertThat(reference).isInstanceOf(HibernateProxy.class);
            assertThat(Hibernate.isInitialized(reference)).isFalse();
            assertThat(factory.getPersistenceUnitUtil().getIdentifier(reference)).isEqualTo(4L);
            assertThat(sql).isEmpty();

            Folder entity = Hibernate.unproxy(reference, Folder.class);
            assertThat(entity).isNotInstanceOf(HibernateProxy.class);
            assertThat(Hibernate.isInitialized(reference)).isTrue();
            assertThat(entity.getId()).isEqualTo(4L);
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).contains("perf_audit_folder"));
            assertThat(Hibernate.isInitialized(entity.getFiles())).isFalse();

            sql.clear();
            Hibernate.initialize(entity.getFiles());
            assertThat(entity.getFiles()).extracting(FileRow::getId).containsExactly(40L, 41L);
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).contains("perf_audit_file"));
            return null;
        });
        Folder detached = tx(s -> s.getReference(Folder.class, 5L));
        assertThat(Hibernate.isInitialized(detached)).isFalse();
        assertThatThrownBy(() -> Hibernate.unproxy(detached, Folder.class))
                .isInstanceOf(LazyInitializationException.class);
    }

    @Test void nestedGraphLoadsSelectedCollectionAndWarmContextDoesNotUnloadIt() {
        GraphRow detached = tx(s -> {
            var graph = s.createEntityGraph(GraphRow.class);
            graph.addSubgraph("secondaryFolder", Folder.class).addAttributeNodes("files");
            sql.clear();
            GraphRow row = s.find(GraphRow.class, 1L, Map.of("jakarta.persistence.fetchgraph", graph));
            assertThat(Hibernate.isInitialized(row.getPrimaryFolder())).isFalse();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder())).isTrue();
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder().getFiles())).isTrue();
            assertThat(sql).anyMatch(q -> q.contains("perf_audit_file"));
            sql.clear();
            assertThat(row.getSecondaryFolder().getFiles()).extracting(FileRow::getId)
                    .containsExactly(20L,21L);
            assertThat(sql).isEmpty();

            var emptyGraph = s.createEntityGraph(GraphRow.class);
            assertThat(s.find(GraphRow.class, 1L, Map.of("jakarta.persistence.fetchgraph", emptyGraph)))
                    .isSameAs(row);
            assertThat(Hibernate.isInitialized(row.getSecondaryFolder().getFiles())).isTrue();
            return row;
        });
        assertThat(detached.getSecondaryFolder().getFiles()).extracting(FileRow::getId)
                .containsExactly(20L,21L);
    }

    @Test void explicitCollectionSizeAndMembershipDoNotMaterializeLazyCollection() {
        tx(s -> {
            Folder folder = s.find(Folder.class, 1L);
            List<FileRow> files = folder.getFiles();
            assertThat(Hibernate.isInitialized(files)).isFalse();

            sql.clear();
            assertThat(Hibernate.size(files)).isEqualTo(2);
            assertThat(Hibernate.isInitialized(files)).isFalse();
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).contains("count(", "perf_audit_file"));
            assertThat(Hibernate.isEmpty(files)).isFalse();
            assertThat(Hibernate.isInitialized(files)).isFalse();

            FileRow member = s.getReference(FileRow.class, 10L);
            FileRow nonMember = s.getReference(FileRow.class, 20L);
            assertThat(Hibernate.contains(files, member)).isTrue();
            assertThat(Hibernate.contains(files, nonMember)).isFalse();
            assertThat(Hibernate.isInitialized(files)).isFalse();

            sql.clear();
            assertThat(files.size()).isEqualTo(2);
            // Ordinary size may reuse the size cached by Hibernate.size; traversal must load.
            assertThat(files).extracting(FileRow::getId).containsExactly(10L,11L);
            assertThat(Hibernate.isInitialized(files)).isTrue();
            assertThat(sql).anyMatch(q -> q.contains("perf_audit_file"));
            return null;
        });
    }

    @Test void nativeKeyedPaginationPreservesTieBreakerScopeAndBackwardNavigation() {
        tx(s -> {
            var key = Page.first(2).<KeyRow>keyedBy(List.of(
                    Order.asc(KeyRow.class,"priority"), Order.asc(KeyRow.class,"id")));
            var query = s.createSelectionQuery("from AuditKeyRow k where k.scope = :scope", KeyRow.class)
                    .setParameter("scope","team-a");
            sql.clear();
            var first = query.getKeyedResultList(key);
            assertThat(first.getResultList()).extracting(KeyRow::getId).containsExactly(1L,2L);
            assertThat(first.isLastPage()).isFalse();
            var second = query.getKeyedResultList(first.getNextPage());
            assertThat(second.getResultList()).extracting(KeyRow::getId).containsExactly(3L,4L);
            var third = query.getKeyedResultList(second.getNextPage());
            assertThat(third.getResultList()).extracting(KeyRow::getId).containsExactly(5L);
            assertThat(third.isLastPage()).isTrue();
            var previous = query.getKeyedResultList(third.getPreviousPage());
            assertThat(previous.getResultList()).extracting(KeyRow::getId).containsExactly(3L,4L);
            assertThat(sql.stream().filter(q -> q.startsWith("select")).toList()).hasSize(4)
                    .allMatch(q -> q.contains("perf_audit_key_row") && q.contains("scope_name")
                            && q.contains("priority_no")
                            && !q.contains("count("));
            return null;
        });
    }

    @Test void enhancementDefersBasicAttributesAndSeparatesLazyGroups() {
        tx(s -> {
            s.persist(new EnhancedDocument(101,"summary","full body","private notes"));
            s.persist(new PlainDocument(101,"summary","full body","private notes"));
            return null;
        });
        // Fail, rather than silently exercise two plain entities, if build enhancement didn't happen.
        assertThat(SelfDirtinessTracker.class.isAssignableFrom(EnhancedDocument.class)).isTrue();
        assertThat(SelfDirtinessTracker.class.isAssignableFrom(PlainDocument.class)).isFalse();
        tx(s -> {
            sql.clear();
            var plain = s.find(PlainDocument.class,101L);
            assertThat(Hibernate.isPropertyInitialized(plain,"body")).isTrue();
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).contains("body_text","notes_text"));
            sql.clear();
            assertThat(plain.getBody()).isEqualTo("full body");
            assertThat(sql).isEmpty();

            var enhanced = s.find(EnhancedDocument.class,101L);
            assertThat(enhanced.getTitle()).isEqualTo("summary");
            assertThat(Hibernate.isPropertyInitialized(enhanced,"body")).isFalse();
            assertThat(Hibernate.isPropertyInitialized(enhanced,"notes")).isFalse();
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).doesNotContain("body_text","notes_text"));
            sql.clear();
            assertThat(enhanced.getBody()).isEqualTo("full body");
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).contains("body_text").doesNotContain("notes_text"));
            assertThat(Hibernate.isPropertyInitialized(enhanced,"body")).isTrue();
            assertThat(Hibernate.isPropertyInitialized(enhanced,"notes")).isFalse();
            sql.clear();
            assertThat(enhanced.getBody()).isEqualTo("full body");
            assertThat(sql).isEmpty();
            assertThat(enhanced.getNotes()).isEqualTo("private notes");
            assertThat(sql).singleElement().satisfies(q -> assertThat(q).contains("notes_text"));
            return null;
        });
    }

    @Test void enhancedDirtyTrackingPersistsChangesWithoutLoadingUnchangedLazyGroups() {
        tx(s -> {
            s.persist(new EnhancedDocument(102,"old","body-102","notes-102"));
            return null;
        });
        tx(s -> {
            var doc = s.find(EnhancedDocument.class,102L);
            assertThat(Hibernate.isPropertyInitialized(doc,"body")).isFalse();
            var tracker = (SelfDirtinessTracker) doc;
            assertThat(tracker.$$_hibernate_hasDirtyAttributes()).isFalse();
            doc.rename("new");
            assertThat(tracker.$$_hibernate_getDirtyAttributes()).contains("title");
            sql.clear();
            s.flush();
            assertThat(sql).anySatisfy(q -> assertThat(q).startsWith("update").contains("title","version"));
            assertThat(sql).noneMatch(q -> q.startsWith("select"));
            assertThat(Hibernate.isPropertyInitialized(doc,"body")).isFalse();
            assertThat(doc.getVersion()).isEqualTo(1);
            return null;
        });
        tx(s -> {
            var doc = s.find(EnhancedDocument.class,102L);
            assertThat(doc.getTitle()).isEqualTo("new");
            assertThat(doc.getBody()).isEqualTo("body-102");
            assertThat(doc.getNotes()).isEqualTo("notes-102");
            return null;
        });
    }

    @Test void readOnlyEntityDoesNotDirtyFlushButReadOnlySessionIsNotDatabaseAuthorization() {
        tx(s -> {
            s.persist(new TaskRow(201,"before","PENDING"));
            s.persist(new TaskRow(202,"normal","PENDING"));
            return null;
        });
        tx(s -> {
            var beforeDefault = s.find(TaskRow.class,202L);
            s.setDefaultReadOnly(true);
            var readOnly = s.find(TaskRow.class,201L);
            assertThat(s.isReadOnly(readOnly)).isTrue();
            assertThat(s.isReadOnly(beforeDefault)).isFalse(); // setting doesn't alter loaded entity
            readOnly.rename("ignored");
            beforeDefault.rename("saved");
            sql.clear();
            s.flush();
            assertThat(sql.stream().filter(q -> q.startsWith("update")).count()).isEqualTo(1);
            assertThat(readOnly.getTitle()).isEqualTo("ignored"); // local Java state changed
            // Explicit bulk DML still works in this ordinary database transaction.
            assertThat(s.createMutationQuery("update AuditTaskRow set status='DONE' where id=201")
                    .executeUpdate()).isEqualTo(1);
            return null;
        });
        tx(s -> {
            assertThat(s.find(TaskRow.class,201L).getTitle()).isEqualTo("before");
            assertThat(s.find(TaskRow.class,201L).getStatus()).isEqualTo("DONE");
            assertThat(s.find(TaskRow.class,202L).getTitle()).isEqualTo("saved");
            return null;
        });
    }

    @Test void stableHqlWithBindsReusesOrmInterpretationButExecutesSqlForEachRead() {
        String hql = "select t.title from AuditTaskRow t where t.id = :taskId";
        var stats = factory.getStatistics();
        stats.clear();
        sql.clear();
        tx(s -> {
            assertThat(s.createQuery(hql,String.class).setParameter("taskId",1L).getSingleResult())
                    .isEqualTo("task-1");
            assertThat(stats.getQueryPlanCacheMissCount()).isPositive();
            long priorHits = stats.getQueryPlanCacheHitCount();
            assertThat(s.createQuery(hql,String.class).setParameter("taskId",2L).getSingleResult())
                    .isEqualTo("task-2");
            assertThat(stats.getQueryPlanCacheHitCount()).isGreaterThan(priorHits);
            return null;
        });
        assertThat(sql.stream().filter(q -> q.startsWith("select")).count()).isEqualTo(2);
        assertThat(sql.stream().filter(q -> q.startsWith("select")).distinct().count()).isEqualTo(1);
    }

    @Test void inPaddingGroupsPositiveMembershipSqlShapesWithoutChangingResults() {
        tx(s -> {
            var a = membership(s,5);
            var b = membership(s,6);
            var c = membership(s,7);
            assertThat(a).isEqualTo(b).isEqualTo(c);
            assertThat(a.chars().filter(ch -> ch=='?').count()).isEqualTo(8);
            return null;
        });
    }

    private String membership(Session s, int count) {
        List<Long> ids = LongStream.rangeClosed(1,count).boxed().toList();
        sql.clear();
        var result = s.createQuery("select t.id from AuditTaskRow t where t.id in :ids order by t.id", Long.class)
                .setParameterList("ids", ids).getResultList();
        assertThat(result).containsExactlyElementsOf(ids);
        return sql.stream().filter(q -> q.startsWith("select")).findFirst().orElseThrow();
    }

    @Test void ordinaryBulkUpdateCanBeOverwrittenByStaleEntityButVersionIncrementRejectsIt() {
        tx(s -> {
            s.persist(new TaskRow(301,"old","PENDING"));
            s.persist(new TaskRow(302,"old","PENDING"));
            return null;
        });
        try (Session stale = factory.openSession()) {
            Transaction transaction = stale.beginTransaction();
            try {
                var task = stale.find(TaskRow.class,301L);
                tx(s -> {
                    assertThat(s.createMutationQuery("update AuditTaskRow set status='DONE' where id=301")
                            .executeUpdate()).isEqualTo(1);
                    return null;
                });
                task.rename("stale edit");
                transaction.commit(); // version unchanged by bulk DML, static UPDATE overwrites status
            } finally { if (transaction.isActive()) transaction.rollback(); }
        }
        tx(s -> {
            var task = s.find(TaskRow.class,301L);
            assertThat(task.getStatus()).isEqualTo("PENDING"); // intentionally reproduced lost update
            assertThat(task.getTitle()).isEqualTo("stale edit");
            return null;
        });
        try (Session stale = factory.openSession()) {
            Transaction transaction = stale.beginTransaction();
            try {
                var task = stale.find(TaskRow.class,302L);
                tx(s -> {
                    assertThat(s.createMutationQuery("""
                            update AuditTaskRow t set t.status='DONE', t.version=t.version+1
                            where t.id=302 and t.version=0
                            """).executeUpdate()).isEqualTo(1);
                    return null;
                });
                task.rename("stale edit");
                assertThatThrownBy(stale::flush).isInstanceOf(OptimisticLockException.class);
            } finally { if (transaction.isActive()) transaction.rollback(); }
        }
        tx(s -> {
            var task = s.find(TaskRow.class,302L);
            assertThat(task.getTitle()).isEqualTo("old");
            assertThat(task.getStatus()).isEqualTo("DONE");
            assertThat(task.getVersion()).isEqualTo(1);
            return null;
        });
    }

    @Test void criteriaBulkTransitionAndDeleteRequireExplicitScopeVersionAndContextReset() {
        tx(s -> {
            s.persist(new TaskRow(501L, "criteria target", "PENDING"));
            s.persist(new TaskRow(502L, "other pending", "PENDING"));
            s.persist(new TaskRow(503L, "other done", "DONE"));
            return null;
        });
        tx(s -> {
            var managed = s.find(TaskRow.class, 501L);
            assertThat(managed.getVersion()).isZero();
            var cb = s.getCriteriaBuilder();
            var model = factory.getMetamodel().entity(TaskRow.class);
            var id = model.getSingularAttribute("id", Long.class);
            var status = model.getSingularAttribute("status", String.class);
            var version = model.getSingularAttribute("version", long.class);

            var update = cb.createCriteriaUpdate(TaskRow.class);
            var r = update.from(TaskRow.class);
            var target = cb.parameter(Long.class, "target");
            var expected = cb.parameter(Long.class, "expected");
            var oldStatus = cb.parameter(String.class, "oldStatus");
            var newStatus = cb.parameter(String.class, "newStatus");
            update.set(r.get(status), newStatus);
            update.set(r.get(version), cb.sum(r.get(version), 1L));
            update.where(cb.equal(r.get(id), target), cb.equal(r.get(version), expected),
                    cb.equal(r.get(status), oldStatus));
            var mutation = s.createMutationQuery(update).setParameter(target, 501L)
                    .setParameter(expected, 0L).setParameter(oldStatus, "PENDING")
                    .setParameter(newStatus, "DONE");
            sql.clear();
            assertThat(mutation.executeUpdate()).isEqualTo(1);
            assertThat(mutation.executeUpdate()).isZero();
            assertThat(sql.stream().filter(q -> q.startsWith("update")).toList())
                    .hasSize(2).allSatisfy(q -> assertThat(q)
                            .contains("perf_audit_task", "task_status", "version", "?"));
            // Bulk DML does not synchronize the already loaded entity.
            assertThat(s.find(TaskRow.class, 501L)).isSameAs(managed);
            assertThat(managed.getStatus()).isEqualTo("PENDING");
            assertThat(managed.getVersion()).isZero();
            s.clear();
            var changed = s.find(TaskRow.class, 501L);
            assertThat(changed.getStatus()).isEqualTo("DONE");
            assertThat(changed.getVersion()).isEqualTo(1L);

            var delete = cb.createCriteriaDelete(TaskRow.class);
            var d = delete.from(TaskRow.class);
            var deleteId = cb.parameter(Long.class, "id");
            var deleteVersion = cb.parameter(Long.class, "version");
            var deleteStatus = cb.parameter(String.class, "status");
            delete.where(cb.equal(d.get(id), deleteId), cb.equal(d.get(version), deleteVersion),
                    cb.equal(d.get(status), deleteStatus));
            var deletion = s.createMutationQuery(delete).setParameter(deleteId, 501L)
                    .setParameter(deleteStatus, "DONE");
            assertThat(deletion.setParameter(deleteVersion, 0L).executeUpdate()).isZero();
            assertThat(deletion.setParameter(deleteVersion, 1L).executeUpdate()).isEqualTo(1);
            assertThat(s.find(TaskRow.class, 501L)).isSameAs(changed);
            s.clear();
            assertThat(s.find(TaskRow.class, 501L)).isNull();
            return null;
        });
        tx(s -> {
            assertThat(s.find(TaskRow.class, 501L)).isNull();
            assertThat(s.find(TaskRow.class, 502L).getStatus()).isEqualTo("PENDING");
            assertThat(s.find(TaskRow.class, 503L).getStatus()).isEqualTo("DONE");
            assertThat(s.find(TaskRow.class, 503L).getVersion()).isZero();
            return null;
        });
    }

    @Test void sessionBatchSizeControlsInsertUpdateDeleteWithoutChangingFactoryDefault() {
        Integer factoryDefault = tx(Session::getJdbcBatchSize);
        for (int size : new int[]{0,3}) {
            long first = size == 0 ? 601L : 611L;
            var events = new AtomicInteger();
            tx(s -> {
                s.setJdbcBatchSize(size);
                assertThat(s.getJdbcBatchSize()).isEqualTo(size);
                s.addEventListeners(new SessionEventListener() {
                    @Override public void jdbcExecuteBatchStart() { events.incrementAndGet(); }
                });
                for (long id=first; id<first+6; id++) {
                    s.persist(new TaskRow(id,"batch-"+id,"PENDING"));
                }
                s.flush();
                assertBatchEvents(size, events.get());
                s.clear();
                var rows = s.createSelectionQuery(
                        "from AuditTaskRow t where t.id>=:first and t.id<:end order by t.id",TaskRow.class)
                        .setParameter("first",first).setParameter("end",first+6).getResultList();
                assertThat(rows).hasSize(6).allSatisfy(t -> assertThat(t.getVersion()).isZero());
                events.set(0);
                rows.forEach(t -> t.rename("batch-updated"));
                s.flush();
                assertBatchEvents(size,events.get());
                return null;
            });
            Integer nextSessionDefault = tx(Session::getJdbcBatchSize);
            assertThat(nextSessionDefault).isEqualTo(factoryDefault);
            tx(s -> {
                var rows = s.createSelectionQuery(
                        "from AuditTaskRow t where t.id>=:first and t.id<:end order by t.id",TaskRow.class)
                        .setParameter("first",first).setParameter("end",first+6).getResultList();
                assertThat(rows).hasSize(6).allSatisfy(t -> {
                    assertThat(t.getTitle()).isEqualTo("batch-updated");
                    assertThat(t.getVersion()).isEqualTo(1L);
                });
                s.setJdbcBatchSize(size);
                events.set(0);
                s.addEventListeners(new SessionEventListener() {
                    @Override public void jdbcExecuteBatchStart() { events.incrementAndGet(); }
                });
                rows.forEach(s::remove);
                s.flush();
                assertBatchEvents(size,events.get());
                return null;
            });
            tx(s -> {
                assertThat(s.createSelectionQuery(
                        "select count(t) from AuditTaskRow t where t.id>=:first and t.id<:end",Long.class)
                        .setParameter("first",first).setParameter("end",first+6).getSingleResult()).isZero();
                return null;
            });
        }
        Integer finalDefault = tx(Session::getJdbcBatchSize);
        assertThat(finalDefault).isEqualTo(factoryDefault);
    }

    private static void assertBatchEvents(int size, int count) {
        if (size==0) assertThat(count).isZero();
        else assertThat(count).isPositive();
    }

    @Test void declaredEagerAssociationPolicyIdentifiesImplicitAndExplicitDefaults() {
        // Deliberately narrow declaration-level guard for these annotation-mapped fixtures.
        // This is not a validator of actual SQL, XML overrides, graphs or enhancement.
        var eager = new java.util.TreeSet<String>();
        for (var entity : factory.getMetamodel().getEntities()) {
            for (var attribute : entity.getAttributes()) {
                if (!attribute.isAssociation()) continue;
                if (!(attribute.getJavaMember() instanceof AnnotatedElement member)) {
                    throw new AssertionError("Unexpected unmapped member: " + attribute.getName());
                }
                FetchType fetch;
                if (member.isAnnotationPresent(ManyToOne.class)) {
                    fetch=member.getAnnotation(ManyToOne.class).fetch();
                } else if (member.isAnnotationPresent(OneToOne.class)) {
                    fetch=member.getAnnotation(OneToOne.class).fetch();
                } else if (member.isAnnotationPresent(OneToMany.class)) {
                    fetch=member.getAnnotation(OneToMany.class).fetch();
                } else if (member.isAnnotationPresent(ManyToMany.class)) {
                    fetch=member.getAnnotation(ManyToMany.class).fetch();
                } else {
                    throw new AssertionError("Unsupported association declaration: "
                            + entity.getName() + "." + attribute.getName());
                }
                if (fetch == FetchType.EAGER) eager.add(entity.getName() + "." + attribute.getName());
            }
        }
        // Intentional legacy examples are the exact allowlist; a new eager association fails this guard.
        assertThat(eager).containsExactly("AuditDefaultGraphRow.folder","AuditGraphRow.primaryFolder");
        assertThat(eager).doesNotContain("AuditGraphRow.secondaryFolder","AuditFileRow.folder","AuditFolder.files");
    }

    @Test void doWorkUsesCurrentTransactionButDoesNotFlushOrRefreshManagedState() {
        tx(s -> {
            s.persist(new TaskRow(801L,"original","PENDING"));
            return null;
        });
        try (Session session=factory.openSession()) {
            Transaction transaction=session.beginTransaction();
            try {
                TaskRow managed=session.find(TaskRow.class,801L);
                managed.rename("pending ORM edit");
                assertThat(readTaskTitleWithJdbc(session,801L)).isEqualTo("original");
                session.flush();
                assertThat(readTaskTitleWithJdbc(session,801L)).isEqualTo("pending ORM edit");
                assertThat(managed.getVersion()).isEqualTo(1L);

                session.doWork(connection -> {
                    assertThat(connection.getAutoCommit()).isFalse();
                    try(var statement=connection.prepareStatement("""
                            update perf_audit_task
                            set task_status=?, version=version+1 where id=? and version=?
                            """)) {
                        statement.setString(1,"DONE");
                        statement.setLong(2,801L);
                        statement.setLong(3,1L);
                        assertThat(statement.executeUpdate()).isEqualTo(1);
                    }
                });
                assertThat(session.find(TaskRow.class,801L)).isSameAs(managed);
                assertThat(managed.getStatus()).isEqualTo("PENDING");
                assertThat(managed.getVersion()).isEqualTo(1L);
                session.refresh(managed);
                assertThat(managed.getStatus()).isEqualTo("DONE");
                assertThat(managed.getVersion()).isEqualTo(2L);
                transaction.rollback();
            } finally { if(transaction.isActive()) transaction.rollback(); }
        }
        tx(s -> {
            TaskRow committed=s.find(TaskRow.class,801L);
            assertThat(committed.getTitle()).isEqualTo("original");
            assertThat(committed.getStatus()).isEqualTo("PENDING");
            assertThat(committed.getVersion()).isZero();
            return null;
        });
    }

    private static String readTaskTitleWithJdbc(Session session, long id) {
        return session.doReturningWork(connection -> {
            try(var statement=connection.prepareStatement(
                    "select title from perf_audit_task where id=?")) {
                statement.setLong(1,id);
                try(var rows=statement.executeQuery()) {
                    assertThat(rows.next()).isTrue();
                    return rows.getString(1);
                }
            }
        });
    }

    private <T> T tx(Function<Session,T> action) {
        try (Session s = factory.openSession()) {
            Transaction transaction = s.beginTransaction();
            try {
                T result = action.apply(s);
                transaction.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                if (transaction.isActive()) transaction.rollback();
                throw failure;
            }
        }
    }
}
