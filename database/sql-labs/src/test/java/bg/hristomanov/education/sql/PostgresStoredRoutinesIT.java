package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PG17/pgJDBC contracts; Oracle examples are independently manual-only. */
@Testcontainers
class PostgresStoredRoutinesIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open(String mode) throws SQLException {
        var props = new Properties();
        props.setProperty("user", POSTGRES.getUsername());
        props.setProperty("password", POSTGRES.getPassword());
        props.setProperty("escapeSyntaxCallMode", mode);
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), props);
    }

    private static Connection open() throws SQLException { return open("callIfNoReturn"); }

    @BeforeAll static void seed() throws SQLException {
        try (var c = open(); var s = c.createStatement()) {
            s.execute("""
                CREATE TABLE vm116_rt_invoice(id bigint PRIMARY KEY, tenant_id bigint NOT NULL,
                    amount numeric(12,2) NOT NULL CHECK(amount>=0))
                """);
            s.execute("INSERT INTO vm116_rt_invoice VALUES(1,10,5),(2,10,10),(3,20,100),(4,30,7)");
            s.execute("""
                CREATE FUNCTION vm116_rt_count(p_tenant bigint) RETURNS bigint LANGUAGE sql STABLE
                AS $$ SELECT count(*) FROM vm116_rt_invoice WHERE tenant_id=p_tenant $$
                """);
            s.execute("""
                CREATE FUNCTION vm116_rt_rows(p_tenant bigint)
                RETURNS TABLE(id bigint, amount numeric) LANGUAGE sql STABLE
                AS $$ SELECT i.id,i.amount FROM vm116_rt_invoice i WHERE i.tenant_id=p_tenant $$
                """);
            s.execute("""
                CREATE PROCEDURE vm116_rt_summary(IN p_tenant bigint, INOUT p_total numeric, OUT p_count bigint)
                LANGUAGE plpgsql AS $$
                BEGIN
                  SELECT coalesce(sum(amount),0)+p_total,count(*) INTO p_total,p_count
                  FROM vm116_rt_invoice WHERE tenant_id=p_tenant;
                END $$ 
                """);
            s.execute("""
                CREATE PROCEDURE vm116_rt_adjust(p_tenant bigint,p_id bigint,p_delta numeric)
                LANGUAGE plpgsql AS $$
                BEGIN
                  UPDATE vm116_rt_invoice SET amount=amount+p_delta WHERE tenant_id=p_tenant AND id=p_id;
                  IF NOT FOUND THEN RAISE EXCEPTION 'Missing invoice' USING ERRCODE='P0002'; END IF;
                END $$
                """);
            s.execute("CREATE TABLE vm116_rt_commit_marker(id int PRIMARY KEY)");
            s.execute("""
                CREATE PROCEDURE vm116_rt_commit(p_id integer) LANGUAGE plpgsql AS $$
                BEGIN INSERT INTO vm116_rt_commit_marker VALUES(p_id); COMMIT; END $$
                """);
            s.execute("""
                CREATE FUNCTION vm116_rt_cursor(p_tenant bigint) RETURNS refcursor LANGUAGE plpgsql AS $$
                DECLARE cur refcursor;
                BEGIN
                  OPEN cur FOR SELECT id,amount FROM vm116_rt_invoice WHERE tenant_id=p_tenant ORDER BY id;
                  RETURN cur;
                END $$
                """);
            s.execute("""
                CREATE FUNCTION vm116_rt_named(p_tenant bigint, p_cursor refcursor)
                RETURNS refcursor LANGUAGE plpgsql AS $$
                BEGIN
                  OPEN p_cursor FOR SELECT id FROM vm116_rt_invoice WHERE tenant_id=p_tenant ORDER BY id;
                  RETURN p_cursor;
                END $$
                """);
            s.execute("CREATE TABLE vm116_rt_change(id int PRIMARY KEY, changed_at timestamp NOT NULL)");
        }
    }

    @Test void callableScalarAndSetReturningSelectHaveDifferentContracts() throws SQLException {
        try (var c=open(); var fn=c.prepareCall("{? = call vm116_rt_count(?)}")) {
            fn.registerOutParameter(1,Types.BIGINT);
            fn.setLong(2,10);
            fn.execute();
            assertThat(fn.getLong(1)).isEqualTo(2);
            assertThat(fn.wasNull()).isFalse();
            try (var query=c.prepareStatement("SELECT id,amount FROM vm116_rt_rows(?) ORDER BY id")) {
                query.setLong(1,10);
                try (var r=query.executeQuery()) { assertThat(ids(r)).containsExactly(1L,2L); }
                query.setLong(1,999);
                try (var r=query.executeQuery()) { assertThat(r.next()).isFalse(); }
            }
        }
    }

    @Test void nativeCallReturnsOneRowOfInoutAndOutParameters() throws SQLException {
        try (var c=open(); var call=c.prepareStatement("CALL vm116_rt_summary(?,?,NULL)")) {
            call.setLong(1,10);
            call.setBigDecimal(2,new BigDecimal("2.50"));
            try (var row=call.executeQuery()) {
                assertThat(row.next()).isTrue();
                assertThat(row.getBigDecimal("p_total")).isEqualByComparingTo("17.50");
                assertThat(row.getLong("p_count")).isEqualTo(2);
                assertThat(row.wasNull()).isFalse();
                assertThat(row.next()).isFalse();
            }
            call.setLong(1,999);
            try (var row=call.executeQuery()) {
                assertThat(row.next()).isTrue();
                assertThat(row.getBigDecimal("p_total")).isEqualByComparingTo("2.50");
                assertThat(row.getLong("p_count")).isZero();
                assertThat(row.next()).isFalse();
            }
        }
    }

    @Test void escapeModeAndCallerOwnedTransactionAreExplicit() throws SQLException {
        try (var wrong=open("select");var call=wrong.prepareCall("{call vm116_rt_adjust(?,?,?)}")) {
            bindAdjustment(call,30,4,2);
            assertThatThrownBy(call::execute).isInstanceOfSatisfying(SQLException.class,
                    e -> assertThat(e.getSQLState()).isEqualTo("42809"));
        }
        try (var c=open();var observer=open()) {
            c.setAutoCommit(false);
            try {
                try (var call=c.prepareCall("{call vm116_rt_adjust(?,?,?)}")) {
                    bindAdjustment(call,30,4,2);
                    call.execute();
                }
                assertThat(scalar(c,"SELECT amount FROM vm116_rt_invoice WHERE id=4")).isEqualTo(9);
                assertThat(scalar(observer,"SELECT amount FROM vm116_rt_invoice WHERE id=4")).isEqualTo(7);
            } finally { c.rollback(); }
            assertThat(scalar(observer,"SELECT amount FROM vm116_rt_invoice WHERE id=4")).isEqualTo(7);
            try {
                try (var call=c.prepareCall("{call vm116_rt_adjust(?,?,?)}")) {
                    bindAdjustment(call,10,4,2); // wrong tenant filter, not a complete authorization test
                    assertThatThrownBy(call::execute).isInstanceOfSatisfying(SQLException.class,
                            e -> assertThat(e.getSQLState()).isEqualTo("P0002"));
                }
            } finally { c.rollback(); }
            assertThat(scalar(observer,"SELECT amount FROM vm116_rt_invoice WHERE id=4")).isEqualTo(7);
        }
    }

    @Test void procedureCommitFailsInsideExplicitTransactionButWorksAtTopLevel() throws SQLException {
        try (var c=open();var observer=open()) {
            c.setAutoCommit(false);
            try (var call=c.prepareCall("{call vm116_rt_commit(?)}")) {
                call.setInt(1,1);
                assertThatThrownBy(call::execute).isInstanceOfSatisfying(SQLException.class,
                        e -> assertThat(e.getSQLState()).isEqualTo("2D000"));
            } finally { c.rollback(); }
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_rt_commit_marker")).isZero();
            c.setAutoCommit(true);
            try (var call=c.prepareCall("{call vm116_rt_commit(?)}")) {
                call.setInt(1,2);
                call.execute();
            }
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_rt_commit_marker WHERE id=2")).isEqualTo(1);
        }
    }

    @Test void refcursorReturnedAsResultSetMustBeConsumedInsideTransaction() throws SQLException {
        try (var c=open()) {
            c.setAutoCommit(false);
            try {
                try (var fn=c.prepareCall("{? = call vm116_rt_cursor(?)}")) {
                    fn.registerOutParameter(1,Types.OTHER);
                    fn.setLong(2,10);
                    fn.execute();
                    try (var rows=(ResultSet)fn.getObject(1)) {
                        assertThat(ids(rows)).containsExactly(1L,2L);
                    }
                }
                // No ResultSet escapes the routine's JDBC ownership boundary.
            } finally { c.rollback(); }
        }
    }

    @Test void explicitNamedCursorSupportsBoundedFetchAndClosesAtCommit() throws SQLException {
        try (var c=open()) {
            c.setAutoCommit(false);
            try {
                try (var q=c.prepareStatement("SELECT vm116_rt_named(?, 'vm116_fixed'::refcursor)")) {
                    q.setLong(1,10);
                    try (var row=q.executeQuery()) {
                        assertThat(row.next()).isTrue();
                        assertThat(row.getString(1)).isEqualTo("vm116_fixed");
                    }
                }
                try (var s=c.createStatement()) {
                    try (var rows=s.executeQuery("FETCH FORWARD 1 FROM vm116_fixed")) {
                        assertThat(ids(rows)).containsExactly(1L);
                    }
                    try (var rows=s.executeQuery("FETCH FORWARD 1 FROM vm116_fixed")) {
                        assertThat(ids(rows)).containsExactly(2L);
                    }
                }
                c.commit();
                try (var s=c.createStatement()) {
                    assertThatThrownBy(() -> s.executeQuery("FETCH FORWARD 1 FROM vm116_fixed"))
                            .isInstanceOfSatisfying(SQLException.class,e -> assertThat(e.getSQLState()).isEqualTo("34000"));
                }
            } finally { c.rollback(); }
        }
    }

    @Test void timestampWatermarkMissesOlderTimestampThatCommitsLate() throws SQLException {
        try (var older=open();var newer=open();var consumer=open()) {
            older.setAutoCommit(false);
            newer.setAutoCommit(false);
            try {
                try (var a=older.createStatement();var b=newer.createStatement()) {
                    a.executeUpdate("INSERT INTO vm116_rt_change VALUES(1,TIMESTAMP '2026-01-01 10:00:00')");
                    b.executeUpdate("INSERT INTO vm116_rt_change VALUES(2,TIMESTAMP '2026-01-01 11:00:00')");
                }
                newer.commit();
                java.time.LocalDateTime watermark;
                try (var s=consumer.createStatement();var r=s.executeQuery("SELECT max(changed_at) FROM vm116_rt_change")) {
                    assertThat(r.next()).isTrue();
                    watermark=r.getObject(1,java.time.LocalDateTime.class);
                    assertThat(watermark).isEqualTo(java.time.LocalDateTime.of(2026,1,1,11,0));
                }
                assertThat(scalar(consumer,"SELECT count(*) FROM vm116_rt_change")).isEqualTo(1);
                older.commit();
                assertThat(scalar(consumer,"SELECT count(*) FROM vm116_rt_change")).isEqualTo(2);
                try (var q=consumer.prepareStatement("SELECT id FROM vm116_rt_change WHERE changed_at>? ORDER BY id")) {
                    q.setObject(1,watermark);
                    try (var rows=q.executeQuery()) { assertThat(ids(rows)).isEmpty(); }
                }
            } finally { older.rollback(); newer.rollback(); }
        }
    }

    private static void bindAdjustment(java.sql.CallableStatement call,long tenant,long id,int delta) throws SQLException {
        call.setLong(1,tenant);call.setLong(2,id);call.setBigDecimal(3,BigDecimal.valueOf(delta));
    }

    private static List<Long> ids(ResultSet rows) throws SQLException {
        var result=new ArrayList<Long>();
        while(rows.next())result.add(rows.getLong("id"));
        return result;
    }

    private static long scalar(Connection c,String sql) throws SQLException {
        try(var s=c.createStatement();var r=s.executeQuery(sql)) {
            assertThat(r.next()).isTrue();return r.getLong(1);
        }
    }
}
