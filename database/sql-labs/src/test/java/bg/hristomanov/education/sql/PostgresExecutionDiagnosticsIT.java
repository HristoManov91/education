package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Real PG17 evidence; no Oracle optimizer or latency claim. */
@Testcontainers
class PostgresExecutionDiagnosticsIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection connection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @BeforeAll
    static void seed() throws SQLException {
        try (var c = connection(); var s = c.createStatement()) {
            s.execute("""
                    CREATE TABLE vm116_diag_event(id int PRIMARY KEY, status varchar(10) NOT NULL,
                        event_time timestamp NOT NULL,payload varchar(100) NOT NULL)
                    """);
            s.execute("""
                    INSERT INTO vm116_diag_event
                    SELECT g,CASE WHEN g%100=0 THEN 'RETRY' ELSE 'DONE' END,
                        TIMESTAMP '2026-01-01'+((g-1)%10)*interval '1 day'+((g-1)/10)*interval '1 second',
                        repeat('x',100)
                    FROM generate_series(1,10000) g
                    """);
            s.execute("CREATE INDEX ON vm116_diag_event(status)");
            s.execute("CREATE INDEX ON vm116_diag_event(event_time)");
            s.execute("ANALYZE vm116_diag_event");
        }
    }

    @Test
    void skewChangesActualCardinalityForSameBoundShapeAndStatisticsExposeDistribution() throws SQLException {
        try (var c = connection()) {
            String sql = "SELECT sum(length(payload)) FROM vm116_diag_event WHERE status=?";
            assertThat(scalar(c, sql, "RETRY")).isEqualTo(10000L);
            assertThat(scalar(c, sql, "DONE")).isEqualTo(990000L);
            var rare = relationStats(c, plan(c, sql, "RETRY"));
            var common = relationStats(c, plan(c, sql, "DONE"));
            assertThat(rare.actualRows()).isEqualTo(100);
            assertThat(common.actualRows()).isEqualTo(9900);
            assertThat(rare.loops()).isEqualTo(1);
            assertThat(common.loops()).isEqualTo(1);
            assertThat(rare.estimatedRows()).isPositive();
            assertThat(common.estimatedRows()).isPositive();
            assertThat(rare.buffers()).isPositive();
            assertThat(common.buffers()).isPositive();
            // The seeded table fits the default ANALYZE sample; do not assert a specific plan.
            assertThat(scalar(c, """
                    SELECT count(*) FROM pg_stats
                    WHERE schemaname=current_schema() AND tablename='vm116_diag_event'
                      AND attname='status' AND n_distinct=2 AND most_common_freqs[1]>0.95
                    """)).isEqualTo(1);
        }
    }

    @Test
    void halfOpenDateRangeMatchesDayExpressionAndExcludesNextMidnight() throws SQLException {
        try (var c = connection()) {
            var start = LocalDateTime.of(2026,1,3,0,0);
            var end = start.plusDays(1);
            String expression = "SELECT count(*) FROM vm116_diag_event WHERE date_trunc('day',event_time)=?";
            String range = "SELECT count(*) FROM vm116_diag_event WHERE event_time>=? AND event_time<?";
            String inclusive = "SELECT count(*) FROM vm116_diag_event WHERE event_time BETWEEN ? AND ?";
            assertThat(scalar(c, expression, start)).isEqualTo(1000);
            assertThat(scalar(c, range, start, end)).isEqualTo(1000);
            assertThat(scalar(c, inclusive, start, end)).isEqualTo(1001);
            assertThat(relationStats(c, plan(c, expression, start)).actualRows()).isEqualTo(1000);
            assertThat(relationStats(c, plan(c, range, start, end)).actualRows()).isEqualTo(1000);
        }
    }

    @Test
    void actualRowsArePerLoopNotTotalForCorrelatedInnerSource() throws SQLException {
        try (var c = connection()) {
            String sql = """
                    SELECT sum((SELECT count(*) FROM vm116_diag_event e WHERE e.id<=x))
                    FROM generate_series(1,3) AS g(x)
                    """;
            assertThat(scalar(c, sql)).isEqualTo(6);
            // The correlated aggregate returns counts 1, 2, 3. PG reports their inner
            // scan's average rows and number of executions (no operator name assertion).
            var stats = relationStats(c, plan(c, sql));
            assertThat(stats.loops()).isEqualTo(3);
            assertThat(stats.actualRows()).isEqualTo(2);
            assertThat(stats.actualRows()*stats.loops()).isEqualTo(6);
        }
    }

    private record RowSource(long estimatedRows, long actualRows, long loops, long buffers) {}

    private static RowSource relationStats(Connection c, String json) throws SQLException {
        // Parse the plan structurally using PG JSONB, not fragile regex or exact costs.
        String sql = """
                WITH RECURSIVE nodes(node) AS (
                    SELECT CAST(? AS jsonb)->0->'Plan'
                    UNION ALL
                    SELECT child.node FROM nodes
                    CROSS JOIN LATERAL jsonb_array_elements(
                        COALESCE(nodes.node->'Plans','[]'::jsonb)) AS child(node)
                )
                SELECT (node->>'Plan Rows')::bigint, (node->>'Actual Rows')::bigint,
                       (node->>'Actual Loops')::bigint,
                       (node->>'Shared Hit Blocks')::bigint+(node->>'Shared Read Blocks')::bigint
                FROM nodes WHERE node->>'Relation Name'='vm116_diag_event'
                """;
        try (var ps = c.prepareStatement(sql)) {
            ps.setString(1,json);
            try (var rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                var result = new RowSource(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getLong(4));
                assertThat(rs.next()).isFalse();
                return result;
            }
        }
    }

    private static String plan(Connection c, String sql, Object... args) throws SQLException {
        try (var ps = c.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, TIMING OFF, FORMAT JSON) "+sql)) {
            bind(ps,args);
            try (var rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                String json=rs.getString(1);
                System.out.println(json);
                return json;
            }
        }
    }

    private static long scalar(Connection c,String sql,Object... args) throws SQLException {
        try (var ps = c.prepareStatement(sql)) {
            bind(ps,args);
            try (var rs=ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getLong(1);
            }
        }
    }

    private static void bind(PreparedStatement ps,Object... args) throws SQLException {
        for(int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
    }
}
