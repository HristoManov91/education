package bg.hristomanov.education.associationlifecycle;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
class PostgresAssociationLifecycleIT extends AssociationLifecycleContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    @Override protected String jdbcUrl() { return POSTGRES.getJdbcUrl(); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }
}
