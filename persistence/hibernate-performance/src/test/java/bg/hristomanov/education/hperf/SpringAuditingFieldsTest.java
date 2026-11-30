package bg.hristomanov.education.hperf;

import bg.hristomanov.education.auditlab.AuditScope;
import bg.hristomanov.education.springauditfields.SpringStampedTask;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class SpringAuditingFieldsTest {
    @Test void actualSpringJpaAuditingListenerUsesConfiguredActorAndDateProvider() {
        try(var context=new AnnotationConfigApplicationContext(Config.class)) {
            var factory=context.getBean(EntityManagerFactory.class);
            var tx=new TransactionTemplate(context.getBean(JpaTransactionManager.class));
            var em=SharedEntityManagerCreator.createSharedEntityManager(factory);
            run(tx,em,AuditLifecycleContract.ALICE,e -> e.persist(new SpringStampedTask(1,"initial")));
            run(tx,em,AuditLifecycleContract.BOB,e -> e.find(SpringStampedTask.class,1L).rename("edited"));
            run(tx,em,AuditLifecycleContract.CAROL,e -> {
                var n=e.find(SpringStampedTask.class,1L);
                assertThat(n.getTitle()).isEqualTo("edited");
                assertThat(n.getCreatedBy()).isEqualTo("alice");
                assertThat(n.getCreatedAt()).isEqualTo(AuditLifecycleContract.ALICE.time());
                assertThat(n.getModifiedBy()).isEqualTo("bob");
                assertThat(n.getModifiedAt()).isEqualTo(AuditLifecycleContract.BOB.time());
            });
        }
    }

    private static void run(TransactionTemplate tx,EntityManager em,AuditScope.Stamp stamp,Consumer<EntityManager> work) {
        AuditScope.callAs(stamp,() -> {
            tx.executeWithoutResult(status -> work.accept(em));
            return null;
        });
    }

    @Configuration(proxyBeanMethods=false)
    @EnableJpaAuditing(auditorAwareRef="auditor",dateTimeProviderRef="auditTime",modifyOnCreate=true)
    static class Config {
        @Bean AuditorAware<String> auditor() {
            return () -> Optional.of(AuditScope.require().actor());
        }
        @Bean DateTimeProvider auditTime() {
            return () -> Optional.of(AuditScope.require().time());
        }
        @Bean DataSource dataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:spring_stamp_fields;DB_CLOSE_DELAY=-1","sa","");
        }
        @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) {
            var factory=new LocalContainerEntityManagerFactoryBean();
            factory.setDataSource(source);
            factory.setPackagesToScan(SpringStampedTask.class.getPackageName());
            factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
            factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto","create-drop","hibernate.jdbc.time_zone","UTC"));
            return factory;
        }
        @Bean JpaTransactionManager transactionManager(EntityManagerFactory factory) {
            return new JpaTransactionManager(factory);
        }
    }
}
