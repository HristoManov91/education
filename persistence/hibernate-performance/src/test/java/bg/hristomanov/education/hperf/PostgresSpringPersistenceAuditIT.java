package bg.hristomanov.education.hperf;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresSpringPersistenceAuditIT extends SpringPersistenceAuditContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private String url(String schema) {
        String base = POSTGRES.getJdbcUrl();
        return base + (base.contains("?") ? "&" : "?") + "currentSchema=" + schema;
    }
    @Override protected String primaryUrl() { return url("audit_primary"); }
    @Override protected String readerUrl() { return url("audit_reader"); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }
    @Override protected void prepareTargets() {
        var admin = new JdbcTemplate(raw(POSTGRES.getJdbcUrl()));
        admin.execute("create schema audit_primary");
        admin.execute("create schema audit_reader");
    }

    @Test void transactionManagerExplicitReadOnlyEnforcementRejectsRealPostgresDml() {
        var source = raw(primaryUrl());
        var jdbc = new JdbcTemplate(source);
        var manager = new DataSourceTransactionManager(source);
        manager.setEnforceReadOnly(true);
        var tx = new TransactionTemplate(manager);
        tx.setReadOnly(true);
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            assertThat(jdbc.queryForObject("show transaction_read_only", String.class)).isEqualTo("on");
            jdbc.update("insert into spring_commit_probe values(400)");
        })).isInstanceOf(DataAccessException.class).satisfies(e -> {
            assertThat(e.getCause()).isInstanceOf(SQLException.class);
            assertThat(((SQLException)e.getCause()).getSQLState()).isEqualTo("25006");
        });
        assertThat(jdbc.queryForObject(
                "select count(*) from spring_commit_probe where id=400", Long.class)).isZero();
    }
}
