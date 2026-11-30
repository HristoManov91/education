package bg.hristomanov.education.tx;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Deterministic two-session schedules; no sleeps, timing assertions or Oracle runtime claims. */
@Testcontainers
class PostgresTransactionAnomaliesIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static Connection tx(int isolation) throws SQLException {
        var c = open();
        try {
            c.setTransactionIsolation(isolation);
            c.setAutoCommit(false);
            return c;
        } catch (SQLException failure) {
            c.close();
            throw failure;
        }
    }

    @BeforeAll
    static void seed() throws SQLException {
        try (var c = open(); var s = c.createStatement()) {
            // Deliberately omit the nonnegative CHECK to expose the negative control.
            s.execute("CREATE TABLE transfer_account(id int PRIMARY KEY,balance bigint NOT NULL)");
            s.execute("INSERT INTO transfer_account VALUES (1,100),(2,0),(3,100),(4,0),(5,100)");
            s.execute("CREATE TABLE snapshot_row(id int PRIMARY KEY,amount int NOT NULL)");
            s.execute("INSERT INTO snapshot_row VALUES (1,10),(2,10),(11,10),(12,10)");
            s.execute("CREATE TABLE optional_step(id int PRIMARY KEY)");
            s.execute("INSERT INTO optional_step VALUES (1)");
            s.execute("CREATE TABLE dirty_control(id int PRIMARY KEY,amount int NOT NULL)");
            s.execute("INSERT INTO dirty_control VALUES (1,10)");
            s.execute("CREATE TABLE version_doc(id int PRIMARY KEY,title varchar(30),stamp timestamp(0),version bigint NOT NULL)");
            s.execute("INSERT INTO version_doc VALUES (1,'initial',TIMESTAMP '2026-01-01 10:00:00.100',0),"
                    + "(2,'initial',TIMESTAMP '2026-01-01 10:00:00.100',0)");
        }
    }

    @Test
    void atomicDebitAndCreditStillOverdrawWhenBothAuthorizeUsingStaleReads() throws SQLException {
        try (var a = tx(Connection.TRANSACTION_READ_COMMITTED); var b = tx(Connection.TRANSACTION_READ_COMMITTED)) {
            assertThat(balance(a,1)).isEqualTo(100);
            assertThat(balance(b,1)).isEqualTo(100);
            // Both authorize 80 before either writes. Each debit + credit is atomic.
            unsafeTransfer(a,1,2,80);
            a.commit();
            unsafeTransfer(b,1,2,80);
            b.commit();
        }
        try (var check = open()) {
            assertThat(balance(check,1)).isEqualTo(-60);
            assertThat(balance(check,2)).isEqualTo(160);
        }
    }

    @Test
    void conditionalDebitRejectsSecondStaleAuthorizationWithoutCrediting() throws SQLException {
        try (var a = tx(Connection.TRANSACTION_READ_COMMITTED); var b = tx(Connection.TRANSACTION_READ_COMMITTED)) {
            assertThat(balance(a,3)).isEqualTo(100);
            assertThat(balance(b,3)).isEqualTo(100);
            assertThat(guardedTransfer(a,3,4,80)).isTrue();
            a.commit();
            assertThat(guardedTransfer(b,3,4,80)).isFalse();
            b.rollback();
        }
        try (var check = open()) {
            assertThat(balance(check,3)).isEqualTo(20);
            assertThat(balance(check,4)).isEqualTo(80);
        }
    }

    @Test
    void missingCreditDestinationRequiresRollbackOfSuccessfulDebit() throws SQLException {
        try (var c = tx(Connection.TRANSACTION_READ_COMMITTED)) {
            try {
                assertThatThrownBy(() -> guardedTransfer(c,5,99,80))
                        .isInstanceOf(IllegalStateException.class).hasMessage("Missing credit destination");
                assertThat(balance(c,5)).isEqualTo(20); // debit still pending
            } finally {
                c.rollback();
            }
        }
        try (var check = open()) {
            assertThat(balance(check,5)).isEqualTo(100);
        }
    }

    private static void unsafeTransfer(Connection c,int from,int to,long amount) throws SQLException {
        assertThat(update(c,"UPDATE transfer_account SET balance=balance-? WHERE id=?",amount,from)).isEqualTo(1);
        assertThat(update(c,"UPDATE transfer_account SET balance=balance+? WHERE id=?",amount,to)).isEqualTo(1);
    }

    // Caller owns the transaction and MUST rollback on failure. Not a full ledger/idempotency service.
    private static boolean guardedTransfer(Connection c,int from,int to,long amount) throws SQLException {
        if (amount <= 0 || from == to) throw new IllegalArgumentException("Invalid transfer");
        int debit = update(c,"UPDATE transfer_account SET balance=balance-? WHERE id=? AND balance>=?",amount,from,amount);
        if (debit == 0) return false;
        if (debit != 1) throw new IllegalStateException("Unexpected debit count");
        if (update(c,"UPDATE transfer_account SET balance=balance+? WHERE id=?",amount,to) != 1)
            throw new IllegalStateException("Missing credit destination");
        return true;
    }

    @Test
    void readCommittedCanMixSnapshotsAndSeePhantomsWhileRepeatableReadKeepsBothStable() throws SQLException {
        for (int isolation : new int[]{Connection.TRANSACTION_READ_COMMITTED, Connection.TRANSACTION_REPEATABLE_READ}) {
            boolean repeatable = isolation == Connection.TRANSACTION_REPEATABLE_READ;
            int first = repeatable ? 11 : 1;
            try (var a = tx(isolation); var b = tx(Connection.TRANSACTION_READ_COMMITTED)) {
                assertThat(scalar(a,"SELECT amount FROM snapshot_row WHERE id=?",first)).isEqualTo(10);
                assertThat(scalar(a,"SELECT count(*) FROM snapshot_row WHERE id BETWEEN ? AND ?",first,first+2)).isEqualTo(2);
                assertThat(update(b,"UPDATE snapshot_row SET amount=20 WHERE id BETWEEN ? AND ?",first,first+1)).isEqualTo(2);
                assertThat(update(b,"INSERT INTO snapshot_row VALUES (?,30)",first+2)).isEqualTo(1);
                b.commit();
                assertThat(scalar(a,"SELECT amount FROM snapshot_row WHERE id=?",first+1)).isEqualTo(repeatable ? 10 : 20);
                assertThat(scalar(a,"SELECT count(*) FROM snapshot_row WHERE id BETWEEN ? AND ?",first,first+2)).isEqualTo(repeatable ? 2 : 3);
                a.rollback();
            }
            try (var fresh = open()) {
                assertThat(scalar(fresh,"SELECT sum(amount) FROM snapshot_row WHERE id BETWEEN ? AND ?",first,first+2)).isEqualTo(70);
            }
        }
    }

    @Test
    void postgresReadUncommittedStillDoesNotExposeAnUncommittedWrite() throws SQLException {
        try (var writer = tx(Connection.TRANSACTION_READ_COMMITTED); var reader = tx(Connection.TRANSACTION_READ_UNCOMMITTED)) {
            assertThat(update(writer,"UPDATE dirty_control SET amount=20 WHERE id=1")).isEqualTo(1);
            assertThat(scalar(reader,"SELECT amount FROM dirty_control WHERE id=1")).isEqualTo(10);
            writer.commit();
            assertThat(scalar(reader,"SELECT amount FROM dirty_control WHERE id=1")).isEqualTo(20);
            reader.rollback();
        }
    }

    @Test
    void duplicateFailureAbortsPostgresTransactionUntilRollbackToPrecedingSavepoint() throws SQLException {
        try (var c = tx(Connection.TRANSACTION_READ_COMMITTED)) {
            assertThat(update(c,"INSERT INTO optional_step VALUES (2)")).isEqualTo(1);
            var save = c.setSavepoint("optional_work");
            assertThatThrownBy(() -> update(c,"INSERT INTO optional_step VALUES (1)"))
                    .isInstanceOfSatisfying(SQLException.class,e -> assertThat(e.getSQLState()).isEqualTo("23505"));
            assertThatThrownBy(() -> scalar(c,"SELECT count(*) FROM optional_step"))
                    .isInstanceOfSatisfying(SQLException.class,e -> assertThat(e.getSQLState()).isEqualTo("25P02"));
            c.rollback(save);
            c.releaseSavepoint(save);
            assertThat(scalar(c,"SELECT count(*) FROM optional_step")).isEqualTo(2);
            assertThat(update(c,"INSERT INTO optional_step VALUES (3)")).isEqualTo(1);
            c.commit();
        }
        try (var fresh = open()) {
            assertThat(scalar(fresh,"SELECT count(*) FROM optional_step")).isEqualTo(3);
        }
    }

    @Test
    void lowPrecisionWallClockTokenCollidesButNumericVersionRejectsStaleWrite() throws SQLException {
        try (var c = open()) {
            LocalDateTime staleTime;
            try (var s=c.prepareStatement("SELECT stamp FROM version_doc WHERE id=1");var r=s.executeQuery()) {
                assertThat(r.next()).isTrue();
                staleTime=r.getObject(1,LocalDateTime.class);
            }
            // Same stored second despite distinct supplied fractional times. No sleeps or system clock dependence.
            assertThat(update(c,"UPDATE version_doc SET title='first',stamp=TIMESTAMP '2026-01-01 10:00:00.200' WHERE id=1 AND stamp=?",staleTime)).isEqualTo(1);
            assertThat(update(c,"UPDATE version_doc SET title='stale',stamp=TIMESTAMP '2026-01-01 10:00:00.300' WHERE id=1 AND stamp=?",staleTime)).isEqualTo(1);
            assertThat(scalar(c,"SELECT count(*) FROM version_doc WHERE id=1 AND title='stale'")).isEqualTo(1);
            long staleVersion=scalar(c,"SELECT version FROM version_doc WHERE id=2");
            assertThat(update(c,"UPDATE version_doc SET title='first',version=version+1 WHERE id=2 AND version=?",staleVersion)).isEqualTo(1);
            assertThat(update(c,"UPDATE version_doc SET title='stale',version=version+1 WHERE id=2 AND version=?",staleVersion)).isZero();
            assertThat(scalar(c,"SELECT count(*) FROM version_doc WHERE id=2 AND title='first' AND version=1")).isEqualTo(1);
        }
    }

    private static long balance(Connection c,int id) throws SQLException {
        return scalar(c,"SELECT balance FROM transfer_account WHERE id=?",id);
    }

    private static int update(Connection c,String sql,Object... args) throws SQLException {
        try (var s=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) s.setObject(i+1,args[i]);
            return s.executeUpdate();
        }
    }

    private static long scalar(Connection c,String sql,Object... args) throws SQLException {
        try (var s=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) s.setObject(i+1,args[i]);
            try (var r=s.executeQuery()) {
                assertThat(r.next()).isTrue();
                return r.getLong(1);
            }
        }
    }
}
