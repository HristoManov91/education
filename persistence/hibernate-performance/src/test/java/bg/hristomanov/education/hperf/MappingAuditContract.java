package bg.hristomanov.education.hperf;

import bg.hristomanov.education.ormaudit.MappingExamples;
import bg.hristomanov.education.ormaudit.MappingExamples.*;
import org.hibernate.Session;
import org.hibernate.FlushMode;
import org.hibernate.query.QueryFlushMode;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.cfg.MappingSettings;
import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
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


    @Test
    void candidateKeyAssociationUsesUniqueBusinessCodeAndStableEquality() {
        RegistryItem item = new RegistryItem(701L, "REG-701", "original");
        RegistryItem equivalent = new RegistryItem(701L, "REG-701", "other description");
        HashSet<RegistryItem> items = new HashSet<>();
        items.add(item);
        assertThat(item).isEqualTo(equivalent);
        assertThat(items).contains(equivalent);
        assertThatThrownBy(() -> new RegistryItem(702L, "", "bad"))
                .isInstanceOf(IllegalArgumentException.class);
        tx(s -> {
            s.persist(item);
            s.persist(new RegistryReference(711L, item));
            return null;
        });
        tx(s -> {
            sql.clear();
            RegistryReference reference = s.createSelectionQuery("""
                    select r from AuditRegistryReference r join fetch r.item
                    where r.id = :id
                    """, RegistryReference.class).setParameter("id", 711L).getSingleResult();
            RegistryItem loaded = reference.getItem();
            assertThat(loaded.getId()).isEqualTo(701L);
            assertThat(loaded.getCode()).isEqualTo("REG-701");
            assertThat(loaded).isEqualTo(item);
            assertThat(sql).anyMatch(statement ->
                    statement.contains("join") && statement.contains("registry_code")
                            && statement.contains("business_code"));
            loaded.rename("updated");
            assertThat(items).contains(loaded);
            s.doWork(connection -> {
                try (PreparedStatement query = connection.prepareStatement("""
                        select registry_code from audit_registry_reference where id=711
                        """); ResultSet result = query.executeQuery()) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getString(1)).isEqualTo("REG-701");
                }
            });
            return null;
        });
        // Verify actual database constraints; ORM annotations are not sufficient evidence.
        for (String invalidSql : List.of(
                "insert into audit_registry_item(id,business_code,description) values (702,'REG-701','duplicate')",
                "insert into audit_registry_reference(id,registry_code) values (712,'MISSING')")) {
            assertThatThrownBy(() -> tx(s -> {
                s.doWork(connection -> {
                    try (Statement statement = connection.createStatement()) {
                        statement.executeUpdate(invalidSql);
                    }
                });
                return null;
            })).isInstanceOf(ConstraintViolationException.class);
        }
        tx(s -> {
            assertThat(s.find(RegistryItem.class, 701L).getDescription()).isEqualTo("updated");
            assertThat(number(s, "select count(*) from audit_registry_reference where id=712")).isZero();
            return null;
        });
    }

    @Test
    void joinFormulaSelectsLatestWithDeterministicTieBreakAndRespectsParent() {
        tx(s -> {
            CaseHeader first = new CaseHeader(801L);
            CaseHeader second = new CaseHeader(802L);
            s.persist(first);
            s.persist(second);
            s.persist(new CaseHeader(803L));
            s.persist(new CaseEvent(811L, first, 5));
            s.persist(new CaseEvent(812L, first, 5));
            s.persist(new CaseEvent(813L, first, 4));
            s.persist(new CaseEvent(821L, second, 99));
            return null;
        });
        tx(s -> {
            sql.clear();
            CaseHeader first = s.find(CaseHeader.class, 801L);
            assertThat(first.getLatestEvent().getId()).isEqualTo(812L);
            assertThat(s.find(CaseHeader.class, 802L).getLatestEvent().getId()).isEqualTo(821L);
            assertThat(s.find(CaseHeader.class, 803L).getLatestEvent()).isNull();
            assertThat(sql).anyMatch(statement ->
                    statement.contains("audit_case_event") && statement.contains("order by")
                            && statement.contains("event_seq") && statement.contains("event_key"));
            return null;
        });
    }

    @Test
    void derivedAssociationIsASnapshotUntilPersistenceContextReload() {
        tx(s -> {
            CaseHeader header = new CaseHeader(901L);
            s.persist(header);
            s.persist(new CaseEvent(911L, header, 1));
            return null;
        });
        tx(s -> {
            CaseHeader header = s.find(CaseHeader.class, 901L);
            assertThat(header.getLatestEvent().getId()).isEqualTo(911L);
            s.persist(new CaseEvent(912L, header, 2));
            s.flush();
            // The association was loaded earlier; a formula is not a live Java reference.
            assertThat(header.getLatestEvent().getId()).isEqualTo(911L);
            s.clear();
            assertThat(s.find(CaseHeader.class, 901L).getLatestEvent().getId()).isEqualTo(912L);
            return null;
        });
        Long latest = tx(s -> s.find(CaseHeader.class, 901L).getLatestEvent().getId());
        assertThat(latest).isEqualTo(912L);
    }


    @Test
    void sameTableReadEntityHasSeparateIdentityAndRequiresReloadAfterWrite() {
        tx(s -> {
            s.persist(new PriceLine(1001L, 2, new BigDecimal("3.00")));
            return null;
        });
        tx(s -> {
            sql.clear();
            PriceSummary summary = s.find(PriceSummary.class, 1001L);
            assertThat(summary.getQuantity()).isEqualTo(2);
            assertThat(sql).anySatisfy(statement -> assertThat(statement)
                    .contains("audit_price_line", "quantity")
                    .doesNotContain("unit_price", "db_state"));
            PriceLine writer = s.find(PriceLine.class, 1001L);
            assertThat((Object) summary).isNotSameAs(writer);
            assertThat(s.contains(summary)).isTrue();
            assertThat(s.contains(writer)).isTrue();

            writer.changeQuantity(5);
            s.flush();
            assertThat(number(s, "select quantity from audit_price_line where id=1001")).isEqualTo(5);
            // Same PK and same SQL row do not imply shared managed state across entity types.
            assertThat(summary.getQuantity()).isEqualTo(2);
            assertThat(s.find(PriceSummary.class, 1001L)).isSameAs(summary);
            s.clear();
            assertThat(s.find(PriceSummary.class, 1001L).getQuantity()).isEqualTo(5);
            return null;
        });
    }

    @Test
    void versionedCustomDeleteRejectsStaleRemovalAndStaleWriter() {
        tx(s -> {
            s.persist(new VersionedRetirement(1101L, "original"));
            s.persist(new VersionedRetirement(1102L, "original"));
            return null;
        });
        // Race A: a newer committed write wins against removal of an older version.
        try (Session stale = factory.openSession()) {
            Transaction transaction = stale.beginTransaction();
            try {
                VersionedRetirement older = stale.find(VersionedRetirement.class, 1101L);
                assertThat(older.getVersion()).isZero();
                tx(s -> {
                    s.find(VersionedRetirement.class, 1101L).rename("winner");
                    return null;
                });
                stale.remove(older);
                assertThatThrownBy(stale::flush).isInstanceOf(OptimisticLockException.class);
            } finally {
                if (transaction.isActive()) transaction.rollback();
            }
        }
        tx(s -> {
            VersionedRetirement current = s.find(VersionedRetirement.class, 1101L);
            assertThat(current.getTitle()).isEqualTo("winner");
            assertThat(current.getVersion()).isEqualTo(1);
            assertThat(number(s, "select deleted_flag from audit_versioned_retirement where id=1101"))
                    .isZero();
            return null;
        });

        // Race B: committed logical deletion invalidates a previously loaded writer.
        try (Session stale = factory.openSession()) {
            Transaction transaction = stale.beginTransaction();
            try {
                VersionedRetirement older = stale.find(VersionedRetirement.class, 1102L);
                assertThat(older.getVersion()).isZero();
                tx(s -> {
                    VersionedRetirement current = s.find(VersionedRetirement.class, 1102L);
                    sql.clear();
                    s.remove(current);
                    s.flush();
                    String deleteUpdate = updateFor("audit_versioned_retirement");
                    assertThat(deleteUpdate).contains("deleted_flag=1", "version_no=version_no+1",
                            "where id=?", "version_no=?");
                    return null;
                });
                older.rename("stale writer");
                assertThatThrownBy(stale::flush).isInstanceOf(OptimisticLockException.class);
            } finally {
                if (transaction.isActive()) transaction.rollback();
            }
        }
        tx(s -> {
            assertThat(s.find(VersionedRetirement.class, 1102L)).isNull();
            assertThat(s.createSelectionQuery("from AuditVersionedRetirement a where a.id=1102",
                    VersionedRetirement.class).getResultList()).isEmpty();
            assertThat(number(s, "select deleted_flag from audit_versioned_retirement where id=1102"))
                    .isEqualTo(1);
            assertThat(number(s, "select version_no from audit_versioned_retirement where id=1102"))
                    .isEqualTo(1);
            assertThat(number(s, "select count(*) from audit_versioned_retirement where id=1102 and title='original'"))
                    .isEqualTo(1);
            return null;
        });
    }

    @Test
    void snakeCaseStrategyTransformsLogicalNamesButPreservesQuotedIdentifier() {
        // Use a separate factory so naming rules never change the other existing mappings.
        Configuration configuration = new Configuration().addAnnotatedClass(NamingProbe.class);
        configuration.setProperty("hibernate.connection.url", jdbcUrl());
        configuration.setProperty("hibernate.connection.username", username());
        configuration.setProperty("hibernate.connection.password", password());
        configuration.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        configuration.setProperty("hibernate.physical_naming_strategy",
                PhysicalNamingStrategySnakeCaseImpl.class.getName());
        try (SessionFactory namingFactory = configuration.buildSessionFactory();
             Session session = namingFactory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                session.persist(new NamingProbe(1L, "display", "legacy", "quoted"));
                session.flush();
                session.doWork(connection -> {
                    try (PreparedStatement query = connection.prepareStatement("""
                            select display_name, legacy_code, "ExactCode"
                            from audit_naming_probe where id=1
                            """); ResultSet result = query.executeQuery()) {
                        assertThat(result.next()).isTrue();
                        assertThat(result.getString(1)).isEqualTo("display");
                        assertThat(result.getString(2)).isEqualTo("legacy");
                        assertThat(result.getString(3)).isEqualTo("quoted");
                    }
                });
                transaction.commit();
            } finally {
                if (transaction.isActive()) transaction.rollback();
            }
        }
    }


    @Test
    void pooledLoReservesDisjointBlocksAcrossFactoriesAndExternalSequenceWriter() {
        // Each SessionFactory holds its own optimizer state. The DB owns the allocation boundary.
        try (SessionFactory first = pooledFactory("create-drop");
             SessionFactory second = pooledFactory("validate")) {
            Long a = tx(first, s -> {
                PooledEntry entry = new PooledEntry("first");
                s.persist(entry);
                return entry.getId();
            });
            assertThat(a).isEqualTo(1L);

            // A direct JDBC writer consumes its own sequence value, not a value inside an ORM block.
            Long external = tx(second, s -> s.doReturningWork(connection -> {
                String next = jdbcUrl().startsWith("jdbc:postgresql:")
                        ? "select nextval('audit_pooled_seq')"
                        : "select next value for audit_pooled_seq";
                long id;
                try (PreparedStatement query = connection.prepareStatement(next);
                     ResultSet rows = query.executeQuery()) {
                    assertThat(rows.next()).isTrue();
                    id = rows.getLong(1);
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "insert into audit_pooled_entry(id,label) values (?,?)")) {
                    insert.setLong(1, id);
                    insert.setString(2, "external");
                    assertThat(insert.executeUpdate()).isEqualTo(1);
                }
                return id;
            }));
            assertThat(external).isEqualTo(6L);

            Long b = tx(second, s -> {
                PooledEntry entry = new PooledEntry("second");
                s.persist(entry);
                return entry.getId();
            });
            assertThat(b).isEqualTo(11L);

            List<Long> rest = tx(first, s -> {
                List<Long> ids = new ArrayList<>();
                for (int i = 0; i < 5; i++) {
                    PooledEntry entry = new PooledEntry("first again");
                    s.persist(entry);
                    ids.add(entry.getId());
                }
                return ids;
            });
            assertThat(rest).containsExactly(2L, 3L, 4L, 5L, 16L);
            List<Long> persisted = tx(second, s -> s.createSelectionQuery(
                    "select e.id from AuditPooledEntry e order by e.id", Long.class).getResultList());
            assertThat(persisted).containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 11L, 16L);
        }
    }

    private SessionFactory pooledFactory(String schemaAction) {
        Configuration configuration = new Configuration().addAnnotatedClass(PooledEntry.class);
        configuration.setProperty("hibernate.connection.url", jdbcUrl());
        configuration.setProperty("hibernate.connection.username", username());
        configuration.setProperty("hibernate.connection.password", password());
        configuration.setProperty("hibernate.hbm2ddl.auto", schemaAction);
        configuration.setProperty(MappingSettings.PREFERRED_POOLED_OPTIMIZER, "pooled-lo");
        return configuration.buildSessionFactory();
    }

    @Test
    void typedIdGeneratorAssignsReferenceBeforeInsertAndRetainsItOnUpdate() {
        String id = tx(s -> {
            ExternalReference first = new ExternalReference("original");
            ExternalReference second = new ExternalReference("second");
            assertThat(first.getId()).isNull();
            s.persist(first);
            s.persist(second);
            String generated = first.getId();
            assertThat(generated).startsWith("REF-");
            assertThat(java.util.UUID.fromString(generated.substring(4)).version()).isEqualTo(4);
            assertThat(second.getId()).isNotEqualTo(generated);
            // JDBC count cannot trigger ORM auto-flush; identifier exists before row insertion.
            assertThat(number(s, "select count(*) from audit_external_reference")).isZero();
            s.flush();
            assertThat(number(s, "select count(*) from audit_external_reference")).isEqualTo(2);
            return generated;
        });
        tx(s -> {
            ExternalReference loaded = s.find(ExternalReference.class, id);
            loaded.rename("updated");
            s.flush();
            assertThat(loaded.getId()).isEqualTo(id);
            return null;
        });
        String updatedTitle = tx(s -> s.find(ExternalReference.class, id).getTitle());
        assertThat(updatedTitle).isEqualTo("updated");
    }

    @Test
    void polymorphicEmbeddableHasDiscriminatorAndOwnerLifecycle() {
        tx(s -> {
            s.persist(new DeliveryPlan(1201L, new EmailDestination("main", "test@example.invalid")));
            s.persist(new DeliveryPlan(1202L, new SmsDestination("backup", "00001")));
            return null;
        });
        tx(s -> {
            DeliveryPlan email = s.find(DeliveryPlan.class, 1201L);
            DeliveryPlan sms = s.find(DeliveryPlan.class, 1202L);
            assertThat(email.getDestination()).isInstanceOfSatisfying(EmailDestination.class, value -> {
                assertThat(value.getLabel()).isEqualTo("main");
                assertThat(value.getEmail()).isEqualTo("test@example.invalid");
            });
            assertThat(sms.getDestination()).isInstanceOfSatisfying(SmsDestination.class, value -> {
                assertThat(value.getLabel()).isEqualTo("backup");
                assertThat(value.getPhone()).isEqualTo("00001");
            });
            assertThat(number(s, "select count(*) from audit_delivery_plan where id=1201 "
                    + "and delivery_kind='EMAIL' and delivery_email is not null and delivery_phone is null"))
                    .isEqualTo(1);
            email.changeDestination(new SmsDestination("new", "00002"));
            s.flush();
            s.clear();
            assertThat(s.find(DeliveryPlan.class, 1201L).getDestination())
                    .isInstanceOfSatisfying(SmsDestination.class, value ->
                            assertThat(value.getPhone()).isEqualTo("00002"));
            assertThat(number(s, "select count(*) from audit_delivery_plan where id=1201 "
                    + "and delivery_kind='SMS' and delivery_email is null and delivery_phone='00002'"))
                    .isEqualTo(1);
            s.remove(s.find(DeliveryPlan.class, 1201L));
            return null;
        });
        tx(s -> {
            assertThat(s.find(DeliveryPlan.class, 1201L)).isNull();
            assertThat(s.find(DeliveryPlan.class, 1202L)).isNotNull();
            return null;
        });
    }


    @Test
    void singleTablePolymorphismUsesStoredDiscriminatorButBusinessOrderIsExplicit() {
        tx(s -> {
            s.persist(new EmailNotification(1301L, "email", "test@example.invalid"));
            s.persist(new SmsNotification(1303L, "sms B", "00002"));
            s.persist(new SmsNotification(1302L, "sms A", "00001"));
            return null;
        });
        tx(s -> {
            sql.clear();
            // Priority is not the numeric discriminator order; ID is a deterministic tie-breaker.
            List<Notification> ordered = s.createSelectionQuery("""
                    select n from AuditNotification n
                    where n.id between 1301 and 1303
                    order by case when type(n) = AuditSmsNotification then 0 else 1 end, n.id
                    """, Notification.class).getResultList();
            assertThat(ordered).extracting(Notification::getId)
                    .containsExactly(1302L, 1303L, 1301L);
            assertThat(ordered.get(0)).isInstanceOfSatisfying(SmsNotification.class,
                    n -> assertThat(n.getNumber()).isEqualTo("00001"));
            assertThat(ordered.get(2)).isInstanceOfSatisfying(EmailNotification.class,
                    n -> assertThat(n.getAddress()).isEqualTo("test@example.invalid"));
            assertThat(sql).anySatisfy(statement -> assertThat(statement)
                    .contains("audit_notification", "notification_kind", "order by", "case"));
            List<Long> emailIds = s.createSelectionQuery("""
                    select n.id from AuditNotification n
                    where n.id between 1301 and 1303 and type(n) = AuditEmailNotification
                    """, Long.class).getResultList();
            assertThat(emailIds).containsExactly(1301L);
            assertThat(number(s, "select count(*) from audit_notification where id=1301 "
                    + "and notification_kind=10 and email_address is not null and phone_number is null"))
                    .isEqualTo(1);
            assertThat(number(s, "select count(*) from audit_notification where id in (1302,1303) "
                    + "and notification_kind=20 and email_address is null and phone_number is not null"))
                    .isEqualTo(2);
            return null;
        });
    }


    @Test
    void criteriaTypeAndExplicitTreatFilterSubtypeWithTypedMetamodelAndFunction() {
        tx(s -> {
            s.persist(new EmailNotification(1701L, "email A", "ALPHA@example.invalid"));
            s.persist(new SmsNotification(1702L, "sms", "00001"));
            s.persist(new EmailNotification(1703L, "email B", "beta@example.invalid"));
            return null;
        });
        tx(s -> {
            var cb = s.getCriteriaBuilder();
            var idAttribute = factory.getMetamodel().entity(Notification.class)
                    .getSingularAttribute("id", Long.class);
            var query = cb.createQuery(Long.class);
            var root = query.from(Notification.class);
            var id = root.get(idAttribute);
            query.select(id).where(cb.between(id, 1701L, 1703L),
                    cb.equal(root.type(), EmailNotification.class)).orderBy(cb.asc(id));
            assertThat(s.createQuery(query).getResultList()).containsExactly(1701L, 1703L);

            // Hibernate 7.0 requires explicit treat for subtype-only Criteria paths.
            var filtered = cb.createQuery(Long.class);
            var n = filtered.from(Notification.class);
            var email = cb.treat(n, EmailNotification.class);
            var address = factory.getMetamodel().entity(EmailNotification.class)
                    .getSingularAttribute("address", String.class);
            var value = cb.parameter(String.class, "address");
            filtered.select(n.get(idAttribute)).where(
                    cb.between(n.get(idAttribute), 1701L, 1703L),
                    cb.equal(n.type(), EmailNotification.class),
                    cb.equal(cb.function("lower", String.class, email.get(address)), value));
            var selection = s.createQuery(filtered);
            sql.clear();
            assertThat(selection.setParameter(value, "alpha@example.invalid").getResultList())
                    .containsExactly(1701L);
            assertThat(selection.setParameter(value, "beta@example.invalid").getResultList())
                    .containsExactly(1703L);
            assertThat(selection.setParameter(value, "missing@example.invalid").getResultList()).isEmpty();
            var queries = sql.stream().filter(q -> q.startsWith("select")).toList();
            assertThat(queries).hasSize(3).allSatisfy(q -> assertThat(q)
                    .contains("audit_notification", "notification_kind", "lower(", "?")
                    .doesNotContain("alpha@example.invalid", "beta@example.invalid", "missing@example.invalid"));
            assertThat(queries.stream().distinct().count()).isEqualTo(1);
            return null;
        });
    }

    @Test
    void actionQueueCanInsertBeforeDeleteAndExplicitFlushChangesBoundary() {
        tx(s -> {
            s.persist(new RegistryItem(1401L, "REPLACE-1401", "original"));
            return null;
        });
        // No dependent FK rows in this fixture; the only conflict is immediate UNIQUE.
        assertThatThrownBy(() -> tx(s -> {
            RegistryItem old = s.find(RegistryItem.class, 1401L);
            sql.clear();
            s.remove(old);
            s.persist(new RegistryItem(1402L, "REPLACE-1401", "replacement"));
            s.flush();
            return null;
        })).isInstanceOf(ConstraintViolationException.class);
        assertThat(sql).anyMatch(statement -> statement.startsWith("insert into audit_registry_item"));
        assertThat(sql).noneMatch(statement -> statement.startsWith("delete from audit_registry_item"));
        tx(s -> {
            assertThat(s.find(RegistryItem.class, 1401L)).isNotNull();
            assertThat(s.find(RegistryItem.class, 1402L)).isNull();
            return null;
        });

        // Preferred when the business identity is unchanged: modify the existing managed row.
        tx(s -> {
            RegistryItem existing = s.find(RegistryItem.class, 1401L);
            sql.clear();
            existing.rename("same identity");
            s.flush();
            assertThat(sql).anyMatch(statement -> statement.startsWith("update audit_registry_item"));
            assertThat(sql).noneMatch(statement -> statement.startsWith("insert ")
                    || statement.startsWith("delete "));
            return null;
        });

        // If a genuinely new identity is required, use a deliberate intermediate flush.
        tx(s -> {
            RegistryItem old = s.find(RegistryItem.class, 1401L);
            sql.clear();
            s.remove(old);
            s.flush();
            s.persist(new RegistryItem(1402L, "REPLACE-1401", "new identity"));
            s.flush();
            List<String> writes = sql.stream()
                    .filter(statement -> statement.startsWith("insert into audit_registry_item")
                            || statement.startsWith("delete from audit_registry_item")).toList();
            assertThat(writes).hasSize(2);
            assertThat(writes.get(0)).startsWith("delete from audit_registry_item");
            assertThat(writes.get(1)).startsWith("insert into audit_registry_item");
            return null;
        });
        tx(s -> {
            assertThat(s.find(RegistryItem.class, 1401L)).isNull();
            assertThat(s.find(RegistryItem.class, 1402L).getCode()).isEqualTo("REPLACE-1401");
            return null;
        });
    }

    @Test
    void queryFlushOverrideIsLocalAndSynchronizedNativeQuerySeesPendingInsert() {
        tx(s -> {
            s.setHibernateFlushMode(FlushMode.AUTO);
            s.persist(new RegistryItem(1501L, "FLUSH-1501", "pending"));
            assertThat(number(s, "select count(*) from audit_registry_item where id=1501")).isZero();
            // The same native SQL is made aware of its affected query space.
            String count = "select count(*) from audit_registry_item where id=1501";
            Long before = s.createNativeQuery(count, Long.class)
                    .addSynchronizedEntityClass(RegistryItem.class)
                    .setQueryFlushMode(QueryFlushMode.NO_FLUSH).getSingleResult();
            assertThat(before).isZero();
            assertThat(s.getHibernateFlushMode()).isEqualTo(FlushMode.AUTO);
            sql.clear();
            Long after = s.createNativeQuery(count, Long.class)
                    .addSynchronizedEntityClass(RegistryItem.class)
                    .getSingleResult();
            assertThat(after).isEqualTo(1L);
            assertThat(sql).anyMatch(statement -> statement.startsWith("insert into audit_registry_item"));

            // A query-level FLUSH overrides COMMIT for that query, not for the session.
            s.setHibernateFlushMode(FlushMode.COMMIT);
            s.persist(new RegistryItem(1502L, "FLUSH-1502", "pending"));
            Long delayed = s.createNativeQuery(
                    "select count(*) from audit_registry_item where id=1502", Long.class)
                    .addSynchronizedEntityClass(RegistryItem.class).getSingleResult();
            assertThat(delayed).isZero();
            Long forced = s.createNativeQuery(
                    "select count(*) from audit_registry_item where id=1502", Long.class)
                    .addSynchronizedEntityClass(RegistryItem.class)
                    .setQueryFlushMode(QueryFlushMode.FLUSH).getSingleResult();
            assertThat(forced).isEqualTo(1L);
            assertThat(s.getHibernateFlushMode()).isEqualTo(FlushMode.COMMIT);
            return null;
        });
        tx(s -> {
            assertThat(number(s, "select count(*) from audit_registry_item where id in (1501,1502)"))
                    .isEqualTo(2L);
            return null;
        });
    }

    private String updateFor(String table) {
        return sql.stream().filter(s -> s.startsWith("update ") && s.contains(table))
                .findFirst().orElseThrow(() -> new AssertionError("Missing update for " + table + ": " + sql));
    }

    private <T> T tx(Function<Session, T> action) {
        return tx(factory, action);
    }

    private static <T> T tx(SessionFactory owner, Function<Session, T> action) {
        try (Session s = owner.openSession()) {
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
