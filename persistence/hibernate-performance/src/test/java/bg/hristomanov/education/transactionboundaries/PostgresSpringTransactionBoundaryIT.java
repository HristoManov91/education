package bg.hristomanov.education.transactionboundaries;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Id;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Table;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.RollbackOn;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real local transaction boundaries. No JTA coordinator or Oracle execution. */
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class PostgresSpringTransactionBoundaryIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private HikariDataSource pool;
    private AnnotationConfigApplicationContext context;
    private JdbcTemplate jdbc;
    private JpaTransactionManager manager;
    private TransactionTemplate tx;
    private BoundaryService service;

    @BeforeAll void initialize() {
        var config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(5000);
        config.setTransactionIsolation("TRANSACTION_READ_COMMITTED");
        pool = new HikariDataSource(config);
        context = new AnnotationConfigApplicationContext();
        context.getBeanFactory().registerSingleton("dataSource",pool);
        context.register(Config.class);
        context.refresh();
        jdbc = context.getBean(JdbcTemplate.class);
        manager = context.getBean(JpaTransactionManager.class);
        tx = new TransactionTemplate(manager);
        service = context.getBean(BoundaryService.class);
        jdbc.execute("create table edu_ad_receipt(id bigint primary key)");
        jdbc.execute("create table edu_ad_independent(id bigint primary key)");
    }

    @AfterAll void close() {
        try { if(context!=null) context.close(); }
        finally { if(pool!=null) pool.close(); }
    }

    @BeforeEach void reset() {
        manager.setValidateExistingTransaction(false);
        jdbc.update("delete from edu_ad_receipt");
        jdbc.update("delete from edu_ad_independent");
        jdbc.update("delete from edu_ad_document");
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void jpaAndJdbcTemplateShareSameBackendAndCommitTogether() {
        service.writeBoth(1,false);
        assertThat(count("edu_ad_document")).isEqualTo(1);
        assertThat(count("edu_ad_receipt")).isEqualTo(1);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void jpaAndJdbcTemplateRollbackTogetherEvenAfterFlush() {
        assertThatThrownBy(() -> service.writeBoth(2,true))
                .isInstanceOf(IllegalStateException.class).hasMessage("fail after both writes");
        assertThat(count("edu_ad_document")).isZero();
        assertThat(count("edu_ad_receipt")).isZero();
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void independentRawLocalCommitIsNotEnlistedBySpringAnnotation() {
        assertThatThrownBy(() -> service.independentCommitThenFail(3))
                .isInstanceOf(IllegalStateException.class).hasMessage("outer fails");
        assertThat(count("edu_ad_document")).isZero();
        assertThat(count("edu_ad_independent")).isEqualTo(1);
    }

    @Test void neverAndMandatoryEnforceEntryBoundaryAndDoNotJoinAccidentally() {
        assertThat(service.never()).isFalse();
        assertThatThrownBy(() -> service.mandatory())
                .isInstanceOf(IllegalTransactionStateException.class);
        tx.executeWithoutResult(status -> assertThat(service.mandatory()).isTrue());
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> service.never()))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
    }

    @Test void notSupportedSuspendsButDoesNotReturnOuterConnection() {
        tx.executeWithoutResult(status -> {
            int before = jdbc.queryForObject("select pg_backend_pid()",Integer.class);
            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
            int outside = service.suspended(before);
            assertThat(outside).isNotEqualTo(before);
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(jdbc.queryForObject("select pg_backend_pid()",Integer.class)).isEqualTo(before);
            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
        });
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void requiredCannotUpgradeOuterIsolationAndStrictModeRejectsMismatch() {
        var outer = new TransactionTemplate(manager);
        outer.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        outer.executeWithoutResult(status -> {
            assertThat(service.serializable()).isEqualTo("read committed");
            assertThat(jdbc.queryForObject("show transaction_isolation",String.class)).isEqualTo("read committed");
        });
        manager.setValidateExistingTransaction(true);
        assertThatThrownBy(() -> outer.executeWithoutResult(status -> service.serializable()))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(service.serializable()).isEqualTo("serializable");
        // New transaction again obtains the configured default, not the previous override.
        assertThat(jdbc.queryForObject("show transaction_isolation",String.class)).isEqualTo("read committed");
    }

    @Test void configuredAllExceptionsRollbackAndExplicitRuleCanOverrideIt() {
        assertThatThrownBy(() -> service.checkedFailure(4))
                .isInstanceOf(IOException.class).hasMessage("checked failure");
        assertThat(count("edu_ad_document")).isZero();
        assertThatThrownBy(() -> service.checkedCommit(5))
                .isInstanceOf(IOException.class).hasMessage("explicit commit");
        assertThat(jdbc.queryForObject("select id from edu_ad_document",Long.class)).isEqualTo(5L);
    }

    private long count(String fixedTable) {
        return jdbc.queryForObject("select count(*) from "+fixedTable,Long.class);
    }

    @Configuration(proxyBeanMethods=false)
    @EnableTransactionManagement(rollbackOn=RollbackOn.ALL_EXCEPTIONS)
    static class Config {
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) {
            var f=new LocalContainerEntityManagerFactoryBean();
            f.setDataSource(source);
            f.setPackagesToScan(Document.class.getPackageName());
            f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            f.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto","create-drop",
                    "hibernate.cache.use_second_level_cache","false"));
            return f;
        }
        @Bean JpaTransactionManager transactionManager(EntityManagerFactory f,DataSource source) {
            var manager = new JpaTransactionManager(f);
            manager.setDataSource(source);
            return manager;
        }
        @Bean JdbcTemplate jdbcTemplate(DataSource source) { return new JdbcTemplate(source); }
        @Bean BoundaryService boundaryService(JdbcTemplate jdbc,DataSource source) {
            return new BoundaryService(jdbc,source);
        }
    }

    @Entity(name="AdDocument") @Table(name="edu_ad_document")
    public static class Document {
        @Id Long id;
        @Column(nullable=false,length=40) String title;
        protected Document() {}
        Document(long id) { this.id=id;this.title="synthetic"; }
    }

    public static class BoundaryService {
        @PersistenceContext private EntityManager em;
        private final JdbcTemplate jdbc;
        private final DataSource source;
        BoundaryService(JdbcTemplate jdbc,DataSource source) { this.jdbc=jdbc;this.source=source; }

        @Transactional
        public void writeBoth(long id,boolean fail) {
            em.persist(new Document(id));
            em.flush(); // JDBC sees flushed ORM work on the same connection.
            Number jpaPid = (Number) em.createNativeQuery("select pg_backend_pid()").getSingleResult();
            String jpaXid = (String) em.createNativeQuery("select pg_current_xact_id_if_assigned()::text").getSingleResult();
            assertThat(jpaXid).isNotBlank();
            assertThat(jdbc.queryForObject("select pg_backend_pid()",Integer.class)).isEqualTo(jpaPid.intValue());
            assertThat(jdbc.queryForObject("select pg_current_xact_id_if_assigned()::text",String.class)).isEqualTo(jpaXid);
            assertThat(jdbc.queryForObject("select count(*) from edu_ad_document where id=?",Long.class,id)).isEqualTo(1);
            jdbc.update("insert into edu_ad_receipt values (?)",id);
            if(fail) throw new IllegalStateException("fail after both writes");
        }

        @Transactional
        public void independentCommitThenFail(long id) throws SQLException {
            em.persist(new Document(id));
            em.flush();
            // Deliberately wrong approach: raw getConnection on the actual pool,
            // not JdbcTemplate/DataSourceUtils/TransactionAwareDataSourceProxy.
            try(var c=source.getConnection()) {
                c.setAutoCommit(false);
                try(var ps=c.prepareStatement("insert into edu_ad_independent values (?)")) {
                    ps.setLong(1,id);
                    ps.executeUpdate();
                    c.commit();
                } finally { c.rollback(); }
            }
            throw new IllegalStateException("outer fails");
        }

        @Transactional(propagation=Propagation.NEVER)
        public boolean never() { return TransactionSynchronizationManager.isActualTransactionActive(); }

        @Transactional(propagation=Propagation.MANDATORY)
        public boolean mandatory() { return TransactionSynchronizationManager.isActualTransactionActive(); }

        @Transactional(propagation=Propagation.NOT_SUPPORTED)
        public int suspended(int outerPid) {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            // No new transaction; outer remains suspended while a separate lease is used.
            try(var c=source.getConnection();var s=c.createStatement();
                var rs=s.executeQuery("select pg_backend_pid()")) {
                assertThat(rs.next()).isTrue();
                int pid=rs.getInt(1);
                assertThat(pid).isNotEqualTo(outerPid);
                return pid;
            } catch(SQLException e) { throw new IllegalStateException(e); }
        }

        @Transactional(isolation=Isolation.SERIALIZABLE)
        public String serializable() {
            return jdbc.queryForObject("show transaction_isolation",String.class);
        }

        @Transactional
        public void checkedFailure(long id) throws IOException {
            em.persist(new Document(id));em.flush();
            throw new IOException("checked failure");
        }

        @Transactional(noRollbackFor=IOException.class)
        public void checkedCommit(long id) throws IOException {
            em.persist(new Document(id));em.flush();
            throw new IOException("explicit commit");
        }
    }
}
