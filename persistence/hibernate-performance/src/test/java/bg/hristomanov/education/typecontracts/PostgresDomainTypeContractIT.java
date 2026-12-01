package bg.hristomanov.education.typecontracts;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumeratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.cfg.Configuration;
import org.hibernate.type.SqlTypes;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PG17 contracts for built-in Hibernate types, not Hypersistence Utils or Oracle runtime. */
@Testcontainers
class PostgresDomainTypeContractIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static SessionFactory factory;
    private static final List<String> SQL = new CopyOnWriteArrayList<>();

    enum Decision {
        PENDING_REVIEW("P"), ACCEPTED("A"), REJECTED("R");

        @EnumeratedValue final String code;
        Decision(String code) { this.code = code; }
    }


    // Имената на DB enum labels са отделен schema contract от stable code A/P/R.
    enum Vm116ReviewStage { RECEIVED, VALIDATED, APPROVED }

    // Persisted logical identifiers, not Java class names or global default typing.
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({
            @JsonSubTypes.Type(value = ScoreRule.class, name = "score"),
            @JsonSubTypes.Type(value = ChannelRule.class, name = "channel")
    })
    public sealed interface Rule permits ScoreRule, ChannelRule {}
    public record ScoreRule(int minimum) implements Rule {}
    public record ChannelRule(String channel) implements Rule {}
    public record RuleSet(List<Rule> rules) {
        public RuleSet { rules = List.copyOf(rules); }
    }

    private static RuleSet rules() {
        return new RuleSet(List.of(new ScoreRule(7), new ChannelRule("WEB")));
    }

    @Entity(name = "TypeContractDocument")
    @Table(name = "vm116_type_contract")
    @DynamicUpdate
    public static class Document {
        @Id Long id;
        @Version long version;

        @Enumerated(EnumType.STRING)
        @Column(name = "decision_code", nullable = false, length = 1)
        Decision decision;

        @Enumerated(EnumType.STRING)
        @JdbcTypeCode(SqlTypes.NAMED_ENUM)
        @Column(name = "review_stage", nullable = false)
        Vm116ReviewStage stage;

        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "rule_set", nullable = false)
        RuleSet ruleSet;

        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "attributes", nullable = false)
        Map<String, String> attributes;

        @JdbcTypeCode(SqlTypes.JSON)
        @Column(name = "steps_json", nullable = false)
        List<String> steps;

        @JdbcTypeCode(SqlTypes.ARRAY)
        @Column(name = "labels", columnDefinition = "varchar(64)[]")
        List<String> labels;

        @JdbcTypeCode(SqlTypes.ARRAY)
        @Column(name = "readings", columnDefinition = "integer[]")
        Integer[] readings;

        protected Document() {}

        Document(long id) {
            this.id = id;
            decision = Decision.PENDING_REVIEW;
            stage = Vm116ReviewStage.RECEIVED;
            ruleSet = rules();
            attributes = new LinkedHashMap<>(Map.of("source", "O'Reilly", "risk", "low"));
            steps = new ArrayList<>(List.of("received", "validated"));
            labels = new ArrayList<>(List.of("red", "blue", "red"));
            readings = new Integer[]{4, 9};
        }
    }

    @BeforeAll static void setup() {
        var config = new Configuration().addAnnotatedClass(Document.class);
        config.setProperty("hibernate.connection.url", POSTGRES.getJdbcUrl());
        config.setProperty("hibernate.connection.username", POSTGRES.getUsername());
        config.setProperty("hibernate.connection.password", POSTGRES.getPassword());
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setProperty("hibernate.type.json_format_mapper", "jackson3");
        config.setStatementInspector(sql -> { SQL.add(sql); return sql; });
        factory = config.buildSessionFactory();
        tx(s -> {
            for (long id = 1; id <= 10; id++) s.persist(new Document(id));
        });
    }

    @AfterAll static void close() {
        if (factory != null) factory.close();
    }

    @Test void jsonCollectionsAndSqlArraysHaveDifferentPhysicalTypesAndRoundTrip() {
        tx(s -> {
            var d = s.find(Document.class, 1L);
            assertThat(d.attributes).containsEntry("source", "O'Reilly");
            assertThat(d.steps).containsExactly("received", "validated");
            assertThat(d.labels).containsExactly("red", "blue", "red");
            assertThat(d.readings).containsExactly(4, 9);
            s.doWork(c -> {
                try (var q = c.prepareStatement("""
                        SELECT cast(pg_typeof(attributes) as text),
                               cast(pg_typeof(steps_json) as text),
                               cast(pg_typeof(labels) as text),
                               cast(pg_typeof(readings) as text),
                               jsonb_typeof(attributes), jsonb_typeof(steps_json),
                               cardinality(labels), readings[2]
                        FROM vm116_type_contract WHERE id=1
                        """); var r = q.executeQuery()) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getString(1)).isEqualTo("jsonb");
                    assertThat(r.getString(2)).isEqualTo("jsonb");
                    assertThat(r.getString(3)).isEqualTo("character varying[]");
                    assertThat(r.getString(4)).isEqualTo("integer[]");
                    assertThat(r.getString(5)).isEqualTo("object");
                    assertThat(r.getString(6)).isEqualTo("array");
                    assertThat(r.getInt(7)).isEqualTo(3);
                    assertThat(r.getInt(8)).isEqualTo(9);
                }
            });
        });
    }

    @Test void mutableJsonChangesAreDirtyAndDoNotRewriteUnchangedArrays() {
        tx(s -> {
            var d = s.find(Document.class, 2L);
            SQL.clear();
            d.attributes.put("risk", "high");
            d.steps.add("approved");
            s.flush();
            assertThat(updates()).singleElement().satisfies(sql ->
                    assertThat(sql).contains("attributes", "steps_json", "version")
                            .doesNotContain("labels", "readings", "decision_code"));
        });
        tx(s -> {
            var d = s.find(Document.class, 2L);
            assertThat(d.attributes).containsEntry("risk", "high");
            assertThat(d.steps).containsExactly("received", "validated", "approved");
            assertThat(d.version).isEqualTo(1);
        });
    }

    @Test void equalReplacementDoesNotCreateAnUnnecessaryVersionedUpdate() {
        tx(s -> {
            var d = s.find(Document.class, 3L);
            SQL.clear();
            d.attributes = new LinkedHashMap<>(d.attributes);
            d.steps = new ArrayList<>(d.steps);
            s.flush();
            assertThat(updates()).isEmpty();
            assertThat(d.version).isZero();
        });
        tx(s -> assertThat(s.find(Document.class, 3L).version).isZero());
    }

    @Test void arraysPreserveOrderAndDuplicatesAndDistinguishEmptyFromNull() {
        tx(s -> {
            var d = s.find(Document.class, 4L);
            d.labels.set(1, "green");
            d.readings[0] = 12;
        });
        tx(s -> {
            var d = s.find(Document.class, 4L);
            assertThat(d.labels).containsExactly("red", "green", "red");
            assertThat(d.readings).containsExactly(12, 9);
            assertThat(s.createNativeQuery("""
                    select id from vm116_type_contract
                    where id=4 and :label = any(labels)
                    """, Long.class).setParameter("label", "green", String.class).getResultList())
                    .containsExactly(4L);
            d.labels = new ArrayList<>();
        });
        tx(s -> {
            var d = s.find(Document.class, 4L);
            assertThat(d.labels).isEmpty();
            assertThat(s.createNativeQuery("""
                    select cardinality(labels) from vm116_type_contract where id=4
                    """, Integer.class).getSingleResult()).isZero();
            d.labels = null;
        });
        tx(s -> {
            assertThat(s.find(Document.class, 4L).labels).isNull();
            assertThat(s.createNativeQuery("""
                    select count(*) from vm116_type_contract where id=4 and labels is null
                    """, Long.class).getSingleResult()).isEqualTo(1L);
        });
    }

    @Test void enumeratedValueUsesStableCodeForWritesReadsAndHqlParameters() {
        tx(s -> s.find(Document.class, 5L).decision = Decision.ACCEPTED);
        tx(s -> {
            assertThat(s.createNativeQuery("""
                    select decision_code from vm116_type_contract where id=5
                    """, String.class).getSingleResult()).isEqualTo("A");
            assertThat(s.createSelectionQuery("""
                    select d.id from TypeContractDocument d
                    where d.id=5 and d.decision=:decision
                    """, Long.class).setParameter("decision", Decision.ACCEPTED).getResultList())
                    .containsExactly(5L);
            assertThat(s.find(Document.class, 5L).decision).isEqualTo(Decision.ACCEPTED);
        });
    }

    @Test void jsonbContainmentRequiresSqlTypeNotJustJavaStringAndUsesBoundData() {
        // Explicit varchar makes the negative control independent of pgJDBC stringtype defaults.
        assertThatThrownBy(() -> tx(s -> s.createNativeQuery("""
                select id from vm116_type_contract
                where id=6 and attributes @> cast(:probe as varchar)
                """, Long.class).setParameter("probe", "{\"source\":\"O'Reilly\"}", String.class)
                .getResultList())).satisfies(e -> assertSqlState(e, "42883"));
        tx(s -> {
            var q = s.createNativeQuery("""
                    select id from vm116_type_contract
                    where id=6 and attributes @> cast(:probe as jsonb)
                    """, Long.class);
            assertThat(q.setParameter("probe", "{\"source\":\"O'Reilly\"}", String.class)
                    .getResultList()).containsExactly(6L);
            assertThat(q.setParameter("probe", "{\"source\":\"other\"}", String.class)
                    .getResultList()).isEmpty();
        });
    }

    @Test void invalidJsonIsRejectedAndTheFailedTransactionIsRolledBack() {
        assertThatThrownBy(() -> tx(s -> {
            s.find(Document.class, 7L).decision = Decision.REJECTED;
            s.flush();
            s.createNativeQuery("""
                    select id from vm116_type_contract
                    where id=7 and attributes @> cast(:probe as jsonb)
                    """, Long.class).setParameter("probe", "{broken", String.class).getResultList();
        })).satisfies(e -> assertSqlState(e, "22P02"));
        tx(s -> {
            var d = s.find(Document.class, 7L);
            assertThat(d.decision).isEqualTo(Decision.PENDING_REVIEW);
            assertThat(d.version).isZero();
        });
    }


    @Test void namedEnumIsARealSqlTypeAndTypedEnumArrayBindingUsesItsElementType() {
        tx(s -> s.find(Document.class, 8L).stage = Vm116ReviewStage.APPROVED);
        tx(s -> {
            Document document = s.find(Document.class, 8L);
            assertThat(document.stage).isEqualTo(Vm116ReviewStage.APPROVED);
            assertThat(s.createSelectionQuery("""
                    select d.id from TypeContractDocument d
                    where d.id=8 and d.stage=:stage
                    """, Long.class).setParameter("stage", Vm116ReviewStage.APPROVED).getResultList())
                    .containsExactly(8L);
            s.doWork(c -> {
                String enumType;
                try (PreparedStatement q = c.prepareStatement("""
                        select t.typname, t.typtype, cast(d.review_stage as text)
                        from vm116_type_contract d
                        join pg_type t on t.oid=pg_typeof(d.review_stage)
                        where d.id=8
                        """); ResultSet rs = q.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    enumType = rs.getString(1);
                    assertThat(rs.getString(2)).isEqualTo("e");
                    assertThat(rs.getString(3)).isEqualTo("APPROVED");
                }
                // JDBC array uses the actual SQL enum name, not varchar or Java class inference.
                Array stages = c.createArrayOf(enumType, new String[]{"RECEIVED", "APPROVED"});
                try {
                    try (PreparedStatement q = c.prepareStatement("""
                            select id from vm116_type_contract
                            where id=8 and review_stage = any(?)
                            """)) {
                        q.setArray(1, stages);
                        try (ResultSet rs = q.executeQuery()) {
                            assertThat(rs.next()).isTrue();
                            assertThat(rs.getLong(1)).isEqualTo(8L);
                            assertThat(rs.next()).isFalse();
                        }
                    }
                } finally {
                    stages.free();
                }
            });
        });
        assertThatThrownBy(() -> tx(s -> s.doWork(c -> {
            try (Statement stmt = c.createStatement()) {
                stmt.executeUpdate("update vm116_type_contract set review_stage='UNKNOWN' where id=8");
            }
        }))).satisfies(e -> assertSqlState(e, "22P02"));
        tx(s -> assertThat(s.find(Document.class, 8L).stage).isEqualTo(Vm116ReviewStage.APPROVED));
    }

    @Test void polymorphicJsonUsesStableAllowlistedNamesAndRejectsAnUnknownDiscriminator() {
        tx(s -> {
            Document document = s.find(Document.class, 9L);
            assertThat(document.ruleSet).isEqualTo(rules());
            s.doWork(c -> {
                try (PreparedStatement q = c.prepareStatement("""
                        select rule_set->'rules'->0->>'kind',
                               rule_set->'rules'->1->>'kind',
                               rule_set->'rules'->0->>'minimum'
                        from vm116_type_contract where id=9
                        """); ResultSet rs = q.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString(1)).isEqualTo("score");
                    assertThat(rs.getString(2)).isEqualTo("channel");
                    assertThat(rs.getString(3)).isEqualTo("7");
                }
            });
        });
        // Valid JSON can still violate the application schema. Use a disposable row.
        tx(s -> s.doWork(c -> {
            try (PreparedStatement q = c.prepareStatement("""
                    update vm116_type_contract set rule_set=cast(? as jsonb) where id=9
                    """)) {
                q.setString(1, "{\"rules\":[{\"kind\":\"not-registered\",\"minimum\":7}]}");
                assertThat(q.executeUpdate()).isEqualTo(1);
            }
        }));
        assertThatThrownBy(() -> tx(s -> s.find(Document.class, 9L)))
                .hasStackTraceContaining("not-registered");
        // Correct the document before subsequent reads, rather than silently accepting an unknown subtype.
        tx(s -> s.doWork(c -> {
            try (PreparedStatement q = c.prepareStatement("""
                    update vm116_type_contract set rule_set=cast(? as jsonb) where id=9
                    """)) {
                q.setString(1, "{\"rules\":[{\"kind\":\"score\",\"minimum\":7},{\"kind\":\"channel\",\"channel\":\"WEB\"}]}");
                assertThat(q.executeUpdate()).isEqualTo(1);
            }
        }));
        tx(s -> assertThat(s.find(Document.class, 9L).ruleSet).isEqualTo(rules()));
    }

    @Test void postgresArrayDimensionsNeedAnExplicitShapeConstraint() {
        // The declared [2][2] dimensions are documentation, not a PostgreSQL constraint.
        tx(s -> s.doWork(c -> {
            try (Statement stmt = c.createStatement()) {
                stmt.execute("create temp table vm116_grid (id integer primary key, grid integer[2][2]) on commit drop");
                stmt.executeUpdate("insert into vm116_grid values (1, array[1,2]), (2, array[[1,2],[3,4]])");
                try (ResultSet rs = stmt.executeQuery("""
                        select array_ndims(grid), cardinality(grid), grid[2][1]
                        from vm116_grid order by id
                        """)) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                    assertThat(rs.getInt(2)).isEqualTo(2);
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(2);
                    assertThat(rs.getInt(2)).isEqualTo(4);
                    assertThat(rs.getInt(3)).isEqualTo(3);
                }
            }
        }));
        assertThatThrownBy(() -> tx(s -> s.doWork(c -> {
            try (Statement stmt = c.createStatement()) {
                stmt.execute("select cast('{{1,2},{3}}' as integer[])");
            }
        }))).satisfies(e -> assertSqlState(e, "22P02"));
        // IS TRUE is important: CHECK alone also accepts SQL UNKNOWN (e.g. empty array).
        assertThatThrownBy(() -> tx(s -> s.doWork(c -> {
            try (Statement stmt = c.createStatement()) {
                stmt.execute("""
                        create temp table vm116_grid_checked (grid integer[] not null,
                          check ((array_ndims(grid)=2 and array_length(grid,1)=2
                              and array_length(grid,2)=2 and array_lower(grid,1)=1
                              and array_lower(grid,2)=1) is true)) on commit drop
                        """);
                stmt.executeUpdate("insert into vm116_grid_checked values (array[[1,2],[3,4]])");
                stmt.executeUpdate("insert into vm116_grid_checked values ('{}')");
            }
        }))).satisfies(e -> assertSqlState(e, "23514"));
    }

    private static void assertSqlState(Throwable error, String expected) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                assertThat(sql.getSQLState()).isEqualTo(expected);
                return;
            }
        }
        throw new AssertionError("Expected SQLException with SQLState " + expected, error);
    }

    private static List<String> updates() {
        return SQL.stream().map(sql -> sql.toLowerCase(Locale.ROOT).stripLeading())
                .filter(sql -> sql.startsWith("update vm116_type_contract ")).toList();
    }

    private static void tx(Consumer<Session> action) {
        try (var s = factory.openSession()) {
            var transaction = s.beginTransaction();
            try { action.accept(s); transaction.commit(); }
            finally { if (transaction.isActive()) transaction.rollback(); }
        }
    }
}
