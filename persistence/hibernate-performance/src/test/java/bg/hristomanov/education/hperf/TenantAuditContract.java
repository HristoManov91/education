package bg.hristomanov.education.hperf;

import bg.hristomanov.education.tenantaudit.TenantDocuments.SharedDocument;
import bg.hristomanov.education.tenantaudit.TenantSessions;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.List;
import java.util.Set;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ORM discriminator contract only; database-enforced policy has separate PG tests. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class TenantAuditContract {
    protected SessionFactory factory;
    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();
    private static final Set<String> BOTH = Set.of("alpha","beta");

    @BeforeAll void initialize() {
        var config = new Configuration().addAnnotatedClass(SharedDocument.class);
        config.setProperty("hibernate.connection.url", jdbcUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setProperty("hibernate.cache.use_query_cache", "false");
        factory = config.buildSessionFactory();
        tx("alpha", s -> { s.persist(new SharedDocument(101,"common","alpha private")); return null; });
        tx("beta", s -> { s.persist(new SharedDocument(201,"common","beta private")); return null; });
    }

    @AfterAll void close() { if (factory != null) factory.close(); }

    @Test void discriminatorAssignedOnPersistAndQueryAndFindStayTenantScoped() {
        tx("alpha", s -> {
            var a = s.find(SharedDocument.class,101L);
            assertThat(a.getTenantId()).isEqualTo("alpha");
            assertThat(a.getTitle()).isEqualTo("alpha private");
            assertThat(s.find(SharedDocument.class,201L)).isNull();
            assertThat(s.createQuery("select d.id from SharedTenantDocument d where d.businessKey=:key",
                    Long.class).setParameter("key","common").getResultList()).containsExactly(101L);
            return null;
        });
        tx("beta", s -> {
            assertThat(s.find(SharedDocument.class,101L)).isNull();
            assertThat(s.find(SharedDocument.class,201L).getTenantId()).isEqualTo("beta");
            assertThat(s.createQuery("select d.id from SharedTenantDocument d where d.businessKey=:key",
                    Long.class).setParameter("key","common").getResultList()).containsExactly(201L);
            return null;
        });
    }

    @Test void tenantAuthorizationFailsClosedBeforeSessionCreation() {
        assertThatThrownBy(() -> TenantSessions.open(factory,Set.of("alpha"),"beta"))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> TenantSessions.open(factory,BOTH,null))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> TenantSessions.open(factory,BOTH,""))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> TenantSessions.open(factory,BOTH,"unknown"))
                .isInstanceOf(SecurityException.class);
        try (Session session = TenantSessions.open(factory,Set.of("alpha"),"alpha")) {
            assertThat(session.getTenantIdentifier()).isEqualTo("alpha");
        }
    }

    @Test void nativeSqlIsNotAutomaticallyFilteredAndExplicitBindingRestoresScope() {
        tx("alpha", s -> {
            // Deliberately unsafe negative control on the two synthetic fixture rows.
            List<String> visible = s.createNativeQuery("""
                    select tenant_id from vm32_shared_document
                    where business_key='common' order by tenant_id
                    """, String.class).getResultList();
            assertThat(visible).containsExactly("alpha","beta");
            List<String> scoped = s.createNativeQuery("""
                    select tenant_id from vm32_shared_document
                    where business_key=:key and tenant_id=:tenant
                    """, String.class)
                    .setParameter("key","common")
                    .setParameter("tenant",s.getTenantIdentifier()).getResultList();
            assertThat(scoped).containsExactly("alpha");
            return null;
        });
    }

    @Test void businessKeyUniqueWithinTenantButNotGlobally() {
        tx("alpha", s -> { s.persist(new SharedDocument(301,"same-key","a")); return null; });
        tx("beta", s -> { s.persist(new SharedDocument(302,"same-key","b")); return null; });
        assertThatThrownBy(() -> tx("alpha", s -> {
            s.persist(new SharedDocument(303,"same-key","duplicate"));
            s.flush();
            return null;
        })).isInstanceOf(ConstraintViolationException.class);
        Long alphaCount = tx("alpha", s -> s.createQuery("""
                select count(d) from SharedTenantDocument d where d.businessKey='same-key'
                """, Long.class).getSingleResult());
        Long betaCount = tx("beta", s -> s.createQuery("""
                select count(d) from SharedTenantDocument d where d.businessKey='same-key'
                """, Long.class).getSingleResult());
        assertThat(alphaCount).isEqualTo(1);
        assertThat(betaCount).isEqualTo(1);
    }

    @Test void scopedEntityUpdatesAndDeletesDoNotChangeOtherTenant() {
        tx("alpha", s -> { s.persist(new SharedDocument(401,"write-key","before alpha")); return null; });
        tx("beta", s -> { s.persist(new SharedDocument(402,"write-key","before beta")); return null; });
        tx("alpha", s -> {
            assertThat(s.find(SharedDocument.class,402L)).isNull();
            var own = s.find(SharedDocument.class,401L);
            own.rename("after alpha");
            s.flush();
            assertThat(own.getVersion()).isEqualTo(1);
            return null;
        });
        tx("alpha", s -> { s.remove(s.find(SharedDocument.class,401L)); return null; });
        tx("beta", s -> {
            var other = s.find(SharedDocument.class,402L);
            assertThat(other.getTitle()).isEqualTo("before beta");
            assertThat(other.getVersion()).isZero();
            return null;
        });
        tx("alpha", s -> { assertThat(s.find(SharedDocument.class,401L)).isNull(); return null; });
    }

    private <T> T tx(String tenant, Function<Session,T> action) {
        try (Session session = TenantSessions.open(factory,BOTH,tenant)) {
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
}
