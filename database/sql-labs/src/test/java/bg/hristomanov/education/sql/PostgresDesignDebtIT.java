package bg.hristomanov.education.sql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class PostgresDesignDebtIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection connection() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @BeforeEach
    void seed() throws SQLException {
        try (Connection c = connection(); Statement s = c.createStatement()) {
            s.execute("DROP TABLE IF EXISTS dd_selection");
            s.execute("DROP TABLE IF EXISTS dd_booking");
            s.execute("""
                    CREATE TABLE dd_selection(
                        selection_id bigint NOT NULL, direction varchar(8) NOT NULL,
                        fare_id varchar(64) NOT NULL, cents bigint NOT NULL,
                        PRIMARY KEY(selection_id, direction),
                        CHECK(direction IN ('OUTBOUND','INBOUND')),
                        CHECK(cents >= 0), CHECK(length(trim(fare_id)) > 0)
                    )
                    """);
            s.execute("""
                    CREATE TABLE dd_booking(
                        id bigint PRIMARY KEY, status varchar(12) NOT NULL,
                        version bigint NOT NULL CHECK(version >= 0),
                        CHECK(status IN ('PENDING','COMPLETED','CANCELLED'))
                    )
                    """);
            s.execute("INSERT INTO dd_selection VALUES (1,'OUTBOUND','fare-a',1000)");
            s.execute("INSERT INTO dd_booking VALUES (1,'PENDING',0)");
        }
    }

    @Test
    void primaryKeyRejectsSecondSelectionForSameDirection() throws SQLException {
        try (Connection c = connection(); Statement s = c.createStatement()) {
            SQLException error = assertThrows(SQLException.class,
                    () -> s.executeUpdate("INSERT INTO dd_selection VALUES (1,'OUTBOUND','fare-b',2000)"));
            assertEquals("23505", error.getSQLState());
            assertEquals(1, s.executeUpdate("INSERT INTO dd_selection VALUES (1,'INBOUND','fare-c',2000)"));
        }
    }

    @Test
    void nullDirectionAndInvalidPriceAreRejected() throws SQLException {
        try (Connection c = connection(); Statement s = c.createStatement()) {
            assertEquals("23502", assertThrows(SQLException.class,
                    () -> s.executeUpdate("INSERT INTO dd_selection VALUES (2,NULL,'fare-x',1000)")).getSQLState());
            assertEquals("23514", assertThrows(SQLException.class,
                    () -> s.executeUpdate("INSERT INTO dd_selection VALUES (2,'INBOUND','fare-x',-1)")).getSQLState());
            assertEquals("23514", assertThrows(SQLException.class,
                    () -> s.executeUpdate("INSERT INTO dd_selection VALUES (2,'UNKNOWN','fare-x',1)")).getSQLState());
            assertEquals("23514", assertThrows(SQLException.class,
                    () -> s.executeUpdate("INSERT INTO dd_selection VALUES (2,'INBOUND',' ',1)")).getSQLState());
        }
    }

    @Test
    void replaceIsOneRowUpdateAndRollbackRestoresOriginal() throws SQLException {
        try (Connection c = connection(); Statement s = c.createStatement()) {
            c.setAutoCommit(false);
            assertEquals(1, s.executeUpdate("UPDATE dd_selection SET fare_id='fare-b', cents=1500 WHERE selection_id=1 AND direction='OUTBOUND'"));
            c.rollback();
            try (ResultSet rs = s.executeQuery("SELECT fare_id,cents FROM dd_selection WHERE selection_id=1")) {
                assertTrue(rs.next());
                assertEquals("fare-a", rs.getString(1));
                assertEquals(1000, rs.getLong(2));
                assertFalse(rs.next());
            }
        }
    }

    @Test
    void concurrentTerminalTransitionsHaveExactlyOneWinner() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> complete = executor.submit(() -> compete("COMPLETED", ready, start));
            Future<Integer> cancel = executor.submit(() -> compete("CANCELLED", ready, start));
            try {
                assertTrue(ready.await(10, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }
            int a = complete.get(15, TimeUnit.SECONDS);
            int b = cancel.get(15, TimeUnit.SECONDS);
            assertEquals(1, a + b);
            try (Connection c = connection(); Statement s = c.createStatement();
                 ResultSet rs = s.executeQuery("SELECT status,version FROM dd_booking WHERE id=1")) {
                assertTrue(rs.next());
                assertEquals(a == 1 ? "COMPLETED" : "CANCELLED", rs.getString(1));
                assertEquals(1, rs.getLong(2));
            }
        }
    }

    @Test
    void staleVersionAndTerminalStatePreventUpdates() throws SQLException {
        try (Connection c = connection()) {
            assertEquals(0, transition(c, "COMPLETED", 1));
            assertEquals(1, transition(c, "CANCELLED", 0));
            assertEquals(0, transition(c, "COMPLETED", 1));
        }
    }

    private static int compete(String target, CountDownLatch ready, CountDownLatch start) throws Exception {
        try (Connection c = connection(); Statement s = c.createStatement()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            s.execute("SET statement_timeout = '10s'");
            c.setAutoCommit(false);
            // И двата клиента виждат една и съща версия преди да опитат преход.
            try (ResultSet rs = s.executeQuery("SELECT version FROM dd_booking WHERE id=1")) {
                assertTrue(rs.next());
                assertEquals(0, rs.getLong(1));
            }
            ready.countDown();
            assertTrue(start.await(10, TimeUnit.SECONDS));
            int changed = transition(c, target, 0);
            c.commit();
            return changed;
        }
    }

    private static int transition(Connection c, String target, long version) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("""
                UPDATE dd_booking SET status=?,version=version+1
                WHERE id=1 AND status='PENDING' AND version=?
                """)) {
            p.setString(1, target);
            p.setLong(2, version);
            return p.executeUpdate();
        }
    }
}
