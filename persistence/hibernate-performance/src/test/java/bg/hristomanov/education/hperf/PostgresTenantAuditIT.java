package bg.hristomanov.education.hperf;

import bg.hristomanov.education.tenantaudit.TenantDataSources;
import bg.hristomanov.education.tenantaudit.TenantDocuments.RoutedDocument;
import bg.hristomanov.education.tenantaudit.TenantSessions;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class PostgresTenantAuditIT extends TenantAuditContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    @Override protected String jdbcUrl() { return POSTGRES.getJdbcUrl(); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }

    private static final Set<String> BOTH = Set.of("alpha","beta");

    @Test void separateSchemaRoutingUsesTenantSpecificSourceAndDoesNotFallback() throws SQLException {
        executeAdmin("create schema vm32_alpha");
        executeAdmin("create schema vm32_beta");
        var a = source(schemaUrl("vm32_alpha"));
        var b = source(schemaUrl("vm32_beta"));
        verifyRouting(a,b,"current_schema()","vm32_alpha","vm32_beta");
    }

    @Test void separateDatabaseRoutingKeepsSameLocalIdInDifferentDatabases() throws SQLException {
        // Actual separate databases on the same disposable PostgreSQL server, not HA isolation.
        executeAdmin("create database vm32_alpha_db");
        executeAdmin("create database vm32_beta_db");
        var a = source(databaseUrl("vm32_alpha_db"));
        var b = source(databaseUrl("vm32_beta_db"));
        verifyRouting(a,b,"current_database()","vm32_alpha_db","vm32_beta_db");
    }

    @Test void poolSchemaStateMustNotLeakAndRawSqlSwitchIsNotJdbcStateTracking() throws SQLException {
        executeAdmin("create schema vm32_pool_a");
        executeAdmin("create schema vm32_pool_b");
        try (var pool = pool(username(), password(), "public")) {
            long pid;
            try (var c = pool.getConnection()) {
                pid = number(c,"select pg_backend_pid()");
                assertThat(c.getSchema()).isEqualTo("public");
                c.setSchema("vm32_pool_a");
                assertThat(c.getSchema()).isEqualTo("vm32_pool_a");
            }
            try (var c = pool.getConnection()) {
                assertThat(number(c,"select pg_backend_pid()")).isEqualTo(pid);
                assertThat(c.getSchema()).isEqualTo("public"); // JDBC state reset tracked by this Hikari setup
                execute(c,"set search_path to vm32_pool_b"); // SQL bypasses JDBC setSchema tracking
            }
            try (var c = pool.getConnection()) {
                try {
                    assertThat(number(c,"select pg_backend_pid()")).isEqualTo(pid);
                    assertThat(text(c,"select current_schema()")).isEqualTo("vm32_pool_b");
                } finally {
                    execute(c,"set search_path to public");
                }
            }
        }
    }

    @Test void compositeForeignKeyRejectsCrossTenantReferenceEvenWithoutOrm() throws SQLException {
        try (var c = admin()) {
            execute(c,"create table vm32_parent(tenant_id text not null, id bigint not null, primary key(tenant_id,id))");
            execute(c,"""
                    create table vm32_child(
                        tenant_id text not null, id bigint not null, parent_id bigint not null,
                        primary key(tenant_id,id),
                        foreign key(tenant_id,parent_id) references vm32_parent(tenant_id,id))
                    """);
            execute(c,"insert into vm32_parent values ('alpha',1),('beta',2)");
            execute(c,"insert into vm32_child values ('alpha',10,1)");
            assertThatThrownBy(() -> execute(c,"insert into vm32_child values ('alpha',11,2)"))
                    .isInstanceOf(SQLException.class).satisfies(e ->
                            assertThat(((SQLException)e).getSQLState()).isEqualTo("23503"));
            assertThat(number(c,"select count(*) from vm32_child")).isEqualTo(1);
        }
    }

    @Test void rowLevelPolicyUsesNonOwnerRoleAndTransactionLocalContextFailsClosed() throws SQLException {
        // Disposable credential for this Testcontainer only, no production authentication claim.
        String role = "vm32_rls_app";
        String secret = "local-test-only";
        try (var c = admin()) {
            execute(c,"create role vm32_rls_app login password 'local-test-only' nosuperuser nobypassrls");
            execute(c,"create table vm32_rls_document(tenant_id text not null, id bigint not null, title text not null, primary key(tenant_id,id))");
            execute(c,"insert into vm32_rls_document values ('alpha',1,'a'),('beta',1,'b')");
            execute(c,"alter table vm32_rls_document enable row level security");
            execute(c,"alter table vm32_rls_document force row level security");
            execute(c,"""
                    create policy vm32_tenant_policy on vm32_rls_document to vm32_rls_app
                    using (tenant_id = nullif(current_setting('app.tenant_id', true),''))
                    with check (tenant_id = nullif(current_setting('app.tenant_id', true),''))
                    """);
            execute(c,"grant usage on schema public to vm32_rls_app");
            execute(c,"grant select,insert,update,delete on vm32_rls_document to vm32_rls_app");
        }

        try (var pool = pool(role,secret,"public")) {
            long pid;
            try (var c = pool.getConnection()) {
                assertThat(text(c,"select current_user")).isEqualTo(role);
                assertThat(number(c,"""
                        select count(*) from pg_roles where rolname=current_user
                        and (rolsuper or rolbypassrls)
                        """)).isZero();
                assertThat(text(c,"select tableowner from pg_tables where schemaname='public' and tablename='vm32_rls_document'"))
                        .isNotEqualTo(role);
                pid = number(c,"select pg_backend_pid()");
                c.setAutoCommit(false);
                setTenant(c,"alpha");
                assertThat(text(c,"select title from vm32_rls_document")).isEqualTo("a");
                assertThat(update(c,"update vm32_rls_document set title='leak' where tenant_id='beta'")).isZero();
                assertThat(update(c,"delete from vm32_rls_document where tenant_id='beta'")).isZero();
                assertThat(update(c,"update vm32_rls_document set title='a2' where id=1")).isEqualTo(1);
                c.commit();
            }
            try (var c = pool.getConnection()) {
                assertThat(number(c,"select pg_backend_pid()")).isEqualTo(pid);
                assertThat(number(c,"select count(*) from vm32_rls_document")).isZero();
                c.setAutoCommit(false);
                setTenant(c,"beta");
                assertThat(text(c,"select title from vm32_rls_document")).isEqualTo("b");
                assertThat(update(c,"insert into vm32_rls_document values ('beta',2,'temporary')")).isEqualTo(1);
                assertThatThrownBy(() -> update(c,"insert into vm32_rls_document values ('alpha',2,'bad')"))
                        .isInstanceOf(SQLException.class).satisfies(e ->
                                assertThat(((SQLException)e).getSQLState()).isEqualTo("42501"));
                c.rollback();
            }
            try (var c = pool.getConnection()) {
                assertThat(number(c,"select pg_backend_pid()")).isEqualTo(pid);
                assertThat(number(c,"select count(*) from vm32_rls_document")).isZero();
            }
        }
        try (var c = admin()) {
            assertThat(text(c,"select title from vm32_rls_document where tenant_id='alpha'")).isEqualTo("a2");
            assertThat(text(c,"select title from vm32_rls_document where tenant_id='beta'")).isEqualTo("b");
            assertThat(number(c,"select count(*) from vm32_rls_document")).isEqualTo(2);
        }
    }

    private void verifyRouting(DataSource a, DataSource b, String identityFunction,
                               String expectedA, String expectedB) throws SQLException {
        for (DataSource target : new DataSource[]{a,b}) {
            try (var c = target.getConnection()) {
                execute(c,"create table vm32_routed_document(id bigint primary key, title varchar(200) not null)");
            }
        }
        var provider = new TenantDataSources(a,Map.of("alpha",a,"beta",b));
        assertThatThrownBy(() -> provider.getConnection("unknown")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> provider.getConnection(null)).isInstanceOf(IllegalArgumentException.class);
        var config = new Configuration().addAnnotatedClass(RoutedDocument.class);
        config.getProperties().put("hibernate.multi_tenant_connection_provider",provider);
        config.setProperty("hibernate.hbm2ddl.auto","none"); // provision/migrate each target explicitly
        config.setProperty("hibernate.cache.use_second_level_cache","false");
        try (SessionFactory routed = config.buildSessionFactory()) {
            routeWrite(routed,"alpha","alpha local",identityFunction,expectedA);
            routeWrite(routed,"beta","beta local",identityFunction,expectedB);
            routeRead(routed,"alpha","alpha local");
            routeRead(routed,"beta","beta local");
        }
        try (var c = a.getConnection()) {
            assertThat(text(c,"select title from vm32_routed_document where id=1")).isEqualTo("alpha local");
        }
        try (var c = b.getConnection()) {
            assertThat(text(c,"select title from vm32_routed_document where id=1")).isEqualTo("beta local");
        }
    }

    private static void routeWrite(SessionFactory factory, String tenant, String title,
                                   String identityFunction, String identity) {
        try (var s = TenantSessions.open(factory,BOTH,tenant)) {
            var tx = s.beginTransaction();
            try {
                assertThat(s.createNativeQuery("select "+identityFunction,String.class).getSingleResult())
                        .isEqualTo(identity);
                s.persist(new RoutedDocument(1,title));
                tx.commit();
            } finally { if (tx.isActive()) tx.rollback(); }
        }
    }

    private static void routeRead(SessionFactory factory, String tenant, String title) {
        try (var s = TenantSessions.open(factory,BOTH,tenant)) {
            var tx = s.beginTransaction();
            try {
                assertThat(s.find(RoutedDocument.class,1L).getTitle()).isEqualTo(title);
                tx.commit();
            } finally { if (tx.isActive()) tx.rollback(); }
        }
    }

    private String schemaUrl(String schema) {
        return jdbcUrl()+(jdbcUrl().contains("?")?"&":"?")+"currentSchema="+schema;
    }

    private String databaseUrl(String db) {
        return "jdbc:postgresql://"+POSTGRES.getHost()+":"+POSTGRES.getMappedPort(5432)+"/"+db;
    }

    private DriverManagerDataSource source(String url) {
        return new DriverManagerDataSource(url,username(),password());
    }

    private HikariDataSource pool(String user,String secret,String schema) {
        var config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl());
        config.setUsername(user);
        config.setPassword(secret);
        config.setSchema(schema);
        config.setAutoCommit(true);
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(3000);
        return new HikariDataSource(config);
    }

    private Connection admin() throws SQLException { return DriverManager.getConnection(jdbcUrl(),username(),password()); }

    private void executeAdmin(String sql) throws SQLException {
        try (var c = admin()) { execute(c,sql); }
    }

    private static void execute(Connection c,String sql) throws SQLException {
        try (var s=c.createStatement()) { s.execute(sql); }
    }

    private static int update(Connection c,String sql) throws SQLException {
        try (var s=c.createStatement()) { return s.executeUpdate(sql); }
    }

    private static String text(Connection c,String sql) throws SQLException {
        try (var s=c.createStatement();var r=s.executeQuery(sql)) {
            if (!r.next()) throw new AssertionError("Expected one row: "+sql);
            String result=r.getString(1);
            if (r.next()) throw new AssertionError("Expected exactly one row: "+sql);
            return result;
        }
    }

    private static long number(Connection c,String sql) throws SQLException {
        try (var s=c.createStatement();var r=s.executeQuery(sql)) {
            if (!r.next()) throw new AssertionError("Expected row: "+sql);
            return r.getLong(1);
        }
    }

    private static void setTenant(Connection c,String tenant) throws SQLException {
        try (var ps=c.prepareStatement("select set_config('app.tenant_id',?,true)")) {
            ps.setString(1,tenant);
            try (var rs=ps.executeQuery()) { assertThat(rs.next()).isTrue(); }
        }
    }
}
