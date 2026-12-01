package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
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

@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class PostgresNestedReadAndIdentityIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try {
            execute(c,"SET statement_timeout='10s'");
            return c;
        } catch (SQLException failure) {
            c.close();
            throw failure;
        }
    }

    @BeforeAll static void seed() throws SQLException {
        try(var c=open()) {
            assertThat(c.getMetaData().getDatabaseMajorVersion()).isEqualTo(17);
            execute(c,"CREATE TABLE edu_x_doc(tenant int,id int,title text,PRIMARY KEY(tenant,id))");
            execute(c,"INSERT INTO edu_x_doc VALUES(10,1,'first'),(10,2,'empty'),(20,1,'other tenant')");
            execute(c,"""
                CREATE TABLE edu_x_comment(tenant int,doc int,id int,label text,
                  PRIMARY KEY(tenant,doc,id),FOREIGN KEY(tenant,doc) REFERENCES edu_x_doc)
                """);
            execute(c,"INSERT INTO edu_x_comment VALUES(10,1,2,NULL),(10,1,1,'same'),(20,1,1,'foreign')");
            execute(c,"""
                CREATE TABLE edu_x_vote(tenant int,doc int,comment_id int,id int,
                  PRIMARY KEY(tenant,doc,comment_id,id),
                  FOREIGN KEY(tenant,doc,comment_id) REFERENCES edu_x_comment)
                """);
            execute(c,"INSERT INTO edu_x_vote VALUES(10,1,1,9),(10,1,1,3),(20,1,1,99)");
            execute(c,"""
                CREATE TABLE edu_x_tag(tenant int,doc int,id int,label text,
                  PRIMARY KEY(tenant,doc,id),FOREIGN KEY(tenant,doc) REFERENCES edu_x_doc)
                """);
            execute(c,"INSERT INTO edu_x_tag VALUES(10,1,8,'same'),(10,1,7,'same'),(10,1,6,'third'),(20,1,99,'foreign')");
            execute(c,"CREATE TABLE edu_x_layout(id int PRIMARY KEY, sort_key int NOT NULL, payload text)");
            execute(c,"INSERT INTO edu_x_layout VALUES(1,30,'a'),(2,10,'b'),(3,20,'c')");
            execute(c,"CREATE INDEX edu_x_layout_cover ON edu_x_layout(sort_key) INCLUDE(payload)");
            execute(c,"CREATE TABLE edu_x_identity(id int PRIMARY KEY, amount int)");
            execute(c,"INSERT INTO edu_x_identity VALUES(1,10),(2,20)");
        }
    }

    private static final String NESTED = """
        WITH page AS (
          SELECT tenant,id FROM edu_x_doc WHERE tenant=? AND id>? ORDER BY id LIMIT ?
        )
        SELECT p.id,
          COALESCE((
            SELECT jsonb_agg(jsonb_build_object('id',c.id,'label',c.label,'votes',
              COALESCE((SELECT jsonb_agg(v.id ORDER BY v.id) FROM edu_x_vote v
                        WHERE v.tenant=c.tenant AND v.doc=c.doc AND v.comment_id=c.id),'[]'::jsonb))
              ORDER BY c.id)
            FROM edu_x_comment c WHERE c.tenant=p.tenant AND c.doc=p.id
          ),'[]'::jsonb) AS comments,
          COALESCE((
            SELECT jsonb_agg(jsonb_build_object('id',t.id,'label',t.label) ORDER BY t.id)
            FROM edu_x_tag t WHERE t.tenant=p.tenant AND t.doc=p.id
          ),'[]'::jsonb) AS tags
        FROM page p ORDER BY p.id
        """;

    private static final String FLAT = """
        SELECT p.id,c.id,v.id,t.id FROM edu_x_doc p
        LEFT JOIN edu_x_comment c ON (c.tenant,c.doc)=(p.tenant,p.id)
        LEFT JOIN edu_x_vote v ON (v.tenant,v.doc,v.comment_id)=(c.tenant,c.doc,c.id)
        LEFT JOIN edu_x_tag t ON (t.tenant,t.doc)=(p.tenant,p.id)
        WHERE p.tenant=10 AND p.id=1
        """;

    private record Parent(int id,String comments,String tags) {}

    private static List<Parent> page(Connection c,int tenant,int after,int size) throws SQLException {
        try(var s=c.prepareStatement(NESTED)) {
            s.setInt(1,tenant);s.setInt(2,after);s.setInt(3,size);
            try(var rs=s.executeQuery()) {
                var out=new ArrayList<Parent>();
                while(rs.next()) out.add(new Parent(rs.getInt(1),rs.getString(2),rs.getString(3)));
                return out;
            }
        }
    }

    @Test void nestedAggregationPreservesDeepCollectionsAndAvoidsCartesianResultRows() throws SQLException {
        try(var c=open()) {
            assertThat(number(c,"SELECT count(*) FROM ("+FLAT+") f")).isEqualTo(9);
            var result=page(c,10,0,10);
            assertThat(result).extracting(Parent::id).containsExactly(1,2);
            jsonEquals(c,result.getFirst().comments(),"""
                [{"id":1,"label":"same","votes":[3,9]},{"id":2,"label":null,"votes":[]}]
                """);
            jsonEquals(c,result.getFirst().tags(),"""
                [{"id":6,"label":"third"},{"id":7,"label":"same"},{"id":8,"label":"same"}]
                """);
            jsonEquals(c,result.get(1).comments(),"[]");
            jsonEquals(c,result.get(1).tags(),"[]");
        }
    }

    @Test void rootPaginationKeepsEntireChildCollectionsInsteadOfLimitingFlatRows() throws SQLException {
        try(var c=open()) {
            assertThat(number(c,"SELECT count(*) FROM ("+FLAT+" ORDER BY c.id,v.id,t.id LIMIT 1) f")).isEqualTo(1);
            var first=page(c,10,0,1);
            assertThat(first).hasSize(1);
            jsonEquals(c,first.getFirst().comments(),"""
                [{"id":1,"label":"same","votes":[3,9]},{"id":2,"label":null,"votes":[]}]
                """);
            jsonEquals(c,first.getFirst().tags(),"""
                [{"id":6,"label":"third"},{"id":7,"label":"same"},{"id":8,"label":"same"}]
                """);
            assertThat(page(c,10,first.getFirst().id(),1)).extracting(Parent::id).containsExactly(2);
            assertThat(page(c,10,2,1)).isEmpty();
        }
    }

    @Test void nestedCorrelationRequiresFullTenantAndParentIdentity() throws SQLException {
        try(var c=open()) {
            assertThat(number(c,"SELECT count(*) FROM edu_x_comment WHERE doc=1")).isEqualTo(3);
            var other=page(c,20,0,1).getFirst();
            jsonEquals(c,other.comments(),"[{\"id\":1,\"label\":\"foreign\",\"votes\":[99]}]");
            jsonEquals(c,other.tags(),"[{\"id\":99,\"label\":\"foreign\"}]");
            var first=page(c,10,0,1).getFirst();
            jsonEquals(c,first.comments(),"""
                [{"id":1,"label":"same","votes":[3,9]},{"id":2,"label":null,"votes":[]}]
                """);
        }
    }

    @Test void nonAllocatingXidLookupLeavesReadOnlyWorkUnassignedAndExplicitAllocationChangesThat() throws SQLException {
        try(var c=open()) {
            c.setAutoCommit(false);
            try {
                assertThat(number(c,"SELECT count(*) FROM edu_x_identity")).isEqualTo(2);
                assertThat(string(c,"SELECT pg_current_xact_id_if_assigned()::text")).isNull();
                String allocated=string(c,"SELECT pg_current_xact_id()::text");
                assertThat(allocated).isNotBlank();
                assertThat(string(c,"SELECT pg_current_xact_id_if_assigned()::text")).isEqualTo(allocated);
            } finally { c.rollback(); }
            assertThat(string(c,"SELECT pg_current_xact_id_if_assigned()::text")).isNull();
            c.rollback();
        }
    }

    @Test void xidIdentifiesTopLevelTransactionNotPhysicalConnectionOrCommittedBusinessEvent() throws SQLException {
        try(var a=open();var b=open()) {
            a.setAutoCommit(false);b.setAutoCommit(false);
            try {
                execute(a,"UPDATE edu_x_identity SET amount=11 WHERE id=1");
                execute(b,"UPDATE edu_x_identity SET amount=21 WHERE id=2");
                String ax=string(a,"SELECT pg_current_xact_id_if_assigned()::text");
                String bx=string(b,"SELECT pg_current_xact_id_if_assigned()::text");
                assertThat(ax).isNotBlank().isNotEqualTo(bx);
                assertThat(bx).isNotBlank();
                execute(a,"SAVEPOINT edu_x_sp");
                execute(a,"UPDATE edu_x_identity SET amount=12 WHERE id=1");
                assertThat(string(a,"SELECT pg_current_xact_id_if_assigned()::text")).isEqualTo(ax);
                execute(a,"ROLLBACK TO SAVEPOINT edu_x_sp");
                assertThat(number(a,"SELECT amount FROM edu_x_identity WHERE id=1")).isEqualTo(11);
                a.rollback();
                b.rollback();
                assertThat(number(a,"SELECT amount FROM edu_x_identity WHERE id=1")).isEqualTo(10);
                assertThat(string(a,"SELECT pg_current_xact_id_if_assigned()::text")).isNull();
                execute(a,"UPDATE edu_x_identity SET amount=13 WHERE id=1");
                assertThat(string(a,"SELECT pg_current_xact_id_if_assigned()::text")).isNotEqualTo(ax);
            } finally {a.rollback();b.rollback();}
        }
    }

    @Test void postgresClusterMarksAnIndexButTableRemainsSeparateHeapAndOrderingMustBeExplicit() throws SQLException {
        try(var c=open()) {
            execute(c,"CLUSTER edu_x_layout USING edu_x_layout_cover");
            assertThat(string(c,"SELECT am.amname FROM pg_class t JOIN pg_am am ON am.oid=t.relam WHERE t.oid='edu_x_layout'::regclass"))
                    .isEqualTo("heap");
            assertThat(number(c,"SELECT count(*) FROM pg_index WHERE indrelid='edu_x_layout'::regclass AND indisclustered"))
                    .isEqualTo(1);
            assertThat(string(c,"SELECT indexrelid::regclass::text FROM pg_index WHERE indrelid='edu_x_layout'::regclass AND indisclustered"))
                    .isEqualTo("edu_x_layout_cover");
            assertThat(number(c,"SELECT count(*) FROM pg_index WHERE indrelid='edu_x_layout'::regclass AND indisprimary"))
                    .isEqualTo(1);
            execute(c,"INSERT INTO edu_x_layout VALUES(4,5,'d')");
            assertThat(string(c,"SELECT string_agg(payload,',' ORDER BY sort_key) FROM edu_x_layout"))
                    .isEqualTo("d,b,c,a");
            // Metadata remembers a clustering index; neither the flag nor this sorted
            // result proves ongoing physical order, index-only scans, or a speedup.
        }
    }

    private static void jsonEquals(Connection c,String actual,String expected) throws SQLException {
        try(var s=c.prepareStatement("SELECT CAST(? AS jsonb)=CAST(? AS jsonb)")) {
            s.setString(1,actual);s.setString(2,expected);
            try(var rs=s.executeQuery()) {assertThat(rs.next()).isTrue();assertThat(rs.getBoolean(1)).isTrue();}
        }
    }
    private static void execute(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement()) {s.execute(sql);}
    }
    private static long number(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var rs=s.executeQuery(sql)) {assertThat(rs.next()).isTrue();return rs.getLong(1);}
    }
    private static String string(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var rs=s.executeQuery(sql)) {assertThat(rs.next()).isTrue();return rs.getString(1);}
    }
}
