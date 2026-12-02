package bg.hristomanov.education.hperf;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.BatchUpdateException;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresPerformanceAuditIT extends PerformanceAuditContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    @Override protected String jdbcUrl() { return POSTGRES.getJdbcUrl(); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }

    @Test void failedJdbcBatchReportsDiagnosticsButCannotCommitEarlierWork() throws SQLException {
        // Compare both pgJDBC modes without assuming update counts identify a single failed input.
        for (boolean rewrite : new boolean[]{false,true}) {
            var properties = new Properties();
            properties.setProperty("user",username());
            properties.setProperty("password",password());
            properties.setProperty("reWriteBatchedInserts",Boolean.toString(rewrite));
            try (var connection = DriverManager.getConnection(jdbcUrl(),properties)) {
                connection.setAutoCommit(false);
                try (var insert = connection.prepareStatement("""
                        insert into perf_audit_task (id,title,task_status,version)
                        values (?,?,'PENDING',0)
                        """)) {
                    insert.setLong(1,701L);
                    insert.setString(2,"earlier-success");
                    assertThat(insert.executeUpdate()).isEqualTo(1);
                    for (long id : new long[]{702L,703L,702L}) {
                        insert.setLong(1,id);
                        insert.setString(2,"batch-"+id);
                        insert.addBatch();
                    }
                    BatchUpdateException failure;
                    try {
                        insert.executeBatch();
                        throw new AssertionError("Expected duplicate primary key");
                    } catch (BatchUpdateException expected) {
                        failure=expected;
                    }
                    assertThat(failure.getSQLState()).isEqualTo("23505");
                    int[] counts = failure.getUpdateCounts();
                    assertThat(counts).isNotNull();
                    assertThat(counts.length).isBetween(0,3);
                    for (int count : counts) {
                        assertThat(count>=0 || count==Statement.SUCCESS_NO_INFO
                                || count==Statement.EXECUTE_FAILED).isTrue();
                    }
                    // A driver may stop early or report EXECUTE_FAILED for the submitted group.
                    assertThat(counts.length<3 || java.util.Arrays.stream(counts)
                            .anyMatch(n -> n==Statement.EXECUTE_FAILED)).isTrue();
                    assertThatThrownBy(() -> {
                        try (var query=connection.createStatement()) {
                            query.executeQuery("select 1").close();
                        }
                    }).isInstanceOf(SQLException.class).satisfies(e ->
                            assertThat(((SQLException)e).getSQLState()).isEqualTo("25P02"));
                } finally {
                    connection.rollback();
                }
            }
            try (var check=DriverManager.getConnection(jdbcUrl(),username(),password());
                 var statement=check.createStatement();
                 var rows=statement.executeQuery("select count(*) from perf_audit_task where id between 701 and 703")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isZero();
            }
        }
    }
}
