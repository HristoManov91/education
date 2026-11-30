package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PostgreSQL 17 only; Oracle equivalents are manual. */
@Testcontainers
class PostgresJsonRelationalIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @BeforeAll static void seed() throws SQLException {
        try(var c=open();var s=c.createStatement()) {
            s.execute("CREATE TABLE vm116_json_doc(id int PRIMARY KEY,payload jsonb)");
            s.execute("""
                INSERT INTO vm116_json_doc VALUES
                (1,'{"flag":null,"label":"","risk":7,"items":[{"code":"A","qty":2},{"code":"B","qty":3}]}'),
                (2,'{"risk":9,"items":[]}'),
                (3,NULL),
                (4,'{"risk":{"invalid":true}}')
                """);
            s.execute("CREATE TABLE vm116_json_weak(id int PRIMARY KEY,payload jsonb NOT NULL CHECK(jsonb_typeof(payload->'risk')='number'))");
            s.execute("""
                CREATE TABLE vm116_json_required(id int PRIMARY KEY,payload jsonb NOT NULL,
                CHECK ((jsonb_typeof(payload)='object' AND
                  CASE WHEN jsonb_typeof(payload->'risk')='number'
                    THEN (payload->>'risk')::numeric BETWEEN 0 AND 100
                    ELSE false END) IS TRUE))
                """);
            s.execute("CREATE TABLE vm116_json_ops(id int PRIMARY KEY,payload jsonb NOT NULL)");
            s.execute("""
                INSERT INTO vm116_json_ops
                SELECT g,jsonb_build_object('channel',CASE WHEN g%100=0 THEN 'MOBILE' ELSE 'WEB' END)
                    || CASE WHEN g%100=0 THEN '{"rare":true}'::jsonb ELSE '{}'::jsonb END
                FROM generate_series(1,2000) g
                """);
            s.execute("CREATE INDEX vm116_json_ops_gin ON vm116_json_ops USING gin(payload jsonb_ops)");
            s.execute("CREATE INDEX vm116_json_channel_ix ON vm116_json_ops((payload->>'channel'))");
            s.execute("CREATE TABLE vm116_json_path AS SELECT * FROM vm116_json_ops");
            s.execute("CREATE INDEX vm116_json_path_gin ON vm116_json_path USING gin(payload jsonb_path_ops)");
            s.execute("ANALYZE vm116_json_ops");s.execute("ANALYZE vm116_json_path");
            s.execute("CREATE TABLE vm116_json_evolution(id int PRIMARY KEY,payload jsonb NOT NULL)");
            s.execute("""
                INSERT INTO vm116_json_evolution VALUES
                (1,'{"schemaVersion":1,"source":"WEB","extension":{"x":5}}'),
                (2,'{"schemaVersion":2,"channel":"MOBILE","extension":{"x":6}}'),
                (3,'{"schemaVersion":99,"future":true}')
                """);
            s.execute("CREATE TABLE vm116_json_patch(id int PRIMARY KEY,version bigint NOT NULL,payload jsonb NOT NULL)");
            s.execute("""
                INSERT INTO vm116_json_patch VALUES
                (1,0,'{"a":1,"b":1}'),(2,0,'{"a":1,"b":1}'),(3,0,'{"a":1,"b":1}')
                """);
        }
    }

    @Test void jsonPreservesInputTextButJsonbNormalizesAndDuplicateValidationPrecedesConversion() throws SQLException {
        String input="{ \"x\": 1, \"x\": 2 }";
        try(var c=open();var q=c.prepareStatement("""
                SELECT CAST(? AS json)::text, CAST(? AS jsonb)->>'x',
                       CAST(? AS text) IS JSON OBJECT WITH UNIQUE KEYS,
                       CAST(? AS jsonb) = '{"x":2}'::jsonb
                """)) {
            for(int i=1;i<=4;i++)q.setString(i,input);
            try(var r=q.executeQuery()) {
                assertThat(r.next()).isTrue();
                assertThat(r.getString(1)).isEqualTo(input);
                assertThat(r.getString(2)).isEqualTo("2");
                assertThat(r.getBoolean(3)).isFalse();
                assertThat(r.getBoolean(4)).isTrue();
            }
            assertThatThrownBy(() -> scalar(c,"SELECT CAST(? AS jsonb)::text","{invalid"))
                    .isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("22P02"));
        }
    }

    @Test void missingJsonNullSqlNullAndEmptyStringHaveSeparateContracts() throws SQLException {
        try(var c=open();var s=c.createStatement();var r=s.executeQuery("""
                SELECT id,payload IS NULL,payload->'flag' IS NULL,
                       jsonb_typeof(payload->'flag'),JSON_EXISTS(payload,'$.flag'),
                       payload->>'label',JSON_VALUE(payload,'$.flag')
                FROM vm116_json_doc WHERE id<=3 ORDER BY id
                """)) {
            assertThat(r.next()).isTrue();assertThat(r.getInt(1)).isEqualTo(1);
            assertThat(r.getBoolean(2)).isFalse();assertThat(r.getBoolean(3)).isFalse();
            assertThat(r.getString(4)).isEqualTo("null");assertThat(r.getBoolean(5)).isTrue();
            assertThat(r.getString(6)).isEmpty();assertThat(r.getString(7)).isNull();
            assertThat(r.next()).isTrue();assertThat(r.getInt(1)).isEqualTo(2);
            assertThat(r.getBoolean(2)).isFalse();assertThat(r.getBoolean(3)).isTrue();
            assertThat(r.getString(4)).isNull();assertThat(r.getBoolean(5)).isFalse();
            assertThat(r.getString(7)).isNull();
            assertThat(r.next()).isTrue();assertThat(r.getInt(1)).isEqualTo(3);
            assertThat(r.getBoolean(2)).isTrue();assertThat(r.getBoolean(3)).isTrue();
            assertThat(r.getString(7)).isNull();assertThat(r.next()).isFalse();
        }
    }

    @Test void scalarAndFragmentQueriesUseExplicitEmptyAndErrorPolicies() throws SQLException {
        try(var c=open()) {
            assertThat(number(c,"SELECT JSON_VALUE(payload,'$.risk' RETURNING integer ERROR ON ERROR) FROM vm116_json_doc WHERE id=1")).isEqualTo(7);
            assertThat(number(c,"SELECT JSON_VALUE(payload,'$.missing' RETURNING integer DEFAULT 42 ON EMPTY ERROR ON ERROR) FROM vm116_json_doc WHERE id=1")).isEqualTo(42);
            assertThat(scalar(c,"SELECT JSON_VALUE(payload,'$.risk' RETURNING integer NULL ON ERROR)::text FROM vm116_json_doc WHERE id=4")).isNull();
            assertThatThrownBy(() -> scalar(c,"SELECT JSON_VALUE(payload,'$.risk' RETURNING integer ERROR ON ERROR)::text FROM vm116_json_doc WHERE id=4"))
                    .isInstanceOf(SQLException.class);
            assertThat(number(c,"SELECT jsonb_array_length(JSON_QUERY(payload,'$.items' RETURNING jsonb)) FROM vm116_json_doc WHERE id=1")).isEqualTo(2);
            assertThat(scalar(c,"SELECT JSON_QUERY(payload,'$.flag' RETURNING jsonb)::text FROM vm116_json_doc WHERE id=1")).isEqualTo("null");
        }
    }

    @Test void jsonTableAndLateralExpansionReturnSameRowsAndLeftJoinPreservesEmptyParent() throws SQLException {
        try(var c=open()) {
            var jsonTable=rows(c,"""
                    SELECT d.id||':'||j.ord||':'||j.code||':'||j.qty
                    FROM vm116_json_doc d CROSS JOIN JSON_TABLE(d.payload,'$.items[*]'
                      COLUMNS(ord FOR ORDINALITY,code varchar(20) PATH '$.code',qty integer PATH '$.qty')) j
                    WHERE d.id=1 ORDER BY j.ord
                    """);
            var lateral=rows(c,"""
                    SELECT d.id||':'||j.ord||':'||(j.item->>'code')||':'||(j.item->>'qty')
                    FROM vm116_json_doc d CROSS JOIN LATERAL jsonb_array_elements(d.payload->'items')
                    WITH ORDINALITY AS j(item,ord) WHERE d.id=1 ORDER BY j.ord
                    """);
            assertThat(jsonTable).containsExactly("1:1:A:2","1:2:B:3");
            assertThat(lateral).isEqualTo(jsonTable);
            assertThat(rows(c,"""
                    SELECT d.id||':'||count(j.ord)
                    FROM vm116_json_doc d LEFT JOIN JSON_TABLE(d.payload,'$.items[*]'
                      COLUMNS(ord FOR ORDINALITY)) j ON true
                    WHERE d.id IN(1,2) GROUP BY d.id ORDER BY d.id
                    """)).containsExactly("1:2","2:0");
        }
    }

    @Test void expressionAndGinOperatorClassesAreEligibleForMatchingPredicates() throws SQLException {
        try(var c=open()) {
            c.setAutoCommit(false);
            try(var s=c.createStatement()) {
                s.execute("SET LOCAL enable_seqscan=off"); // controlled eligibility, not normal plan choice
                String exists="SELECT id FROM vm116_json_ops WHERE payload ? 'rare'";
                String channel="SELECT id FROM vm116_json_ops WHERE payload->>'channel'='MOBILE'";
                String contains="SELECT id FROM vm116_json_path WHERE payload @> '{\"rare\":true}'::jsonb";
                // Fixed SQL through Statement, so '?' is the PG operator, not a JDBC parameter.
                for(String query:List.of(exists,channel,contains)) {
                    try(var r=s.executeQuery("SELECT count(*) FROM ("+query+") q")) {
                        assertThat(r.next()).isTrue();assertThat(r.getInt(1)).isEqualTo(20);
                    }
                }
                assertThat(plan(s,exists)).contains("vm116_json_ops_gin");
                assertThat(plan(s,channel)).contains("vm116_json_channel_ix");
                assertThat(plan(s,contains)).contains("vm116_json_path_gin");
            } finally { c.rollback(); }
        }
    }

    @Test void syntacticValidityAndUnknownCheckAreNotBusinessValidationAndBackfillIsIdempotent() throws SQLException {
        try(var c=open()) {
            assertThat(update(c,"INSERT INTO vm116_json_weak VALUES (1,'{}')")).isEqualTo(1);
            assertThat(update(c,"INSERT INTO vm116_json_required VALUES (1,'{\"risk\":7}')")).isEqualTo(1);
            for(String bad:List.of("{}","{\"risk\":null}","{\"risk\":\"7\"}","{\"risk\":101}","[]")) {
                assertThatThrownBy(() -> update(c,"INSERT INTO vm116_json_required VALUES (2,CAST(? AS jsonb))",bad))
                        .isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("23514"));
            }
            String compatibleRead="""
                SELECT CASE WHEN payload @> '{"schemaVersion":1}'::jsonb THEN payload->>'source'
                            WHEN payload @> '{"schemaVersion":2}'::jsonb THEN payload->>'channel'
                       ELSE 'UNSUPPORTED' END FROM vm116_json_evolution ORDER BY id
                """;
            assertThat(rows(c,compatibleRead)).containsExactly("WEB","MOBILE","UNSUPPORTED");
            String backfill="""
                UPDATE vm116_json_evolution
                SET payload=jsonb_set(jsonb_set(payload-'source','{channel}',payload->'source',true),
                                      '{schemaVersion}','2'::jsonb,true)
                WHERE payload @> '{"schemaVersion":1}'::jsonb AND jsonb_typeof(payload->'source')='string'
                  AND NOT jsonb_exists(payload,'channel')
                """;
            assertThat(update(c,backfill)).isEqualTo(1);
            assertThat(update(c,backfill)).isZero();
            assertThat(rows(c,compatibleRead)).containsExactly("WEB","MOBILE","UNSUPPORTED");
            assertThat(number(c,"SELECT count(*) FROM vm116_json_evolution WHERE id=1 AND payload @> '{\"schemaVersion\":2,\"channel\":\"WEB\",\"extension\":{\"x\":5}}'::jsonb AND NOT jsonb_exists(payload,'source')")).isEqualTo(1);
        }
    }

    @Test void staleReplacementLosesIndependentKeyWhereRelativePatchAndVersionCasGiveExplicitContracts() throws SQLException {
        try(var a=open();var b=open()) {
            assertThat(scalar(a,"SELECT payload->>'a' FROM vm116_json_patch WHERE id=1")).isEqualTo("1");
            assertThat(scalar(b,"SELECT payload->>'a' FROM vm116_json_patch WHERE id=1")).isEqualTo("1");
            assertThat(update(a,"UPDATE vm116_json_patch SET payload=CAST(? AS jsonb) WHERE id=1","{\"a\":2,\"b\":1}")).isEqualTo(1);
            assertThat(update(b,"UPDATE vm116_json_patch SET payload=CAST(? AS jsonb) WHERE id=1","{\"a\":1,\"b\":2}")).isEqualTo(1);
            assertThat(scalar(a,"SELECT payload->>'a' FROM vm116_json_patch WHERE id=1")).isEqualTo("1");

            assertThat(update(a,"UPDATE vm116_json_patch SET payload=jsonb_set(payload,'{a}','2'::jsonb),version=version+1 WHERE id=2")).isEqualTo(1);
            assertThat(update(b,"UPDATE vm116_json_patch SET payload=jsonb_set(payload,'{b}','2'::jsonb),version=version+1 WHERE id=2")).isEqualTo(1);
            assertThat(number(a,"SELECT count(*) FROM vm116_json_patch WHERE id=2 AND version=2 AND payload='{\"a\":2,\"b\":2}'::jsonb")).isEqualTo(1);
            assertThat(update(a,"UPDATE vm116_json_patch SET payload=jsonb_set(payload,'{flag}','null'::jsonb) WHERE id=2")).isEqualTo(1);
            assertThat(scalar(a,"SELECT jsonb_typeof(payload->'flag') FROM vm116_json_patch WHERE id=2")).isEqualTo("null");
            assertThat(update(a,"UPDATE vm116_json_patch SET payload=payload-'flag' WHERE id=2")).isEqualTo(1);
            assertThat(scalar(a,"SELECT jsonb_typeof(payload->'flag') FROM vm116_json_patch WHERE id=2")).isNull();

            long stale=number(b,"SELECT version FROM vm116_json_patch WHERE id=3");
            assertThat(update(a,"UPDATE vm116_json_patch SET payload=jsonb_set(payload,'{a}','2'::jsonb),version=version+1 WHERE id=3 AND version=?",stale)).isEqualTo(1);
            assertThat(update(b,"UPDATE vm116_json_patch SET payload=jsonb_set(payload,'{b}','2'::jsonb),version=version+1 WHERE id=3 AND version=?",stale)).isZero();
            assertThat(number(a,"SELECT count(*) FROM vm116_json_patch WHERE id=3 AND version=1 AND payload='{\"a\":2,\"b\":1}'::jsonb")).isEqualTo(1);
        }
    }

    private static String plan(java.sql.Statement s,String query) throws SQLException {
        var out=new StringBuilder();
        try(var r=s.executeQuery("EXPLAIN "+query)) { while(r.next())out.append(r.getString(1)).append('\n'); }
        return out.toString();
    }
    private static List<String> rows(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
            try(var r=q.executeQuery()) {
                var out=new ArrayList<String>();while(r.next())out.add(r.getString(1));return out;
            }
        }
    }
    private static String scalar(Connection c,String sql,Object... args) throws SQLException {
        var result=rows(c,sql,args);assertThat(result).hasSize(1);return result.getFirst();
    }
    private static long number(Connection c,String sql,Object... args) throws SQLException {
        return Long.parseLong(scalar(c,sql,args));
    }
    private static int update(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);return q.executeUpdate();
        }
    }
}
