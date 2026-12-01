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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Real PG17 local 2PC participant contracts, not a distributed coordinator or crash test. */
@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class PostgresPreparedTransactionsIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                    .withCommand("postgres", "-c", "max_prepared_transactions=8",
                            "-c", "fsync=on", "-c", "synchronous_commit=on", "-c", "full_page_writes=on");

    private static Connection open() throws SQLException {
        var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try {
            execute(c, "SET statement_timeout='10s'");
            execute(c, "SET lock_timeout='500ms'");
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
            assertThat(scalar(c, "SELECT current_setting('max_prepared_transactions')::int")).isEqualTo(8);
            execute(c, "CREATE TABLE edu_prepared_account(id int PRIMARY KEY, balance int NOT NULL CHECK(balance>=0))");
            execute(c, "INSERT INTO edu_prepared_account VALUES(1,100),(2,100),(3,100),(4,100)");
        }
    }

    @Test
    void preparedWorkSurvivesDisconnectRemainsInvisibleAndHoldsLockUntilCommit() throws SQLException {
        try (var participant = new Participant(); var observer = open()) {
            participant.prepare("UPDATE edu_prepared_account SET balance=80 WHERE id=1");
            assertThat(participant.isPrepared()).isTrue();
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=1")).isEqualTo(100);
            var blocked = assertThrows(SQLException.class,
                    () -> execute(observer, "UPDATE edu_prepared_account SET balance=90 WHERE id=1"));
            assertThat(blocked.getSQLState()).isEqualTo("55P03");
            participant.commit();
            assertThat(participant.isPrepared()).isFalse();
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=1")).isEqualTo(80);
            execute(observer, "UPDATE edu_prepared_account SET balance=81 WHERE id=1");
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=1")).isEqualTo(81);
        }
    }

    @Test
    void rollbackPreparedFromFreshConnectionReleasesLockAndDiscardsWork() throws SQLException {
        try (var participant = new Participant(); var observer = open()) {
            participant.prepare("UPDATE edu_prepared_account SET balance=70 WHERE id=2");
            assertThat(participant.isPrepared()).isTrue();
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=2")).isEqualTo(100);
            participant.rollback();
            assertThat(participant.isPrepared()).isFalse();
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=2")).isEqualTo(100);
            execute(observer, "UPDATE edu_prepared_account SET balance=101 WHERE id=2");
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=2")).isEqualTo(101);
        }
    }

    @Test
    void sequentiallyResolvingTwoIndependentParticipantsIsNotAGlobalReadSnapshot() throws SQLException {
        try (var debit = new Participant(); var credit = new Participant(); var observer = open()) {
            debit.prepare("UPDATE edu_prepared_account SET balance=balance-30 WHERE id=3");
            credit.prepare("UPDATE edu_prepared_account SET balance=balance+30 WHERE id=4");
            assertThat(debit.isPrepared()).isTrue();
            assertThat(credit.isPrepared()).isTrue();
            String sum = "SELECT sum(balance) FROM edu_prepared_account WHERE id IN (3,4)";
            assertThat(scalar(observer, sum)).isEqualTo(200);
            // External durable commit decision assumed, NOT implemented by this lab.
            // Independent participant commits illustrate a visibility gap without a global read protocol.
            debit.commit();
            assertThat(credit.isPrepared()).isTrue();
            assertThat(scalar(observer, sum)).isEqualTo(170);
            credit.commit();
            assertThat(scalar(observer, sum)).isEqualTo(200);
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=3")).isEqualTo(70);
            assertThat(scalar(observer, "SELECT balance FROM edu_prepared_account WHERE id=4")).isEqualTo(130);
            assertThat(debit.isPrepared()).isFalse();
            assertThat(credit.isPrepared()).isFalse();
        }
    }

    private static final class Participant implements AutoCloseable {
        private final String gid = "edu_w_" + UUID.randomUUID().toString().replace("-", "");

        void prepare(String fixedLabSql) throws SQLException {
            try (var c = open()) {
                // SQL-level transaction commands, JDBC autocommit remains true.
                execute(c, "BEGIN");
                execute(c, fixedLabSql);
                execute(c, "PREPARE TRANSACTION '" + gid + "'");
            }
        }

        boolean isPrepared() throws SQLException {
            try (var c = open(); var s = c.prepareStatement(
                    "SELECT count(*) FROM pg_prepared_xacts WHERE database=current_database() AND gid=?")) {
                s.setString(1, gid);
                try (var rs = s.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    return rs.getLong(1) == 1;
                }
            }
        }

        void commit() throws SQLException {
            resolve("COMMIT PREPARED");
        }

        void rollback() throws SQLException {
            resolve("ROLLBACK PREPARED");
        }

        private void resolve(String fixedCommand) throws SQLException {
            try (var c = open()) {
                assertThat(c.getAutoCommit()).isTrue();
                execute(c, fixedCommand + " '" + gid + "'");
            }
        }

        @Override public void close() throws SQLException {
            // Cleanup only our generated GID. A real coordinator must NEVER
            // choose rollback without knowing its durable decision.
            if (isPrepared()) rollback();
        }
    }

    private static void execute(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement()) { s.execute(sql); }
    }

    private static long scalar(Connection c, String sql) throws SQLException {
        try (var s = c.createStatement(); var rs = s.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getLong(1);
        }
    }
}
