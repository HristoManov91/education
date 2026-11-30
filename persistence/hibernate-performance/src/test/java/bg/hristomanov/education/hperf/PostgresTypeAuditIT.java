package bg.hristomanov.education.hperf;

import bg.hristomanov.education.typeaudit.TypeExamples.State;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class PostgresTypeAuditIT extends TypeAuditContract {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    @Override protected String jdbcUrl() { return POSTGRES.getJdbcUrl(); }
    @Override protected String username() { return POSTGRES.getUsername(); }
    @Override protected String password() { return POSTGRES.getPassword(); }

    @Test void nativeUuidAndTimestamptzExposeDifferentPhysicalContracts() throws SQLException {
        var id = create(State.NEW,null,FIRST);
        try (var c = DriverManager.getConnection(jdbcUrl(),username(),password());
             var s = c.createStatement()) {
            try (var ps = c.prepareStatement("""
                    select pg_typeof(id)::text, pg_column_size(id), observed_offset
                    from type_audit_record where id=?
                    """)) {
                ps.setObject(1,id);
                try (var r = ps.executeQuery()) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getString(1)).isEqualTo("uuid");
                    assertThat(r.getInt(2)).isEqualTo(16);
                    assertThat(r.getInt(3)).isEqualTo(FIRST.getOffset().getTotalSeconds());
                }
            }
            // Native PG timestamptz represents an instant, not the source offset.
            for (String zone : new String[]{"UTC","Europe/Sofia"}) {
                s.execute("set time zone '"+zone+"'");
                try (var r = s.executeQuery("""
                        select timestamptz '2026-10-25 03:30:00+03' as native_time,
                               extract(timezone from timestamptz '2026-10-25 03:30:00+03') as session_offset
                        """)) {
                    assertThat(r.next()).isTrue();
                    assertThat(r.getObject(1,OffsetDateTime.class).toInstant()).isEqualTo(FIRST.toInstant());
                    assertThat(r.getInt(2)).isEqualTo(zone.equals("UTC") ? 0 : 10800);
                }
            }
        }
    }

    @Test void fixedWidthScalarValuesAreMeasuredNotExtrapolatedToTableSize() throws SQLException {
        try (var c = DriverManager.getConnection(jdbcUrl(),username(),password());
             var s = c.createStatement();
             var r = s.executeQuery("""
                     select pg_column_size(1::smallint), pg_column_size(1::integer),
                            pg_column_size(1::bigint), pg_column_size('00000000-0000-0000-0000-000000000001'::uuid)
                     """)) {
            assertThat(r.next()).isTrue();
            assertThat(r.getInt(1)).isEqualTo(2);
            assertThat(r.getInt(2)).isEqualTo(4);
            assertThat(r.getInt(3)).isEqualTo(8);
            assertThat(r.getInt(4)).isEqualTo(16);
        }
    }
}
