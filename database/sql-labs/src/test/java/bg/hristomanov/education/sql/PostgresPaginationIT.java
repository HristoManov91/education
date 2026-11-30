package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Real PostgreSQL 17 paging contracts; no Oracle runtime or latency claim. */
@Testcontainers
class PostgresPaginationIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    @BeforeAll static void seed() throws SQLException {
        try (var c=open(); var s=c.createStatement()) {
            s.execute("CREATE TABLE vm116_page_rank(id int PRIMARY KEY,tenant_id int NOT NULL,score int)");
            s.execute("INSERT INTO vm116_page_rank VALUES (1,10,90),(2,10,80),(3,10,80),(4,10,60),(5,10,NULL),(6,10,NULL),(7,20,1000)");
            s.execute("CREATE TABLE vm116_page_live(scenario varchar(12) NOT NULL,id int NOT NULL,score int NOT NULL,PRIMARY KEY(scenario,id))");
            s.execute("""
                INSERT INTO vm116_page_live
                SELECT scenario,g,60-g*10
                FROM (VALUES ('insert'),('delete'),('move'),('rc'),('rr')) v(scenario)
                CROSS JOIN generate_series(1,5) g
                """);
            s.execute("CREATE TABLE vm116_page_big(id int PRIMARY KEY,tenant_id int NOT NULL,sort_key int NOT NULL)");
            s.execute("INSERT INTO vm116_page_big SELECT g,10,g/5 FROM generate_series(1,10000) g");
            s.execute("INSERT INTO vm116_page_big SELECT g,20,g/5 FROM generate_series(10001,11000) g");
            s.execute("CREATE INDEX vm116_page_big_seek ON vm116_page_big(tenant_id,sort_key DESC,id DESC)");
            s.execute("ANALYZE vm116_page_big");
            s.execute("CREATE TABLE vm116_page_parent(id int PRIMARY KEY,tenant_id int NOT NULL)");
            s.execute("CREATE TABLE vm116_page_child(id int PRIMARY KEY,parent_id int NOT NULL REFERENCES vm116_page_parent(id),status varchar(10) NOT NULL)");
            s.execute("INSERT INTO vm116_page_parent VALUES (1,10),(2,10),(3,10),(4,10),(5,20)");
            s.execute("INSERT INTO vm116_page_child VALUES (1,1,'OK'),(2,1,'OK'),(3,1,'OK'),(4,2,'OK'),(5,3,'PENDING'),(6,5,'OK')");
            s.execute("CREATE INDEX vm116_page_child_filter ON vm116_page_child(parent_id,status)");
        }
    }

    @Test void topNFixedLimitAndBusinessTiesHaveDifferentContracts() throws SQLException {
        try (var c=open()) {
            assertThat(ids(c,"""
                    SELECT id FROM vm116_page_rank WHERE tenant_id=10
                    ORDER BY score DESC NULLS LAST,id ASC FETCH FIRST 2 ROWS ONLY
                    """)).containsExactly(1,2);
            assertThat(ids(c,"""
                    SELECT id FROM (SELECT id,score FROM vm116_page_rank WHERE tenant_id=10
                    ORDER BY score DESC NULLS LAST FETCH FIRST 2 ROWS WITH TIES) ranked
                    ORDER BY score DESC NULLS LAST,id ASC
                    """)).containsExactly(1,2,3);
            // Unique ID in the ranking order removes business ties.
            assertThat(ids(c,"""
                    SELECT id FROM vm116_page_rank WHERE tenant_id=10
                    ORDER BY score DESC NULLS LAST,id ASC FETCH FIRST 2 ROWS WITH TIES
                    """)).containsExactly(1,2);
        }
    }

    @Test void mixedDirectionNullableSeekNeedsExplicitBranchesAndTieBreaker() throws SQLException {
        try(var c=open()) {
            assertThat(ids(c,"SELECT id FROM vm116_page_rank WHERE tenant_id=10 ORDER BY score DESC NULLS LAST,id ASC LIMIT 2"))
                    .containsExactly(1,2);
            assertThat(nullableSeek(c,80,2,2)).containsExactly(3,4);
            assertThat(nullableSeek(c,60,4,2)).containsExactly(5,6);
            assertThat(nullableSeek(c,null,5,2)).containsExactly(6);
            assertThat(nullableSeek(c,null,6,2)).isEmpty();
            // Negative control: same-direction tuple inequality is wrong for DESC/ASC
            // and cannot pass through a NULL sort-key group.
            assertThat(ids(c,"""
                    SELECT id FROM vm116_page_rank WHERE tenant_id=10 AND (score,id)<(80,2)
                    ORDER BY score DESC NULLS LAST,id ASC
                    """)).containsExactly(4);
        }
    }

    @Test void backwardPageUsesInverseOrderThenReversesRowsForPresentation() throws SQLException {
        try(var c=open()) {
            // Current page starts at row 3 (score=80), following [1,2].
            // Non-null predecessor branch, reverse the mixed direction.
            var reverse=ids(c,"""
                    SELECT id FROM vm116_page_rank WHERE tenant_id=10
                    AND (score>? OR (score=? AND id<?))
                    ORDER BY score ASC NULLS FIRST,id DESC LIMIT 2
                    """,80,80,3);
            assertThat(reverse).containsExactly(2,1);
            Collections.reverse(reverse);
            assertThat(reverse).containsExactly(1,2);
        }
    }

    @Test void committedInsertOrDeleteShiftsOffsetButNotStableSeekBoundary() throws SQLException {
        try(var reader=open();var writer=open()) {
            assertThat(offset(reader,"insert",0)).containsExactly(1,2);
            assertThat(offset(reader,"delete",0)).containsExactly(1,2);
            // Separate auto-commit connection models committed change between requests.
            try(var s=writer.createStatement()) {
                s.executeUpdate("INSERT INTO vm116_page_live VALUES ('insert',6,60)");
                s.executeUpdate("DELETE FROM vm116_page_live WHERE scenario='delete' AND id=1");
            }
            assertThat(offset(reader,"insert",2)).containsExactly(2,3); // repeats row 2
            assertThat(offset(reader,"delete",2)).containsExactly(4,5); // misses row 3
            assertThat(seekLive(reader,"insert",40,2,2)).containsExactly(3,4);
            assertThat(seekLive(reader,"delete",40,2,2)).containsExactly(3,4);
        }
    }

    @Test void changingSortKeysCanDuplicateOrSkipRowsEvenWithKeyset() throws SQLException {
        try(var reader=open();var writer=open()) {
            assertThat(offset(reader,"move",0)).containsExactly(1,2);
            try(var s=writer.createStatement()) {
                s.executeUpdate("UPDATE vm116_page_live SET score=CASE id WHEN 1 THEN 25 WHEN 3 THEN 45 END WHERE scenario='move' AND id IN (1,3)");
            }
            assertThat(seekLive(reader,"move",40,2,10)).containsExactly(1,4,5);
            // Row 1 reappears, row 3 moved ahead and is absent. Not a fixed snapshot.
        }
    }

    @Test void deepOffsetAndSeekReturnSamePageButDeliverDifferentRowsToLimit() throws SQLException {
        String offset="SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10 ORDER BY sort_key DESC,id DESC LIMIT 10 OFFSET 9000";
        String seek="SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10 AND (sort_key,id)<(200,1001) ORDER BY sort_key DESC,id DESC LIMIT 10";
        String portable="SELECT id,sort_key FROM vm116_page_big WHERE tenant_id=10 AND (sort_key<200 OR (sort_key=200 AND id<1001)) ORDER BY sort_key DESC,id DESC FETCH FIRST 10 ROWS ONLY";
        try(var c=open();var s=c.createStatement()) {
            s.execute("SET max_parallel_workers_per_gather=0"); // isolated lab; simple row-source instrumentation
            var page=ids(c,offset);
            assertThat(page).containsExactly(1000,999,998,997,996,995,994,993,992,991);
            assertThat(ids(c,seek)).isEqualTo(page);
            assertThat(ids(c,portable)).isEqualTo(page);
            assertThat(rowsDeliveredToLimit(c,offset)).isEqualTo(9010);
            assertThat(rowsDeliveredToLimit(c,seek)).isEqualTo(10);
        }
    }

    @Test void joinCountCountsChildRowsWhereExistsAndDistinctCountParents() throws SQLException {
        String join=" FROM vm116_page_parent p JOIN vm116_page_child c ON c.parent_id=p.id WHERE p.tenant_id=10 AND c.status='OK'";
        String exists=" FROM vm116_page_parent p WHERE p.tenant_id=10 AND EXISTS (SELECT 1 FROM vm116_page_child c WHERE c.parent_id=p.id AND c.status='OK')";
        try(var c=open()) {
            assertThat(scalar(c,"SELECT count(*)"+join)).isEqualTo(4);
            assertThat(scalar(c,"SELECT count(DISTINCT p.id)"+join)).isEqualTo(2);
            assertThat(scalar(c,"SELECT count(*)"+exists)).isEqualTo(2);
            assertThat(ids(c,"SELECT p.id"+exists+" ORDER BY p.id LIMIT 1")).containsExactly(1);
            assertThat(scalar(c,"SELECT count(*) FROM (SELECT p.id"+join+" GROUP BY p.id HAVING count(*)>=2) grouped"))
                    .isEqualTo(1);
            try(var s=c.createStatement();var r=s.executeQuery("SELECT p.id,count(*) OVER()"+exists+" ORDER BY p.id LIMIT 1")) {
                assertThat(r.next()).isTrue();
                assertThat(r.getInt(1)).isEqualTo(1);
                assertThat(r.getLong(2)).isEqualTo(2);
                assertThat(r.next()).isFalse();
            }
            try(var s=c.createStatement();var r=s.executeQuery("SELECT p.id,count(*) OVER()"+exists+" ORDER BY p.id LIMIT 1 OFFSET 2")) {
                assertThat(r.next()).isFalse(); // no result row carries total even though two parents match
            }
        }
    }

    @Test void separatePageAndCountCanSeeDifferentSnapshotsAtReadCommittedButNotRepeatableRead() throws SQLException {
        for(int isolation:new int[]{Connection.TRANSACTION_READ_COMMITTED,Connection.TRANSACTION_REPEATABLE_READ}) {
            boolean repeatable=isolation==Connection.TRANSACTION_REPEATABLE_READ;
            String scenario=repeatable?"rr":"rc";
            try(var reader=open();var writer=open()) {
                reader.setTransactionIsolation(isolation);
                reader.setAutoCommit(false);
                try {
                    assertThat(ids(reader,"SELECT id FROM vm116_page_live WHERE scenario=? ORDER BY score DESC,id ASC LIMIT 10",scenario))
                            .containsExactly(1,2,3,4,5);
                    try(var q=writer.prepareStatement("INSERT INTO vm116_page_live VALUES (?,6,60)")) {
                        q.setString(1,scenario);
                        assertThat(q.executeUpdate()).isEqualTo(1);
                    }
                    assertThat(scalar(reader,"SELECT count(*) FROM vm116_page_live WHERE scenario=?",scenario))
                            .isEqualTo(repeatable?5:6);
                } finally { reader.rollback(); }
                assertThat(scalar(reader,"SELECT count(*) FROM vm116_page_live WHERE scenario=?",scenario)).isEqualTo(6);
                reader.rollback();
            }
        }
    }

    private static List<Integer> nullableSeek(Connection c,Integer score,int id,int limit) throws SQLException {
        String order=" ORDER BY score DESC NULLS LAST,id ASC LIMIT ?";
        if(score==null) return ids(c,"SELECT id FROM vm116_page_rank WHERE tenant_id=10 AND score IS NULL AND id>?"+order,id,limit);
        return ids(c,"SELECT id FROM vm116_page_rank WHERE tenant_id=10 AND (score<? OR (score=? AND id>?) OR score IS NULL)"+order,score,score,id,limit);
    }
    private static List<Integer> offset(Connection c,String scenario,int offset) throws SQLException {
        return ids(c,"SELECT id FROM vm116_page_live WHERE scenario=? ORDER BY score DESC,id ASC LIMIT 2 OFFSET ?",scenario,offset);
    }
    private static List<Integer> seekLive(Connection c,String scenario,int score,int id,int limit) throws SQLException {
        return ids(c,"SELECT id FROM vm116_page_live WHERE scenario=? AND (score<? OR (score=? AND id>?)) ORDER BY score DESC,id ASC LIMIT ?",scenario,score,score,id,limit);
    }
    private static long rowsDeliveredToLimit(Connection c,String sql) throws SQLException {
        String plan;
        try(var s=c.createStatement();var r=s.executeQuery("EXPLAIN (ANALYZE, BUFFERS, TIMING OFF, FORMAT JSON) "+sql)) {
            assertThat(r.next()).isTrue();
            plan=r.getString(1);
            System.out.println(plan);
        }
        try(var q=c.prepareStatement("""
                SELECT node->>'Node Type',(node->>'Actual Rows')::bigint,
                       (node->'Plans'->0->>'Actual Rows')::bigint,
                       (node->'Plans'->0->>'Actual Loops')::bigint
                FROM (SELECT CAST(? AS jsonb)->0->'Plan' AS node) plan
                """)) {
            q.setString(1,plan);
            try(var r=q.executeQuery()) {
                assertThat(r.next()).isTrue();
                assertThat(r.getString(1)).isEqualTo("Limit");
                assertThat(r.getLong(2)).isEqualTo(10);
                assertThat(r.getLong(4)).isEqualTo(1);
                return r.getLong(3);
            }
        }
    }
    private static List<Integer> ids(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            bind(q,args);
            try(var r=q.executeQuery()) {
                var out=new ArrayList<Integer>();
                while(r.next())out.add(r.getInt(1));
                return out;
            }
        }
    }
    private static long scalar(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            bind(q,args);
            try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();return r.getLong(1); }
        }
    }
    private static void bind(PreparedStatement q,Object... args) throws SQLException {
        for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
    }
}
