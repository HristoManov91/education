package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PostgreSQL 17 evidence. No forced timing, H2 emulation or external services. */
@Testcontainers
class PostgresAdvancedSqlIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static DataSource source;

    @BeforeAll
    static void configure() {
        var pg = new PGSimpleDataSource();
        pg.setURL(POSTGRES.getJdbcUrl());
        pg.setUser(POSTGRES.getUsername());
        pg.setPassword(POSTGRES.getPassword());
        source = pg;
    }

    @Test
    void lateralTopNPreservesParentsAndUsesStableTieBreaker() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE parents(id int PRIMARY KEY)");
            execute(c, "CREATE TEMP TABLE events(id int PRIMARY KEY, parent_id int, occurred int)");
            execute(c, "INSERT INTO parents VALUES (1), (2), (3)");
            execute(c, "INSERT INTO events VALUES (11,1,100),(12,1,100),(13,1,90),(21,2,80)");
            execute(c, "CREATE INDEX ON events(parent_id, occurred DESC, id DESC)");

            String lateral = """
                    SELECT p.id || ':' || COALESCE(e.id::text, 'none')
                    FROM parents p
                    LEFT JOIN LATERAL (
                      SELECT id, occurred FROM events
                      WHERE parent_id = p.id
                      ORDER BY occurred DESC, id DESC LIMIT 2
                    ) e ON true
                    ORDER BY p.id, e.occurred DESC, e.id DESC
                    """;
            String window = """
                    SELECT p.id || ':' || COALESCE(e.id::text, 'none')
                    FROM parents p
                    LEFT JOIN (
                      SELECT id, parent_id, occurred,
                        row_number() OVER (PARTITION BY parent_id ORDER BY occurred DESC, id DESC) AS rn
                      FROM events
                    ) e ON e.parent_id=p.id AND e.rn<=2
                    ORDER BY p.id, e.occurred DESC, e.id DESC
                    """;
            assertThat(strings(c, lateral)).containsExactly("1:12", "1:11", "2:21", "3:none");
            assertThat(strings(c, window)).isEqualTo(strings(c, lateral));
            assertThat(strings(c, lateral.replace("LEFT JOIN LATERAL", "JOIN LATERAL")))
                    .containsExactly("1:12", "1:11", "2:21");
        }
    }

    @Test
    void allRequiredTagsIsNotTheSameAsEveryChildBeingAllowed() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE parents(id int PRIMARY KEY)");
            execute(c, "CREATE TEMP TABLE tags(parent_id int, tag text, PRIMARY KEY(parent_id,tag))");
            execute(c, "INSERT INTO parents VALUES (1),(2),(3),(4),(5)");
            execute(c, "INSERT INTO tags VALUES (1,'A'),(1,'B'),(2,'A'),(3,'A'),(3,'B'),(3,'C'),(5,'C')");
            String naive = """
                    SELECT DISTINCT parent_id FROM tags WHERE tag IN ('A','B') ORDER BY parent_id
                    """;
            String allRequired = """
                    SELECT p.id FROM parents p
                    WHERE NOT EXISTS (
                      SELECT 1 FROM (VALUES ('A'),('B')) required(tag)
                      WHERE NOT EXISTS (
                        SELECT 1 FROM tags t WHERE t.parent_id=p.id AND t.tag=required.tag
                      )
                    ) ORDER BY p.id
                    """;
            String onlyAllowed = """
                    SELECT p.id FROM parents p
                    WHERE NOT EXISTS (
                      SELECT 1 FROM tags t WHERE t.parent_id=p.id AND t.tag NOT IN ('A','B')
                    ) ORDER BY p.id
                    """;
            assertThat(strings(c, naive)).containsExactly("1", "2", "3");
            assertThat(strings(c, allRequired)).containsExactly("1", "3");
            // Universal quantification is vacuously true for the empty parent 4.
            assertThat(strings(c, onlyAllowed)).containsExactly("1", "2", "4");
            assertThat(strings(c, allRequired.replace(") ORDER BY p.id", """
                    ) AND NOT EXISTS (
                        SELECT 1 FROM tags t WHERE t.parent_id=p.id AND t.tag NOT IN ('A','B')
                    ) ORDER BY p.id
                    """))).containsExactly("1");
        }
    }

    @Test
    void indexAccessMethodsAndOperatorsAreExplicitContracts() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, """
                    CREATE TEMP TABLE catalog(
                        id int PRIMARY KEY, token text, attributes jsonb,
                        validity int4range, position point, created_on date
                    )
                    """);
            execute(c, """
                    INSERT INTO catalog VALUES
                    (1,'alpha','{"risk":"HIGH"}','[1,5)',point(1,1),DATE '2026-01-01'),
                    (2,'beta','{"risk":"LOW"}','[5,9)',point(9,9),DATE '2026-01-02')
                    """);
            execute(c, "CREATE INDEX adv_hash ON catalog USING hash(token)");
            execute(c, "CREATE INDEX adv_gin ON catalog USING gin(attributes)");
            execute(c, "CREATE INDEX adv_gist ON catalog USING gist(validity)");
            execute(c, "CREATE INDEX adv_spgist ON catalog USING spgist(position)");
            execute(c, "CREATE INDEX adv_brin ON catalog USING brin(created_on)");
            assertThat(strings(c, """
                    SELECT am.amname FROM pg_index i
                    JOIN pg_class x ON x.oid=i.indexrelid
                    JOIN pg_am am ON am.oid=x.relam
                    WHERE i.indrelid='catalog'::regclass ORDER BY am.amname
                    """)).containsExactly("brin", "btree", "gin", "gist", "hash", "spgist");
            assertThat(strings(c, "SELECT id FROM catalog WHERE token='alpha'")).containsExactly("1");
            assertThat(strings(c, """
                    SELECT id FROM catalog WHERE attributes @> '{"risk":"HIGH"}'::jsonb
                    """)).containsExactly("1");
            assertThat(strings(c, "SELECT id FROM catalog WHERE validity @> 6")).containsExactly("2");
            assertThat(strings(c, "SELECT id FROM catalog WHERE position <@ box(point(0,0),point(2,2))"))
                    .containsExactly("1");
            assertThat(strings(c, "SELECT id FROM catalog WHERE created_on >= DATE '2026-01-02'"))
                    .containsExactly("2");
            // Tiny tables often favor a sequential scan; the planner is not the assertion.
            System.out.println("Index workload plan: " + strings(c,
                    "EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) SELECT id FROM catalog WHERE token='alpha'"));
        }
    }

    @Test
    void partialUniqueIndexEnforcesBusinessRuleAndExpressionIndexMatchesPredicate() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE account(id int PRIMARY KEY, email text NOT NULL, active boolean NOT NULL)");
            execute(c, "CREATE UNIQUE INDEX adv_active_email ON account(lower(email)) WHERE active");
            execute(c, "CREATE INDEX adv_covering ON account(active,id) INCLUDE (email)");
            execute(c, "INSERT INTO account VALUES (1,'Alice@example.test',true),(2,'ALICE@example.test',false)");
            assertThat(strings(c, "SELECT id FROM account WHERE active AND lower(email)='alice@example.test'"))
                    .containsExactly("1");
            assertThatThrownBy(() -> execute(c, "INSERT INTO account VALUES (3,'alice@example.test',true)"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23505"));
            assertThat(scalar(c, "SELECT count(*) FROM account")).isEqualTo(2);
            assertThat(strings(c, "SELECT indexdef FROM pg_indexes WHERE indexname='adv_covering'"))
                    .singleElement().satisfies(definition -> assertThat(definition).contains("INCLUDE (email)"));
        }
    }

    @Test
    void hotUpdatesDependOnIndexedColumnsAndAvailablePageSpace() throws SQLException {
        try (var c = source.getConnection()) {
            // Small fixed-width rows and reserved free space make an eligible HOT case reproducible.
            execute(c, "CREATE TABLE adv_hot(id int PRIMARY KEY, status int, payload int) WITH (fillfactor=50)");
            execute(c, "CREATE INDEX adv_hot_status ON adv_hot(status)");
            execute(c, "INSERT INTO adv_hot SELECT i,0,0 FROM generate_series(1,10) i");
            c.setAutoCommit(false);
            execute(c, "UPDATE adv_hot SET payload=1");
            assertThat(scalar(c, "SELECT n_tup_upd FROM pg_stat_xact_user_tables WHERE relid='adv_hot'::regclass"))
                    .isEqualTo(10);
            assertThat(scalar(c, "SELECT n_tup_hot_upd FROM pg_stat_xact_user_tables WHERE relid='adv_hot'::regclass"))
                    .isGreaterThan(0);
            c.commit();
        }
        // A fresh physical backend isolates pending table statistics.
        // On PG17 the same backend can retain unflushed counters across COMMIT.
        // Do not wait for the stats flush or assume a transaction resets them.
        try (var c = source.getConnection()) {
            c.setAutoCommit(false);
            assertThat(scalar(c, "SELECT count(*) FROM adv_hot WHERE status=0 AND payload=1"))
                    .isEqualTo(10);
            assertThat(scalar(c, "SELECT n_tup_upd FROM pg_stat_xact_user_tables WHERE relid='adv_hot'::regclass"))
                    .isZero();
            assertThat(scalar(c, "SELECT n_tup_hot_upd FROM pg_stat_xact_user_tables WHERE relid='adv_hot'::regclass"))
                    .isZero();
            // The changed column is referenced by a non-summarizing index: HOT cannot apply.
            execute(c, "UPDATE adv_hot SET status=1");
            assertThat(scalar(c, "SELECT n_tup_upd FROM pg_stat_xact_user_tables WHERE relid='adv_hot'::regclass"))
                    .isEqualTo(10);
            assertThat(scalar(c, "SELECT n_tup_hot_upd FROM pg_stat_xact_user_tables WHERE relid='adv_hot'::regclass"))
                    .isZero();
            assertThat(scalar(c, "SELECT count(*) FROM adv_hot WHERE status=1 AND payload=1")).isEqualTo(10);
            c.commit();
        }
    }

    @Test
    void preparedStatementCustomAndGenericPlansReturnSameResultsAndHaveSeparateCounters() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE tasks(id int PRIMARY KEY, status text NOT NULL)");
            execute(c, "INSERT INTO tasks SELECT i, CASE WHEN i<=10 THEN 'RETRY' ELSE 'DONE' END FROM generate_series(1,1000) i");
            execute(c, "CREATE INDEX ON tasks(status)");
            execute(c, "ANALYZE tasks");
            execute(c, "PREPARE vm_plan(text) AS SELECT count(*) FROM tasks WHERE status=$1");
            execute(c, "SET plan_cache_mode=force_custom_plan");
            assertThat(scalar(c, "EXECUTE vm_plan('RETRY')")).isEqualTo(10);
            assertThat(scalar(c, "EXECUTE vm_plan('DONE')")).isEqualTo(990);
            execute(c, "SET plan_cache_mode=force_generic_plan");
            assertThat(scalar(c, "EXECUTE vm_plan('RETRY')")).isEqualTo(10);
            assertThat(scalar(c, "EXECUTE vm_plan('DONE')")).isEqualTo(990);
            assertThat(scalar(c, "SELECT custom_plans FROM pg_prepared_statements WHERE name='vm_plan'")).isEqualTo(2);
            assertThat(scalar(c, "SELECT generic_plans FROM pg_prepared_statements WHERE name='vm_plan'")).isEqualTo(2);
            System.out.println("Generic plan: " + strings(c, "EXPLAIN (FORMAT JSON) EXECUTE vm_plan('RETRY')"));
            execute(c, "SET plan_cache_mode=force_custom_plan");
            System.out.println("Custom plan: " + strings(c, "EXPLAIN (FORMAT JSON) EXECUTE vm_plan('RETRY')"));
            execute(c, "DEALLOCATE vm_plan");
        }
    }

    @Test
    void partitionsRouteRowsPruneByKeyAndRejectMissingRange() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE measurements(id int, day date NOT NULL, PRIMARY KEY(id,day)) PARTITION BY RANGE(day)");
            execute(c, """
                    CREATE TEMP TABLE measurements_jan PARTITION OF measurements
                    FOR VALUES FROM ('2026-01-01') TO ('2026-02-01')
                    """);
            execute(c, """
                    CREATE TEMP TABLE measurements_feb PARTITION OF measurements
                    FOR VALUES FROM ('2026-02-01') TO ('2026-03-01')
                    """);
            execute(c, "INSERT INTO measurements VALUES (1,DATE '2026-01-31'),(1,DATE '2026-02-01')");
            assertThat(strings(c, "SELECT tableoid::regclass::text FROM measurements ORDER BY day"))
                    .containsExactly("measurements_jan", "measurements_feb");
            String query = "SELECT id FROM measurements WHERE day >= DATE '2026-02-01' AND day < DATE '2026-03-01'";
            execute(c, "SET enable_partition_pruning=on");
            assertThat(strings(c, query)).containsExactly("1");
            assertThat(strings(c, "EXPLAIN (FORMAT JSON) " + query).getFirst())
                    .contains("measurements_feb").doesNotContain("measurements_jan");
            execute(c, "SET enable_partition_pruning=off");
            assertThat(strings(c, "EXPLAIN (FORMAT JSON) " + query).getFirst())
                    .contains("measurements_jan", "measurements_feb");
            assertThatThrownBy(() -> execute(c, "INSERT INTO measurements VALUES (1,DATE '2026-03-01')"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23514"));
            assertThatThrownBy(() -> execute(c, "INSERT INTO measurements VALUES (1,DATE '2026-02-01')"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23505"));
        }
    }

    @Test
    void transactionAdvisoryLocksAreCooperativeAndReleasedOnCommitOrRollback() throws SQLException {
        try (var a = source.getConnection(); var b = source.getConnection()) {
            execute(a, "CREATE TABLE adv_cooperative(id int PRIMARY KEY)");
            a.setAutoCommit(false);
            b.setAutoCommit(false);
            assertThat(flag(a, "SELECT pg_try_advisory_xact_lock(1001,42)")).isTrue();
            assertThat(flag(b, "SELECT pg_try_advisory_xact_lock(1001,42)")).isFalse();
            assertThat(flag(b, "SELECT pg_try_advisory_xact_lock(1001,43)")).isTrue();
            // A non-cooperating writer is not blocked by an advisory lock.
            execute(b, "INSERT INTO adv_cooperative VALUES (42)");
            b.commit();
            a.rollback();
            assertThat(flag(b, "SELECT pg_try_advisory_xact_lock(1001,42)")).isTrue();
            b.commit();
            assertThat(flag(a, "SELECT pg_try_advisory_xact_lock(1001,42)")).isTrue();
            a.commit();
            assertThat(scalar(b, "SELECT count(*) FROM adv_cooperative")).isEqualTo(1);
            b.commit();
        }
    }

    @Test
    void sessionAdvisoryLockSurvivesRollbackAndMustBeReleasedExplicitly() throws SQLException {
        try (var a = source.getConnection(); var b = source.getConnection()) {
            a.setAutoCommit(false);
            assertThat(flag(a, "SELECT pg_try_advisory_lock(1002,42)")).isTrue();
            a.rollback();
            assertThat(flag(b, "SELECT pg_try_advisory_lock(1002,42)")).isFalse();
            assertThat(flag(a, "SELECT pg_advisory_unlock(1002,42)")).isTrue();
            a.commit();
            assertThat(flag(b, "SELECT pg_try_advisory_lock(1002,42)")).isTrue();
            assertThat(flag(b, "SELECT pg_advisory_unlock(1002,42)")).isTrue();
        }
    }

    private static void execute(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) {
            s.setQueryTimeout(5);
            s.execute(sql);
        }
    }

    private static List<String> strings(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) {
            s.setQueryTimeout(5);
            try (var r = s.executeQuery(sql)) {
                var out = new ArrayList<String>();
                while (r.next()) out.add(r.getString(1));
                return out;
            }
        }
    }

    private static boolean flag(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) {
            s.setQueryTimeout(5);
            try (var r = s.executeQuery(sql)) {
                assertThat(r.next()).isTrue();
                boolean value = r.getBoolean(1);
                assertThat(r.wasNull()).isFalse();
                assertThat(r.next()).isFalse();
                return value;
            }
        }
    }

    private static long scalar(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) {
            s.setQueryTimeout(5);
            try (var r = s.executeQuery(sql)) {
                assertThat(r.next()).isTrue();
                long value = r.getLong(1);
                assertThat(r.wasNull()).isFalse();
                assertThat(r.next()).isFalse();
                return value;
            }
        }
    }
}
