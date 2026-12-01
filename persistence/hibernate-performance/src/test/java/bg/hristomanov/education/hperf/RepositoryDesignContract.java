package bg.hristomanov.education.hperf;

import bg.hristomanov.education.repositorydesign.*;
import bg.hristomanov.education.springaudit.ExplicitJpaRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real container-created Spring Data repositories, not manual JpaRepositoryFactory. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
abstract class RepositoryDesignContract {
    private AnnotationConfigApplicationContext context;
    private DesignDocumentRepository documents;
    private DesignReceiptRepository receipts;
    private DocumentPublicationService service;
    private EntityManagerFactory factory;
    private TransactionTemplate tx;

    protected abstract String url();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll void initialize() {
        context=new AnnotationConfigApplicationContext();
        context.getBeanFactory().registerSingleton("dataSource",new DriverManagerDataSource(url(),username(),password()));
        context.register(Config.class);
        context.refresh();
        documents=context.getBean(DesignDocumentRepository.class);
        receipts=context.getBean(DesignReceiptRepository.class);
        service=context.getBean(DocumentPublicationService.class);
        factory=context.getBean(EntityManagerFactory.class);
        tx=new TransactionTemplate(context.getBean(JpaTransactionManager.class));
    }

    @AfterAll void close() {
        if(context!=null) context.close();
    }

    @BeforeEach void reset() {
        var em=SharedEntityManagerCreator.createSharedEntityManager(factory);
        tx.executeWithoutResult(status -> {
            em.createQuery("delete from DesignReceipt").executeUpdate();
            em.createQuery("delete from DesignDocument").executeUpdate();
            documents.persistNew(new DesignDocument(1,10,"OPEN","literal%_title","private-1"));
            documents.persistNew(new DesignDocument(2,10,"CLOSED","needle","private-2"));
            documents.persistNew(new DesignDocument(3,20,"CLOSED","needle","foreign"));
            documents.persistNew(new DesignDocument(4,10,"OPEN","literalXYtitle","private-4"));
            documents.persistNew(new DesignDocument(5,20,"OPEN","foreign-open","foreign"));
        });
    }

    @Test void narrowInterfaceUsesActualConfiguredBaseAndCommitsExplicitPersistOutsideService() {
        assertThat(AopUtils.isAopProxy(documents)).isTrue();
        assertThat(Arrays.stream(DesignDocumentRepository.class.getMethods()).map(m -> m.getName()))
                .doesNotContain("save","saveAll","findAll","deleteAll");
        var newDocument=new DesignDocument(6,10,"OPEN","new","body");
        assertThat(documents.persistNew(newDocument)).isSameAs(newDocument);
        assertThat(documents.findByIdAndTenantId(6L,10)).isPresent();
        assertThat(documents.findByIdAndTenantId(6L,20)).isEmpty();
    }

    @Test void discoveredFragmentReturnsBoundedKeysetDtoWithoutEntityHydration() {
        var stats=factory.unwrap(SessionFactory.class).getStatistics();
        long before=stats.getEntityLoadCount();
        assertThat(documents.nextOpenPage(10,0,1))
                .containsExactly(new DocumentRow(1L,"literal%_title"));
        assertThat(documents.nextOpenPage(10,1,1))
                .containsExactly(new DocumentRow(4L,"literalXYtitle"));
        assertThat(documents.nextOpenPage(10,4,1)).isEmpty();
        assertThat(documents.nextOpenPage(20,0,5))
                .containsExactly(new DocumentRow(5L,"foreign-open"));
        assertThat(stats.getEntityLoadCount()).isEqualTo(before);
        // The repository proxy translates the fragment validation exception.
        assertThatThrownBy(() -> documents.nextOpenPage(10,0,101))
                .isInstanceOf(InvalidDataAccessApiUsageException.class)
                .hasCauseInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid tenant, cursor or page limit");
    }

    @Test void derivedOrLeaksOtherTenantButExplicitGroupingRestoresAuthorizedScope() {
        // Negative fixture intentionally has a bad method; never expose it in a real service.
        assertThat(documents.findTop20ByTenantIdAndStatusOrTitleOrderByIdAsc(10,"OPEN","needle"))
                .extracting(DesignDocument::getId).containsExactly(1L,2L,3L,4L);
        assertThat(documents.findScoped(10,"OPEN","needle",PageRequest.of(0,20)))
                .extracting(DesignDocument::getId).containsExactly(1L,2L,4L);
    }

    @Test void containingEscapesLiteralWildcardsWhereLikeAcceptsAPattern() {
        assertThat(documents.findTop20ByTenantIdAndTitleContainingOrderByIdAsc(10,"%_"))
                .extracting(DesignDocument::getId).containsExactly(1L);
        assertThat(documents.findTop20ByTenantIdAndTitleLikeOrderByIdAsc(10,"%_%"))
                .extracting(DesignDocument::getId).containsExactly(1L,2L,4L);
    }

    @Test void serviceProxyCommitsDirtyCheckingAndSecondRepositoryInOneUnitOfWork() {
        assertThat(AopUtils.isAopProxy(service)).isTrue();
        service.publish(10,1,false);
        assertThat(documents.findById(1L).orElseThrow().getStatus()).isEqualTo("PUBLISHED");
        assertThat(receipts.findById(1L).orElseThrow().getTenantId()).isEqualTo(10L);
        assertThat(documents.findById(1L).orElseThrow().getVersion()).isPositive();
    }

    @Test void serviceFailureRollsBackBothRepositoriesEvenAfterExplicitFlush() {
        assertThatThrownBy(() -> service.publish(10,1,true))
                .isInstanceOf(IllegalStateException.class).hasMessage("Synthetic failure after flush");
        assertThat(documents.findById(1L).orElseThrow().getStatus()).isEqualTo("OPEN");
        assertThat(receipts.findById(1L)).isEmpty();
    }

    @Test void serviceUsesTenantScopedLookupAndRejectsCrossTenantWrite() {
        assertThatThrownBy(() -> service.publish(10,5,false))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Document unavailable");
        assertThat(documents.findById(5L).orElseThrow().getStatus()).isEqualTo("OPEN");
        assertThat(receipts.findById(5L)).isEmpty();
    }

    @Configuration(proxyBeanMethods=false)
    @EnableTransactionManagement
    @EnableJpaRepositories(basePackageClasses=DesignDocumentRepository.class,
            repositoryBaseClass=ExplicitJpaRepository.class)
    static class Config {
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) {
            var f=new LocalContainerEntityManagerFactoryBean();
            f.setDataSource(source);
            f.setPackagesToScan(DesignDocument.class.getPackageName());
            f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            f.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto","create-drop",
                    "hibernate.generate_statistics","true","hibernate.cache.use_second_level_cache","false"));
            return f;
        }
        @Bean JpaTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
        @Bean DocumentPublicationService publicationService(DesignDocumentRepository documents,DesignReceiptRepository receipts) {
            return new DocumentPublicationService(documents,receipts);
        }
    }
}
