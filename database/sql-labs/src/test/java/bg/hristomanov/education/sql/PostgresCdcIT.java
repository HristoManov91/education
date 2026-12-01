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
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Actual PG17 WAL logical decoding with the example test_decoding plugin.
 * Not a Debezium, Kafka, or Oracle connector integration test.
 */
@Testcontainers
class PostgresCdcIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                    .withCommand("postgres", "-c", "wal_level=logical",
                            "-c", "max_replication_slots=8", "-c", "max_wal_senders=8");

    private record Change(String lsn, String xid, String data) {}

    private static Connection open() throws SQLException {
        var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try (var s = c.createStatement()) {
            s.execute("SET statement_timeout='15s'");
            s.execute("SET lock_timeout='5s'");
        } catch (SQLException failure) {
            c.close();
            throw failure;
        }
        return c;
    }

    @BeforeAll static void seed() throws SQLException {
        try (var c = open(); var s = c.createStatement()) {
            s.execute("CREATE TABLE vm116_cdc_item(id int PRIMARY KEY, value text NOT NULL)");
            s.execute("CREATE TABLE vm116_cdc_order(id int PRIMARY KEY, status text NOT NULL)");
            s.execute("CREATE TABLE vm116_cdc_outbox(event_id text PRIMARY KEY, aggregate_id int NOT NULL, payload text NOT NULL)");
            s.execute("CREATE TABLE vm116_cdc_default(id int PRIMARY KEY, value text NOT NULL)");
            s.execute("CREATE TABLE vm116_cdc_full(id int PRIMARY KEY, value text NOT NULL)");
            s.execute("ALTER TABLE vm116_cdc_full REPLICA IDENTITY FULL");
            s.execute("INSERT INTO vm116_cdc_default VALUES (1,'old_default')");
            s.execute("INSERT INTO vm116_cdc_full VALUES (1,'old_full')");
            s.execute("CREATE TABLE vm116_cdc_replay(id int PRIMARY KEY)");
            s.execute("CREATE TABLE vm116_cdc_late(id int PRIMARY KEY)");
            s.execute("""
                CREATE TABLE vm116_cdc_inbox(event_id text PRIMARY KEY, aggregate_id int NOT NULL,
                    revision bigint NOT NULL, deleted boolean NOT NULL, value text)
                """);
            s.execute("""
                CREATE TABLE vm116_cdc_projection(aggregate_id int PRIMARY KEY, revision bigint NOT NULL,
                    deleted boolean NOT NULL, value text, CHECK(deleted=(value IS NULL)))
                """);
            s.execute("CREATE TABLE vm116_cdc_audited(id int PRIMARY KEY, value int NOT NULL)");
            s.execute("""
                CREATE TABLE vm116_cdc_audit(audit_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                    item_id int NOT NULL, operation text NOT NULL, old_value int, new_value int,
                    db_actor text NOT NULL, claimed_actor text, observed_at timestamptz NOT NULL)
                """);
            s.execute("""
                CREATE FUNCTION vm116_cdc_audit_row() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                  INSERT INTO vm116_cdc_audit(item_id,operation,old_value,new_value,db_actor,claimed_actor,observed_at)
                  VALUES (CASE WHEN TG_OP='DELETE' THEN OLD.id ELSE NEW.id END,TG_OP,
                    CASE WHEN TG_OP='INSERT' THEN NULL ELSE OLD.value END,
                    CASE WHEN TG_OP='DELETE' THEN NULL ELSE NEW.value END,
                    session_user, NULLIF(current_setting('education.audit_actor',true),''), clock_timestamp());
                  RETURN NULL;
                END $$
                """);
            s.execute("""
                CREATE TRIGGER vm116_cdc_audit_trg AFTER INSERT OR UPDATE OR DELETE ON vm116_cdc_audited
                FOR EACH ROW EXECUTE FUNCTION vm116_cdc_audit_row()
                """);
        }
    }

    @Test void onlyCommittedSourceDmlAppearsInNonStreamingDecoder() throws SQLException {
        try (var reader = open(); var writer = open()) {
            slot(reader, "vm116_cdc_commit");
            writer.setAutoCommit(false);
            try {
                update(writer, "INSERT INTO vm116_cdc_item VALUES (1,'initial')");
                assertThat(table(peek(reader,"vm116_cdc_commit"),"vm116_cdc_item")).isEmpty();
                writer.commit();

                update(writer, "UPDATE vm116_cdc_item SET value='committed' WHERE id=1");
                writer.commit();

                update(writer, "INSERT INTO vm116_cdc_item VALUES (2,'rolled_back')");
                writer.rollback();

                update(writer, "DELETE FROM vm116_cdc_item WHERE id=1");
                writer.commit();
            } finally { writer.rollback(); }
            var records = table(peek(reader,"vm116_cdc_commit"), "vm116_cdc_item");
            assertThat(records).hasSize(3);
            assertThat(records.get(0).data()).contains(": INSERT:", "initial");
            assertThat(records.get(1).data()).contains(": UPDATE:", "committed");
            assertThat(records.get(2).data()).contains(": DELETE:", "id[integer]:1");
            assertThat(records).noneMatch(x -> x.data().contains("rolled_back"));
        }
    }

    @Test void businessRowAndOutboxShareCommittedTransactionAndRollbackRemovesBoth() throws SQLException {
        try (var reader = open(); var writer = open()) {
            slot(reader,"vm116_cdc_outbox_slot");
            writer.setAutoCommit(false);
            try {
                update(writer,"INSERT INTO vm116_cdc_order VALUES (1,'APPROVED')");
                update(writer,"INSERT INTO vm116_cdc_outbox VALUES ('event-1',1,'approved')");
                writer.commit();
                update(writer,"INSERT INTO vm116_cdc_order VALUES (2,'APPROVED')");
                update(writer,"INSERT INTO vm116_cdc_outbox VALUES ('event-rollback',2,'approved')");
                writer.rollback();
            } finally { writer.rollback(); }
            var all = peek(reader,"vm116_cdc_outbox_slot");
            var business = table(all,"vm116_cdc_order");
            var outbox = table(all,"vm116_cdc_outbox");
            assertThat(business).hasSize(1);
            assertThat(outbox).hasSize(1);
            assertThat(outbox.getFirst().data()).contains("event-1");
            assertThat(outbox.getFirst().xid()).isEqualTo(business.getFirst().xid());
            String xid=business.getFirst().xid();
            assertThat(all.stream().filter(x -> Objects.equals(xid,x.xid())).map(Change::data).toList())
                    .hasSize(4).satisfies(rows -> {
                        assertThat(rows.getFirst()).startsWith("BEGIN");
                        assertThat(rows.get(1)).contains("vm116_cdc_order: INSERT");
                        assertThat(rows.get(2)).contains("vm116_cdc_outbox: INSERT");
                        assertThat(rows.getLast()).startsWith("COMMIT");
                    });
        }
    }

    @Test void replicaIdentityControlsOldValuesAvailableOnDelete() throws SQLException {
        try(var reader=open();var writer=open()) {
            slot(reader,"vm116_cdc_identity");
            update(writer,"DELETE FROM vm116_cdc_default WHERE id=1");
            update(writer,"DELETE FROM vm116_cdc_full WHERE id=1");
            var all=peek(reader,"vm116_cdc_identity");
            var defaultDelete=table(all,"vm116_cdc_default");
            var fullDelete=table(all,"vm116_cdc_full");
            assertThat(defaultDelete).hasSize(1);
            assertThat(fullDelete).hasSize(1);
            assertThat(defaultDelete.getFirst().data()).contains(": DELETE:", "id[integer]:1")
                    .doesNotContain("old_default");
            assertThat(fullDelete.getFirst().data()).contains(": DELETE:", "id[integer]:1", "old_full");
        }
    }

    @Test void peekReplaysWithoutConfirmationWhileGetConsumesAndTemporarySlotClosesWithSession() throws Exception {
        String name="vm116_cdc_replay_slot";
        try(var reader=open();var writer=open()) {
            slot(reader,name);
            String baseline=confirmed(reader,name);
            update(writer,"INSERT INTO vm116_cdc_replay VALUES (1)");
            var first=table(peek(reader,name),"vm116_cdc_replay");
            assertThat(first).hasSize(1);
            assertThat(table(peek(reader,name),"vm116_cdc_replay")).isEqualTo(first);
            assertThat(confirmed(reader,name)).isEqualTo(baseline);
            // Isolated fixture: no sink work between peek and get. Do not copy
            // this unbounded get call as an external consumer acknowledgement algorithm.
            assertThat(table(decode(reader,name,true),"vm116_cdc_replay")).isEqualTo(first);
            assertThat(scalar(reader,"SELECT pg_wal_lsn_diff(CAST(? AS pg_lsn),CAST(? AS pg_lsn))",
                    confirmed(reader,name),baseline)).isPositive();
            assertThat(table(peek(reader,name),"vm116_cdc_replay")).isEmpty();
            assertThat(scalar(reader,"SELECT count(*) FROM pg_replication_slots WHERE slot_name=? AND temporary",name)).isEqualTo(1);
        }
        try(var observer=open()) {
            // JDBC close sends termination; server backend cleanup is asynchronous.
            // Observe eventual absence of the temporary slot, not a race with close().
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            long remaining;
            do {
                remaining=scalar(observer,"SELECT count(*) FROM pg_replication_slots WHERE slot_name=?",name);
                if(remaining==0) break;
                if(System.nanoTime()>=deadline) break;
                Thread.sleep(20);
            } while(true);
            assertThat(remaining).as("temporary slot released by terminated backend").isZero();
        }
    }

    @Test void commitOrderedDecodingDoesNotLoseOlderIdThatCommitsAfterNewerId() throws SQLException {
        try(var reader=open();var older=open();var newer=open()) {
            slot(reader,"vm116_cdc_late_slot");
            older.setAutoCommit(false);
            try {
                update(older,"INSERT INTO vm116_cdc_late VALUES (1)");
                update(newer,"INSERT INTO vm116_cdc_late VALUES (2)");
                var first=table(decode(reader,"vm116_cdc_late_slot",true),"vm116_cdc_late");
                assertThat(first).hasSize(1);
                assertThat(first.getFirst().data()).contains("id[integer]:2");
                older.commit();
                var later=table(decode(reader,"vm116_cdc_late_slot",true),"vm116_cdc_late");
                assertThat(later).hasSize(1);
                assertThat(later.getFirst().data()).contains("id[integer]:1");
                assertThat(scalar(newer,"SELECT count(*) FROM vm116_cdc_late WHERE id>2")).isZero();
                assertThat(scalar(newer,"SELECT count(*) FROM vm116_cdc_late")).isEqualTo(2);
            } finally { older.rollback(); }
        }
    }

    // Synthetic FULL-STATE envelope, not a parsed Debezium record.
    private record Event(String id,int aggregate,long revision,boolean deleted,String value) {}
    private enum Outcome { APPLIED, DUPLICATE, STALE_OR_SAME }

    @Test void fullStateProjectionDedupesReplayAndKeepsDeleteVersionAgainstStaleResurrection() throws SQLException {
        try(var sink=open()) {
            var v1=new Event("100-v1",100,1,false,"draft");
            var v2=new Event("100-v2",100,2,false,"approved");
            var v3=new Event("100-v3",100,3,true,null);
            assertThat(apply(sink,v2,false)).isEqualTo(Outcome.APPLIED);
            assertThat(apply(sink,v2,false)).isEqualTo(Outcome.DUPLICATE);
            assertThat(apply(sink,v1,false)).isEqualTo(Outcome.STALE_OR_SAME);
            assertThat(apply(sink,v3,false)).isEqualTo(Outcome.APPLIED);
            assertThat(apply(sink,new Event("100-late-copy",100,2,false,"approved"),false))
                    .isEqualTo(Outcome.STALE_OR_SAME);
            assertThat(scalar(sink,"SELECT count(*) FROM vm116_cdc_projection WHERE aggregate_id=100 AND revision=3 AND deleted AND value IS NULL"))
                    .isEqualTo(1);
            // Same event id but different content is a contract violation, not a benign duplicate.
            assertThatThrownBy(() -> apply(sink,new Event("100-v2",100,2,false,"different"),false))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Event identity conflict");
            // Another ID with a conflicting current revision is not silently accepted.
            assertThatThrownBy(() -> apply(sink,new Event("100-v3-conflict",100,3,false,"alive"),false))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Revision conflict");
            assertThat(scalar(sink,"SELECT count(*) FROM vm116_cdc_inbox WHERE aggregate_id=100")).isEqualTo(4);
        }
    }

    @Test void rollbackBetweenInboxClaimAndProjectionAllowsSafeReplay() throws SQLException {
        try(var sink=open();var observer=open()) {
            var event=new Event("101-v1",101,1,false,"created");
            assertThatThrownBy(() -> apply(sink,event,true)).isInstanceOf(IllegalStateException.class)
                    .hasMessage("Injected failure after claim");
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_inbox WHERE event_id='101-v1'")).isZero();
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_projection WHERE aggregate_id=101")).isZero();
            assertThat(apply(sink,event,false)).isEqualTo(Outcome.APPLIED);
            // Simulated lost external acknowledgement after local commit.
            assertThat(apply(sink,event,false)).isEqualTo(Outcome.DUPLICATE);
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_projection WHERE aggregate_id=101 AND revision=1 AND value='created'")).isEqualTo(1);
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_inbox WHERE event_id='101-v1'")).isEqualTo(1);
        }
    }

    /** Caller passes an owned auto-commit connection. Single local transaction, not a Kafka XA transaction. */
    private static Outcome apply(Connection c,Event e,boolean failAfterClaim) throws SQLException {
        c.setAutoCommit(false);
        try {
            int claimed=update(c,"""
                    INSERT INTO vm116_cdc_inbox(event_id,aggregate_id,revision,deleted,value)
                    VALUES (?,?,?,?,?) ON CONFLICT(event_id) DO NOTHING
                    """,e.id(),e.aggregate(),e.revision(),e.deleted(),e.value());
            if(claimed==0) {
                if(scalar(c,"""
                    SELECT count(*) FROM vm116_cdc_inbox WHERE event_id=? AND aggregate_id=?
                    AND revision=? AND deleted=? AND value IS NOT DISTINCT FROM ?
                    """,e.id(),e.aggregate(),e.revision(),e.deleted(),e.value())!=1)
                    throw new IllegalStateException("Event identity conflict");
                c.commit();
                return Outcome.DUPLICATE;
            }
            if(failAfterClaim) throw new IllegalStateException("Injected failure after claim");
            int changed=update(c,"""
                    INSERT INTO vm116_cdc_projection AS p(aggregate_id,revision,deleted,value)
                    VALUES (?,?,?,?) ON CONFLICT(aggregate_id) DO UPDATE
                    SET revision=EXCLUDED.revision,deleted=EXCLUDED.deleted,value=EXCLUDED.value
                    WHERE p.revision<EXCLUDED.revision
                    """,e.aggregate(),e.revision(),e.deleted(),e.value());
            if(changed==0 && scalar(c,"""
                    SELECT count(*) FROM vm116_cdc_projection WHERE aggregate_id=? AND revision=?
                    AND (deleted<>? OR value IS DISTINCT FROM ?)
                    """,e.aggregate(),e.revision(),e.deleted(),e.value())!=0)
                throw new IllegalStateException("Revision conflict");
            c.commit();
            return changed==1?Outcome.APPLIED:Outcome.STALE_OR_SAME;
        } finally {
            // rollback also clears PostgreSQL failed-transaction state; never commit failed partial work.
            try { c.rollback(); } finally { c.setAutoCommit(true); }
        }
    }

    @Test void rowAuditHandlesMultiRowDmlAndLocalActorDoesNotLeakAcrossTransactions() throws SQLException {
        try(var writer=open()) {
            writer.setAutoCommit(false);
            try {
                actor(writer,"alice");
                update(writer,"INSERT INTO vm116_cdc_audited VALUES (1,10),(2,20)");
                update(writer,"UPDATE vm116_cdc_audited SET value=value+1");
                update(writer,"UPDATE vm116_cdc_audited SET value=value+1");
                writer.commit();
                // Local application claim is reset; DB login remains separately recorded.
                update(writer,"DELETE FROM vm116_cdc_audited WHERE id=2");
                writer.commit();
                actor(writer,"rolled_back_actor");
                update(writer,"UPDATE vm116_cdc_audited SET value=99 WHERE id=1");
                writer.rollback();
            } finally { writer.rollback(); }
        }
        try(var observer=open()) {
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_audit")).isEqualTo(7);
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_audit WHERE claimed_actor='alice'")).isEqualTo(6);
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_audit WHERE operation='DELETE' AND claimed_actor IS NULL AND old_value=22 AND new_value IS NULL")).isEqualTo(1);
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_audit WHERE db_actor IS NOT NULL AND observed_at IS NOT NULL")).isEqualTo(7);
            assertThat(scalar(observer,"SELECT count(*) FROM vm116_cdc_audit WHERE claimed_actor='rolled_back_actor' OR new_value=99")).isZero();
            assertThat(scalar(observer,"SELECT value FROM vm116_cdc_audited WHERE id=1")).isEqualTo(12);
        }
    }

    private static void actor(Connection c,String name) throws SQLException {
        try(var q=c.prepareStatement("SELECT set_config('education.audit_actor',?,true)")) {
            q.setString(1,name);
            try(var r=q.executeQuery()) { assertThat(r.next()).isTrue(); }
        }
    }

    private static void slot(Connection c,String name) throws SQLException {
        // Temporary slot owns resources only for this reader session. No persistent slot in CI.
        try(var q=c.prepareStatement("SELECT slot_name FROM pg_create_logical_replication_slot(CAST(? AS name),'test_decoding',true)")) {
            q.setString(1,name);
            try(var r=q.executeQuery()) {
                assertThat(r.next()).isTrue();
                assertThat(r.getString(1)).isEqualTo(name);
            }
        }
    }

    private static List<Change> peek(Connection c,String name) throws SQLException {
        return decode(c,name,false);
    }

    private static List<Change> decode(Connection c,String name,boolean consume) throws SQLException {
        String fn=consume?"pg_logical_slot_get_changes":"pg_logical_slot_peek_changes";
        try(var q=c.prepareStatement("SELECT lsn::text,xid::text,data FROM "+fn+
                "(CAST(? AS name),NULL,NULL,'skip-empty-xacts','1','include-xids','1')")) {
            q.setString(1,name);
            try(var r=q.executeQuery()) {
                var out=new ArrayList<Change>();
                while(r.next())out.add(new Change(r.getString(1),r.getString(2),r.getString(3)));
                return out;
            }
        }
    }

    private static List<Change> table(List<Change> changes,String name) {
        return changes.stream().filter(x -> x.data().startsWith("table public."+name+":")).toList();
    }

    private static String confirmed(Connection c,String name) throws SQLException {
        try(var q=c.prepareStatement("SELECT confirmed_flush_lsn::text FROM pg_replication_slots WHERE slot_name=?")) {
            q.setString(1,name);
            try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();return r.getString(1); }
        }
    }

    private static int update(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
            return q.executeUpdate();
        }
    }

    private static long scalar(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
            try(var r=q.executeQuery()) { assertThat(r.next()).isTrue();return r.getLong(1); }
        }
    }
}
