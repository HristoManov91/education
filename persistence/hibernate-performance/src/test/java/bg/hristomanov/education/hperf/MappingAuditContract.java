package bg.hristomanov.education.hperf;

import bg.hristomanov.education.ormaudit.MappingExamples;
import bg.hristomanov.education.ormaudit.MappingExamples.*;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Same contracts on H2 and real PostgreSQL, separate from the application's
 * entity scan and Spring contexts. Assertions concern state, constraints and
 * actual SQL shape, never elapsed-time estimates or Oracle behavior.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class MappingAuditContract {
    private final List<String> sql = new ArrayList<>();
    private SessionFactory factory;

    protected abstract String jdbcUrl();
    protected abstract String username();
    protected abstract String password();

    @BeforeAll
    void createFactory() {
        var config = new Configuration();
        for (Class<?> entity : MappingExamples.entityClasses()) config.addAnnotatedClass(entity);
        config.setProperty("hibernate.connection.url", jdbcUrl());
        config.setProperty("hibernate.connection.username", username());
        config.setProperty("hibernate.connection.password", password());
        config.setProperty("hibernate.connection.pool_size", "4");
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setProperty("hibernate.cache.use_query_cache", "false");
        config.setProperty("hibernate.jdbc.batch_size", "0");
        config.getProperties().put("hibernate.session_factory.statement_inspector",
                (StatementInspector) statement -> {
                    sql.add(statement.toLowerCase(Locale.ROOT));
                    return statement;
                });
        factory = config.buildSessionFactory();
    }

    @AfterAll
    void closeFactory() {
        if (factory != null) factory.close();
    }

    @Test
    void generatedIdDoesNotBreakHashCollectionAndDetachedEquality() {
        var first = new Ticket("first");
        var second = new Ticket("second");
        var set = new HashSet<Ticket>();
        set.add(first);
        set.add(second);
        assertThat(first).isNotEqualTo(second);
        assertThat(set).hasSize(2);
        int originalHash = first.hashCode();
        tx(s -> {
            s.persist(first);
            s.persist(second);
            return null;
        });
        assertThat(first.getId()).isNotNull();
        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(first.hashCode()).isEqualTo(originalHash);
        assertThat(set).contains(first, second);
        tx(s -> {
            Ticket reference = s.getReference(Ticket.class, first.getId());
            // Proxy is used inside its owning session: no detached lazy-init promise.
            assertThat(first.equals(reference)).isTrue();
            assertThat(reference.equals(first)).isTrue();
            assertThat(reference.hashCode()).isEqualTo(originalHash);
            assertThat(set.contains(reference)).isTrue();
            return null;
        });
        Ticket loaded = tx(s -> s.find(Ticket.class, first.getId()));
        assertThat(loaded).isNotSameAs(first).isEqualTo(first);
    }

    @Test
    void mapsIdSharesPrimaryKeyAndForeignKeyAndAllowsAbsentOptionalChild() {
        tx(s -> {
            var account = new Account(101, "account");
            s.persist(account);
            s.persist(new Account(102, "without settings"));
            var settings = new AccountSettings(account, "bg");
            s.persist(settings);
            s.flush();
            assertThat(settings.getId()).isEqualTo(account.getId());
            return null;
        });
        tx(s -> {
            var settings = s.find(AccountSettings.class, 101L);
            assertThat(settings.getAccount().getId()).isEqualTo(101L);
            assertThat(settings.getLanguage()).isEqualTo("bg");
            assertThat(s.find(AccountSettings.class, 102L)).isNull();
            assertThat(number(s, "select count(*) from audit_account_settings where account_id=101"))
                    .isEqualTo(1);
            return null;
        });
        // A second child for the same parent is a DB integrity violation.
        assertThatThrownBy(() -> tx(s -> {
            s.persist(new AccountSettings(s.getReference(Account.class, 101L), "en"));
            s.flush();
            return null;
        })).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void associationEntityHasStableCompositeKeyPayloadAndUniquePair() {
        var key = new MembershipKey(201L, 202L);
        tx(s -> {
            var team = new Team(201);
            var member = new Member(202);
            s.persist(team);
            s.persist(member);
            s.persist(new Membership(team, member, "viewer"));
            return null;
        });
        tx(s -> {
            var link = s.find(Membership.class, key);
            assertThat(link.getRole()).isEqualTo("viewer");
            link.changeRole("editor");
            return null;
        });
        assertThat(this.<String>tx(s -> s.find(Membership.class, key).getRole())).isEqualTo("editor");
        assertThatThrownBy(() -> tx(s -> {
            s.persist(new Membership(s.getReference(Team.class, 201L),
                    s.getReference(Member.class, 202L), "other"));
            s.flush();
            return null;
        })).isInstanceOf(ConstraintViolationException.class);
        assertThat(this.<Long>tx(s -> number(s, "select count(*) from audit_membership "
                + "where team_id=201 and member_id=202"))).isEqualTo(1);
        tx(s -> {
            s.remove(s.find(Membership.class, key));
            return null;
        });
        tx(s -> {
            assertThat(s.find(Membership.class, key)).isNull();
            assertThat(s.find(Team.class, 201L)).isNotNull();
            assertThat(s.find(Member.class, 202L)).isNotNull();
            return null;
        });
    }

    @Test
    void dynamicUpdateOmitsUnchangedPayloadButRetainsVersionPredicate() {
        String payload = "metadata-" + "x".repeat(1500);
        tx(s -> {
            s.persist(new StaticProfile(301, "old", payload));
            s.persist(new DynamicProfile(301, "old", payload));
            return null;
        });
        tx(s -> {
            var ordinary = s.find(StaticProfile.class, 301L);
            var dynamic = s.find(DynamicProfile.class, 301L);
            sql.clear();
            ordinary.rename("renamed");
            dynamic.rename("renamed");
            s.flush();
            String staticUpdate = updateFor("audit_static_profile");
            String dynamicUpdate = updateFor("audit_dynamic_profile");
            assertThat(staticUpdate).contains("large_payload", "title", "version");
            assertThat(dynamicUpdate).contains("title", "version").doesNotContain("large_payload");
            assertThat(dynamicUpdate.substring(dynamicUpdate.indexOf("where")))
                    .contains("version");
            assertThat(ordinary.getVersion()).isEqualTo(1);
            assertThat(dynamic.getVersion()).isEqualTo(1);
            return null;
        });
        tx(s -> {
            var ordinary = s.find(StaticProfile.class, 301L);
            var dynamic = s.find(DynamicProfile.class, 301L);
            assertThat(ordinary.getPayload()).isEqualTo(payload);
            assertThat(dynamic.getPayload()).isEqualTo(payload);
            assertThat(dynamic.getTitle()).isEqualTo("renamed");
            return null;
        });
    }

    @Test
    void dynamicUpdateDoesNotReplaceOptimisticLocking() {
        tx(s -> { s.persist(new DynamicProfile(302, "original", "payload")); return null; });
        try (Session stale = factory.openSession()) {
            Transaction transaction = stale.beginTransaction();
            try {
                DynamicProfile previouslyRead = stale.find(DynamicProfile.class, 302L);
                tx(s -> { s.find(DynamicProfile.class, 302L).rename("winner"); return null; });
                previouslyRead.rename("stale writer");
                assertThatThrownBy(stale::flush).isInstanceOf(OptimisticLockException.class);
            } finally {
                if (transaction.isActive()) transaction.rollback();
            }
        }
        assertThat(this.<String>tx(s -> s.find(DynamicProfile.class, 302L).getTitle())).isEqualTo("winner");
    }

    @Test
    void softDeleteHidesEntityButRetainsPhysicalRowAndUniqueKey() {
        tx(s -> { s.persist(new RetiredAsset(401, "ASSET-401")); return null; });
        tx(s -> {
            assertThat(number(s, "select deleted_flag from audit_retired_asset where id=401")).isZero();
            sql.clear();
            s.remove(s.find(RetiredAsset.class, 401L));
            s.flush();
            assertThat(updateFor("audit_retired_asset")).contains("deleted_flag");
            assertThat(sql).noneMatch(statement -> statement.startsWith("delete"));
            return null;
        });
        tx(s -> {
            assertThat(s.find(RetiredAsset.class, 401L)).isNull();
            assertThat(s.createQuery("from AuditRetiredAsset", RetiredAsset.class).getResultList())
                    .isEmpty();
            assertThat(number(s, "select count(*) from audit_retired_asset where id=401")).isEqualTo(1);
            assertThat(number(s, "select deleted_flag from audit_retired_asset where id=401")).isEqualTo(1);
            return null;
        });
        assertThatThrownBy(() -> tx(s -> {
            s.persist(new RetiredAsset(402, "ASSET-401"));
            s.flush();
            return null;
        })).isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void databaseGeneratedDefaultIsReadBackAndFormulaIsCalculatedOnLoad() {
        tx(s -> {
            var line = new PriceLine(501, 2, new BigDecimal("3.00"));
            s.persist(line);
            s.flush();
            assertThat(line.getDbState()).isEqualTo("NEW");
            return null;
        });
        tx(s -> {
            var line = s.find(PriceLine.class, 501L);
            assertThat(line.getTotal()).isEqualByComparingTo("6.00");
            line.changeQuantity(4);
            s.flush();
            s.refresh(line);
            assertThat(line.getTotal()).isEqualByComparingTo("12.00");
            assertThat(line.getDbState()).isEqualTo("NEW");
            return null;
        });
    }

    @Test
    void synchronizedSubselectAutoFlushesButImmutableIsNotJavaImmutability() {
        tx(s -> { s.persist(new PriceLine(502, 2, new BigDecimal("5.00"))); return null; });
        tx(s -> {
            var line = s.find(PriceLine.class, 502L);
            line.changeQuantity(3);
            // No explicit flush: @Synchronize registers the base-table query space.
            LineView view = s.createQuery("from AuditLineView v where v.id = :id", LineView.class)
                    .setParameter("id", 502L).getSingleResult();
            assertThat(view.getTotal()).isEqualByComparingTo("15.00");
            sql.clear();
            view.changeInMemoryTotal(new BigDecimal("999.00"));
            s.flush();
            assertThat(sql).noneMatch(statement -> statement.startsWith("update"));
            assertThat(view.getTotal()).isEqualByComparingTo("999.00");
            return null;
        });
        assertThat(this.<BigDecimal>tx(s -> s.find(LineView.class, 502L).getTotal()))
                .isEqualByComparingTo("15.00");
    }

    private String updateFor(String table) {
        return sql.stream().filter(s -> s.startsWith("update ") && s.contains(table))
                .findFirst().orElseThrow(() -> new AssertionError("Missing update for " + table + ": " + sql));
    }

    private <T> T tx(Function<Session, T> action) {
        try (Session s = factory.openSession()) {
            Transaction transaction = s.beginTransaction();
            try {
                T result = action.apply(s);
                transaction.commit();
                return result;
            } catch (RuntimeException | Error failure) {
                if (transaction.isActive()) transaction.rollback();
                throw failure;
            }
        }
    }

    private static long number(Session s, String query) {
        return s.doReturningWork(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(query);
                 var result = ps.executeQuery()) {
                if (!result.next()) throw new AssertionError("No row: " + query);
                return result.getLong(1);
            }
        });
    }
}
