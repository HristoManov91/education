package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Real PG17 monitoring evidence, not a latency or Oracle benchmark. */
@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class PostgresMonitoringIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                    .withCommand("postgres", "-c", "shared_preload_libraries=pg_stat_statements",
                            "-c", "compute_query_id=on", "-c", "pg_stat_statements.track=top",
                            "-c", "fsync=on", "-c", "synchronous_commit=on", "-c", "full_page_writes=on");

    private static Connection open() throws SQLException {
        var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try {
            execute(c, "SET statement_timeout='20s'");
            return c;
        } catch (SQLException failure) {
            c.close();
            throw failure;
        }
    }

    @BeforeAll
    static void seed() throws SQLException {
        try (var c = open()) {
            assertThat(c.getMetaData().getDatabaseMajorVersion()).isEqualTo(17);
            execute(c, "CREATE EXTENSION pg_stat_statements");
            execute(c, "CREATE TABLE vm116_monitor_lock(id int PRIMARY KEY, value int NOT NULL)");
            execute(c, "INSERT INTO vm116_monitor_lock VALUES(1,0),(2,0)");
            execute(c, "CREATE TABLE vm116_monitor_read(id int PRIMARY KEY, payload text NOT NULL)");
            execute(c, "INSERT INTO vm116_monitor_read VALUES(1,'first'),(2,'second')");
        }
    }

    @Test
    void observerFindsActualBlockingBackendAndIdleTransactionBeforeRelease() throws Exception {
        try (var holder = open(); var waiter = open(); var observer = open()) {
            long holderPid = scalar(holder, "SELECT pg_backend_pid()");
            long waiterPid = scalar(waiter, "SELECT pg_backend_pid()");
            long before = scalar(holder, "SELECT value FROM vm116_monitor_lock WHERE id=1");
            holder.setAutoCommit(false);
            update(holder, "UPDATE vm116_monitor_lock SET value=value+1 WHERE id=1");
            var executor = Executors.newSingleThreadExecutor();
            try {
                var waiting = executor.submit(() ->
                        update(waiter, "UPDATE vm116_monitor_lock SET value=value+1 WHERE id=1"));
                awaitTrue(() -> scalar(observer, """
                        SELECT count(*) FROM pg_stat_activity
                        WHERE pid=? AND state='active' AND wait_event_type='Lock'
                          AND CAST(? AS integer)=ANY(pg_blocking_pids(pid))
                        """, waiterPid, holderPid) == 1);
                assertThat(scalar(observer, """
                        SELECT count(*) FROM pg_stat_activity
                        WHERE pid=? AND state='idle in transaction' AND xact_start IS NOT NULL
                        """, holderPid)).isEqualTo(1);
                assertThat(waiting.isDone()).isFalse();
                holder.commit();
                assertThat(waiting.get(15, TimeUnit.SECONDS)).isEqualTo(1);
                assertThat(scalar(observer, "SELECT value FROM vm116_monitor_lock WHERE id=1")).isEqualTo(before+2);
                assertThat(scalar(observer, "SELECT cardinality(pg_blocking_pids(CAST(? AS integer)))",
                        waiterPid)).isZero();
            } finally {
                // Release the lock even if an observation/assertion fails, then join the worker.
                try {
                    holder.rollback();
                } finally {
                    executor.shutdownNow();
                    assertThat(executor.awaitTermination(25, TimeUnit.SECONDS)).isTrue();
                }
            }
        }
    }

    @Test
    void lockTimeoutAbortsExplicitTransactionUntilRollbackButMvccReadCanProceed() throws SQLException {
        try (var holder = open(); var waiter = open()) {
            holder.setAutoCommit(false);
            try {
                update(holder, "UPDATE vm116_monitor_lock SET value=9 WHERE id=2");
                waiter.setAutoCommit(false);
                assertThat(scalar(waiter, "SELECT value FROM vm116_monitor_lock WHERE id=2")).isZero();
                execute(waiter, "SET LOCAL lock_timeout='200ms'");
                var timeout = assertThrows(SQLException.class,
                        () -> update(waiter, "UPDATE vm116_monitor_lock SET value=7 WHERE id=2"));
                assertThat(timeout.getSQLState()).isEqualTo("55P03");
                assertThat(assertThrows(SQLException.class,
                        () -> scalar(waiter, "SELECT 1")).getSQLState()).isEqualTo("25P02");
                waiter.rollback();
                assertThat(scalar(waiter, "SELECT value FROM vm116_monitor_lock WHERE id=2")).isZero();
                waiter.rollback();
            } finally {
                holder.rollback();
            }
        }
    }

    @Test
    void statementTimeoutIsDifferentFromLockTimeoutAndRollbackRestoresUsability() throws SQLException {
        try (var c = open()) {
            c.setAutoCommit(false);
            execute(c, "SET LOCAL statement_timeout='200ms'");
            var timeout = assertThrows(SQLException.class, () -> execute(c, "SELECT pg_sleep(5)"));
            assertThat(timeout.getSQLState()).isEqualTo("57014");
            assertThat(assertThrows(SQLException.class,
                    () -> scalar(c, "SELECT 1")).getSQLState()).isEqualTo("25P02");
            c.rollback();
            assertThat(scalar(c, "SELECT 1")).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void normalizedSqlShapeAggregatesCallsAndRowsWithoutResettingCounters() throws SQLException {
        try (var workload = open(); var observer = open()) {
            assertThat(label(workload, "SELECT payload FROM vm116_monitor_read WHERE id = 1")).isEqualTo("first");
            var before = stats(observer);
            assertThat(label(workload, "SELECT payload FROM vm116_monitor_read WHERE id = 2")).isEqualTo("second");
            assertThat(label(workload, "SELECT payload FROM vm116_monitor_read WHERE id = 1")).isEqualTo("first");
            var after = stats(observer);
            assertThat(after.queryId()).isEqualTo(before.queryId());
            assertThat(after.since()).isEqualTo(before.since());
            assertThat(after.calls()-before.calls()).isEqualTo(2);
            assertThat(after.rows()-before.rows()).isEqualTo(2);
            assertThat(after.executionMs()).isGreaterThanOrEqualTo(before.executionMs());
            // No timing floor/speedup claim: tiny executions may round to zero.
            System.out.printf("PG17 monitoring contract: delta calls=%d, delta rows=%d, execution ms=%f%n",
                    after.calls()-before.calls(), after.rows()-before.rows(),
                    after.executionMs()-before.executionMs());
        }
    }

    private record Stats(long queryId, String since, long calls, long rows, double executionMs) {}

    private static Stats stats(Connection c) throws SQLException {
        try (var s = c.prepareStatement("""
                SELECT queryid, stats_since, calls, rows, total_exec_time, query
                FROM pg_stat_statements
                WHERE dbid=(SELECT oid FROM pg_database WHERE datname=current_database())
                  AND userid=(SELECT oid FROM pg_roles WHERE rolname=current_user)
                  AND toplevel AND query LIKE ?
                """)) {
            s.setString(1, "SELECT payload FROM vm116_monitor_read WHERE id = %");
            try (var rs = s.executeQuery()) {
                assertThat(rs.next()).isTrue();
                var result = new Stats(rs.getLong(1), rs.getString(2), rs.getLong(3),
                        rs.getLong(4), rs.getDouble(5));
                assertThat(rs.getString(6)).contains("$1");
                assertThat(rs.next()).isFalse();
                return result;
            }
        }
    }

    @FunctionalInterface
    private interface CheckedCondition { boolean get() throws SQLException; }

    private static void awaitTrue(CheckedCondition condition) throws Exception {
        long deadline = System.nanoTime()+Duration.ofSeconds(10).toNanos();
        do {
            if (condition.get()) return;
            Thread.sleep(25);
        } while (System.nanoTime()-deadline < 0);
        throw new AssertionError("Expected observed lock edge before bounded deadline");
    }

    private static void execute(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) { s.execute(sql); }
    }

    private static int update(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) { return s.executeUpdate(sql); }
    }

    private static long scalar(Connection c, String sql, Object... args) throws SQLException {
        try (var s = c.prepareStatement(sql)) {
            for (int i=0;i<args.length;i++) s.setObject(i+1,args[i]);
            try (var rs = s.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getLong(1);
            }
        }
    }

    private static String label(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement(); var rs = s.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            String result = rs.getString(1);
            assertThat(rs.next()).isFalse();
            return result;
        }
    }
}
