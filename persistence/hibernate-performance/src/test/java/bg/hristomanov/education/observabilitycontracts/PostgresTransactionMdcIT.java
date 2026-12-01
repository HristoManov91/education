package bg.hristomanov.education.observabilitycontracts;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static bg.hristomanov.education.observabilitycontracts.TransactionLogScope.DB_XID;
import static bg.hristomanov.education.observabilitycontracts.TransactionLogScope.OPERATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real SLF4J MDC, Spring local JDBC transactions, Hikari and PostgreSQL17. */
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class PostgresTransactionMdcIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private HikariDataSource pool;
    private JdbcTemplate jdbc;
    private DataSourceTransactionManager manager;
    private TransactionTemplate tx;

    @BeforeAll void initialize() {
        var config=new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        config.setMaximumPoolSize(2);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(5000);
        pool=new HikariDataSource(config);
        jdbc=new JdbcTemplate(pool);
        manager=new DataSourceTransactionManager(pool);
        tx=new TransactionTemplate(manager);
        jdbc.execute("create table edu_ae_mdc(id int primary key)");
    }

    @AfterAll void close() { if(pool!=null) pool.close(); }
    @BeforeEach void reset() { jdbc.update("delete from edu_ae_mdc"); }

    @Test void lexicalScopeAloneDoesNotAcquireAConnectionOrInventADatabaseId() {
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        String previous=MDC.get(OPERATION);
        try(var scope=new TransactionLogScope()) {
            assertThat(MDC.get(OPERATION)).isNotBlank();
            assertThat(MDC.get(DB_XID)).isNull();
            assertThatThrownBy(() -> scope.captureAssignedPostgresXid(pool,jdbc))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        }
        assertThat(MDC.get(OPERATION)).isEqualTo(previous);
    }

    @Test void readOnlyWorkRemainsUnassignedButAfterWriteCaptureUsesActualTransactionId() {
        String previousXid=MDC.get(DB_XID);
        try(var scope=new TransactionLogScope()) {
            tx.executeWithoutResult(status -> {
                assertThat(jdbc.queryForObject("select count(*) from edu_ae_mdc",Long.class)).isZero();
                scope.captureAssignedPostgresXid(pool,jdbc);
                assertThat(MDC.get(DB_XID)).isNull();
                jdbc.update("insert into edu_ae_mdc values(1)");
                scope.captureAssignedPostgresXid(pool,jdbc);
                assertThat(MDC.get(DB_XID)).isNotBlank()
                        .isEqualTo(jdbc.queryForObject("select pg_current_xact_id_if_assigned()::text",String.class));
            });
        }
        assertThat(MDC.get(DB_XID)).isEqualTo(previousXid);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from edu_ae_mdc",Long.class)).isEqualTo(1);
    }

    @Test void requiresNewGetsSeparateScopeAndRestoresOuterContextEvenAfterInnerRollback() {
        var inner=new TransactionTemplate(manager);
        inner.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        String previousOp=MDC.get(OPERATION),previousXid=MDC.get(DB_XID);
        try(var outerScope=new TransactionLogScope()) {
            tx.executeWithoutResult(status -> {
                jdbc.update("insert into edu_ae_mdc values(10)");
                outerScope.captureAssignedPostgresXid(pool,jdbc);
                String outerOp=MDC.get(OPERATION),outerXid=MDC.get(DB_XID);
                assertThat(outerXid).isNotBlank();
                assertThatThrownBy(() -> {
                    // Open scope before crossing inner transaction boundary.
                    try(var innerScope=new TransactionLogScope()) {
                        assertThat(MDC.get(DB_XID)).isNull();
                        assertThat(MDC.get(OPERATION)).isNotEqualTo(outerOp);
                        inner.executeWithoutResult(innerStatus -> {
                            jdbc.update("insert into edu_ae_mdc values(11)");
                            innerScope.captureAssignedPostgresXid(pool,jdbc);
                            assertThat(MDC.get(DB_XID)).isNotBlank().isNotEqualTo(outerXid);
                            throw new IllegalStateException("inner rollback");
                        });
                    }
                }).isInstanceOf(IllegalStateException.class).hasMessage("inner rollback");
                assertThat(MDC.get(OPERATION)).isEqualTo(outerOp);
                assertThat(MDC.get(DB_XID)).isEqualTo(outerXid);
                assertThat(jdbc.queryForObject("select pg_current_xact_id_if_assigned()::text",String.class))
                        .isEqualTo(outerXid);
            });
        }
        assertThat(MDC.get(OPERATION)).isEqualTo(previousOp);
        assertThat(MDC.get(DB_XID)).isEqualTo(previousXid);
        assertThat(jdbc.queryForList("select id from edu_ae_mdc order by id",Integer.class)).containsExactly(10);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void failedTransactionRestoresOwnedKeysAndDoesNotLeakIntoNextTaskOnSameWorker() throws Exception {
        try(var executor=Executors.newSingleThreadExecutor()) {
            long worker=executor.submit(() -> {
                assertThat(MDC.get(OPERATION)).isNull();
                assertThat(MDC.get(DB_XID)).isNull();
                MDC.put("edu.request","synthetic-request");
                try {
                    assertThatThrownBy(() -> {
                        try(var scope=new TransactionLogScope()) {
                            tx.executeWithoutResult(status -> {
                                jdbc.update("insert into edu_ae_mdc values(20)");
                                scope.captureAssignedPostgresXid(pool,jdbc);
                                assertThat(MDC.get(DB_XID)).isNotBlank();
                                throw new IllegalStateException("synthetic rollback");
                            });
                        }
                    }).isInstanceOf(IllegalStateException.class).hasMessage("synthetic rollback");
                    assertThat(MDC.get("edu.request")).isEqualTo("synthetic-request");
                    return Thread.currentThread().threadId();
                } finally { MDC.remove("edu.request"); }
            }).get(20,TimeUnit.SECONDS);

            executor.submit(() -> {
                assertThat(Thread.currentThread().threadId()).isEqualTo(worker);
                assertThat(MDC.get(OPERATION)).isNull();
                assertThat(MDC.get(DB_XID)).isNull();
                assertThat(MDC.get("edu.request")).isNull();
                assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                assertThat(jdbc.queryForObject("select count(*) from edu_ae_mdc",Long.class)).isZero();
            }).get(20,TimeUnit.SECONDS);
        }
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }
}
