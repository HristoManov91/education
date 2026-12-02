package bg.hristomanov.education.hperf;

import bg.hristomanov.education.queryaudit.QueryExamples.TreeRow;
import bg.hristomanov.education.queryaudit.QueryExamples.Hit;
import org.junit.jupiter.api.Test;
import org.hibernate.JDBCException;
import org.hibernate.cfg.Configuration;
import org.hibernate.query.TypedParameterValue;
import org.hibernate.type.StandardBasicTypes;
import java.sql.SQLException;
import java.time.LocalDate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresAdvancedQueryIT extends AdvancedQueryContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    @Override protected String jdbcUrl() { return POSTGRES.getJdbcUrl(); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }

    @Test void recursiveHqlWalksTreeAndBoundsCyclicTraversal() {
        tx(s -> {
            String hql="""
                    with walk as (
                        select n.id as id,0 as depth from QueryAuditNode n where n.id=:root
                        union all
                        select n.id as id,w.depth+1 as depth
                        from walk w join QueryAuditNode n on n.parentId=w.id where w.depth<:maxDepth
                    )
                    select w.id,w.depth from walk w order by w.depth,w.id
                    """;
            assertThat(s.createSelectionQuery(hql,TreeRow.class)
                    .setParameter("root",4L).setParameter("maxDepth",3).getResultList())
                    .containsExactly(new TreeRow(4L,0),new TreeRow(5L,1),new TreeRow(6L,2));
            assertThat(s.createSelectionQuery(hql,TreeRow.class)
                    .setParameter("root",1L).setParameter("maxDepth",3).getResultList())
                    .containsExactly(new TreeRow(1L,0),new TreeRow(2L,1),new TreeRow(3L,2),new TreeRow(1L,3));
            return null;
        });
    }

    @Test void jdbcQueryTimeoutAndServerStatementTimeoutAbortPostgresTransactionAndRequireRollback() {
        for (boolean serverTimeout : new boolean[]{false,true}) {
            long id = serverTimeout ? 902L : 901L;
            assertThatThrownBy(() -> tx(s -> {
                s.createNativeMutationQuery("insert into qa_hit(id,slug) values (:id,:slug)")
                        .setParameter("id",id).setParameter("slug","timeout-probe").executeUpdate();
                if (serverTimeout) {
                    s.doWork(c -> {
                        try (var statement = c.createStatement()) {
                            statement.execute("set local statement_timeout = '250ms'");
                        }
                    });
                }
                var query = s.createNativeQuery("select 1 from pg_sleep(3)",Integer.class);
                if (!serverTimeout) {
                    // JPA milliseconds; Hibernate applies the JDBC timeout in seconds.
                    query.setHint("jakarta.persistence.query.timeout",1000);
                }
                query.getSingleResult();
                throw new AssertionError("Expected the statement to be canceled");
            })).satisfies(failure -> {
                boolean canceled = false;
                for (Throwable cause=failure; cause!=null; cause=cause.getCause()) {
                    if (cause instanceof JDBCException jdbc && "57014".equals(jdbc.getSQLState())
                            || cause instanceof SQLException sql && "57014".equals(sql.getSQLState())) {
                        canceled=true; break;
                    }
                }
                assertThat(canceled).as("PostgreSQL query_canceled SQLSTATE 57014: %s",failure).isTrue();
            });
            tx(s -> {
                assertThat(s.createNativeQuery("select count(*) from qa_hit where id=:id",Long.class)
                        .setParameter("id",id).getSingleResult()).isZero();
                assertThat(s.createNativeQuery("select 1",Integer.class).getSingleResult()).isEqualTo(1);
                return null;
            });
        }
    }

    @Test void typedNullAndExplicitDateCastPreservePostgresParameterTypes() {
        tx(s -> {
            assertThat(s.createNativeQuery("select cast(pg_typeof(:probe) as text)",String.class)
                    .setParameter("probe",new TypedParameterValue<>(StandardBasicTypes.INTEGER,null))
                    .getSingleResult()).isEqualTo("integer");
            assertThat(s.createNativeQuery("select cast(:dateText as date)",LocalDate.class)
                    .setParameter("dateText","2026-02-28").getSingleResult())
                    .isEqualTo(LocalDate.of(2026,2,28));
            return null;
        });
        assertThatThrownBy(() -> tx(s -> s.createNativeQuery(
                "select cast(:dateText as date)",LocalDate.class)
                .setParameter("dateText","not-a-date").getSingleResult()))
                .satisfies(failure -> {
                    boolean invalidDate = false;
                    for (Throwable cause=failure; cause!=null; cause=cause.getCause()) {
                        if (cause instanceof JDBCException jdbc && "22007".equals(jdbc.getSQLState())
                                || cause instanceof SQLException sql && "22007".equals(sql.getSQLState())) {
                            invalidDate=true; break;
                        }
                    }
                    assertThat(invalidDate).as("invalid date SQLSTATE 22007: %s",failure).isTrue();
                });
        tx(s -> {
            assertThat(s.createNativeQuery("select 1",Integer.class).getSingleResult()).isEqualTo(1);
            return null;
        });
    }

    @Test void defaultSchemaPlaceholderSelectsMappedSchemaNotConnectionSearchPath() {
        // The schema and table names are fixed test identifiers, never request input.
        tx(s -> {
            s.doWork(c -> {
                try (var st=c.createStatement()) {
                    st.execute("create schema qa_native_scope");
                    st.execute("create table qa_native_scope.qa_hit (id bigint primary key, slug varchar(255) not null)");
                    st.execute("insert into qa_native_scope.qa_hit(id,slug) values (1,'qualified')");
                }
            });
            return null;
        });
        try {
            var cfg = new Configuration().addAnnotatedClass(Hit.class);
            cfg.setProperty("hibernate.connection.url",jdbcUrl());
            cfg.setProperty("hibernate.connection.username",username());
            cfg.setProperty("hibernate.connection.password",password());
            cfg.setProperty("hibernate.default_schema","qa_native_scope");
            cfg.setProperty("hibernate.hbm2ddl.auto","none");
            cfg.setProperty("hibernate.cache.use_second_level_cache","false");
            try (var scoped = cfg.buildSessionFactory(); var s = scoped.openSession()) {
                var t=s.beginTransaction();
                try {
                    s.doWork(c -> {
                        try (var st=c.createStatement()) { st.execute("set local search_path = public"); }
                    });
                    assertThat(s.createSelectionQuery("select h.slug from QueryAuditHit h where h.id=:id",String.class)
                            .setParameter("id",1L).getSingleResult()).isEqualTo("qualified");
                    assertThat(s.createNativeQuery("select slug from {h-schema}qa_hit where id=:id",String.class)
                            .setParameter("id",1L).getSingleResult()).isEqualTo("qualified");
                    assertThat(s.createNativeQuery("select slug from qa_hit where id=:id",String.class)
                            .setParameter("id",1L).getSingleResult()).isEqualTo("alpha");
                    t.commit();
                } finally { if(t.isActive()) t.rollback(); }
            }
        } finally {
            tx(s -> {
                s.doWork(c -> {
                    try (var st=c.createStatement()) {
                        st.execute("drop table qa_native_scope.qa_hit");
                        st.execute("drop schema qa_native_scope");
                    }
                });
                return null;
            });
        }
    }

    @Test void statelessUpsertWithAssignedIdentityInsertsUpdatesAndRollsBack() {
        try (var s = factory.openStatelessSession()) {
            var t = s.beginTransaction();
            try {
                s.upsert(new Hit(930L, "stateless-insert"));
                s.upsert(new Hit(930L, "stateless-update"));
                t.commit();
            } finally { if (t.isActive()) t.rollback(); }
        }
        tx(s -> {
            assertThat(s.createSelectionQuery("select h.slug from QueryAuditHit h where h.id=:id",String.class)
                    .setParameter("id",930L).getSingleResult()).isEqualTo("stateless-update");
            return null;
        });
        try (var s = factory.openStatelessSession()) {
            var t = s.beginTransaction();
            try {
                s.upsert(new Hit(930L, "rolled-back-update"));
                s.upsert(new Hit(931L, "rolled-back-insert"));
                t.rollback();
            } finally { if (t.isActive()) t.rollback(); }
        }
        tx(s -> {
            assertThat(s.createSelectionQuery("select h.slug from QueryAuditHit h where h.id=:id",String.class)
                    .setParameter("id",930L).getSingleResult()).isEqualTo("stateless-update");
            assertThat(s.find(Hit.class,931L)).isNull();
            return null;
        });
    }

    @Test void hqlConflictClauseReturnsAffectedCountAndKeepsExistingValueOnDoNothing() {
        tx(s -> {
            String insert = """
                    insert into QueryAuditHit (id, slug) values (:id, :slug)
                    on conflict (id) do update set slug = excluded.slug
                    """;
            assertThat(s.createMutationQuery(insert).setParameter("id",940L)
                    .setParameter("slug","hql-insert").executeUpdate()).isEqualTo(1);
            assertThat(s.createMutationQuery(insert).setParameter("id",940L)
                    .setParameter("slug","hql-update").executeUpdate()).isEqualTo(1);
            assertThat(s.createMutationQuery("""
                    insert into QueryAuditHit (id, slug) values (:id, :slug)
                    on conflict (id) do nothing
                    """).setParameter("id",940L).setParameter("slug","ignored")
                    .executeUpdate()).isZero();
            assertThat(s.createSelectionQuery("select h.slug from QueryAuditHit h where h.id=:id",String.class)
                    .setParameter("id",940L).getSingleResult()).isEqualTo("hql-update");
            return null;
        });
        tx(s -> {
            assertThat(s.createSelectionQuery("select h.slug from QueryAuditHit h where h.id=:id",String.class)
                    .setParameter("id",940L).getSingleResult()).isEqualTo("hql-update");
            return null;
        });
    }

    @Test void statelessExplicitMultipleUpdateAndDeleteRespectTransactionBoundaries() {
        var ids = java.util.List.of(950L,951L,952L);
        try (var session=factory.openStatelessSession()) {
            var t=session.beginTransaction();
            try {
                session.insertMultiple(ids.stream().map(id -> new Hit(id,"initial-"+id)).toList());
                t.commit();
            } finally { if(t.isActive()) t.rollback(); }
        }
        try (var session=factory.openStatelessSession()) {
            var t=session.beginTransaction();
            try {
                session.updateMultiple(ids.stream().map(id -> new Hit(id,"updated-"+id)).toList());
                t.commit();
            } finally { if(t.isActive()) t.rollback(); }
        }
        tx(s -> {
            assertThat(s.createSelectionQuery(
                    "select h.slug from QueryAuditHit h where h.id in :ids order by h.id",String.class)
                    .setParameterList("ids",ids).getResultList())
                    .containsExactly("updated-950","updated-951","updated-952");
            return null;
        });
        for (boolean commit : new boolean[]{false,true}) {
            try (var session=factory.openStatelessSession()) {
                var t=session.beginTransaction();
                try {
                    session.deleteMultiple(ids.stream().map(id -> new Hit(id,"unused")).toList());
                    if(commit) t.commit(); else t.rollback();
                } finally { if(t.isActive()) t.rollback(); }
            }
            tx(s -> {
                assertThat(s.createSelectionQuery(
                        "select count(h) from QueryAuditHit h where h.id in :ids",Long.class)
                        .setParameterList("ids",ids).getSingleResult()).isEqualTo(commit ? 0L : 3L);
                return null;
            });
        }
    }

    @Test void independentJsonAggregatesPreserveTwoCollectionsWithoutCartesianRows() {
        tx(s -> {
            // Native SQL equivalent to the nested collection idea, NOT a Blaze MULTISET API test.
            var rows=s.createNativeQuery("""
                    select p.id,
                      cast(coalesce((select jsonb_agg(c.id order by c.id) from qa_comment c
                        where c.parent_id=p.id),cast('[]' as jsonb)) as text),
                      cast(coalesce((select jsonb_agg(l.id order by l.id) from qa_label l
                        where l.parent_id=p.id),cast('[]' as jsonb)) as text)
                    from qa_parent p order by p.id
                    """,Object[].class).getResultList();
            assertThat(rows).hasSize(3);
            assertThat(rows.get(0)).containsExactly(1L,"[11, 12]","[101, 102, 103]");
            assertThat(rows.get(1)).containsExactly(2L,"[21]","[]");
            assertThat(rows.get(2)).containsExactly(3L,"[]","[301]");
            return null;
        });
    }
}
