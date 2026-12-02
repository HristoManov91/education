package bg.hristomanov.education.hperf;

import bg.hristomanov.education.queryaudit.QueryExamples;
import bg.hristomanov.education.queryaudit.QueryExamples.*;
import bg.hristomanov.education.queryaudit.QueryReadModels;
import jakarta.persistence.Tuple;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.loader.MultipleBagFetchException;
import org.hibernate.query.SemanticException;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AdvancedQueryContract {
    protected SessionFactory factory;
    protected final List<String> sql = new ArrayList<>();
    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config = new Configuration();
        for (Class<?> entity : QueryExamples.entityClasses()) config.addAnnotatedClass(entity);
        config.setProperty("hibernate.connection.url", jdbcUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.hbm2ddl.auto","create-drop");
        config.setProperty("hibernate.mapping.default_list_semantics","BAG");
        config.setProperty("hibernate.cache.use_second_level_cache","false");
        config.setProperty("hibernate.cache.use_query_cache","false");
        config.getProperties().put("hibernate.session_factory.statement_inspector",
                (StatementInspector) statement -> {
                    sql.add(statement.toLowerCase(Locale.ROOT));
                    return statement;
                });
        factory = config.buildSessionFactory();
        tx(s -> {
            var a = new Parent(1,"Alpha","alpha");
            a.addComment(11,"shared"); a.addComment(12,"shared");
            a.addLabel(101,"shared"); a.addLabel(102,"only-label"); a.addLabel(103,"third-label");
            var b = new Parent(2,"Beta","beta"); b.addComment(21,"only-comment");
            var c = new Parent(3,"Gamma","gamma"); c.addLabel(301,"third-label");
            s.persist(a); s.persist(b); s.persist(c);
            s.persist(new Hit(1,"alpha")); s.persist(new Hit(2,"alpha"));
            s.persist(new Hit(3,"unmatched"));
            s.persist(new Ledger(1,10,1,100)); s.persist(new Ledger(2,10,1,-20));
            s.persist(new Ledger(3,10,2,5)); s.persist(new Ledger(4,20,1,7));
            s.persist(new Node(1,3L)); s.persist(new Node(2,1L)); s.persist(new Node(3,2L));
            s.persist(new Node(4,null)); s.persist(new Node(5,4L)); s.persist(new Node(6,5L));
            return null;
        });
    }

    @AfterAll void close() { if (factory!=null) factory.close(); }

    @Test void simultaneousBagFetchFailsButBoundedSplitFetchPreservesBothCollections() {
        assertThatThrownBy(() -> tx(s -> s.createSelectionQuery("""
                select p from QueryAuditParent p
                left join fetch p.comments left join fetch p.labels
                """,Parent.class).getResultList())).satisfies(e -> {
                    boolean found=false;
                    for (Throwable cause=e; cause!=null; cause=cause.getCause()) {
                        if (cause instanceof MultipleBagFetchException) { found=true; break; }
                    }
                    assertThat(found).as("actual multiple-bag exception: %s",e).isTrue();
                });
        tx(s -> {
            // The product is a relational shape, independent of bag vs Set mapping.
            long joinedRows = s.createSelectionQuery("""
                    select count(*) from QueryAuditParent p
                    left join p.comments c left join p.labels l where p.id=1
                    """,Long.class).getSingleResult();
            assertThat(joinedRows).isEqualTo(6);
            sql.clear();
            var page = QueryReadModels.fetchTwoCollections(s,2);
            assertThat(page).extracting(Parent::getId).containsExactly(1L,2L);
            assertThat(page).allSatisfy(p -> {
                assertThat(Hibernate.isInitialized(p.getComments())).isTrue();
                assertThat(Hibernate.isInitialized(p.getLabels())).isTrue();
            });
            assertThat(page.getFirst().getComments()).extracting(Comment::getId).containsExactlyInAnyOrder(11L,12L);
            assertThat(page.getFirst().getLabels()).extracting(Label::getId).containsExactlyInAnyOrder(101L,102L,103L);
            assertThat(page.get(1).getComments()).extracting(Comment::getId).containsExactly(21L);
            assertThat(page.get(1).getLabels()).isEmpty();
            assertThat(selects()).hasSize(3);
            return null;
        });
    }

    @Test void nestedRecordProjectionPreservesEmptyParentAndDistinctChildrenWithSameText() {
        tx(s -> {
            sql.clear();
            var result=QueryReadModels.commentPage(s,3);
            assertThat(result).extracting(ParentRow::id).containsExactly(1L,2L,3L);
            assertThat(result.getFirst().children()).containsExactly(
                    new ChildRow(11L,"shared"),new ChildRow(12L,"shared"));
            assertThat(result.get(1).children()).containsExactly(new ChildRow(21L,"only-comment"));
            assertThat(result.get(2).children()).isEmpty();
            assertThat(selects()).hasSize(2).allSatisfy(q -> assertThat(q).doesNotContain("large_payload"));
            return null;
        });
    }

    @Test void parentPageIsNotJoinedRowLimitAndRejectsUnboundedSize() {
        tx(s -> {
            var naive=s.createSelectionQuery("""
                    select p.id from QueryAuditParent p left join p.comments c
                    order by p.id,c.id
                    """,Long.class).setMaxResults(2).getResultList();
            assertThat(naive).containsExactly(1L,1L);
            var correct=QueryReadModels.commentPage(s,2);
            assertThat(correct).extracting(ParentRow::id).containsExactly(1L,2L);
            assertThat(correct.getFirst().children()).hasSize(2);
            assertThatThrownBy(() -> QueryReadModels.commentPage(s,101))
                    .isInstanceOf(IllegalArgumentException.class);
            return null;
        });
    }

    @Test void tupleTransformerMapsRowsAndListTransformerDoesNotReduceDatabaseRows() {
        tx(s -> {
            sql.clear();
            var rows=s.createQuery("""
                    select p.id,p.title,c.id,c.text from QueryAuditParent p
                    left join p.comments c order by p.id,c.id
                    """,Object[].class)
                    .setTupleTransformer((tuple,aliases) -> new FlatRow(
                            (Long)tuple[0],(String)tuple[1],(Long)tuple[2],(String)tuple[3]))
                    .getResultList();
            assertThat(rows).hasSize(4);
            assertThat(QueryReadModels.assemble(rows)).hasSize(3);
            var dedup=s.createQuery("""
                    select p.id,p.title from QueryAuditParent p left join p.comments c
                    order by p.id,c.id
                    """,Object[].class)
                    .setTupleTransformer((tuple,aliases) -> new Summary((Long)tuple[0],(String)tuple[1],0L))
                    .setResultListTransformer(list -> new ArrayList<>(new LinkedHashSet<>(list)))
                    .getResultList();
            assertThat(dedup).extracting(Summary::id).containsExactly(1L,2L,3L);
            assertThat(selects()).hasSize(2).allSatisfy(q -> assertThat(q).doesNotContain("distinct"));
            return null;
        });
    }

    @Test void setOperationsPreserveMultiplicityOrRemoveDuplicatesAccordingToOperator() {
        tx(s -> {
            String left="select c.text from QueryAuditComment c";
            String right="select l.text from QueryAuditLabel l";
            assertThat(s.createSelectionQuery(left+" union all "+right,String.class).getResultList())
                    .containsExactlyInAnyOrder("shared","shared","only-comment","shared",
                            "only-label","third-label","third-label");
            assertThat(s.createSelectionQuery(left+" union "+right,String.class).getResultList())
                    .containsExactlyInAnyOrder("shared","only-comment","only-label","third-label");
            assertThat(s.createSelectionQuery(left+" intersect "+right,String.class).getResultList())
                    .containsExactly("shared");
            assertThat(s.createSelectionQuery(left+" except "+right,String.class).getResultList())
                    .containsExactly("only-comment");
            return null;
        });
    }

    @Test void unrelatedLeftJoinCountsMatchesAndKeepsZeroMatchParents() {
        tx(s -> {
            var rows=s.createSelectionQuery("""
                    select p.id,p.title,count(h.id) from QueryAuditParent p
                    left join QueryAuditHit h on h.slug=p.slug
                    group by p.id,p.title order by p.id
                    """,Summary.class).getResultList();
            assertThat(rows).containsExactly(new Summary(1L,"Alpha",2L),
                    new Summary(2L,"Beta",0L),new Summary(3L,"Gamma",0L));
            // A record containing entities is NOT a scalar DTO.
            var pair=s.createSelectionQuery("""
                    select p,h from QueryAuditParent p
                    left join QueryAuditHit h on h.slug=p.slug where p.id=2
                    """,EntityPair.class).getSingleResult();
            assertThat(s.contains(pair.parent())).isTrue();
            assertThat(pair.hit()).isNull();
            return null;
        });
    }

    @Test void windowFunctionsUseStableTieBreakerAndExplicitFrame() {
        tx(s -> {
            sql.clear();
            var rows=s.createSelectionQuery("""
                    select l.id,l.accountId,
                        row_number() over(partition by l.accountId order by l.eventOrder,l.id),
                        sum(l.amount) over(partition by l.accountId order by l.eventOrder,l.id
                            rows between unbounded preceding and current row)
                    from QueryAuditLedger l order by l.accountId,l.eventOrder,l.id
                    """,LedgerRow.class).getResultList();
            assertThat(rows).containsExactly(new LedgerRow(1L,10L,1L,100L),
                    new LedgerRow(2L,10L,2L,80L),new LedgerRow(3L,10L,3L,85L),
                    new LedgerRow(4L,20L,1L,7L));
            assertThat(selects()).singleElement().satisfies(q -> assertThat(q).contains("over","partition by"));
            return null;
        });
    }

    @Test void hqlCteAggregatesInDatabaseAndFiltersNamedIntermediateResult() {
        tx(s -> {
            var rows=s.createSelectionQuery("""
                    with balances as (
                        select l.accountId as accountId,sum(l.amount) as balance
                        from QueryAuditLedger l group by l.accountId
                    )
                    select b.accountId,b.balance from balances b
                    where b.balance>=:floor order by b.accountId
                    """,Balance.class).setParameter("floor",10L).getResultList();
            assertThat(rows).containsExactly(new Balance(10L,85L));
            return null;
        });
    }

    @Test void nativeConstructorMappingUsesExplicitAliasesAndTypes() {
        tx(s -> {
            var rows=s.createNativeQuery("""
                    select p.id as parent_id,p.title as parent_title,count(c.id) as child_count
                    from qa_parent p left join qa_comment c on c.parent_id=p.id
                    where p.id>=:minId group by p.id,p.title order by p.id
                    ""","qa_summary",Summary.class).setParameter("minId",1L).getResultList();
            assertThat(rows).containsExactly(new Summary(1L,"Alpha",2L),
                    new Summary(2L,"Beta",1L),new Summary(3L,"Gamma",0L));
            return null;
        });
    }

    @Test void existsFiltersParentsWithoutJoinMultiplicationAndCriteriaMatchesHql() {
        tx(s -> {
            String join = "select p.id from QueryAuditParent p join p.comments c "
                    + "where c.text = :text order by p.id";
            assertThat(s.createSelectionQuery(join,Long.class).setParameter("text","shared").getResultList())
                    .containsExactly(1L,1L);
            assertThat(s.createSelectionQuery(join.replace("select p.id","select distinct p.id"),Long.class)
                    .setParameter("text","shared").getResultList()).containsExactly(1L);

            sql.clear();
            var hql = s.createSelectionQuery("""
                    select p.id from QueryAuditParent p where exists
                    (select 1 from QueryAuditComment c where c.parent = p and c.text = :text)
                    order by p.id
                    """,Long.class);
            assertThat(hql.setParameter("text","shared").getResultList()).containsExactly(1L);
            assertThat(selects()).singleElement().satisfies(q -> assertThat(q)
                    .contains("exists", "qa_comment", "?").doesNotContain("distinct", "'shared'"));

            var cb = s.getCriteriaBuilder();
            var query = cb.createQuery(Long.class);
            var p = query.from(Parent.class);
            var sub = query.subquery(Integer.class);
            var c = sub.from(Comment.class);
            var text = cb.parameter(String.class,"text");
            sub.select(cb.literal(1)).where(cb.equal(c.get("parent"),p), cb.equal(c.get("text"),text));
            query.select(p.<Long>get("id")).where(cb.exists(sub)).orderBy(cb.asc(p.get("id")));
            var criteria = s.createQuery(query);
            sql.clear();
            assertThat(criteria.setParameter(text,"shared").getResultList()).containsExactly(1L);
            assertThat(criteria.setParameter(text,"only-comment").getResultList()).containsExactly(2L);
            assertThat(criteria.setParameter(text,"missing").getResultList()).isEmpty();
            assertThat(selects()).hasSize(3).allSatisfy(q -> assertThat(q)
                    .contains("exists", "qa_comment", "?").doesNotContain("distinct", "'shared'"));
            assertThat(new LinkedHashSet<>(selects())).hasSize(1);
            return null;
        });
    }

    @Test void semanticTypeValidationRejectsAssociationScalarComparisonBeforeSql() {
        tx(s -> {
            sql.clear();
            assertThatThrownBy(() -> s.createSelectionQuery(
                    "select c.id from QueryAuditComment c where c.parent = c.id",Long.class))
                    .satisfies(failure -> {
                        boolean semantic = false;
                        for (Throwable cause=failure; cause!=null; cause=cause.getCause()) {
                            if (cause instanceof SemanticException) { semantic=true; break; }
                        }
                        assertThat(semantic).as("semantic validation: %s",failure).isTrue();
                    });
            assertThat(sql).isEmpty();
            assertThat(s.createSelectionQuery(
                    "select c.id from QueryAuditComment c where c.parent.id = :id order by c.id",Long.class)
                    .setParameter("id",1L).getResultList()).containsExactly(11L,12L);
            assertThat(selects()).hasSize(1);
            return null;
        });
    }

    @Test void entityFetchDeduplicationDiffersFromScalarDistinct() {
        tx(s -> {
            sql.clear();
            var parents = s.createSelectionQuery(
                    "select p from QueryAuditParent p left join fetch p.comments order by p.id",Parent.class)
                    .getResultList();
            assertThat(parents).extracting(Parent::getId).containsExactly(1L,2L,3L);
            assertThat(parents.getFirst().getComments()).extracting(Comment::getId)
                    .containsExactlyInAnyOrder(11L,12L);
            assertThat(parents.getLast().getComments()).isEmpty();
            assertThat(selects()).singleElement().satisfies(q -> assertThat(q).doesNotContain("distinct"));
            return null;
        });
        tx(s -> {
            sql.clear();
            var parents = s.createSelectionQuery(
                    "select distinct p from QueryAuditParent p left join fetch p.comments order by p.id",Parent.class)
                    .getResultList();
            assertThat(parents).extracting(Parent::getId).containsExactly(1L,2L,3L);
            assertThat(parents.getFirst().getComments()).hasSize(2);
            assertThat(selects()).singleElement().satisfies(q -> assertThat(q).contains("select distinct"));
            sql.clear();
            assertThat(s.createSelectionQuery("select c.text from QueryAuditComment c order by c.text",String.class)
                    .getResultList()).containsExactly("only-comment","shared","shared");
            assertThat(s.createSelectionQuery("select distinct c.text from QueryAuditComment c order by c.text",String.class)
                    .getResultList()).containsExactly("only-comment","shared");
            assertThat(selects()).hasSize(2);
            assertThat(selects().get(0)).doesNotContain("distinct");
            assertThat(selects().get(1)).contains("select distinct");
            return null;
        });
    }

    @Test void sessionInspectorSeesSqlShapeNotBoundValuesAndDoesNotLeakToOtherSessions() {
        var captured = new ArrayList<String>();
        sql.clear();
        try (Session session = factory.withOptions().statementInspector((StatementInspector) statement -> {
            captured.add(statement);
            // Returning null leaves SQL unchanged. No general SQL rewriting.
            return null;
        }).openSession()) {
            var t = session.beginTransaction();
            try {
                var query = session.createSelectionQuery(
                        "select p.id from QueryAuditParent p where p.slug = :slug",Long.class);
                assertThat(query.setParameter("slug","alpha").getResultList()).containsExactly(1L);
                assertThat(query.setParameter("slug","beta").getResultList()).containsExactly(2L);
                t.commit();
            } finally { if (t.isActive()) t.rollback(); }
        }
        assertThat(captured).hasSize(2).allSatisfy(q -> assertThat(q.toLowerCase(Locale.ROOT))
                .contains("qa_parent","?").doesNotContain("'alpha'","'beta'"));
        assertThat(captured.get(0)).isEqualTo(captured.get(1));
        assertThat(sql).isEmpty();
        tx(s -> {
            assertThat(s.createSelectionQuery("select p.id from QueryAuditParent p where p.slug = :slug",Long.class)
                    .setParameter("slug","gamma").getResultList()).containsExactly(3L);
            return null;
        });
        assertThat(selects()).hasSize(1);
        assertThat(captured).hasSize(2);
    }

    @Test void groupedTupleMapPreservesZeroCountAndRejectsDuplicateKeys() {
        tx(s -> {
            sql.clear();
            var hql = s.createSelectionQuery("""
                    select p.id as parent_id, count(c.id) as child_count
                    from QueryAuditParent p left join p.comments c
                    group by p.id order by p.id
                    """,Tuple.class).getResultList();
            var nativeRows = s.createNativeQuery("""
                    select p.id as "parent_id", count(c.id) as "child_count"
                    from qa_parent p left join qa_comment c on c.parent_id=p.id
                    group by p.id order by p.id
                    """,Tuple.class).getResultList();
            Map<Long,Long> expected = Map.of(1L,2L,2L,1L,3L,0L);
            assertThat(toUniqueCountMap(hql)).isEqualTo(expected);
            var nativeMap = toUniqueCountMap(nativeRows);
            assertThat(nativeMap).isEqualTo(expected);
            assertThat(new ArrayList<>(nativeMap.keySet())).containsExactly(1L,2L,3L);
            assertThat(selects()).hasSize(2).allSatisfy(q -> assertThat(q)
                    .contains("count(", "group by").doesNotContain("large_payload"));

            // A two-column result does not guarantee a unique first column.
            var duplicateKeys = s.createSelectionQuery("""
                    select p.id as parent_id, c.id as child_count
                    from QueryAuditParent p join p.comments c order by p.id,c.id
                    """,Tuple.class).getResultList();
            assertThat(duplicateKeys).hasSize(3);
            assertThatThrownBy(() -> toUniqueCountMap(duplicateKeys))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("duplicate key");
            return null;
        });
    }

    private static Map<Long,Long> toUniqueCountMap(List<Tuple> rows) {
        Map<Long,Long> result = new LinkedHashMap<>();
        for (Tuple row : rows) {
            long key = ((Number) row.get("parent_id")).longValue();
            long count = ((Number) row.get("child_count")).longValue();
            if (result.putIfAbsent(key,count) != null) {
                throw new IllegalArgumentException("duplicate key: " + key);
            }
        }
        return result;
    }

    @Test void nativeLatestStateRanksBeforeFilteringAndUsesDeterministicTieBreaker() {
        tx(s -> {
            String latest = """
                    select id from (
                        select id, account_id, amount,
                            row_number() over(partition by account_id order by event_order desc,id desc) as rn
                        from qa_ledger where event_order <= :cutoff
                    ) ranked where rn=1 and amount > :floor order by account_id
                    """;
            assertThat(s.createNativeQuery(latest,Long.class)
                    .setParameter("cutoff",1).setParameter("floor",0L).getResultList())
                    .containsExactly(4L);
            assertThat(s.createNativeQuery(latest,Long.class)
                    .setParameter("cutoff",2).setParameter("floor",0L).getResultList())
                    .containsExactly(3L,4L);

            // Negative control: filtering before ranking resurrects an older positive state.
            String wrong = """
                    select id from (
                        select id, account_id,
                            row_number() over(partition by account_id order by event_order desc,id desc) as rn
                        from qa_ledger where event_order <= :cutoff and amount > :floor
                    ) ranked where rn=1 order by account_id
                    """;
            assertThat(s.createNativeQuery(wrong,Long.class)
                    .setParameter("cutoff",1).setParameter("floor",0L).getResultList())
                    .containsExactly(1L,4L);
            return null;
        });
    }

    protected List<String> selects() {
        return sql.stream().filter(q -> q.startsWith("select")).toList();
    }

    protected <T> T tx(Function<Session,T> action) {
        try (Session session=factory.openSession()) {
            var t=session.beginTransaction();
            try {
                T result=action.apply(session);
                t.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                if (t.isActive()) t.rollback();
                throw failure;
            }
        }
    }
}
