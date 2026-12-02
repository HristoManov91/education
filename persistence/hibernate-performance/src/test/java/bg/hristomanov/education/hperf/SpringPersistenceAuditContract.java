package bg.hristomanov.education.hperf;

import bg.hristomanov.education.springaudit.AuditCatalogItem;
import bg.hristomanov.education.springaudit.AuditCatalogRepository;
import bg.hristomanov.education.springaudit.ExplicitJpaRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.support.WindowIterator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Shared tests for H2 and actual PostgreSQL 17. Separate logical targets emulate
 * independently changing primary/replica data; no real replication is claimed.
 * RepositoryFactory tests use explicit Hibernate transactions, not Spring AOP.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class SpringPersistenceAuditContract {
    private HikariDataSource primaryPool;
    private HikariDataSource readerPool;
    private CountingDataSource primary;
    private CountingDataSource reader;
    private JdbcTemplate directPrimary;
    private JdbcTemplate directReader;
    private JdbcTemplate routed;
    private DataSourceTransactionManager manager;
    private SessionFactory factory;
    private final List<String> sql = new ArrayList<>();

    protected abstract String primaryUrl();
    protected abstract String readerUrl();
    protected abstract String username();
    protected abstract String password();
    protected void prepareTargets() {}

    @BeforeAll void initialize() {
        prepareTargets();
        directPrimary = new JdbcTemplate(raw(primaryUrl()));
        directReader = new JdbcTemplate(raw(readerUrl()));
        for (JdbcTemplate target : List.of(directPrimary, directReader)) {
            target.execute("create table spring_route_value(id bigint primary key, label varchar(80) not null)");
        }
        directPrimary.update("insert into spring_route_value values(1,'primary')");
        directReader.update("insert into spring_route_value values(1,'reader')");
        directPrimary.execute("create table spring_commit_probe(id bigint primary key)");

        primaryPool = pool(primaryUrl(), true, false);
        readerPool = pool(readerUrl(), true, true);
        primary = new CountingDataSource(primaryPool);
        reader = new CountingDataSource(readerPool);
        var lazy = new LazyConnectionDataSourceProxy(primary);
        lazy.setDefaultAutoCommit(true);
        lazy.setDefaultTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        lazy.setReadOnlyDataSource(reader);
        routed = new JdbcTemplate(lazy);
        manager = new DataSourceTransactionManager(lazy);

        var config = new Configuration().addAnnotatedClass(AuditCatalogItem.class);
        config.setProperty("hibernate.connection.url", primaryUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.getProperties().put("hibernate.session_factory.statement_inspector",
                (StatementInspector) statement -> {
                    sql.add(statement.toLowerCase(Locale.ROOT));
                    return statement;
                });
        factory = config.buildSessionFactory();
        orm(s -> {
            AuditCatalogRepository repository = repository(s);
            var time = LocalDateTime.of(2026,1,1,12,0);
            for (long id=1; id<=7; id++) {
                // Three duplicate sort values, with ID tie-breaker.
                repository.persistNew(new AuditCatalogItem(id, "code-"+id, "catalog",
                        time.plusDays((id-1)/3), "payload-"+id));
            }
            return null;
        });
    }

    @AfterAll void close() {
        try {
            if (factory != null) factory.close();
        } finally {
            if (primaryPool != null) primaryPool.close();
            if (readerPool != null) readerPool.close();
        }
    }

    @Test void emptyLazyTransactionBorrowsNoConnectionUnlikeEagerTransaction() {
        primary.reset();
        reader.reset();
        var eager = new TransactionTemplate(new DataSourceTransactionManager(primary));
        eager.executeWithoutResult(status -> assertThat(primaryPool.getHikariPoolMXBean()
                .getActiveConnections()).isEqualTo(1));
        assertThat(primary.calls.get()).isEqualTo(1);
        assertThat(primaryPool.getHikariPoolMXBean().getActiveConnections()).isZero();

        primary.reset();
        template(false, TransactionDefinition.PROPAGATION_REQUIRED).executeWithoutResult(status -> {
            assertThat(primary.calls.get()).isZero();
            assertThat(reader.calls.get()).isZero();
            assertThat(primaryPool.getHikariPoolMXBean().getActiveConnections()).isZero();
        });
        assertThat(primary.calls.get()).isZero();
        assertThat(reader.calls.get()).isZero();

        template(true, TransactionDefinition.PROPAGATION_REQUIRED).executeWithoutResult(status ->
                status.setRollbackOnly());
        assertThat(primary.calls.get()).isZero();
        assertThat(reader.calls.get()).isZero();
    }

    @Test void firstSqlRoutesAndPinsConnectionReadOnlyCanSeeOlderState() {
        directPrimary.update("update spring_route_value set label='primary' where id=1");
        primary.reset();
        reader.reset();
        var write = template(false, TransactionDefinition.PROPAGATION_REQUIRED);
        var read = template(true, TransactionDefinition.PROPAGATION_REQUIRED);
        write.executeWithoutResult(status -> {
            assertThat(primary.calls.get()).isZero();
            assertThat(label()).isEqualTo("primary");
            assertThat(primary.calls.get()).isEqualTo(1);
            routed.update("update spring_route_value set label='committed' where id=1");
            assertThat(label()).isEqualTo("committed");
            assertThat(primary.calls.get()).isEqualTo(1);
        });
        assertThat(primaryPool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(reader.calls.get()).isZero();

        read.executeWithoutResult(status -> {
            assertThat(reader.calls.get()).isZero();
            assertThat(label()).isEqualTo("reader"); // intentionally independently seeded stale target
            assertThat(reader.calls.get()).isEqualTo(1);
            assertThat(label()).isEqualTo("reader");
            assertThat(reader.calls.get()).isEqualTo(1);
        });
        assertThat(readerPool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(label()).isEqualTo("committed"); // outside TX defaults to primary
        directPrimary.update("update spring_route_value set label='primary' where id=1");
    }

    @Test void requiredJoinsOuterRouteWhileRequiresNewCanAcquireSeparateReader() {
        directPrimary.update("update spring_route_value set label='primary' where id=1");
        primary.reset();
        reader.reset();
        var outer = template(false, TransactionDefinition.PROPAGATION_REQUIRED);
        var joined = template(true, TransactionDefinition.PROPAGATION_REQUIRED);
        var independent = template(true, TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        outer.executeWithoutResult(status -> {
            assertThat(label()).isEqualTo("primary");
            joined.executeWithoutResult(inner -> {
                assertThat(label()).isEqualTo("primary");
                assertThat(reader.calls.get()).isZero();
            });
            assertThat(primary.calls.get()).isEqualTo(1);
            independent.executeWithoutResult(inner -> {
                assertThat(label()).isEqualTo("reader");
                assertThat(reader.calls.get()).isEqualTo(1);
                assertThat(primaryPool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
                assertThat(readerPool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
            });
            assertThat(label()).isEqualTo("primary");
            assertThat(primary.calls.get()).isEqualTo(1);
        });
        assertThat(primaryPool.getHikariPoolMXBean().getActiveConnections()).isZero();
        assertThat(readerPool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void providerAutocommitPromiseDelaysResourceLocalCheckoutAndStillRollsBack() {
        for (boolean providerDisablesAutocommit : List.of(false,true)) {
            try (var pool = pool(primaryUrl(), false, false)) {
                assertThat(pool.isAutoCommit()).isFalse();
                var counted = new CountingDataSource(pool);
                var config = new Configuration();
                config.getProperties().put("jakarta.persistence.nonJtaDataSource", counted);
                config.setProperty("hibernate.connection.handling_mode",
                        "DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION");
                config.setProperty("hibernate.connection.provider_disables_autocommit",
                        Boolean.toString(providerDisablesAutocommit));
                config.setProperty("hibernate.hbm2ddl.auto", "none");
                try (SessionFactory local = config.buildSessionFactory()) {
                    counted.reset(); // exclude bootstrap metadata/driver work
                    try (Session session = local.openSession()) {
                        Transaction tx = session.beginTransaction();
                        try {
                            assertThat(counted.calls.get()).isEqualTo(providerDisablesAutocommit ? 0 : 1);
                            session.doWork(connection -> {
                                assertThat(connection.getAutoCommit()).isFalse();
                                try (var statement = connection.prepareStatement(
                                        "insert into spring_commit_probe(id) values(?)")) {
                                    statement.setLong(1, 200);
                                    assertThat(statement.executeUpdate()).isEqualTo(1);
                                }
                            });
                            assertThat(counted.calls.get()).isEqualTo(1);
                        } finally {
                            if (tx.isActive()) tx.rollback();
                        }
                    }
                    assertThat(directPrimary.queryForObject(
                            "select count(*) from spring_commit_probe where id=200", Long.class)).isZero();
                }
            }
        }
    }

    @Test void resourceLocalReleaseAfterTransactionReturnsLeaseBeforeSessionClose() {
        for (boolean hold : List.of(false,true)) {
            try (var pool=pool(primaryUrl(),false,false)) {
                var counted=new CountingDataSource(pool);
                var config=new Configuration();
                config.getProperties().put("jakarta.persistence.nonJtaDataSource",counted);
                config.setProperty("hibernate.connection.handling_mode",hold
                        ? "DELAYED_ACQUISITION_AND_HOLD"
                        : "DELAYED_ACQUISITION_AND_RELEASE_AFTER_TRANSACTION");
                config.setProperty("hibernate.connection.provider_disables_autocommit","true");
                config.setProperty("hibernate.hbm2ddl.auto","none");
                try (var local=config.buildSessionFactory()) {
                    counted.reset();
                    try (var session=local.openSession()) {
                        var t=session.beginTransaction();
                        try {
                            assertThat(counted.calls.get()).isZero();
                            session.doWork(connection -> {
                                assertThat(connection.getAutoCommit()).isFalse();
                                try (var statement=connection.prepareStatement(
                                        "insert into spring_commit_probe(id) values(?)")) {
                                    statement.setLong(1,210L);
                                    assertThat(statement.executeUpdate()).isEqualTo(1);
                                }
                            });
                            assertThat(counted.calls.get()).isEqualTo(1);
                            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
                            t.rollback();
                            assertThat(session.isOpen()).isTrue();
                            assertThat(pool.getHikariPoolMXBean().getActiveConnections())
                                    .isEqualTo(hold ? 1 : 0);
                        } finally { if(t.isActive()) t.rollback(); }
                    }
                    assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
                    assertThat(directPrimary.queryForObject(
                            "select count(*) from spring_commit_probe where id=210",Long.class)).isZero();
                }
            }
        }
    }

    @Test void restrictedRepositoryUsesExplicitPersistAndMergeSemantics() {
        assertThat(Arrays.stream(AuditCatalogRepository.class.getMethods()).map(m -> m.getName()))
                .doesNotContain("save", "findAll", "deleteAll");
        var item = new AuditCatalogItem(100,"explicit-100","explicit",
                LocalDateTime.of(2026,1,1,12,0),"initial");
        orm(session -> {
            var repository = repository(session);
            assertThat(repository.persistNew(item)).isSameAs(item);
            assertThat(session.contains(item)).isTrue();
            return null;
        });
        assertThat(item.getVersion()).isNotNull();
        item.changePayload("changed while detached");
        orm(session -> {
            var repository = repository(session);
            AuditCatalogItem managed = repository.mergeDetached(item);
            assertThat(managed).isNotSameAs(item);
            assertThat(session.contains(managed)).isTrue();
            assertThat(session.contains(item)).isFalse();
            return null;
        });
        orm(session -> {
            assertThat(repository(session).findById(100L).orElseThrow().getPayload())
                    .isEqualTo("changed while detached");
            return null;
        });
        assertThatThrownBy(() -> orm(session -> {
            repository(session).persistNew(new AuditCatalogItem(101,"explicit-100","explicit",
                    LocalDateTime.of(2026,1,1,12,0),"duplicate"));
            session.flush();
            return null;
        })).isInstanceOf(org.hibernate.exception.ConstraintViolationException.class);
        assertThat(directPrimary.queryForObject(
                "select count(*) from spring_audit_catalog where id=101", Long.class)).isZero();
    }

    @Test void derivedExistsSelectsOnlyIdAndBoundsResultWithoutCountOrEntityLoading() {
        orm(session -> {
            var repository = repository(session);
            sql.clear();
            assertThat(repository.existsByCategory("catalog")).isTrue(); // seven matches
            assertThat(repository.existsByCategory("absent")).isFalse();
            var selects = sql.stream().filter(q -> q.startsWith("select")).toList();
            assertThat(selects).hasSize(2).allSatisfy(q -> {
                assertThat(q).contains("id", "category").doesNotContain("count(", "large_payload", "created_at");
                assertThat(q).containsAnyOf("fetch first", "limit");
            });
            return null;
        });
    }

    @Test void windowIteratorKeysetTraversesTiedSortKeysWithoutCountOrDuplicates() {
        orm(session -> {
            var repository = repository(session);
            sql.clear();
            WindowIterator<AuditCatalogItem> iterator = WindowIterator
                    .of(position -> repository.findFirst3ByCategoryOrderByCreatedAtDescIdDesc("catalog",position))
                    .startingAt(ScrollPosition.keyset());
            List<Long> ids = new ArrayList<>();
            iterator.forEachRemaining(item -> ids.add(item.getId()));
            assertThat(ids).containsExactly(7L,6L,5L,4L,3L,2L,1L);
            var selects = sql.stream().filter(q -> q.startsWith("select")).toList();
            assertThat(selects).hasSize(3).allSatisfy(q -> {
                assertThat(q).doesNotContain("count(");
                assertThat(q).containsAnyOf("fetch first", "limit");
            });
            assertThat(selects.get(1)).contains("created_at", "order by");
            assertThat(selects.get(1)).doesNotContain("offset");
            return null;
        });
    }

    @Test void commitAndRollbackAreObservedFromIndependentConnectionWithoutOuterTestTransaction() {
        var tx = template(false, TransactionDefinition.PROPAGATION_REQUIRED);
        try {
            tx.executeWithoutResult(status -> routed.update("insert into spring_commit_probe values(300)"));
            assertThat(directPrimary.queryForObject(
                    "select count(*) from spring_commit_probe where id=300", Long.class)).isEqualTo(1);
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
                routed.update("insert into spring_commit_probe values(301)");
                throw new IllegalStateException("synthetic business failure");
            })).isInstanceOf(IllegalStateException.class);
            assertThat(directPrimary.queryForObject(
                    "select count(*) from spring_commit_probe where id=301", Long.class)).isZero();
        } finally {
            directPrimary.update("delete from spring_commit_probe where id in (300,301)");
        }
    }

    private AuditCatalogRepository repository(Session session) {
        var repositoryFactory = new JpaRepositoryFactory(session);
        repositoryFactory.setRepositoryBaseClass(ExplicitJpaRepository.class);
        return repositoryFactory.getRepository(AuditCatalogRepository.class);
    }

    private <T> T orm(Function<Session,T> action) {
        try (Session session = factory.openSession()) {
            Transaction tx = session.beginTransaction();
            try {
                T result = action.apply(session);
                tx.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                if (tx.isActive()) tx.rollback();
                throw failure;
            }
        }
    }

    private TransactionTemplate template(boolean readOnly, int propagation) {
        var result = new TransactionTemplate(manager);
        result.setReadOnly(readOnly);
        result.setPropagationBehavior(propagation);
        return result;
    }

    private String label() {
        return routed.queryForObject("select label from spring_route_value where id=1", String.class);
    }

    protected DriverManagerDataSource raw(String url) {
        return new DriverManagerDataSource(url, username(), password());
    }

    private HikariDataSource pool(String url, boolean autoCommit, boolean readOnly) {
        var cfg = new HikariConfig();
        cfg.setJdbcUrl(url);
        cfg.setUsername(username());
        cfg.setPassword(password());
        cfg.setAutoCommit(autoCommit);
        cfg.setReadOnly(readOnly);
        cfg.setTransactionIsolation("TRANSACTION_READ_COMMITTED");
        cfg.setMaximumPoolSize(2);
        cfg.setMinimumIdle(0);
        cfg.setConnectionTimeout(3000);
        return new HikariDataSource(cfg);
    }

    private static final class CountingDataSource extends DelegatingDataSource {
        private final AtomicInteger calls = new AtomicInteger();
        CountingDataSource(DataSource source) { super(source); }
        @Override public Connection getConnection() throws SQLException {
            calls.incrementAndGet();
            return super.getConnection();
        }
        @Override public Connection getConnection(String user, String password) throws SQLException {
            calls.incrementAndGet();
            return super.getConnection(user,password);
        }
        void reset() { calls.set(0); }
    }
}
