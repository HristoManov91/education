package bg.hristomanov.education.sql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Реален PG17, disposable DB. Runtime login не е собственик на schema/table. */
@Testcontainers
class PostgresLeastPrivilegeIT {
    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    @BeforeAll
    static void seed() throws SQLException {
        try (var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(), POSTGRES.getPassword()); var s = c.createStatement()) {
            s.execute("CREATE ROLE sec_owner NOLOGIN");
            s.execute("CREATE ROLE sec_runtime LOGIN PASSWORD 'local-sec02-only' NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT");
            s.execute("CREATE SCHEMA sec_lab AUTHORIZATION sec_owner");
            s.execute("SET ROLE sec_owner");
            s.execute("CREATE TABLE sec_lab.documents(id int primary key, title text not null)");
            s.execute("INSERT INTO sec_lab.documents VALUES (1, 'draft')");
            s.execute("CREATE TABLE sec_lab.private_notes(id int primary key, note text)");
            s.execute("INSERT INTO sec_lab.private_notes VALUES (1, 'fixture')");
            s.execute("REVOKE ALL ON SCHEMA sec_lab FROM PUBLIC");
            s.execute("REVOKE ALL ON ALL TABLES IN SCHEMA sec_lab FROM PUBLIC");
            s.execute("GRANT USAGE ON SCHEMA sec_lab TO sec_runtime");
            s.execute("GRANT SELECT, INSERT, UPDATE ON sec_lab.documents TO sec_runtime");
            s.execute("RESET ROLE");
        }
    }

    private static Connection runtime() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), "sec_runtime", "local-sec02-only");
    }

    @Test
    void runtimeCanReadAndUpdateOnlyItsGrantedBusinessTable() throws SQLException {
        try (var c = runtime()) {
            c.setAutoCommit(false);
            try (var update = c.prepareStatement("UPDATE sec_lab.documents SET title=? WHERE id=?")) {
                update.setString(1, "approved");
                update.setInt(2, 1);
                assertThat(update.executeUpdate()).isEqualTo(1);
            }
            try (var query = c.prepareStatement("SELECT title FROM sec_lab.documents WHERE id=?")) {
                query.setInt(1, 1);
                try (var rs = query.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString(1)).isEqualTo("approved");
                }
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    void unrelatedTableReadIsDenied() throws SQLException {
        denied("SELECT note FROM sec_lab.private_notes");
    }

    @Test
    void schemaCreationAndTableDdlAreDenied() throws SQLException {
        denied("CREATE TABLE sec_lab.unexpected(id int)");
        denied("ALTER TABLE sec_lab.documents ADD COLUMN unexpected int");
    }

    @Test
    void deleteAndTruncateAreNotImplicitInUpdateGrant() throws SQLException {
        denied("DELETE FROM sec_lab.documents WHERE id=1");
        denied("TRUNCATE sec_lab.documents");
    }

    @Test
    void runtimeCannotAssumeOwnerRole() throws SQLException {
        denied("SET ROLE sec_owner");
    }

    private static void denied(String sql) throws SQLException {
        try (var c = runtime(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            try {
                SQLException error = catchThrowableOfType(() -> s.execute(sql), SQLException.class);
                assertThat(error).as("database must deny: " + sql).isNotNull();
                assertThat(error.getSQLState()).isEqualTo("42501");
            } finally {
                c.rollback();
            }
        }
    }
}
