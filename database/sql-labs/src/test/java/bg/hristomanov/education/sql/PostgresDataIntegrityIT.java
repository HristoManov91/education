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

/** Real PostgreSQL 17 database invariants, independent of ORM validation. */
@Testcontainers
class PostgresDataIntegrityIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        var c=DriverManager.getConnection(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword());
        try(var s=c.createStatement()) {
            s.execute("SET statement_timeout='15s'");
            s.execute("SET lock_timeout='5s'");
        } catch(SQLException e) { c.close();throw e; }
        return c;
    }

    @BeforeAll static void seed() throws SQLException {
        try(var c=open();var s=c.createStatement()) {
            s.execute("CREATE TABLE vm116_di_account(id int PRIMARY KEY)");
            s.execute("INSERT INTO vm116_di_account VALUES(1),(2)");
            s.execute("CREATE TABLE vm116_di_weak_details(id int PRIMARY KEY,account_id int NOT NULL REFERENCES vm116_di_account(id))");
            s.execute("CREATE TABLE vm116_di_unique_details(id int PRIMARY KEY,account_id int NOT NULL UNIQUE REFERENCES vm116_di_account(id))");
            s.execute("CREATE TABLE vm116_di_shared_details(account_id int PRIMARY KEY REFERENCES vm116_di_account(id))");
            s.execute("CREATE TABLE vm116_di_parent(tenant_id int NOT NULL,id int NOT NULL,PRIMARY KEY(tenant_id,id))");
            s.execute("INSERT INTO vm116_di_parent VALUES(10,1),(20,2)");
            s.execute("CREATE TABLE vm116_di_simple(id int PRIMARY KEY,tenant_id int,parent_id int,FOREIGN KEY(tenant_id,parent_id) REFERENCES vm116_di_parent)");
            s.execute("CREATE TABLE vm116_di_full(id int PRIMARY KEY,tenant_id int,parent_id int,FOREIGN KEY(tenant_id,parent_id) REFERENCES vm116_di_parent MATCH FULL)");
            s.execute("CREATE TABLE vm116_di_tenant(id int PRIMARY KEY)");
            s.execute("INSERT INTO vm116_di_tenant VALUES(30)");
            s.execute("CREATE TABLE vm116_di_user(tenant_id int REFERENCES vm116_di_tenant,id int,PRIMARY KEY(tenant_id,id))");
            s.execute("INSERT INTO vm116_di_user VALUES(30,1),(30,2)");
            s.execute("CREATE TABLE vm116_di_owned(tenant_id int,id int,PRIMARY KEY(tenant_id,id),FOREIGN KEY(tenant_id,id) REFERENCES vm116_di_user ON DELETE CASCADE)");
            s.execute("CREATE TABLE vm116_di_document(id int PRIMARY KEY,tenant_id int NOT NULL REFERENCES vm116_di_tenant,author_id int,FOREIGN KEY(tenant_id,author_id) REFERENCES vm116_di_user ON DELETE SET NULL(author_id))");
            s.execute("CREATE TABLE vm116_di_reference(id int PRIMARY KEY,tenant_id int NOT NULL,user_id int NOT NULL,FOREIGN KEY(tenant_id,user_id) REFERENCES vm116_di_user)");
            s.execute("INSERT INTO vm116_di_owned VALUES(30,1)");
            s.execute("INSERT INTO vm116_di_document VALUES(1,30,1)");
            s.execute("INSERT INTO vm116_di_reference VALUES(1,30,2)");
            s.execute("CREATE TABLE vm116_di_weak_asset(id int PRIMARY KEY,kind text NOT NULL,capacity int,CHECK(kind<>'VAN' OR capacity>0))");
            s.execute("""
                CREATE TABLE vm116_di_asset(id int PRIMARY KEY,kind text NOT NULL,capacity int,flight_minutes int,
                    CHECK((kind='VAN' AND capacity IS NOT NULL AND capacity>0 AND flight_minutes IS NULL)
                       OR (kind='DRONE' AND flight_minutes IS NOT NULL AND flight_minutes>0 AND capacity IS NULL)))
                """);
            s.execute("CREATE TABLE vm116_di_base(id int PRIMARY KEY,kind text NOT NULL CHECK(kind IN('VAN','DRONE')),UNIQUE(id,kind))");
            s.execute("CREATE TABLE vm116_di_van(id int PRIMARY KEY,kind text NOT NULL CHECK(kind='VAN'),capacity int NOT NULL CHECK(capacity>0),FOREIGN KEY(id,kind) REFERENCES vm116_di_base(id,kind))");
            s.execute("CREATE TABLE vm116_di_drone(id int PRIMARY KEY,kind text NOT NULL CHECK(kind='DRONE'),flight_minutes int NOT NULL CHECK(flight_minutes>0),FOREIGN KEY(id,kind) REFERENCES vm116_di_base(id,kind))");
            s.execute("INSERT INTO vm116_di_base VALUES(1,'VAN'),(2,'DRONE'),(3,'VAN')");
            s.execute("CREATE TABLE vm116_di_position(id int PRIMARY KEY,position int NOT NULL,CONSTRAINT vm116_di_uq_position UNIQUE(position) DEFERRABLE INITIALLY IMMEDIATE)");
            s.execute("INSERT INTO vm116_di_position VALUES(1,1),(2,2)");
            s.execute("CREATE TABLE vm116_di_legacy(id int PRIMARY KEY,amount int NOT NULL)");
            s.execute("INSERT INTO vm116_di_legacy VALUES(1,-5),(2,10)");
            s.execute("CREATE TABLE vm116_di_index_child(id int PRIMARY KEY,tenant_id int NOT NULL,parent_id int NOT NULL,FOREIGN KEY(tenant_id,parent_id) REFERENCES vm116_di_parent)");
        }
    }

    @Test void foreignKeyAloneDoesNotEnforceOneToOneButUniqueAndSharedPkDo() throws SQLException {
        try(var c=open()) {
            exec(c,"INSERT INTO vm116_di_weak_details VALUES(1,1),(2,1)");
            assertThat(number(c,"SELECT count(*) FROM vm116_di_weak_details WHERE account_id=1")).isEqualTo(2);
            exec(c,"INSERT INTO vm116_di_unique_details VALUES(1,1)");
            fails(c,"INSERT INTO vm116_di_unique_details VALUES(2,1)","23505");
            exec(c,"INSERT INTO vm116_di_shared_details VALUES(1)");
            fails(c,"INSERT INTO vm116_di_shared_details VALUES(1)","23505");
            fails(c,"INSERT INTO vm116_di_shared_details VALUES(99)","23503");
            assertThat(number(c,"SELECT count(*) FROM vm116_di_account a LEFT JOIN vm116_di_shared_details d ON d.account_id=a.id WHERE d.account_id IS NULL")).isEqualTo(1);
        }
    }

    @Test void matchSimpleAllowsPartialNullWhileMatchFullRequiresAllOrNone() throws SQLException {
        try(var c=open()) {
            exec(c,"INSERT INTO vm116_di_simple VALUES(1,999,NULL),(2,NULL,999),(3,NULL,NULL)");
            assertThat(number(c,"SELECT count(*) FROM vm116_di_simple")).isEqualTo(3);
            fails(c,"INSERT INTO vm116_di_simple VALUES(4,10,2)","23503");
            exec(c,"INSERT INTO vm116_di_full VALUES(1,NULL,NULL),(2,10,1)");
            fails(c,"INSERT INTO vm116_di_full VALUES(3,999,NULL)","23503");
            fails(c,"INSERT INTO vm116_di_full VALUES(4,NULL,999)","23503");
            fails(c,"INSERT INTO vm116_di_full VALUES(5,10,2)","23503");
            assertThat(number(c,"SELECT count(*) FROM vm116_di_full")).isEqualTo(2);
        }
    }

    @Test void referentialActionsFollowOwnershipAndRollbackAtomically() throws SQLException {
        try(var c=open()) {
            fails(c,"DELETE FROM vm116_di_user WHERE tenant_id=30 AND id=2","23503");
            c.setAutoCommit(false);
            try {
                exec(c,"DELETE FROM vm116_di_user WHERE tenant_id=30 AND id=1");
                assertThat(number(c,"SELECT count(*) FROM vm116_di_owned")).isZero();
                assertThat(number(c,"SELECT count(*) FROM vm116_di_document WHERE tenant_id=30 AND author_id IS NULL")).isEqualTo(1);
            } finally { c.rollback(); }
            assertThat(number(c,"SELECT count(*) FROM vm116_di_owned")).isEqualTo(1);
            assertThat(number(c,"SELECT author_id FROM vm116_di_document WHERE id=1")).isEqualTo(1);
            c.rollback();
        }
    }

    @Test void discriminatorCheckMustRejectUnknownAndIncompatibleSubtypeAttributes() throws SQLException {
        try(var c=open()) {
            exec(c,"INSERT INTO vm116_di_weak_asset VALUES(1,'VAN',NULL)");
            assertThat(number(c,"SELECT count(*) FROM vm116_di_weak_asset")).isEqualTo(1);
            exec(c,"INSERT INTO vm116_di_asset VALUES(1,'VAN',10,NULL),(2,'DRONE',NULL,20)");
            fails(c,"INSERT INTO vm116_di_asset VALUES(3,'VAN',NULL,NULL)","23514");
            fails(c,"INSERT INTO vm116_di_asset VALUES(3,'DRONE',10,20)","23514");
            fails(c,"INSERT INTO vm116_di_asset VALUES(3,'OTHER',NULL,NULL)","23514");
            fails(c,"INSERT INTO vm116_di_asset VALUES(3,NULL,10,NULL)","23502");
            fails(c,"UPDATE vm116_di_asset SET capacity=0 WHERE id=1","23514");
            assertThat(number(c,"SELECT count(*) FROM vm116_di_asset")).isEqualTo(2);
        }
    }

    @Test void joinedSubtypeCompositeForeignKeyChecksDiscriminatorButNotTotalParticipation() throws SQLException {
        try(var c=open()) {
            exec(c,"INSERT INTO vm116_di_van VALUES(1,'VAN',10)");
            exec(c,"INSERT INTO vm116_di_drone VALUES(2,'DRONE',20)");
            fails(c,"INSERT INTO vm116_di_drone VALUES(1,'DRONE',30)","23503");
            fails(c,"INSERT INTO vm116_di_van VALUES(2,'VAN',10)","23503");
            fails(c,"INSERT INTO vm116_di_van VALUES(99,'VAN',10)","23503");
            fails(c,"UPDATE vm116_di_base SET kind='DRONE' WHERE id=1","23503");
            // Ordinary parent->child existence is NOT guaranteed by a child FK.
            assertThat(rows(c,"SELECT b.id FROM vm116_di_base b LEFT JOIN vm116_di_van v ON v.id=b.id LEFT JOIN vm116_di_drone d ON d.id=b.id WHERE v.id IS NULL AND d.id IS NULL")).containsExactly("3");
        }
    }

    @Test void deferredUniqueAllowsSwapButRejectsUnresolvedConflictAtCommit() throws SQLException {
        try(var c=open()) {
            fails(c,"UPDATE vm116_di_position SET position=2 WHERE id=1","23505");
            c.setAutoCommit(false);
            try {
                exec(c,"SET CONSTRAINTS vm116_di_uq_position DEFERRED");
                exec(c,"UPDATE vm116_di_position SET position=2 WHERE id=1");
                exec(c,"UPDATE vm116_di_position SET position=1 WHERE id=2");
                exec(c,"SET CONSTRAINTS vm116_di_uq_position IMMEDIATE");
                c.commit();
                exec(c,"SET CONSTRAINTS vm116_di_uq_position DEFERRED");
                exec(c,"UPDATE vm116_di_position SET position=1 WHERE id=1");
                assertThat(number(c,"SELECT count(*) FROM vm116_di_position WHERE position=1")).isEqualTo(2);
                assertThatThrownBy(c::commit).isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("23505"));
            } finally { c.rollback(); }
            assertThat(rows(c,"SELECT id||':'||position FROM vm116_di_position ORDER BY id")).containsExactly("1:2","2:1");
            c.rollback();
        }
        try(var c=open()) {
            fails(c,"INSERT INTO vm116_di_position VALUES(3,2) ON CONFLICT(position) DO NOTHING","55000");
        }
    }

    @Test void notValidCheckEnforcesNewWritesBeforeLegacyRowsAreRepairedAndValidated() throws SQLException {
        try(var c=open()) {
            exec(c,"ALTER TABLE vm116_di_legacy ADD CONSTRAINT vm116_di_amount CHECK(amount>=0) NOT VALID");
            assertThat(number(c,"SELECT count(*) FROM pg_constraint WHERE conname='vm116_di_amount' AND NOT convalidated")).isEqualTo(1);
            assertThat(number(c,"SELECT count(*) FROM vm116_di_legacy WHERE amount<0")).isEqualTo(1);
            fails(c,"INSERT INTO vm116_di_legacy VALUES(3,-1)","23514");
            fails(c,"ALTER TABLE vm116_di_legacy VALIDATE CONSTRAINT vm116_di_amount","23514");
            exec(c,"UPDATE vm116_di_legacy SET amount=0 WHERE id=1");
            exec(c,"ALTER TABLE vm116_di_legacy VALIDATE CONSTRAINT vm116_di_amount");
            assertThat(number(c,"SELECT count(*) FROM pg_constraint WHERE conname='vm116_di_amount' AND convalidated")).isEqualTo(1);
            fails(c,"UPDATE vm116_di_legacy SET amount=-1 WHERE id=2","23514");
        }
    }

    @Test void compositeForeignKeyNeedsLeadingKeyColumnsNotMerelyIncludedOrPartialColumns() throws SQLException {
        try(var c=open()) {
            assertThat(coverage(c)).isEmpty();
            exec(c,"CREATE INDEX vm116_di_idx_include ON vm116_di_index_child(tenant_id) INCLUDE(parent_id)");
            exec(c,"CREATE INDEX vm116_di_idx_trailing ON vm116_di_index_child(id,tenant_id,parent_id)");
            exec(c,"CREATE INDEX vm116_di_idx_partial ON vm116_di_index_child(tenant_id,parent_id) WHERE tenant_id=10");
            assertThat(coverage(c)).isEmpty();
            exec(c,"CREATE INDEX vm116_di_idx_full ON vm116_di_index_child(tenant_id,parent_id,id)");
            exec(c,"CREATE INDEX vm116_di_idx_reverse ON vm116_di_index_child(parent_id,tenant_id)");
            assertThat(coverage(c)).containsExactly("vm116_di_idx_full","vm116_di_idx_reverse");
        }
    }

    private static List<String> coverage(Connection c) throws SQLException {
        // Fixture-specific catalog check: full, valid B-tree; both leading key columns
        // are FK columns in either order. INCLUDE columns do not count as key columns.
        // This is a conservative equality-lookup candidate, not an optimizer proof.
        return rows(c,"""
            SELECT x.relname FROM pg_index i JOIN pg_class x ON x.oid=i.indexrelid
            JOIN pg_am am ON am.oid=x.relam
            WHERE i.indrelid='vm116_di_index_child'::regclass
              AND i.indisvalid AND i.indisready AND i.indpred IS NULL
              AND am.amname='btree' AND i.indnkeyatts>=2
              AND ((i.indkey[0]=2 AND i.indkey[1]=3) OR (i.indkey[0]=3 AND i.indkey[1]=2))
            ORDER BY x.relname
            """);
    }

    private static void exec(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement()) { s.execute(sql); }
    }
    private static void fails(Connection c,String sql,String state) {
        assertThatThrownBy(()->exec(c,sql)).isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo(state));
    }
    private static List<String> rows(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var r=s.executeQuery(sql)) {
            var out=new ArrayList<String>();while(r.next())out.add(r.getString(1));return out;
        }
    }
    private static long number(Connection c,String sql) throws SQLException {
        var r=rows(c,sql);assertThat(r).hasSize(1);return Long.parseLong(r.getFirst());
    }
}
