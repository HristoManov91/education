package bg.hristomanov.education.sql;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * One disposable PG17 container, independently owned schemas/transactions.
 * The opt-in tmpfs run proves the same contracts, not a durability or latency benchmark.
 */
@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class PostgresIntegrationIsolationIT {
    private static final boolean TMPFS = Boolean.getBoolean("education.pg.tmpfs");

    @Container static final PostgreSQLContainer POSTGRES = database();

    private static PostgreSQLContainer database() {
        var pg = new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
        // Testcontainers versions can default to fsync=off. Make this lab explicit.
        pg.withCommand("postgres", "-c", "fsync=on", "-c", "synchronous_commit=on",
                "-c", "full_page_writes=on");
        if (TMPFS) {
            pg.withTmpFs(Map.of("/testtmpfs", "rw,size=256m"));
            pg.withEnv("PGDATA", "/testtmpfs/pgdata");
        }
        return pg;
    }

    private static Connection open() throws SQLException {
        var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try {
            execute(c,"SET statement_timeout='10s'");
            execute(c,"SET lock_timeout='5s'");
            return c;
        } catch (SQLException failure) {
            c.close();
            throw failure;
        }
    }

    /** Generated, safe identifier, owned by this test in this disposable container only. */
    private record Schema(String name) implements AutoCloseable {
        static Schema create() throws SQLException {
            String name = "edu_it_" + UUID.randomUUID().toString().replace("-", "");
            try (var c=open()) { execute(c,"CREATE SCHEMA " + name); }
            return new Schema(name);
        }
        Connection connect() throws SQLException {
            var c=open();
            try {
                c.setSchema(name);
                return c;
            } catch (SQLException failure) {
                c.close();
                throw failure;
            }
        }
        @Override public void close() throws SQLException {
            try (var c=open()) { execute(c,"DROP SCHEMA " + name + " CASCADE"); }
        }
    }

    @Test void actualEngineVersionSettingsAndOptionalTmpfsAreVerified() throws Exception {
        try(var c=open()) {
            assertThat(c.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
            assertThat(c.getMetaData().getDatabaseMajorVersion()).isEqualTo(17);
            assertThat(rows(c,"SHOW fsync")).containsExactly("on");
            assertThat(rows(c,"SHOW synchronous_commit")).containsExactly("on");
            assertThat(rows(c,"SHOW full_page_writes")).containsExactly("on");
            String dataDir=rows(c,"SHOW data_directory").getFirst();
            if(TMPFS) {
                assertThat(dataDir).isEqualTo("/testtmpfs/pgdata");
                var mounts=POSTGRES.execInContainer("cat","/proc/mounts");
                assertThat(mounts.getExitCode()).isZero();
                assertThat(mounts.getStdout().lines().anyMatch(line ->
                        line.contains(" /testtmpfs tmpfs "))).isTrue();
            } else {
                assertThat(dataDir).doesNotStartWith("/testtmpfs/");
            }
            System.out.printf("PG17 test storage mode=%s; data_directory=%s%n",TMPFS?"tmpfs":"default",dataDir);
        }
    }

    @Test void twoOwnedSchemasShareContainerButNotCommittedRowsAndAreRemovedAfterUse() throws SQLException {
        String first;
        String second;
        try(var a=Schema.create();var b=Schema.create()) {
            first=a.name();second=b.name();
            try(var ca=a.connect();var cb=b.connect()) {
                execute(ca,"CREATE TABLE account(id int PRIMARY KEY, label text NOT NULL)");
                execute(cb,"CREATE TABLE account(id int PRIMARY KEY, label text NOT NULL)");
                execute(ca,"INSERT INTO account VALUES(1,'first')");
                execute(cb,"INSERT INTO account VALUES(1,'second')");
                assertThat(rows(ca,"SELECT current_schema()")).containsExactly(first);
                assertThat(rows(cb,"SELECT current_schema()")).containsExactly(second);
                assertThat(rows(ca,"SELECT label FROM account")).containsExactly("first");
                assertThat(rows(cb,"SELECT label FROM account")).containsExactly("second");
            }
        }
        try(var observer=open();var q=observer.prepareStatement(
                "SELECT count(*) FROM pg_namespace WHERE nspname IN (?,?)")) {
            q.setString(1,first);q.setString(2,second);
            try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();assertThat(r.getLong(1)).isZero(); }
        }
    }

    @Test void rollingBackTestConnectionCannotUndoAnotherConnectionsCommittedWrite() throws SQLException {
        try(var schema=Schema.create();var a=schema.connect();var b=schema.connect()) {
            execute(a,"CREATE TABLE account(id int PRIMARY KEY)");
            a.setAutoCommit(false);
            try {
                execute(a,"INSERT INTO account VALUES(1)");
                assertThat(rows(b,"SELECT id FROM account")).isEmpty();
                execute(b,"INSERT INTO account VALUES(2)");
                assertThat(rows(a,"SELECT id FROM account ORDER BY id")).containsExactly("1","2");
            } finally { a.rollback(); }
            try(var observer=schema.connect()) {
                assertThat(rows(observer,"SELECT id FROM account ORDER BY id")).containsExactly("2");
            }
        }
    }

    @Test void temporaryTablesAreSessionLocalAndOnCommitDropHasAnExplicitBoundary() throws SQLException {
        try(var schema=Schema.create();var a=schema.connect();var b=schema.connect()) {
            a.setAutoCommit(false);
            try {
                execute(a,"CREATE TEMP TABLE edu_temp_probe(id int) ON COMMIT DROP");
                execute(a,"INSERT INTO edu_temp_probe VALUES(1)");
                assertThat(rows(a,"SELECT id FROM edu_temp_probe")).containsExactly("1");
                assertThat(rows(b,"SELECT CASE WHEN to_regclass('pg_temp.edu_temp_probe') IS NULL THEN 'ABSENT' ELSE 'PRESENT' END")).containsExactly("ABSENT");
                a.commit();
                assertThat(rows(a,"SELECT CASE WHEN to_regclass('pg_temp.edu_temp_probe') IS NULL THEN 'ABSENT' ELSE 'PRESENT' END")).containsExactly("ABSENT");
            } finally { a.rollback(); }
        }
    }

    @Test void upgradeMigratesExistingDataAndFailedTransactionalDdlLeavesLastGoodSchema(@TempDir Path folder) throws Exception {
        try(var schema=Schema.create()) {
            Files.writeString(folder.resolve("V1__base.sql"),"""
                CREATE TABLE account(id int PRIMARY KEY, balance int NOT NULL CHECK(balance>=0));
                """);
            assertThat(flyway(schema,folder).migrate().migrationsExecuted).isEqualTo(1);
            try(var c=schema.connect()) { execute(c,"INSERT INTO account VALUES(1,10),(2,20)"); }

            Files.writeString(folder.resolve("V2__status.sql"),"""
                ALTER TABLE account ADD COLUMN status varchar(12) NOT NULL DEFAULT 'ACTIVE';
                ALTER TABLE account ADD CONSTRAINT ck_account_status CHECK(status IN ('ACTIVE','CLOSED'));
                """);
            assertThat(flyway(schema,folder).migrate().migrationsExecuted).isEqualTo(1);
            try(var c=schema.connect()) {
                assertThat(rows(c,"SELECT id||':'||balance||':'||status FROM account ORDER BY id"))
                        .containsExactly("1:10:ACTIVE","2:20:ACTIVE");
            }

            Files.writeString(folder.resolve("V3__deliberately_bad.sql"),"""
                ALTER TABLE account ADD COLUMN probe int;
                UPDATE account SET balance=-1 WHERE id=1;
                """);
            assertThatThrownBy(() -> flyway(schema,folder).migrate()).isInstanceOf(FlywayException.class);
            try(var c=schema.connect()) {
                assertThat(rows(c,"SELECT id||':'||balance||':'||status FROM account ORDER BY id"))
                        .containsExactly("1:10:ACTIVE","2:20:ACTIVE");
                assertThat(rows(c,"""
                    SELECT count(*) FROM information_schema.columns
                    WHERE table_schema=current_schema() AND table_name='account' AND column_name='probe'
                    """)).containsExactly("0");
                assertThat(rows(c,"SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank"))
                        .containsExactly("1","2");
            }
        }
    }

    @Test void h2CompatibilityModeIsAnExplicitDifferentEngineNotTargetDialectEvidence() throws SQLException {
        try(var pg=open();var h2=DriverManager.getConnection("jdbc:h2:mem:edu_mode_"+UUID.randomUUID()+";MODE=Oracle","sa","")) {
            assertThat(h2.getMetaData().getDatabaseProductName()).isEqualTo("H2");
            assertThat(pg.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
            assertThat(rows(pg,"SELECT CASE WHEN CAST('' AS varchar(10)) IS NULL THEN 'NULL' ELSE 'VALUE' END"))
                    .containsExactly("VALUE");
            assertThat(rows(h2,"SELECT CASE WHEN CAST('' AS varchar(10)) IS NULL THEN 'NULL' ELSE 'VALUE' END"))
                    .containsExactly("NULL");
            // This establishes H2-mode behavior and actual PG behavior only, not Oracle runtime.
        }
    }

    private static Flyway flyway(Schema schema,Path folder) {
        return Flyway.configure().dataSource(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword())
                .schemas(schema.name()).defaultSchema(schema.name())
                .locations("filesystem:"+folder.toAbsolutePath()).load();
    }
    private static void execute(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement()) { s.execute(sql); }
    }
    private static List<String> rows(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var r=s.executeQuery(sql)) {
            var out=new ArrayList<String>();while(r.next())out.add(r.getString(1));return out;
        }
    }
}
