package bg.hristomanov.education.hperf;

import bg.hristomanov.education.jsonlab.JsonRiskDocument;
import bg.hristomanov.education.jsonlab.JsonRiskDocument.Measurement;
import bg.hristomanov.education.jsonlab.JsonRiskDocument.RiskMetadata;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real Hibernate/PG17 typed JSON and generated SQL. Not Oracle runtime evidence. */
@Testcontainers
class PostgresJsonMappingIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static SessionFactory factory;
    private static final List<String> SQL = new CopyOnWriteArrayList<>();

    private static RiskMetadata metadata(int risk) {
        return new RiskMetadata(2, "WEB", risk, List.of(new Measurement("A", 2), new Measurement("B", 3)));
    }

    @BeforeAll static void setup() {
        var config = new Configuration().addAnnotatedClass(JsonRiskDocument.class);
        config.setProperty("hibernate.connection.url", POSTGRES.getJdbcUrl());
        config.setProperty("hibernate.connection.username", POSTGRES.getUsername());
        config.setProperty("hibernate.connection.password", POSTGRES.getPassword());
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setStatementInspector(sql -> { SQL.add(sql); return sql; });
        factory = config.buildSessionFactory();
        tx(s -> {
            for (long id : List.of(1L, 2L, 3L)) s.persist(new JsonRiskDocument(id, "initial", metadata(7)));
        });
    }

    @AfterAll static void close() {
        if (factory != null) factory.close();
    }

    @Test void recordWithNestedListRoundTripsAsJsonbAndHasDefensiveValueSemantics() {
        var mutable = new ArrayList<>(List.of(new Measurement("A", 2)));
        var defensive = new RiskMetadata(2, "WEB", 7, mutable);
        mutable.add(new Measurement("B", 3));
        assertThat(defensive.items()).containsExactly(new Measurement("A", 2));
        assertThatThrownBy(() -> defensive.items().add(new Measurement("C", 1)))
                .isInstanceOf(UnsupportedOperationException.class);
        tx(s -> {
            var doc = s.find(JsonRiskDocument.class, 1L);
            assertThat(doc.payload()).isEqualTo(metadata(7));
            assertThat(doc.version()).isZero();
            s.doWork(c -> {
                try (var q = c.prepareStatement("""
                        SELECT pg_typeof(payload)::text,
                               payload->>'channel',payload->'items'->1->>'code',
                               jsonb_typeof(payload->'risk')
                        FROM vm116_json_orm WHERE id=1
                        """); var r = q.executeQuery()) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getString(1)).isEqualTo("jsonb");
                    assertThat(r.getString(2)).isEqualTo("WEB");
                    assertThat(r.getString(3)).isEqualTo("B");
                    assertThat(r.getString(4)).isEqualTo("number");
                }
            });
        });
    }

    @Test void dynamicUpdateOmitsUnchangedJsonButIncludesReplacedPayloadAndVersion() {
        tx(s -> {
            var doc = s.find(JsonRiskDocument.class, 2L);
            SQL.clear();
            doc.rename("renamed");
            s.flush();
            assertThat(updates()).singleElement().satisfies(sql ->
                    assertThat(sql).contains("title", "version").doesNotContain("payload"));
        });
        tx(s -> {
            var doc = s.find(JsonRiskDocument.class, 2L);
            assertThat(doc.title()).isEqualTo("renamed");
            assertThat(doc.version()).isEqualTo(1);
            assertThat(doc.payload()).isEqualTo(metadata(7));
            SQL.clear();
            doc.replacePayload(doc.payload().withRisk(9));
            s.flush();
            assertThat(updates()).singleElement().satisfies(sql ->
                    assertThat(sql).contains("payload", "version").doesNotContain("title"));
        });
        tx(s -> {
            var doc = s.find(JsonRiskDocument.class, 2L);
            assertThat(doc.payload()).isEqualTo(metadata(9));
            assertThat(doc.title()).isEqualTo("renamed");
            assertThat(doc.version()).isEqualTo(2);
        });
    }

    @Test void nativeJsonPatchKeepsManagedStateStaleUntilRefreshAndRollbackRestoresBothValueAndVersion() {
        try(var s = factory.openSession()) {
            var transaction = s.beginTransaction();
            try {
                var doc = s.find(JsonRiskDocument.class, 3L);
                s.flush();
                s.doWork(c -> {
                    try (var q = c.prepareStatement("""
                            UPDATE vm116_json_orm SET payload=jsonb_set(payload,'{risk}','12'::jsonb),
                              version=version+1 WHERE id=? AND version=?
                            """)) {
                        q.setLong(1,3);q.setLong(2,doc.version());
                        assertThat(q.executeUpdate()).isEqualTo(1);
                    }
                });
                assertThat(doc.payload()).isEqualTo(metadata(7));
                assertThat(doc.version()).isZero();
                s.refresh(doc);
                assertThat(doc.payload()).isEqualTo(metadata(12));
                assertThat(doc.version()).isEqualTo(1);
            } finally { transaction.rollback(); }
        }
        tx(s -> {
            var doc = s.find(JsonRiskDocument.class, 3L);
            assertThat(doc.payload()).isEqualTo(metadata(7));
            assertThat(doc.version()).isZero();
        });
    }

    private static List<String> updates() {
        return SQL.stream().map(sql -> sql.toLowerCase(Locale.ROOT).stripLeading())
                .filter(sql -> sql.startsWith("update vm116_json_orm ")).toList();
    }

    private static void tx(Consumer<Session> action) {
        try(var s=factory.openSession()) {
            var transaction=s.beginTransaction();
            try { action.accept(s); transaction.commit(); }
            finally { if(transaction.isActive())transaction.rollback(); }
        }
    }
}
