package bg.hristomanov.education.typecontracts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Type;
import org.hibernate.cfg.Configuration;
import org.hibernate.type.SqlTypes;
import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.usertype.UserType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PGobject;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.util.BitSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Isolated PG17 type contracts; explicit test-only mappings, no global registry or Oracle runtime. */
@Testcontainers
class PostgresNativeDomainTypesIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static SessionFactory factory;
    private static final List<String> SQL = new CopyOnWriteArrayList<>();
    private static final Duration ELAPSED = Duration.ofSeconds(12, 345_678_000);

    /** Bounded 128-bit domain; b: alone represents empty, not SQL NULL. */
    public static class FlagsType implements UserType<BitSet> {
        private static final HexFormat HEX = HexFormat.of();

        @Override public int getSqlType() { return Types.VARCHAR; }
        @Override public Class<BitSet> returnedClass() { return BitSet.class; }
        @Override public boolean equals(BitSet x, BitSet y) { return Objects.equals(x, y); }
        @Override public int hashCode(BitSet value) { return Objects.hashCode(value); }
        @Override public boolean isMutable() { return true; }
        @Override public BitSet deepCopy(BitSet value) {
            return value == null ? null : (BitSet) value.clone();
        }

        static String encode(BitSet value) {
            if (value == null) return null;
            if (value.length() > 128) throw new IllegalArgumentException("Only 128 flags allowed");
            return "b:" + HEX.formatHex(value.toByteArray());
        }

        static BitSet decode(String value) {
            if (value == null) return null;
            if (!value.startsWith("b:") || value.length() > 34) {
                throw new IllegalArgumentException("Invalid flag encoding");
            }
            var flags = BitSet.valueOf(HEX.parseHex(value.substring(2)));
            if (!value.equals(encode(flags))) throw new IllegalArgumentException("Noncanonical flags");
            return flags;
        }

        @Override public BitSet nullSafeGet(ResultSet rs, int index, WrapperOptions options)
                throws SQLException {
            return decode(rs.getString(index));
        }

        @Override public void nullSafeSet(PreparedStatement st, BitSet value, int index,
                                          WrapperOptions options) throws SQLException {
            if (value == null) st.setNull(index, Types.VARCHAR);
            else st.setString(index, encode(value));
        }

        @Override public Serializable disassemble(BitSet value) { return encode(value); }
        @Override public BitSet assemble(Serializable cached, Object owner) {
            return decode((String) cached);
        }
        @Override public BitSet replace(BitSet detached, BitSet managed, Object owner) {
            return deepCopy(detached);
        }
    }

    /** Deliberately supports only finite, nonempty, discrete half-open ranges. */
    public record IntBand(int lower, int upperExclusive) implements Serializable {
        public IntBand {
            if (lower >= upperExclusive) throw new IllegalArgumentException("Expected lower < upper");
        }
    }

    public static class IntBandType implements UserType<IntBand> {
        private static final Pattern CANONICAL = Pattern.compile("\\[(-?\\d+),(-?\\d+)\\)");

        @Override public int getSqlType() { return Types.OTHER; }
        @Override public Class<IntBand> returnedClass() { return IntBand.class; }
        @Override public boolean equals(IntBand x, IntBand y) { return Objects.equals(x, y); }
        @Override public int hashCode(IntBand value) { return Objects.hashCode(value); }
        @Override public boolean isMutable() { return false; }
        @Override public IntBand deepCopy(IntBand value) { return value; }

        static PGobject bindValue(IntBand value) throws SQLException {
            var object = new PGobject();
            object.setType("int4range");
            object.setValue("[" + value.lower() + "," + value.upperExclusive() + ")");
            return object;
        }

        @Override public IntBand nullSafeGet(ResultSet rs, int index, WrapperOptions options)
                throws SQLException {
            var value = rs.getString(index);
            if (value == null) return null;
            var matcher = CANONICAL.matcher(value);
            if (!matcher.matches()) throw new SQLException("Unsupported int4range domain", "22000");
            return new IntBand(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
        }

        @Override public void nullSafeSet(PreparedStatement st, IntBand value, int index,
                                          WrapperOptions options) throws SQLException {
            if (value == null) st.setNull(index, Types.OTHER);
            else st.setObject(index, bindValue(value));
        }

        @Override public Serializable disassemble(IntBand value) { return value; }
        @Override public IntBand assemble(Serializable cached, Object owner) { return (IntBand) cached; }
        @Override public IntBand replace(IntBand detached, IntBand managed, Object owner) { return detached; }
    }

    @Entity(name = "NativeTypeRecord")
    @Table(name = "vm116_native_types")
    @DynamicUpdate
    public static class NativeTypeRecord {
        @Id Long id;
        @Version long version;

        @Type(FlagsType.class)
        @Column(name = "flags_code", length = 34)
        BitSet flags;

        @Type(IntBandType.class)
        @Column(name = "allowed_band", columnDefinition = "int4range")
        IntBand band;

        @JdbcTypeCode(SqlTypes.INET)
        @Column(name = "host_address", columnDefinition = "inet")
        InetAddress host;

        @JdbcTypeCode(SqlTypes.INTERVAL_SECOND)
        @Column(name = "elapsed", columnDefinition = "interval second(6)")
        Duration elapsed;

        protected NativeTypeRecord() {}
        NativeTypeRecord(long id) {
            this.id = id;
            flags = new BitSet();
            flags.set(2);
            band = new IntBand(10, 20);
            host = ipv4();
            elapsed = ELAPSED;
        }
    }

    private static InetAddress ipv4() {
        return address(new byte[]{(byte) 192, 0, 2, 5});
    }

    private static InetAddress ipv6() {
        return address(new byte[]{0x20, 1, 0x0d, (byte) 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5});
    }

    private static InetAddress address(byte[] bytes) {
        try { return InetAddress.getByAddress(bytes); }
        catch (UnknownHostException e) { throw new IllegalArgumentException(e); }
    }

    @BeforeAll static void setup() {
        var config = new Configuration().addAnnotatedClass(NativeTypeRecord.class);
        config.setProperty("hibernate.connection.url", POSTGRES.getJdbcUrl());
        config.setProperty("hibernate.connection.username", POSTGRES.getUsername());
        config.setProperty("hibernate.connection.password", POSTGRES.getPassword());
        config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        config.setProperty("hibernate.cache.use_second_level_cache", "false");
        config.setStatementInspector(sql -> { SQL.add(sql); return sql; });
        factory = config.buildSessionFactory();
        tx(s -> {
            s.doWork(c -> {
                try (var stmt = c.createStatement()) {
                    stmt.execute("""
                            alter table vm116_native_types add constraint ck_finite_band
                            check (allowed_band is null or
                                (not isempty(allowed_band) and not lower_inf(allowed_band)
                                  and not upper_inf(allowed_band)))
                            """);
                    stmt.execute("""
                            alter table vm116_native_types add constraint ck_host_only
                            check (host_address is null or masklen(host_address) =
                                case family(host_address) when 4 then 32 else 128 end)
                            """);
                }
            });
            for (long id = 1; id <= 7; id++) s.persist(new NativeTypeRecord(id));
        });
    }

    @AfterAll static void close() {
        if (factory != null) factory.close();
    }

    @Test void mutableTypeSnapshotsAndSerializedCacheValuesAreIndependent() {
        var type = new FlagsType();
        var original = new BitSet();
        original.set(2);
        var copy = type.deepCopy(original);
        var cached = type.disassemble(original);
        var assembled = type.assemble(cached, null);
        var merged = type.replace(original, null, null);
        original.set(90);
        assertThat(copy).isNotSameAs(original).isEqualTo(assembled).isEqualTo(merged);
        assertThat(copy.get(90)).isFalse();
        assembled.set(5);
        assertThat(type.assemble(cached, null).get(5)).isFalse();
        assertThat(type.assemble(null, null)).isNull();
        assertThat(FlagsType.encode(new BitSet())).isEqualTo("b:");
        assertThatThrownBy(() -> FlagsType.decode("b:00")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void inPlaceMutationUpdatesAndEqualReplacementDoesNot() {
        tx(s -> {
            var record = s.find(NativeTypeRecord.class, 1L);
            SQL.clear();
            record.flags.set(90);
            s.flush();
            assertThat(updates()).singleElement().satisfies(sql ->
                    assertThat(sql).contains("flags_code", "version")
                            .doesNotContain("allowed_band", "host_address", "elapsed"));
            assertThat(record.version).isEqualTo(1);
        });
        tx(s -> {
            var record = s.find(NativeTypeRecord.class, 1L);
            assertThat(record.flags.get(90)).isTrue();
            assertThat(record.version).isEqualTo(1);
            SQL.clear();
            record.flags = (BitSet) record.flags.clone();
            s.flush();
            assertThat(updates()).isEmpty();
            assertThat(record.version).isEqualTo(1);
        });
    }

    @Test void emptyFlagsAndNullHaveDifferentDatabaseRepresentations() {
        tx(s -> {
            s.find(NativeTypeRecord.class, 2L).flags.clear();
            s.find(NativeTypeRecord.class, 3L).flags = null;
        });
        tx(s -> {
            assertThat(s.find(NativeTypeRecord.class, 2L).flags).isEqualTo(new BitSet());
            assertThat(s.find(NativeTypeRecord.class, 3L).flags).isNull();
            assertThat(s.createNativeQuery("""
                    select flags_code from vm116_native_types where id=2
                    """, String.class).getSingleResult()).isEqualTo("b:");
            assertThat(s.createNativeQuery("""
                    select count(*) from vm116_native_types where id=3 and flags_code is null
                    """, Long.class).getSingleResult()).isEqualTo(1L);
        });
    }

    @Test void customRangeRoundTripsAndUsesHalfOpenOverlapSemantics() {
        tx(s -> {
            var record = s.find(NativeTypeRecord.class, 4L);
            assertThat(record.band).isEqualTo(new IntBand(10, 20));
            s.doWork(c -> {
                try (var q = c.prepareStatement("""
                        select cast(pg_typeof(allowed_band) as text),
                            allowed_band @> 10, allowed_band @> 20,
                            allowed_band && ?, allowed_band && ?
                        from vm116_native_types where id=4
                        """)) {
                    q.setObject(1, IntBandType.bindValue(new IntBand(19, 21)));
                    q.setObject(2, IntBandType.bindValue(new IntBand(20, 30)));
                    try (var rs = q.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getString(1)).isEqualTo("int4range");
                        assertThat(rs.getBoolean(2)).isTrue();
                        assertThat(rs.getBoolean(3)).isFalse();
                        assertThat(rs.getBoolean(4)).isTrue();
                        assertThat(rs.getBoolean(5)).isFalse();
                    }
                }
            });
            record.band = new IntBand(-5, 0);
        });
        tx(s -> assertThat(s.find(NativeTypeRecord.class, 4L).band).isEqualTo(new IntBand(-5, 0)));
    }

    @Test void postgresCanonicalizesDiscreteRangeAndCheckRejectsUnsupportedEmptyRange() {
        tx(s -> s.doWork(c -> {
            try (var q = c.prepareStatement("""
                    update vm116_native_types set allowed_band=cast(? as int4range) where id=5
                    """)) {
                q.setString(1, "(9,19]");
                assertThat(q.executeUpdate()).isEqualTo(1);
            }
        }));
        tx(s -> assertThat(s.find(NativeTypeRecord.class, 5L).band).isEqualTo(new IntBand(10, 20)));
        assertThatThrownBy(() -> tx(s -> s.doWork(c -> {
            try (var stmt = c.createStatement()) {
                stmt.executeUpdate("update vm116_native_types set allowed_band='empty'::int4range where id=5");
            }
        }))).satisfies(e -> assertSqlState(e, "23514"));
        tx(s -> assertThat(s.find(NativeTypeRecord.class, 5L).band).isEqualTo(new IntBand(10, 20)));
        assertThatThrownBy(() -> new IntBand(20, 20)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void builtInInetMappingPreservesHostsAndPrefixContractIsSeparate() {
        tx(s -> {
            var record = s.find(NativeTypeRecord.class, 6L);
            assertThat(record.host).isEqualTo(ipv4());
            s.doWork(c -> {
                try (var q = c.prepareStatement("""
                        select cast(pg_typeof(host_address) as text), family(host_address),
                               masklen(host_address), host_address <<= cast(? as inet),
                               masklen(cast(? as inet))
                        from vm116_native_types where id=6
                        """)) {
                    q.setString(1, "192.0.2.0/24");
                    q.setString(2, "192.0.2.5/24");
                    try (var rs = q.executeQuery()) {
                        assertThat(rs.next()).isTrue();
                        assertThat(rs.getString(1)).isEqualTo("inet");
                        assertThat(rs.getInt(2)).isEqualTo(4);
                        assertThat(rs.getInt(3)).isEqualTo(32);
                        assertThat(rs.getBoolean(4)).isTrue();
                        assertThat(rs.getInt(5)).isEqualTo(24);
                    }
                }
            });
            record.host = ipv6();
        });
        tx(s -> {
            assertThat(s.find(NativeTypeRecord.class, 6L).host).isEqualTo(ipv6());
            assertThat(s.createNativeQuery("select family(host_address) from vm116_native_types where id=6",
                    Integer.class).getSingleResult()).isEqualTo(6);
        });
        assertThatThrownBy(() -> tx(s -> s.doWork(c -> {
            try (var stmt = c.createStatement()) {
                stmt.executeUpdate("update vm116_native_types set host_address='192.0.2.5/24'::inet where id=6");
            }
        }))).satisfies(e -> assertSqlState(e, "23514"));
    }

    @Test void fixedSecondsDurationUsesIntervalWithMicrosecondPrecision() {
        tx(s -> {
            var record = s.find(NativeTypeRecord.class, 7L);
            assertThat(record.elapsed).isEqualTo(ELAPSED);
            s.doWork(c -> {
                try (var q = c.prepareStatement("""
                        select cast(pg_typeof(elapsed) as text), extract(epoch from elapsed)
                        from vm116_native_types where id=7
                        """); var rs = q.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString(1)).isEqualTo("interval");
                    assertThat(rs.getBigDecimal(2)).isEqualByComparingTo(new BigDecimal("12.345678"));
                }
            });
            record.elapsed = Duration.ofSeconds(0, 125_000_000);
        });
        tx(s -> assertThat(s.find(NativeTypeRecord.class, 7L).elapsed).isEqualTo(Duration.ofMillis(125)));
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
                .filter(sql -> sql.startsWith("update vm116_native_types ")).toList();
    }

    private static void tx(Consumer<Session> action) {
        try (var s = factory.openSession()) {
            var transaction = s.beginTransaction();
            try { action.accept(s); transaction.commit(); }
            finally { if (transaction.isActive()) transaction.rollback(); }
        }
    }
}
