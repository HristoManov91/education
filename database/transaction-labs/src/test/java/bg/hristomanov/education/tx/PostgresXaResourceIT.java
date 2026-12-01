package bg.hristomanov.education.tx;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.postgresql.xa.PGXADataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.XAConnection;
import javax.transaction.xa.XAResource;
import javax.transaction.xa.Xid;
import java.nio.ByteBuffer;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Raw XAResource participant protocol with real pgJDBC and PG17.
 * NOT a JTA manager, durable coordinator, crash/restart test, or global snapshot.
 */
@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class PostgresXaResourceIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                    .withCommand("postgres","-c","max_prepared_transactions=8",
                            "-c","fsync=on","-c","synchronous_commit=on","-c","full_page_writes=on");

    @BeforeAll static void seed() throws SQLException {
        try(var c=DriverManager.getConnection(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword());
            var s=c.createStatement()) {
            assertThat(c.getMetaData().getDatabaseMajorVersion()).isEqualTo(17);
            try(var rs=s.executeQuery("select current_setting('max_prepared_transactions')::int")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1)).isEqualTo(8);
            }
            s.execute("create table edu_ad_xa(id int primary key, amount int not null)");
            s.execute("insert into edu_ad_xa values(1,100),(2,100),(3,100)");
        }
    }

    private static PGXADataSource source() {
        var ds=new PGXADataSource();
        ds.setURL(POSTGRES.getJdbcUrl());
        ds.setUser(POSTGRES.getUsername());
        ds.setPassword(POSTGRES.getPassword());
        return ds;
    }

    @Test void preparedBranchCanBeRecoveredAndCommittedThroughFreshXaHandle() throws Exception {
        Xid xid=branch(UUID.randomUUID(),1);
        try {
            prepare(xid,1,80);
            assertThat(amount(1)).isEqualTo(100);
            try(var handle=new Handle()) {
                assertThat(recover(handle.resource(),xid)).isTrue();
                handle.resource().commit(xid,false);
                assertThat(recover(handle.resource(),xid)).isFalse();
            }
            assertThat(amount(1)).isEqualTo(80);
        } finally { cleanup(xid); }
    }

    @Test void twoPreparedBranchesWithSameGlobalIdCanBeRecoveredAndRolledBack() throws Exception {
        UUID global=UUID.randomUUID();
        Xid debit=branch(global,1);
        Xid credit=branch(global,2);
        try {
            // Two independent prepared branches in one disposable database, not two RMs.
            prepare(debit,2,70);
            prepare(credit,3,130);
            assertThat(amount(2)).isEqualTo(100);
            assertThat(amount(3)).isEqualTo(100);
            try(var handle=new Handle()) {
                assertThat(recover(handle.resource(),debit)).isTrue();
                assertThat(recover(handle.resource(),credit)).isTrue();
                handle.resource().rollback(debit);
                handle.resource().rollback(credit);
                assertThat(recover(handle.resource(),debit)).isFalse();
                assertThat(recover(handle.resource(),credit)).isFalse();
            }
            assertThat(amount(2)).isEqualTo(100);
            assertThat(amount(3)).isEqualTo(100);
        } finally {
            try { cleanup(debit); }
            finally { cleanup(credit); }
        }
    }

    private static void prepare(Xid xid,int id,int nextAmount) throws Exception {
        try(var handle=new Handle();var c=handle.connection().getConnection()) {
            var resource=handle.resource();
            resource.start(xid,XAResource.TMNOFLAGS);
            try(var ps=c.prepareStatement("update edu_ad_xa set amount=? where id=?")) {
                ps.setInt(1,nextAmount);ps.setInt(2,id);
                assertThat(ps.executeUpdate()).isEqualTo(1);
            }
            resource.end(xid,XAResource.TMSUCCESS);
            assertThat(resource.prepare(xid)).isEqualTo(XAResource.XA_OK);
        }
    }

    private static int amount(int id) throws SQLException {
        try(var c=DriverManager.getConnection(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword());
            var ps=c.prepareStatement("select amount from edu_ad_xa where id=?")) {
            ps.setInt(1,id);
            try(var rs=ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getInt(1);
            }
        }
    }

    private static boolean recover(XAResource resource,Xid expected) throws Exception {
        return Arrays.stream(resource.recover(XAResource.TMSTARTRSCAN | XAResource.TMENDRSCAN))
                .anyMatch(xid -> xid.getFormatId()==expected.getFormatId()
                        && Arrays.equals(xid.getGlobalTransactionId(),expected.getGlobalTransactionId())
                        && Arrays.equals(xid.getBranchQualifier(),expected.getBranchQualifier()));
    }

    private static void cleanup(Xid xid) throws Exception {
        try(var handle=new Handle()) {
            // Only our disposable test branch, and only if still prepared.
            // Never make this rollback decision for an unknown production XID.
            if(recover(handle.resource(),xid)) handle.resource().rollback(xid);
        }
    }

    private static Xid branch(UUID global,int branch) {
        byte[] globalBytes=ByteBuffer.allocate(16)
                .putLong(global.getMostSignificantBits()).putLong(global.getLeastSignificantBits()).array();
        byte[] branchBytes=ByteBuffer.allocate(4).putInt(branch).array();
        return new Xid() {
            @Override public int getFormatId() { return 0x454455; }
            @Override public byte[] getGlobalTransactionId() { return globalBytes.clone(); }
            @Override public byte[] getBranchQualifier() { return branchBytes.clone(); }
        };
    }

    // XAConnection is not AutoCloseable, so make physical ownership explicit.
    private static final class Handle implements AutoCloseable {
        private final XAConnection connection;
        Handle() throws SQLException { connection=source().getXAConnection(); }
        XAConnection connection() { return connection; }
        XAResource resource() throws SQLException { return connection.getXAResource(); }
        @Override public void close() throws SQLException { connection.close(); }
    }
}
