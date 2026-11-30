package bg.hristomanov.education.sql;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.PGConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.StringReader;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real PostgreSQL 17 correctness contracts, not Oracle or throughput benchmarks. */
@Testcontainers
class PostgresBulkImportIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static Connection open() throws SQLException {
        var c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try (var s=c.createStatement()) {
            s.execute("SET statement_timeout='20s'");
            s.execute("SET lock_timeout='15s'");
        } catch (SQLException failure) {
            c.close();
            throw failure;
        }
        return c;
    }

    @BeforeAll static void seed() throws SQLException {
        try(var c=open();var s=c.createStatement()) {
            s.execute("""
                CREATE TABLE vm116_bulk_state(tenant_id int NOT NULL, ref text NOT NULL,
                    revision bigint NOT NULL, amount int NOT NULL CHECK(amount>=0),
                    PRIMARY KEY(tenant_id,ref))
                """);
            s.execute("""
                INSERT INTO vm116_bulk_state VALUES
                (10,'existing',2,20),(10,'duplicate',1,10),
                (30,'keep',1,10),(30,'remove',1,20),(40,'other',1,30),
                (50,'A',3,30),(50,'B',1,10),(60,'A',9,90)
                """);
            s.execute("CREATE TABLE vm116_bulk_race(id int PRIMARY KEY,value int NOT NULL)");
            s.execute("CREATE TABLE vm116_bulk_csv(id int PRIMARY KEY,label text)");
            s.execute("CREATE TABLE vm116_bulk_csv_roundtrip(LIKE vm116_bulk_csv INCLUDING ALL)");
            s.execute("CREATE TABLE vm116_bulk_checked(id int PRIMARY KEY,amount int NOT NULL CHECK(amount>=0))");
            s.execute("CREATE TABLE vm116_bulk_owner(tenant_id int PRIMARY KEY)");
            s.execute("INSERT INTO vm116_bulk_owner VALUES (50),(70)");
            s.execute("CREATE TABLE vm116_bulk_import_receipt(tenant_id int NOT NULL,job_id text NOT NULL,fingerprint text NOT NULL,PRIMARY KEY(tenant_id,job_id))");
        }
    }

    @Test void conditionalConflictReturningDistinguishesChangedAndUnchangedRows() throws SQLException {
        String sql="""
            INSERT INTO vm116_bulk_state AS t(tenant_id,ref,revision,amount) VALUES(10,'existing',?,?)
            ON CONFLICT(tenant_id,ref) DO UPDATE SET revision=EXCLUDED.revision,amount=EXCLUDED.amount
            WHERE t.revision<EXCLUDED.revision
            RETURNING revision
            """;
        try(var c=open()) {
            assertThat(rows(c,sql,1,99)).isEmpty();
            assertThat(rows(c,sql,2,20)).isEmpty();
            assertThat(rows(c,sql,3,35)).containsExactly("3");
            assertThat(rows(c,"SELECT revision||':'||amount FROM vm116_bulk_state WHERE tenant_id=10 AND ref='existing'"))
                    .containsExactly("3:35");
            assertThat(rows(c,"""
                    INSERT INTO vm116_bulk_state VALUES(10,'existing',4,99)
                    ON CONFLICT(tenant_id,ref) DO NOTHING RETURNING revision
                    """)).isEmpty();
            // The following statement is a fresh RC read. No fake UPDATE just to RETURNING existing row.
            assertThat(number(c,"SELECT revision FROM vm116_bulk_state WHERE tenant_id=10 AND ref='existing'")).isEqualTo(3);
        }
    }

    @Test void duplicateInputCannotUpdateSameTargetTwiceInEitherPgUpsertOrMerge() throws SQLException {
        try(var c=open()) {
            assertThatThrownBy(() -> update(c,"""
                    INSERT INTO vm116_bulk_state VALUES(10,'duplicate',2,20),(10,'duplicate',3,30)
                    ON CONFLICT(tenant_id,ref) DO UPDATE SET revision=EXCLUDED.revision,amount=EXCLUDED.amount
                    """)).isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("21000"));
            assertThatThrownBy(() -> update(c,"""
                    MERGE INTO vm116_bulk_state t
                    USING (VALUES (10,'duplicate',2,20),(10,'duplicate',3,30)) s(tenant_id,ref,revision,amount)
                    ON t.tenant_id=s.tenant_id AND t.ref=s.ref
                    WHEN MATCHED THEN UPDATE SET revision=s.revision,amount=s.amount
                    """)).isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("21000"));
            assertThat(number(c,"SELECT revision FROM vm116_bulk_state WHERE tenant_id=10 AND ref='duplicate'")).isEqualTo(1);
        }
    }

    @Test void pg17MergeReportsActionsAndDeletesOnlyWithinAnExplicitCompleteSnapshotScope() throws SQLException {
        // This fixture represents a verified complete snapshot of tenant 30 only.
        // Never run NOT MATCHED BY SOURCE deletion for an incremental file or a failed/empty extract.
        try(var c=open()) {
            assertThat(rows(c,"""
                    MERGE INTO vm116_bulk_state t
                    USING (VALUES (30,'keep',2,15),(30,'new',1,25)) s(tenant_id,ref,revision,amount)
                    ON t.tenant_id=s.tenant_id AND t.ref=s.ref
                    WHEN MATCHED AND s.revision>t.revision THEN UPDATE SET revision=s.revision,amount=s.amount
                    WHEN NOT MATCHED BY TARGET THEN INSERT(tenant_id,ref,revision,amount)
                        VALUES(s.tenant_id,s.ref,s.revision,s.amount)
                    WHEN NOT MATCHED BY SOURCE AND t.tenant_id=30 THEN DELETE
                    RETURNING merge_action()||':'||t.ref
                    """)).containsExactlyInAnyOrder("UPDATE:keep","INSERT:new","DELETE:remove");
            assertThat(rows(c,"SELECT ref FROM vm116_bulk_state WHERE tenant_id=30 ORDER BY ref")).containsExactly("keep","new");
            assertThat(number(c,"SELECT count(*) FROM vm116_bulk_state WHERE tenant_id=40 AND ref='other'")).isEqualTo(1);
        }
    }

    @Test void concurrentAbsentKeyInsertIsHandledByOnConflictButNotPg17Merge() throws Exception {
        // Observe actual lock dependency before allowing first transaction to commit.
        assertThat(race(1,"""
                INSERT INTO vm116_bulk_race VALUES(1,20) ON CONFLICT(id) DO UPDATE SET value=EXCLUDED.value
                """)).isEqualTo("OK");
        assertThat(race(2,"""
                MERGE INTO vm116_bulk_race t USING (VALUES(2,20)) s(id,value) ON t.id=s.id
                WHEN MATCHED THEN UPDATE SET value=s.value
                WHEN NOT MATCHED THEN INSERT(id,value) VALUES(s.id,s.value)
                """)).isEqualTo("23505");
        try(var c=open()) {
            assertThat(rows(c,"SELECT value::text FROM vm116_bulk_race ORDER BY id")).containsExactly("20","10");
        }
    }

    private static String race(int id,String secondSql) throws Exception {
        try(var a=open();var b=open();var observer=open();var worker=Executors.newSingleThreadExecutor()) {
            a.setAutoCommit(false);
            long aPid=number(a,"SELECT pg_backend_pid()");
            long bPid=number(b,"SELECT pg_backend_pid()");
            update(a,"INSERT INTO vm116_bulk_race VALUES(?,10)",id);
            var result=worker.submit(() -> {
                try { update(b,secondSql);return "OK"; }
                catch(SQLException error) { return error.getSQLState(); }
            });
            try {
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
                boolean blocked=false;
                do {
                    blocked=number(observer,
                            "SELECT count(*) FROM unnest(pg_blocking_pids(CAST(? AS integer))) AS blockers(pid) WHERE pid=?",
                            bPid,aPid)==1;
                    if(!blocked&&!result.isDone()) Thread.sleep(10);
                } while(!blocked&&!result.isDone()&&System.nanoTime()<deadline);
                assertThat(blocked).as("actual lock wait on the first transaction").isTrue();
                a.commit();
                return result.get(10,TimeUnit.SECONDS);
            } finally { a.rollback(); }
        }
    }

    @Test void copyCsvRoundTripPreservesNullEmptyQuotesCommaNewlineAndUnicode() throws Exception {
        String csv="id,label\n1,\n2,\"\"\n3,\"comma,quote \"\"yes\"\"\nsecond line\"\n4,София\n";
        try(var c=open()) {
            var copy=c.unwrap(PGConnection.class).getCopyAPI();
            assertThat(copy.copyIn("COPY vm116_bulk_csv(id,label) FROM STDIN WITH (FORMAT csv,HEADER MATCH)",
                    new StringReader(csv))).isEqualTo(4);
            var out=new StringWriter();
            assertThat(copy.copyOut("COPY (SELECT id,label FROM vm116_bulk_csv ORDER BY id) TO STDOUT WITH (FORMAT csv,HEADER)",
                    out)).isEqualTo(4);
            assertThat(copy.copyIn("COPY vm116_bulk_csv_roundtrip(id,label) FROM STDIN WITH (FORMAT csv,HEADER MATCH)",
                    new StringReader(out.toString()))).isEqualTo(4);
            assertThat(number(c,"""
                    SELECT count(*) FROM vm116_bulk_csv a JOIN vm116_bulk_csv_roundtrip b USING(id)
                    WHERE a.label IS NOT DISTINCT FROM b.label
                    """)).isEqualTo(4);
            assertThat(number(c,"SELECT count(*) FROM vm116_bulk_csv WHERE id=1 AND label IS NULL")).isEqualTo(1);
            assertThat(number(c,"SELECT count(*) FROM vm116_bulk_csv WHERE id=2 AND label=''")).isEqualTo(1);
            assertThat(rows(c,"SELECT label FROM vm116_bulk_csv WHERE id>=3 ORDER BY id"))
                    .containsExactly("comma,quote \"yes\"\nsecond line","София");
        }
    }

    @Test void copyOnErrorIgnoreSkipsConversionErrorsButConstraintFailureStillNeedsRollback() throws Exception {
        try(var c=open()) {
            var copy=c.unwrap(PGConnection.class).getCopyAPI();
            c.setAutoCommit(false);
            try {
                assertThat(copy.copyIn("COPY vm116_bulk_checked FROM STDIN WITH (FORMAT csv,ON_ERROR ignore)",
                        new StringReader("1,10\n2,not-an-int\n3,30\n"))).isEqualTo(2);
                assertThat(number(c,"SELECT count(*) FROM vm116_bulk_checked")).isEqualTo(2);
                c.commit();
                assertThatThrownBy(() -> copy.copyIn("COPY vm116_bulk_checked FROM STDIN WITH (FORMAT csv,ON_ERROR ignore)",
                        new StringReader("4,40\n5,-1\n"))).isInstanceOfSatisfying(SQLException.class,
                        e->assertThat(e.getSQLState()).isEqualTo("23514"));
                assertThatThrownBy(() -> number(c,"SELECT count(*) FROM vm116_bulk_checked"))
                        .isInstanceOfSatisfying(SQLException.class,e->assertThat(e.getSQLState()).isEqualTo("25P02"));
            } finally { c.rollback(); }
            assertThat(rows(c,"SELECT id::text FROM vm116_bulk_checked ORDER BY id")).containsExactly("1","3");
            c.rollback();
        }
    }

    @Test void stagedImportDeduplicatesByRevisionAndReplaysWithoutOverwritingNewerState() throws Exception {
        String csv="1,A,2,20\n2,B,2,20\n3,B,3,30\n4,B,3,30\n5,C,1,5\n";
        try(var c=open()) {
            assertThat(importChunk(c,50,"job-1",csv,false)).isEqualTo(2);
            assertThat(importChunk(c,50,"job-1",csv,false)).isZero(); // durable receipt
            assertThat(importChunk(c,50,"job-2",csv,false)).isZero(); // version guard
            assertThat(rows(c,"SELECT ref||':'||revision||':'||amount FROM vm116_bulk_state WHERE tenant_id=50 ORDER BY ref"))
                    .containsExactly("A:3:30","B:3:30","C:1:5");
            assertThat(number(c,"SELECT count(*) FROM vm116_bulk_state WHERE tenant_id=60 AND ref='A' AND revision=9")).isEqualTo(1);
            assertThatThrownBy(() -> importChunk(c,50,"job-1","1,A,9,90\n",false))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Job identity conflict");
        }
    }

    @Test void stagedImportRejectsConflictingRevisionsAndRollsBackReceiptAndTargetOnFailure() throws Exception {
        try(var c=open();var observer=open()) {
            assertThatThrownBy(() -> importChunk(c,70,"bad","1,A,1,10\n2,A,1,11\n",false))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Conflicting input revision");
            assertThat(number(observer,"SELECT count(*) FROM vm116_bulk_import_receipt WHERE tenant_id=70")).isZero();
            assertThatThrownBy(() -> importChunk(c,70,"retry","1,A,1,10\n",true))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Injected before commit");
            assertThat(number(observer,"SELECT count(*) FROM vm116_bulk_state WHERE tenant_id=70")).isZero();
            assertThat(number(observer,"SELECT count(*) FROM vm116_bulk_import_receipt WHERE tenant_id=70")).isZero();
            assertThat(importChunk(c,70,"retry","1,A,1,10\n",false)).isEqualTo(1);
            assertThatThrownBy(() -> importChunk(c,70,"same-revision","1,A,1,11\n",false))
                    .isInstanceOf(IllegalStateException.class).hasMessage("Target revision conflict");
            assertThat(number(observer,"SELECT amount FROM vm116_bulk_state WHERE tenant_id=70 AND ref='A'")).isEqualTo(10);
            assertThat(number(observer,"SELECT count(*) FROM vm116_bulk_import_receipt WHERE tenant_id=70")).isEqualTo(1);
        }
    }

    /** Teaching chunk with exclusive per-tenant import owner; all target writers must cooperate for the conflict precheck. */
    private static int importChunk(Connection c,int tenant,String job,String csv,boolean fail) throws Exception {
        String hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        c.setAutoCommit(false);
        try {
            assertThat(number(c,"SELECT tenant_id FROM vm116_bulk_owner WHERE tenant_id=? FOR UPDATE",tenant)).isEqualTo(tenant);
            int claimed=update(c,"""
                    INSERT INTO vm116_bulk_import_receipt VALUES(?,?,?) ON CONFLICT(tenant_id,job_id) DO NOTHING
                    """,tenant,job,hash);
            if(claimed==0) {
                if(number(c,"SELECT count(*) FROM vm116_bulk_import_receipt WHERE tenant_id=? AND job_id=? AND fingerprint=?",tenant,job,hash)!=1)
                    throw new IllegalStateException("Job identity conflict");
                c.commit();
                return 0;
            }
            update(c,"CREATE TEMP TABLE vm116_stage(line_no int PRIMARY KEY,ref text NOT NULL,revision bigint NOT NULL CHECK(revision>0),amount int NOT NULL CHECK(amount>=0)) ON COMMIT DROP");
            c.unwrap(PGConnection.class).getCopyAPI().copyIn("COPY vm116_stage FROM STDIN WITH (FORMAT csv)",new StringReader(csv));
            if(number(c,"SELECT count(*) FROM (SELECT ref,revision FROM vm116_stage GROUP BY ref,revision HAVING count(DISTINCT amount)>1) conflicts")!=0)
                throw new IllegalStateException("Conflicting input revision");
            if(number(c,"""
                    SELECT count(*) FROM vm116_stage s JOIN vm116_bulk_state t
                    ON t.tenant_id=? AND t.ref=s.ref AND t.revision=s.revision
                    WHERE t.amount<>s.amount
                    """,tenant)!=0)
                throw new IllegalStateException("Target revision conflict");
            int changed=update(c,"""
                    INSERT INTO vm116_bulk_state AS t(tenant_id,ref,revision,amount)
                    SELECT ?,ref,revision,amount FROM (
                        SELECT ref,revision,amount,row_number() OVER(PARTITION BY ref ORDER BY revision DESC,line_no DESC) rn
                        FROM vm116_stage
                    ) ranked WHERE rn=1 ORDER BY ref
                    ON CONFLICT(tenant_id,ref) DO UPDATE SET revision=EXCLUDED.revision,amount=EXCLUDED.amount
                    WHERE t.revision<EXCLUDED.revision
                    """,tenant);
            if(fail) throw new IllegalStateException("Injected before commit");
            c.commit();
            return changed;
        } finally {
            // Never restore autocommit if rollback itself failed.
            c.rollback();
            c.setAutoCommit(true);
        }
    }

    private static List<String> rows(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);
            try(var r=q.executeQuery()) {
                var out=new ArrayList<String>();while(r.next())out.add(r.getString(1));return out;
            }
        }
    }
    private static long number(Connection c,String sql,Object... args) throws SQLException {
        var result=rows(c,sql,args);assertThat(result).hasSize(1);return Long.parseLong(result.getFirst());
    }
    private static int update(Connection c,String sql,Object... args) throws SQLException {
        try(var q=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++)q.setObject(i+1,args[i]);return q.executeUpdate();
        }
    }
}
