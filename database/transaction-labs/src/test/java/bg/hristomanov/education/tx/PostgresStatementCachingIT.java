package bg.hristomanov.education.tx;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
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
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PG17/pgJDBC server observations; no Oracle runtime or latency claims. */
@Testcontainers
class PostgresStatementCachingIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private record Prepared(String name, String types, long executions) {}

    private static Connection open(int threshold, int cacheQueries) throws SQLException {
        var p = new Properties();
        p.setProperty("user", POSTGRES.getUsername());
        p.setProperty("password", POSTGRES.getPassword());
        p.setProperty("prepareThreshold", Integer.toString(threshold));
        p.setProperty("preparedStatementCacheQueries", Integer.toString(cacheQueries));
        p.setProperty("preparedStatementCacheSizeMiB", cacheQueries == 0 ? "0" : "2");
        p.setProperty("preferQueryMode", "extended");
        p.setProperty("autosave", "never");
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), p);
    }

    private static HikariDataSource pool(int threshold) {
        var cfg = new HikariConfig();
        cfg.setJdbcUrl(POSTGRES.getJdbcUrl());
        cfg.setUsername(POSTGRES.getUsername());
        cfg.setPassword(POSTGRES.getPassword());
        cfg.setMaximumPoolSize(1);
        cfg.setMinimumIdle(1);
        cfg.setAutoCommit(true);
        cfg.addDataSourceProperty("prepareThreshold", Integer.toString(threshold));
        cfg.addDataSourceProperty("preparedStatementCacheQueries", "32");
        cfg.addDataSourceProperty("preparedStatementCacheSizeMiB", "2");
        cfg.addDataSourceProperty("preferQueryMode", "extended");
        return new HikariDataSource(cfg);
    }

    @BeforeAll static void seed() throws SQLException {
        try (var c = open(0,0); var s = c.createStatement()) {
            s.execute("CREATE TABLE vm116_sc_lookup(id integer PRIMARY KEY,label text NOT NULL)");
            try (var q = c.prepareStatement("INSERT INTO vm116_sc_lookup VALUES (?,?)")) {
                q.setInt(1,1); q.setString(2,"O'Reilly"); q.executeUpdate();
                q.setInt(1,2); q.setString(2,"ordinary"); q.executeUpdate();
            }
            s.execute("CREATE TABLE vm116_sc_ddl(id integer PRIMARY KEY)");
            s.execute("INSERT INTO vm116_sc_ddl VALUES (7)");
            s.execute("CREATE TABLE vm116_sc_cleanup(id integer PRIMARY KEY,amount integer NOT NULL)");
            s.execute("INSERT INTO vm116_sc_cleanup VALUES (1,10)");
        }
    }

    @Test void namedServerStatementAppearsAtConfiguredThresholdNotAtPrepareMethod() throws SQLException {
        String prefix = "SELECT /* VM116_SC_THRESHOLD */";
        try (var c = open(3,32); var q = c.prepareStatement(prefix+" ?::integer + 1")) {
            assertThat(named(c,prefix)).isEmpty();
            for(int i=1;i<=2;i++) {
                assertThat(evalInt(q,i)).isEqualTo(i+1);
                assertThat(named(c,prefix)).isEmpty();
            }
            assertThat(evalInt(q,3)).isEqualTo(4);
            var statements=named(c,prefix);
            assertThat(statements).hasSize(1);
            assertThat(statements.getFirst().types()).contains("integer");
            assertThat(statements.getFirst().executions()).isPositive();
            assertThat(evalInt(q,4)).isEqualTo(5);
            assertThat(named(c,prefix)).extracting(Prepared::name)
                    .containsExactly(statements.getFirst().name());
        }
    }

    @Test void closedStatementsWarmDriverCacheAcrossHikariLeasesButNotAnotherPhysicalSession() throws SQLException {
        String prefix="SELECT /* VM116_SC_POOL */";
        String sql=prefix+" ?::integer + 1";
        try(var pool=pool(2)) {
            long pid;
            try(var first=pool.getConnection()) {
                pid=scalar(first,"SELECT pg_backend_pid()");
                assertThat(evalClosed(first,sql,10)).isEqualTo(11);
                assertThat(named(first,prefix)).isEmpty();
            }
            String name;
            try(var second=pool.getConnection()) {
                assertThat(scalar(second,"SELECT pg_backend_pid()")).isEqualTo(pid);
                assertThat(evalClosed(second,sql,20)).isEqualTo(21);
                var statements=named(second,prefix);
                assertThat(statements).hasSize(1);
                name=statements.getFirst().name();
            }
            try(var third=pool.getConnection();var independent=open(2,32)) {
                assertThat(scalar(third,"SELECT pg_backend_pid()")).isEqualTo(pid);
                assertThat(scalar(independent,"SELECT pg_backend_pid()")).isNotEqualTo(pid);
                assertThat(named(independent,prefix)).isEmpty();
                assertThat(evalClosed(third,sql,30)).isEqualTo(31);
                assertThat(named(third,prefix)).extracting(Prepared::name).containsExactly(name);
            }
            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        }
    }

    @Test void disabledDriverQueryCacheDoesNotAccumulateExecutionsAcrossClosedHandles() throws SQLException {
        String prefix="SELECT /* VM116_SC_NOCACHE */";
        String sql=prefix+" ?::integer + 1";
        try(var c=open(3,0)) {
            for(int i=1;i<=5;i++) {
                assertThat(evalClosed(c,sql,i)).isEqualTo(i+1);
                assertThat(named(c,prefix)).isEmpty();
            }
            // Disabling the driver query cache is not the same as disabling named prepare.
            try(var q=c.prepareStatement(sql)) {
                for(int i=1;i<=3;i++) assertThat(evalInt(q,i)).isEqualTo(i+1);
                assertThat(named(c,prefix)).hasSize(1);
            }
        }
    }

    @Test void disablingNamedPrepareKeepsParameterBindingAndRejectsUnknownSortStructure() throws SQLException {
        String prefix="SELECT /* VM116_SC_BOUND */";
        try(var c=open(0,32)) {
            for(int i=0;i<6;i++) {
                assertThat(lookup(c,prefix,"O'Reilly","id")).containsExactly(1);
                // Only a bound string in a disposable table, never executed as SQL syntax.
                assertThat(lookup(c,prefix,"missing' OR 'x'='x","id")).isEmpty();
            }
            assertThatThrownBy(() -> lookup(c,prefix,"ordinary","id DESC, label"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("Unsupported sort");
            assertThat(lookup(c,prefix,"ordinary","name")).containsExactly(2);
            assertThat(named(c,prefix)).isEmpty();
            assertThat(scalar(c,"SELECT count(*) FROM vm116_sc_lookup")).isEqualTo(2);
        }
    }

    private static List<Integer> lookup(Connection c,String prefix,String label,String sort) throws SQLException {
        String order=switch(sort) {
            case "id" -> "id ASC";
            case "name" -> "label ASC, id ASC";
            default -> throw new IllegalArgumentException("Unsupported sort");
        };
        try(var q=c.prepareStatement(prefix+" id FROM vm116_sc_lookup WHERE label=? ORDER BY "+order)) {
            q.setString(1,label);
            try(var r=q.executeQuery()) {
                var out=new ArrayList<Integer>();
                while(r.next())out.add(r.getInt(1));
                return out;
            }
        }
    }

    @Test void parameterTypesAndTypedNullAreServerVisible() throws SQLException {
        String prefix="SELECT /* VM116_SC_TYPE */";
        try(var c=open(1,32);var q=c.prepareStatement(prefix+" pg_typeof(?)::text")) {
            q.setInt(1,42);
            assertThat(readType(q)).isEqualTo("integer");
            assertThat(named(c,prefix)).anyMatch(p -> p.types().contains("integer"));
            q.setLong(1,42L);
            assertThat(readType(q)).isEqualTo("bigint");
            q.setNull(1,Types.BIGINT);
            assertThat(readType(q)).isEqualTo("bigint");
            assertThat(named(c,prefix)).anyMatch(p -> p.types().contains("bigint"));
            // No fixed number of driver invalidations or server plans asserted.
        }
    }

    @Test void incompatibleCachedWildcardAfterDdlFailsTransactionButExplicitProjectionRemainsCompatible() throws SQLException {
        String wildcard="SELECT /* VM116_SC_DDL_STAR */ * FROM vm116_sc_ddl WHERE id=?";
        String projection="SELECT /* VM116_SC_DDL_ID */ id FROM vm116_sc_ddl WHERE id=?";
        try(var c=open(1,32);var ddl=open(0,0);
            var star=c.prepareStatement(wildcard);var stable=c.prepareStatement(projection)) {
            star.setInt(1,7); stable.setInt(1,7);
            assertOneId(star,1);
            assertOneId(stable,1);
            assertThat(named(c,"SELECT /* VM116_SC_DDL_STAR */")).hasSize(1);
            try(var s=ddl.createStatement()) { s.execute("ALTER TABLE vm116_sc_ddl ADD COLUMN note text"); }
            c.setAutoCommit(false);
            try {
                assertThatThrownBy(() -> { try(var ignored=star.executeQuery()) { /* unexpected */ } })
                        .isInstanceOfSatisfying(SQLException.class,e -> assertThat(e.getSQLState()).isEqualTo("0A000"));
                assertThatThrownBy(() -> scalar(c,"SELECT 1"))
                        .isInstanceOfSatisfying(SQLException.class,e -> assertThat(e.getSQLState()).isEqualTo("25P02"));
            } finally { c.rollback(); }
            try { assertOneId(stable,1); } finally { c.rollback(); }
        }
    }

    @Test void returningLeaseClosesOutstandingStatementAndRollsBackUncommittedWrite() throws SQLException {
        try(var pool=pool(2)) {
            long pid;
            PreparedStatement leaked;
            try(var lease=pool.getConnection()) {
                pid=scalar(lease,"SELECT pg_backend_pid()");
                lease.setAutoCommit(false);
                try(var update=lease.prepareStatement("UPDATE vm116_sc_cleanup SET amount=99 WHERE id=1")) {
                    assertThat(update.executeUpdate()).isEqualTo(1);
                }
                // Intentional negative control: Hikari owns tracked statements at lease close.
                // Normal code must always close the result set and statement itself.
                leaked=lease.prepareStatement("SELECT amount FROM vm116_sc_cleanup WHERE id=1");
                try(var row=leaked.executeQuery()) {
                    assertThat(row.next()).isTrue();
                    assertThat(row.getInt(1)).isEqualTo(99);
                }
            }
            assertThat(leaked.isClosed()).isTrue();
            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
            try(var next=pool.getConnection()) {
                assertThat(scalar(next,"SELECT pg_backend_pid()")).isEqualTo(pid);
                assertThat(next.getAutoCommit()).isTrue();
                assertThat(scalar(next,"SELECT amount FROM vm116_sc_cleanup WHERE id=1")).isEqualTo(10);
            }
        }
    }

    private static void assertOneId(PreparedStatement q,int columns) throws SQLException {
        try(var r=q.executeQuery()) {
            assertThat(r.getMetaData().getColumnCount()).isEqualTo(columns);
            assertThat(r.next()).isTrue();
            assertThat(r.getInt(1)).isEqualTo(7);
            assertThat(r.next()).isFalse();
        }
    }
    private static String readType(PreparedStatement q) throws SQLException {
        try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();return r.getString(1); }
    }
    private static int evalInt(PreparedStatement q,int value) throws SQLException {
        q.setInt(1,value);
        try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();return r.getInt(1); }
    }
    private static int evalClosed(Connection c,String sql,int value) throws SQLException {
        try(var q=c.prepareStatement(sql)) { return evalInt(q,value); }
    }
    private static long scalar(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var r=s.executeQuery(sql)) {
            assertThat(r.next()).isTrue();return r.getLong(1);
        }
    }
    private static List<Prepared> named(Connection c,String prefix) throws SQLException {
        try(var q=c.prepareStatement("""
                SELECT name,parameter_types::text,custom_plans+generic_plans
                FROM pg_prepared_statements
                WHERE NOT from_sql AND starts_with(statement,?)
                ORDER BY name
                """)) {
            q.setString(1,prefix);
            try(var r=q.executeQuery()) {
                var result=new ArrayList<Prepared>();
                while(r.next())result.add(new Prepared(r.getString(1),r.getString(2),r.getLong(3)));
                return result;
            }
        }
    }
}
