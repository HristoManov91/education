package bg.hristomanov.education.hperf;

import bg.hristomanov.education.lockaudit.LockingExamples.Budget;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.DriverManager;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresAdvancedLockingIT extends AdvancedLockingContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    @Override protected String jdbcUrl() { return POSTGRES.getJdbcUrl(); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }

    @Test void postgresSharedAndExclusiveJpaLocksHaveDifferentRowCompatibility() throws SQLException {
        seed(30);
        for (LockModeType mode : new LockModeType[]{LockModeType.PESSIMISTIC_READ, LockModeType.PESSIMISTIC_WRITE}) {
            try (Session a = factory.openSession()) {
                Transaction ta = a.beginTransaction();
                try {
                    assertThat(a.find(Budget.class, 30L, mode)).isNotNull();
                    try (var b = DriverManager.getConnection(jdbcUrl(), username(), password());
                         var statement = b.createStatement()) {
                        b.setAutoCommit(false);
                        statement.setQueryTimeout(5);
                        statement.execute("set local lock_timeout='2s'");
                        // Ordinary MVCC read still succeeds under either row lock.
                        try (var rows = statement.executeQuery("select capacity from lock_audit_root where id=30")) {
                            assertThat(rows.next()).isTrue();
                            assertThat(rows.getInt(1)).isEqualTo(100);
                        }
                        if (mode == LockModeType.PESSIMISTIC_READ) {
                            try (var rows = statement.executeQuery("select id from lock_audit_root where id=30 for share nowait")) {
                                assertThat(rows.next()).isTrue();
                            }
                            b.rollback();
                            statement.execute("set local lock_timeout='2s'");
                        } else {
                            assertThatThrownBy(() -> statement.executeQuery(
                                    "select id from lock_audit_root where id=30 for share nowait"))
                                    .isInstanceOf(SQLException.class).satisfies(e ->
                                            assertThat(((SQLException)e).getSQLState()).isEqualTo("55P03"));
                            b.rollback();
                            statement.execute("set local lock_timeout='2s'");
                        }
                        assertThatThrownBy(() -> statement.executeQuery(
                                "select id from lock_audit_root where id=30 for update nowait"))
                                .isInstanceOf(SQLException.class).satisfies(e ->
                                        assertThat(((SQLException)e).getSQLState()).isEqualTo("55P03"));
                        b.rollback();
                    }
                } finally { if (ta.isActive()) ta.rollback(); }
            }
        }
    }
}
