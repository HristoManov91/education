package bg.hristomanov.education.hperf;

import bg.hristomanov.education.queryaudit.QueryExamples.TreeRow;
import org.junit.jupiter.api.Test;
import org.hibernate.JDBCException;
import java.sql.SQLException;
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
