package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PG17 experiments: exact results, SQLSTATEs and server-observed effects. */
@Testcontainers
class PostgresSqlCorrectnessIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static PGSimpleDataSource source;

    @BeforeAll
    static void initialize() {
        source = dataSource(false);
    }

    private static PGSimpleDataSource dataSource(boolean rewrite) {
        var ds = new PGSimpleDataSource();
        ds.setURL(POSTGRES.getJdbcUrl());
        ds.setUser(POSTGRES.getUsername());
        ds.setPassword(POSTGRES.getPassword());
        ds.setReWriteBatchedInserts(rewrite);
        return ds;
    }

    @Test
    void joinAlgorithmsPreserveDuplicatesAndIgnoreNullJoinKeys() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE join_a(id int, k int)");
            execute(c, "CREATE TEMP TABLE join_b(id int, k int)");
            execute(c, "INSERT INTO join_a VALUES (1,5),(2,5),(3,7),(4,NULL),(5,9)");
            execute(c, "INSERT INTO join_b VALUES (10,5),(11,5),(12,7),(13,NULL)");
            execute(c, "ANALYZE join_a");
            execute(c, "ANALYZE join_b");
            String query = "SELECT a.id || ':' || b.id FROM join_a a JOIN join_b b ON a.k=b.k ORDER BY a.id,b.id";
            String[] settings = {"nestloop", "hashjoin", "mergejoin"};
            String[] nodes = {"Nested Loop", "Hash Join", "Merge Join"};
            for (int i = 0; i < settings.length; i++) {
                for (String setting : settings) {
                    execute(c, "SET enable_" + setting + "=" + (setting.equals(settings[i]) ? "on" : "off"));
                }
                // Controlled eligible equijoin, all three alternatives; not a production hint.
                String plan = strings(c, "EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + query).getFirst();
                assertThat(plan).contains("\"Node Type\": \"" + nodes[i] + "\"");
                assertThat(strings(c, query)).containsExactly("1:10", "1:11", "2:10", "2:11", "3:12");
                System.out.println("Controlled join " + nodes[i] + ": " + plan);
            }
        }
    }

    @Test
    void anyAndAllRetainThreeValuedLogicIncludingEmptySets() throws SQLException {
        try (var c = source.getConnection();
             var s = c.createStatement();
             var r = s.executeQuery("""
                     SELECT 5 > ANY (VALUES (3),(7)), 5 > ALL (VALUES (3),(7)),
                            5 = ANY (VALUES (7),(NULL::int)),
                            5 = ANY (VALUES (5),(NULL::int)),
                            5 > ANY (SELECT 1 WHERE false),
                            5 > ALL (SELECT 1 WHERE false)
                     """)) {
            assertThat(r.next()).isTrue();
            assertThat(r.getObject(1, Boolean.class)).isTrue();
            assertThat(r.getObject(2, Boolean.class)).isFalse();
            assertThat(r.getObject(3, Boolean.class)).isNull();
            assertThat(r.getObject(4, Boolean.class)).isTrue();
            assertThat(r.getObject(5, Boolean.class)).isFalse();
            assertThat(r.getObject(6, Boolean.class)).isTrue();
        }
    }

    @Test
    void continuousAndDiscretePercentilesDifferAndNullsAreIgnored() throws SQLException {
        try (var c = source.getConnection();
             var s = c.createStatement();
             var r = s.executeQuery("""
                     SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY ms),
                            percentile_disc(0.5) WITHIN GROUP (ORDER BY ms),
                            percentile_cont(0.75) WITHIN GROUP (ORDER BY ms), count(ms), count(*)
                     FROM (VALUES (10),(20),(30),(40),(NULL::int)) samples(ms)
                     """)) {
            assertThat(r.next()).isTrue();
            assertThat(r.getDouble(1)).isEqualTo(25.0);
            assertThat(r.getInt(2)).isEqualTo(20);
            assertThat(r.getDouble(3)).isEqualTo(32.5);
            assertThat(r.getInt(4)).isEqualTo(4);
            assertThat(r.getInt(5)).isEqualTo(5);
            assertThat(strings(c, """
                    SELECT COALESCE(percentile_cont(0.5) WITHIN GROUP (ORDER BY ms)::text,'empty')
                    FROM (SELECT NULL::int AS ms WHERE false) v
                    """)).containsExactly("empty");
        }
    }

    @Test
    void conditionalAggregationPivotsByFullBusinessKeyWithoutInventingMissingValues() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE metric(service text, metric text, amount int, PRIMARY KEY(service,metric))");
            execute(c, "INSERT INTO metric VALUES ('A','ok',12),('A','failed',2),('B','ok',7)");
            String byCase = """
                    SELECT service || ':' || max(CASE WHEN metric='ok' THEN amount END)
                        || ':' || coalesce(max(CASE WHEN metric='failed' THEN amount END)::text,'missing')
                    FROM metric GROUP BY service ORDER BY service
                    """;
            String byFilter = """
                    SELECT service || ':' || max(amount) FILTER (WHERE metric='ok')
                        || ':' || coalesce((max(amount) FILTER (WHERE metric='failed'))::text,'missing')
                    FROM metric GROUP BY service ORDER BY service
                    """;
            // Parentheses make the FILTER aggregate binding explicit.
            byFilter = byFilter.replace("max(amount) FILTER (WHERE metric='ok')",
                    "(max(amount) FILTER (WHERE metric='ok'))");
            assertThat(strings(c, byCase)).containsExactly("A:12:2", "B:7:missing");
            assertThat(strings(c, byFilter)).isEqualTo(strings(c, byCase));
            assertThatThrownBy(() -> execute(c, "INSERT INTO metric VALUES ('A','ok',99)"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23505"));
        }
    }

    @Test
    void foreignKeyDoesNotAutomaticallyIndexReferencingColumns() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE index_parent(id int PRIMARY KEY, code text UNIQUE)");
            execute(c, "CREATE TEMP TABLE index_child(id int PRIMARY KEY, parent_id int REFERENCES index_parent(id))");
            assertThat(scalar(c, "SELECT count(*) FROM pg_index WHERE indrelid='index_parent'::regclass"))
                    .isEqualTo(2);
            assertThat(scalar(c, "SELECT count(*) FROM pg_index WHERE indrelid='index_child'::regclass"))
                    .isEqualTo(1);
            execute(c, "CREATE INDEX idx_child_parent ON index_child(parent_id)");
            assertThat(scalar(c, "SELECT count(*) FROM pg_index WHERE indrelid='index_child'::regclass"))
                    .isEqualTo(2);
            assertThatThrownBy(() -> execute(c, "INSERT INTO index_child VALUES (1,999)"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23503"));
        }
    }

    @Test
    void repeatableReadAllowsWriteSkewEvenWithCrossRowTrigger() throws SQLException {
        createDutyFixture("rr_duty");
        assertThat(dutySchedule("rr_duty", Connection.TRANSACTION_REPEATABLE_READ)).isEqualTo(2);
        try (var c = source.getConnection()) {
            assertThat(scalar(c, "SELECT count(*) FROM rr_duty WHERE on_call")).isZero();
        }
    }

    @Test
    void serializableRejectsWriteSkewWithWholeTransactionFailure() throws SQLException {
        createDutyFixture("ssi_duty");
        assertThat(dutySchedule("ssi_duty", Connection.TRANSACTION_SERIALIZABLE)).isEqualTo(1);
        try (var c = source.getConnection()) {
            assertThat(scalar(c, "SELECT count(*) FROM ssi_duty WHERE on_call")).isEqualTo(1);
        }
    }

    private static void createDutyFixture(String table) throws SQLException {
        try (var c = source.getConnection()) {
            // Only fixed private test identifiers are used, not user inputs.
            execute(c, "CREATE TABLE " + table + "(id int PRIMARY KEY,on_call boolean NOT NULL)");
            execute(c, "INSERT INTO " + table + " VALUES (1,true),(2,true)");
            execute(c, """
                    CREATE FUNCTION %s_check() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN
                      IF NOT EXISTS (SELECT 1 FROM %s WHERE on_call) THEN
                        RAISE EXCEPTION 'At least one person must remain on call' USING ERRCODE='23514';
                      END IF;
                      RETURN NEW;
                    END $$;
                    """.formatted(table, table));
            execute(c, "CREATE TRIGGER duty_guard AFTER UPDATE ON " + table
                    + " FOR EACH ROW EXECUTE FUNCTION " + table + "_check()");
            // The trigger works for a single transaction that violates the rule.
            c.setAutoCommit(false);
            assertThatThrownBy(() -> execute(c, "UPDATE " + table + " SET on_call=false"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23514"));
            c.rollback();
        }
    }

    /** Force overlapping snapshots without sleeps, barriers or nondeterministic thread timing. */
    private static int dutySchedule(String table, int isolation) throws SQLException {
        try (var a = source.getConnection(); var b = source.getConnection()) {
            a.setTransactionIsolation(isolation);
            b.setTransactionIsolation(isolation);
            a.setAutoCommit(false);
            b.setAutoCommit(false);
            assertThat(scalar(a, "SELECT count(*) FROM " + table + " WHERE on_call")).isEqualTo(2);
            assertThat(scalar(b, "SELECT count(*) FROM " + table + " WHERE on_call")).isEqualTo(2);
            execute(a, "UPDATE " + table + " SET on_call=false WHERE id=1");
            // PostgreSQL may abort an SSI victim on UPDATE or COMMIT; preserve both cases.
            boolean bWrote = true;
            try {
                execute(b, "UPDATE " + table + " SET on_call=false WHERE id=2");
            } catch (SQLException ex) {
                assertThat(ex.getSQLState()).isEqualTo("40001");
                b.rollback();
                bWrote = false;
            }
            int committed = commitOrSerializationFailure(a);
            if (bWrote) committed += commitOrSerializationFailure(b);
            return committed;
        }
    }

    private static int commitOrSerializationFailure(Connection c) throws SQLException {
        try {
            c.commit();
            return 1;
        } catch (SQLException ex) {
            assertThat(ex.getSQLState()).isEqualTo("40001");
            c.rollback();
            return 0;
        }
    }

    @Test
    void noKeyUpdateAllowsForeignKeyInsertButStillBlocksConflictingUpdate() throws SQLException {
        try (var a = source.getConnection(); var b = source.getConnection()) {
            execute(a, "CREATE TABLE lock_parent(id int PRIMARY KEY, payload int)");
            execute(a, "CREATE TABLE lock_child(id int PRIMARY KEY, parent_id int REFERENCES lock_parent(id))");
            execute(a, "INSERT INTO lock_parent VALUES (1,0)");
            a.setAutoCommit(false);
            b.setAutoCommit(false);
            assertThat(scalar(a, "SELECT id FROM lock_parent WHERE id=1 FOR UPDATE")).isEqualTo(1);
            execute(b, "SET LOCAL lock_timeout='500ms'");
            assertThatThrownBy(() -> execute(b, "INSERT INTO lock_child VALUES (10,1)"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("55P03"));
            b.rollback();
            a.rollback();

            assertThat(scalar(a, "SELECT id FROM lock_parent WHERE id=1 FOR NO KEY UPDATE")).isEqualTo(1);
            execute(b, "SET LOCAL lock_timeout='500ms'");
            execute(b, "INSERT INTO lock_child VALUES (10,1)");
            b.commit();
            assertThatThrownBy(() -> scalar(b, "SELECT id FROM lock_parent WHERE id=1 FOR NO KEY UPDATE NOWAIT"))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("55P03"));
            b.rollback();
            a.rollback();
            assertThat(scalar(a, "SELECT count(*) FROM lock_child")).isEqualTo(1);
        }
    }

    @Test
    void jdbcBatchRewriteChangesServerStatementCountNotRowsAndRollsBackOnFailure() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TABLE rewrite_item(id int PRIMARY KEY, payload text)");
            execute(c, "CREATE TABLE rewrite_statement_log(id bigint GENERATED ALWAYS AS IDENTITY)");
            execute(c, """
                    CREATE FUNCTION log_insert_statement() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN
                        INSERT INTO rewrite_statement_log DEFAULT VALUES;
                        RETURN NULL;
                    END $$;
                    """);
            execute(c, """
                    CREATE TRIGGER rewrite_count AFTER INSERT ON rewrite_item
                    FOR EACH STATEMENT EXECUTE FUNCTION log_insert_statement()
                    """);
        }
        try (var plain = dataSource(false).getConnection()) {
            runBatch(plain, 1, 8);
            assertThat(scalar(plain, "SELECT count(*) FROM rewrite_item")).isEqualTo(8);
            assertThat(scalar(plain, "SELECT count(*) FROM rewrite_statement_log")).isEqualTo(8);
            execute(plain, "TRUNCATE rewrite_item,rewrite_statement_log");
        }
        try (var rewritten = dataSource(true).getConnection()) {
            runBatch(rewritten, 1, 8);
            assertThat(scalar(rewritten, "SELECT count(*) FROM rewrite_item")).isEqualTo(8);
            assertThat(scalar(rewritten, "SELECT sum(id) FROM rewrite_item")).isEqualTo(36);
            long statements = scalar(rewritten, "SELECT count(*) FROM rewrite_statement_log");
            assertThat(statements).isBetween(1L, 7L);
            rewritten.setAutoCommit(false);
            assertThatThrownBy(() -> runBatch(rewritten, 8, 2))
                    .isInstanceOf(SQLException.class)
                    .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("23505"));
            rewritten.rollback();
            assertThat(scalar(rewritten, "SELECT count(*) FROM rewrite_item")).isEqualTo(8);
            assertThat(scalar(rewritten, "SELECT count(*) FROM rewrite_statement_log")).isEqualTo(statements);
            rewritten.rollback();
        }
    }

    private static void runBatch(Connection c, int start, int count) throws SQLException {
        try (var ps = c.prepareStatement("INSERT INTO rewrite_item(id,payload) VALUES (?,?)")) {
            ps.setQueryTimeout(5);
            for (int i = start; i < start + count; i++) {
                ps.setInt(1, i);
                ps.setString(2, "item-" + i);
                ps.addBatch();
            }
            int[] updates = ps.executeBatch();
            assertThat(updates).hasSize(count);
            for (int update : updates) {
                assertThat(update).isIn(1, Statement.SUCCESS_NO_INFO);
            }
        }
    }

    @Test
    void rowAuditTriggerCapturesOldNewAndRollsBackWithBusinessTransaction() throws SQLException {
        try (var c = source.getConnection()) {
            execute(c, "CREATE TEMP TABLE audit_item(id int PRIMARY KEY, amount int)");
            execute(c, """
                    CREATE TEMP TABLE audit_log(seq bigint GENERATED ALWAYS AS IDENTITY,
                        operation text, before_value int, after_value int)
                    """);
            execute(c, """
                    CREATE FUNCTION pg_temp.capture_audit() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN
                      INSERT INTO audit_log(operation,before_value,after_value)
                      VALUES(TG_OP,
                        CASE WHEN TG_OP <> 'INSERT' THEN OLD.amount END,
                        CASE WHEN TG_OP <> 'DELETE' THEN NEW.amount END);
                      RETURN NULL;
                    END $$;
                    """);
            execute(c, """
                    CREATE TRIGGER capture AFTER INSERT OR UPDATE OR DELETE ON audit_item
                    FOR EACH ROW EXECUTE FUNCTION pg_temp.capture_audit()
                    """);
            execute(c, "INSERT INTO audit_item VALUES(1,10)");
            execute(c, "UPDATE audit_item SET amount=20 WHERE id=1");
            c.setAutoCommit(false);
            execute(c, "UPDATE audit_item SET amount=30 WHERE id=1");
            assertThat(scalar(c, "SELECT count(*) FROM audit_log")).isEqualTo(3);
            c.rollback();
            assertThat(scalar(c, "SELECT amount FROM audit_item WHERE id=1")).isEqualTo(20);
            execute(c, "DELETE FROM audit_item WHERE id=1");
            c.commit();
            assertThat(strings(c, """
                    SELECT operation || ':' || coalesce(before_value::text,'-')
                        || ':' || coalesce(after_value::text,'-') FROM audit_log ORDER BY seq
                    """)).containsExactly("INSERT:-:10", "UPDATE:10:20", "DELETE:20:-");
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
