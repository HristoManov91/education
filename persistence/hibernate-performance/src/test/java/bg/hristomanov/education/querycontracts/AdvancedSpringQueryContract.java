package bg.hristomanov.education.querycontracts;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.resource.jdbc.spi.StatementInspector;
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
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real Spring Data 4.1 repository/projection/stream contracts, not a cursor throughput benchmark. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
abstract class AdvancedSpringQueryContract {
    private static final Sort BY_ID=Sort.by("id");
    private AnnotationConfigApplicationContext context;
    private HikariDataSource pool;
    private EntryRepository repository;
    private EntryService service;
    private EntityManagerFactory factory;
    private TransactionTemplate tx;
    private final List<String> sql=new ArrayList<>();

    protected abstract String url();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        var config=new HikariConfig();
        config.setJdbcUrl(url());config.setUsername(username());config.setPassword(password());
        config.setMaximumPoolSize(2);config.setMinimumIdle(0);config.setConnectionTimeout(5000);
        pool=new HikariDataSource(config);
        context=new AnnotationConfigApplicationContext();
        context.getBeanFactory().registerSingleton("dataSource",pool);
        context.getBeanFactory().registerSingleton("inspector",(StatementInspector) statement -> {
            sql.add(statement.toLowerCase(Locale.ROOT));
            return statement;
        });
        context.register(Config.class);
        context.refresh();
        repository=context.getBean(EntryRepository.class);
        service=context.getBean(EntryService.class);
        factory=context.getBean(EntityManagerFactory.class);
        tx=new TransactionTemplate(context.getBean(JpaTransactionManager.class));
    }

    @AfterAll void close() {
        try { if(context!=null) context.close(); }
        finally { if(pool!=null) pool.close(); }
    }

    @BeforeEach void seed() {
        var em=SharedEntityManagerCreator.createSharedEntityManager(factory);
        tx.executeWithoutResult(status -> {
            em.createQuery("delete from QueryEntry").executeUpdate();
            em.persist(new QueryEntry(1L,10L,"OPEN","needle",0,"private-1"));
            em.persist(new QueryEntry(2L,10L,"CLOSED","needle",5,"private-2"));
            em.persist(new QueryEntry(3L,10L,"OPEN","other",7,"private-3"));
            em.persist(new QueryEntry(4L,20L,"CLOSED","needle",0,"foreign-4"));
            em.persist(new QueryEntry(5L,20L,"OPEN","other",0,"foreign-5"));
            em.persist(new QueryEntry(6L,10L,"CLOSED","other",0,"private-6"));
        });
        sql.clear();
    }

    @Test void specificationsKeepMandatoryScopeOutsideOrAndOptionalPredicates() {
        assertThat(repository.findAll(EntrySearch.search(10,"OPEN","needle"),BY_ID))
                .extracting(QueryEntry::getId).containsExactly(1L,2L,3L);
        assertThat(repository.findAll(EntrySearch.search(10,null,null),BY_ID))
                .extracting(QueryEntry::getId).containsExactly(1L,2L,3L,6L);
        assertThat(repository.findAll(EntrySearch.search(10,"MISSING",null),BY_ID)).isEmpty();
        assertThatThrownBy(() -> EntrySearch.search(0,null,null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void specificationFluentSliceProjectsOnlyRequestedFieldsAndAvoidsCount() {
        long before=loads();
        var slice=repository.findBy(EntrySearch.search(10,"OPEN","needle"),
                q -> q.as(EntryView.class).slice(PageRequest.of(0,2,BY_ID)));
        assertThat(slice.getContent()).extracting(EntryView::getId).containsExactly(1L,2L);
        assertThat(slice.hasNext()).isTrue();
        assertThat(loads()).isEqualTo(before);
        assertThat(selects()).hasSize(1).allMatch(q -> !q.contains("count(") && !q.contains("large_payload"));
    }

    @Test void queryByExamplePrimitiveDefaultNarrowsResultsUnlessExplicitlyIgnored() {
        var probe=QueryEntry.probe(10,"needle");
        assertThat(repository.findAll(Example.of(probe),BY_ID))
                .extracting(QueryEntry::getId).containsExactly(1L);
        var example=Example.of(probe,ExampleMatcher.matchingAll().withIgnorePaths("priority"));
        var result=repository.findBy(example,q -> q.as(EntryView.class).page(PageRequest.of(0,10,BY_ID)));
        assertThat(result.getContent()).extracting(EntryView::getId).containsExactly(1L,2L);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test void matchingAnyCannotExpressMandatoryTenantAndOptionalDisjunction() {
        var example=Example.of(QueryEntry.probe(10,"needle"),
                ExampleMatcher.matchingAny().withIgnorePaths("priority"));
        // Intentional negative fixture: tenant OR title, including foreign tenant 20 / id 4.
        assertThat(repository.findAll(example,BY_ID)).extracting(QueryEntry::getId)
                .containsExactly(1L,2L,3L,4L,6L);
        assertThat(repository.findAll(EntrySearch.search(10,"OPEN","needle"),BY_ID))
                .extracting(QueryEntry::getId).containsExactly(1L,2L,3L);
    }

    @Test void interfaceRecordAndConstructorProjectionsDoNotLoadTheEntityOrPayload() {
        long before=loads();
        var page=PageRequest.of(0,2);
        var views=repository.findByTenantIdOrderByIdAsc(10L,EntryView.class,page);
        assertThat(views).extracting(EntryView::getId).containsExactly(1L,2L);
        assertThat(views).extracting(EntryView::getTitle).containsExactly("needle","needle");
        var expected=List.of(new EntryRow(1L,"needle"),new EntryRow(2L,"needle"));
        assertThat(repository.findByTenantIdOrderByIdAsc(10L,EntryRow.class,page)).isEqualTo(expected);
        assertThat(repository.rows(10L,page)).isEqualTo(expected);
        assertThat(loads()).isEqualTo(before);
        assertThat(selects()).hasSize(3).allMatch(q -> !q.contains("large_payload"));
    }

    @Test void streamRepositoryRequiresSurroundingTransaction() {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        assertThatThrownBy(() -> {
            try(var stream=repository.streamRows(10L)) {
                stream.findFirst();
            }
        }).isInstanceOf(InvalidDataAccessApiUsageException.class);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void serviceConsumesPrefixInsideReadOnlyTransactionAndReleasesPoolConnection() {
        long before=loads();
        var ids=new ArrayList<Long>();
        service.consumePrefix(10,2,row -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isTrue();
            assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isEqualTo(1);
            ids.add(row.id());
        });
        assertThat(ids).containsExactly(1L,2L);
        assertThat(loads()).isEqualTo(before);
        assertThat(selects()).hasSize(1).allMatch(q -> !q.contains("large_payload"));
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void consumerFailureStillClosesStreamAndEndsTransaction() {
        assertThatThrownBy(() -> service.consumePrefix(10,10,row -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            throw new IllegalStateException("Synthetic sink failure");
        })).isInstanceOf(IllegalStateException.class).hasMessage("Synthetic sink failure");
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
        var ids=new ArrayList<Long>();
        service.consumePrefix(10,10,row -> ids.add(row.id()));
        assertThat(ids).containsExactly(1L,2L,3L,6L);
        assertThat(pool.getHikariPoolMXBean().getActiveConnections()).isZero();
    }

    @Test void writeCommandRetainsUnprojectedStateAndRejectsStaleVersionAndForeignTenant() {
        var read=repository.rows(10L,PageRequest.of(0,1)).getFirst();
        assertThat(read).isEqualTo(new EntryRow(1L,"needle"));
        service.rename(10,new EntryService.RenameCommand(read.id(),0L,"renamed"));
        var updated=repository.findById(1L).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("renamed");
        assertThat(updated.getPayload()).isEqualTo("private-1");
        assertThat(updated.getPriority()).isZero();
        assertThat(updated.getVersion()).isEqualTo(1L);
        assertThatThrownBy(() -> service.rename(10,new EntryService.RenameCommand(1L,0,"stale")))
                .isInstanceOf(IllegalStateException.class).hasMessage("Stale command version");
        assertThatThrownBy(() -> service.rename(10,new EntryService.RenameCommand(4L,0,"foreign")))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Entry unavailable");
        assertThat(repository.findById(1L).orElseThrow().getTitle()).isEqualTo("renamed");
        assertThat(repository.findById(4L).orElseThrow().getTitle()).isEqualTo("needle");
    }

    private long loads() { return factory.unwrap(SessionFactory.class).getStatistics().getEntityLoadCount(); }
    private List<String> selects() { return sql.stream().filter(q -> q.stripLeading().startsWith("select")).toList(); }

    @Configuration(proxyBeanMethods=false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses=EntryRepository.class)
    static class Config {
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source,StatementInspector inspector) {
            var f=new LocalContainerEntityManagerFactoryBean();
            f.setDataSource(source);
            f.setPackagesToScan(QueryEntry.class.getPackageName());
            f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            f.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto","create-drop",
                    "hibernate.generate_statistics","true","hibernate.cache.use_second_level_cache","false",
                    "hibernate.session_factory.statement_inspector",inspector));
            return f;
        }
        @Bean JpaTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
        @Bean EntryService entryService(EntryRepository repository) { return new EntryService(repository); }
    }
}
