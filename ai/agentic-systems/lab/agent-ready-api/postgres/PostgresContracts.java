package edu.agentready.pg;

import java.lang.reflect.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import static edu.agentready.pg.ImpactStore.*;

public final class PostgresContracts {
    static final Actor OWNER=new Actor("tenant-a","operator",Role.OWNER);
    static final Actor REVIEWER=new Actor("tenant-a","reviewer",Role.REVIEWER);
    static final Actor FOREIGN=new Actor("tenant-b","foreign",Role.OWNER);
    static final Actor FOREIGN_REVIEWER=new Actor("tenant-b","reviewer",Role.REVIEWER);
    static final Actor OTHER=new Actor("tenant-a","other",Role.OWNER);
    static final String SCHEMA_SQL;
    static {
        try{SCHEMA_SQL=Files.readString(Path.of("schema.sql"));}
        catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    static void eq(Object expected,Object actual){
        if(!Objects.equals(expected,actual))throw new AssertionError("expected "+expected+" got "+actual);
    }
    static void yes(boolean value){if(!value)throw new AssertionError("expected true");}
    @FunctionalInterface interface Action{void run()throws Exception;}
    @FunctionalInterface interface Work<T>{T run(Connection c)throws Exception;}
    static <T extends Throwable>T expect(Class<T> type,Action action)throws Exception{
        try{action.run();}catch(Throwable e){if(type.isInstance(e))return type.cast(e);throw new AssertionError("wrong exception",e);}
        throw new AssertionError("missing "+type.getName());
    }
    static void held(Reason reason,Action action)throws Exception{eq(reason,expect(Held.class,action).reason);}
    static final class TestClock extends Clock{
        final AtomicReference<Instant> now=new AtomicReference<>(Instant.parse("2026-10-07T10:00:00Z"));
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId zone){if(!zone.equals(ZoneOffset.UTC))throw new IllegalArgumentException();return this;}
        public Instant instant(){return now.get();}
        void advance(long seconds){now.updateAndGet(x->x.plusSeconds(seconds));}
    }
    static final class Fixture implements AutoCloseable{
        final String schema="aa51_"+UUID.randomUUID().toString().replace("-","");
        final TestClock clock=new TestClock();
        final ImpactStore store=new ImpactStore(clock);
        final String url,user,password;
        Fixture()throws Exception{
            url=Objects.requireNonNull(System.getenv("AA51_PG_URL"),"local disposable PG URL required");
            user=Objects.requireNonNull(System.getenv("AA51_PG_USER"));
            password=Objects.requireNonNull(System.getenv("AA51_PG_PASSWORD"));
            if(!url.matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]{1,5}/aa51"))
                throw new IllegalArgumentException("only local disposable aa51 database");
            try(Connection c=raw();Statement s=c.createStatement()){
                try(var r=s.executeQuery("SHOW server_version_num")){yes(r.next());int v=r.getInt(1);yes(v>=170000&&v<180000);}
                s.execute("CREATE SCHEMA "+schema);
            }
            try{try(Connection c=connection();Statement s=c.createStatement()){
                for(String command:SCHEMA_SQL.split(";"))if(!command.isBlank())s.execute(command);
                c.commit();
            }}catch(Exception e){close();throw e;}
        }
        Connection raw()throws SQLException{
            Properties p=new Properties();p.setProperty("user",user);p.setProperty("password",password);
            p.setProperty("connectTimeout","5");p.setProperty("socketTimeout","12");
            return DriverManager.getConnection(url,p);
        }
        Connection connection()throws SQLException{
            Connection c=raw();
            try{
                c.setSchema(schema);c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);c.setAutoCommit(false);
                try(var s=c.createStatement()){s.execute("SET LOCAL lock_timeout='8s'");s.execute("SET LOCAL statement_timeout='10s'");}
                return c;
            }catch(SQLException e){c.close();throw e;}
        }
        <T>T tx(Work<T> work)throws Exception{
            try(Connection c=connection()){
                try{T out=work.run(c);c.commit();return out;}
                catch(Exception|Error e){c.rollback();throw e;}
            }
        }
        Plan prepare()throws Exception{return tx(c->store.prepare(c,OWNER,17));}
        Plan approve(Plan p)throws Exception{return tx(c->store.approve(c,REVIEWER,p.id(),p.digest()));}
        Plan inspect(Plan p)throws Exception{return tx(c->store.inspect(c,OWNER,p.id()));}
        Receipt execute(Plan p)throws Exception{return tx(c->store.execute(c,OWNER,p.id(),p.digest()));}
        int scalar(String sql)throws Exception{
            return tx(c->{try(var s=c.createStatement();var r=s.executeQuery(sql)){yes(r.next());return r.getInt(1);}});
        }
        void sql(String sql)throws Exception{tx(c->{try(var s=c.createStatement()){s.execute(sql);}return null;});}
        void assertState(boolean destroyed,int depCount,int receipts,int version)throws Exception{
            eq(destroyed?1:0,scalar("SELECT count(*) FROM resources WHERE tenant='tenant-a' AND destroyed AND payload IS NULL"));
            eq(destroyed?0:1,scalar("SELECT count(*) FROM resources WHERE tenant='tenant-a' AND NOT destroyed AND payload='synthetic payload'"));
            eq(depCount,scalar("SELECT count(*) FROM dependencies WHERE tenant='tenant-a'"));
            eq(receipts,scalar("SELECT count(*) FROM receipts"));
            eq(version,scalar("SELECT version FROM resources WHERE tenant='tenant-a' AND id=17"));
            eq(1,scalar("SELECT count(*) FROM resources WHERE tenant='tenant-b' AND NOT destroyed AND payload='foreign synthetic payload'"));
            eq(1,scalar("SELECT count(*) FROM dependencies WHERE tenant='tenant-b'"));
        }
        @Override public void close()throws SQLException{
            if(!schema.matches("aa51_[0-9a-f]{32}"))throw new IllegalStateException("schema");
            try(Connection c=raw();Statement s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
    static int pid(Connection c)throws SQLException{
        try(var s=c.createStatement();var r=s.executeQuery("SELECT pg_backend_pid()")){r.next();return r.getInt(1);}
    }
    static void actualBlocked(Fixture f,int waiting,int blocker)throws Exception{
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        try(Connection c=f.raw();var p=c.prepareStatement("SELECT ? = ANY(pg_blocking_pids(?))")){
            p.setInt(1,blocker);p.setInt(2,waiting);
            do{
                try(var r=p.executeQuery()){r.next();if(r.getBoolean(1))return;}
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
            }while(System.nanoTime()-until<0);
        }
        throw new AssertionError("expected actual PostgreSQL blocker relationship");
    }

    static void testPrepareAndInspectExactBlastRadiusWithoutEffect()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.prepare();eq(State.PREPARED,p.state());eq(List.of(101,102),p.dependencies());
            eq("backup-fixture-1",p.backup());eq(1L,p.version());yes(p.digest().matches("[0-9a-f]{64}"));
            eq(p,f.tx(c->f.store.inspect(c,REVIEWER,p.id())));
            f.assertState(false,2,0,1);
        }
    }
    static void testUnlinkPreservesDataAndOtherDependency()throws Exception{
        try(var f=new Fixture()){
            yes(f.tx(c->f.store.unlink(c,OWNER,17,101)));
            eq(false,f.tx(c->f.store.unlink(c,OWNER,17,101)));
            f.assertState(false,1,0,2);eq(List.of(102),f.prepare().dependencies());
        }
    }
    static void testDestroyRequiresSeparateApprovalAndExactDigest()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.prepare();held(Reason.NOT_APPROVED,()->f.execute(p));
            held(Reason.DENIED,()->f.tx(c->f.store.approve(c,OWNER,p.id(),p.digest())));
            held(Reason.DENIED,()->f.tx(c->f.store.approve(c,new Actor("tenant-a","operator",Role.REVIEWER),p.id(),p.digest())));
            held(Reason.INVALID_PLAN,()->f.tx(c->f.store.approve(c,REVIEWER,p.id(),"0".repeat(64))));
            eq(State.PREPARED,f.inspect(p).state());f.assertState(false,2,0,1);
        }
    }
    static void testForeignTenantAndOtherOwnerCannotInspectApproveExecute()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.prepare();held(Reason.DENIED,()->f.tx(c->f.store.inspect(c,FOREIGN,p.id())));
            held(Reason.DENIED,()->f.tx(c->f.store.inspect(c,OTHER,p.id())));
            held(Reason.DENIED,()->f.tx(c->f.store.approve(c,FOREIGN_REVIEWER,p.id(),p.digest())));
            Plan a=f.approve(p);
            held(Reason.DENIED,()->f.tx(c->f.store.execute(c,OTHER,a.id(),a.digest())));
            held(Reason.DENIED,()->f.tx(c->f.store.execute(c,FOREIGN,a.id(),a.digest())));
            f.assertState(false,2,0,1);
        }
    }
    static void testApprovedPlanAppliesExactLocalEffectAndReplayAfterReopen()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare());eq("reviewer",p.approver());
            Receipt first=f.execute(p);eq(Outcome.APPLIED,first.outcome());eq(2,first.removedCount());
            var reopened=new ImpactStore(f.clock);
            Receipt replay=f.tx(c->reopened.execute(c,OWNER,p.id(),p.digest()));
            eq(Outcome.REPLAY,replay.outcome());eq(first.planId(),replay.planId());eq(2,replay.removedCount());
            eq(State.EXECUTED,f.inspect(p).state());f.assertState(true,0,1,2);
            held(Reason.INVALID_PLAN,()->f.tx(c->f.store.execute(c,OWNER,p.id(),"0".repeat(64))));
        }
    }
    static void testNewDependencyAfterApprovalBlocksExecution()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare());f.tx(c->{f.store.attach(c,OWNER,17,103);return null;});
            held(Reason.STALE,()->f.execute(p));eq(State.APPROVED,f.inspect(p).state());
            f.assertState(false,3,0,2);
        }
    }
    static void testUnlinkAndReattachSameRosterStillChangesVersion()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare());
            f.tx(c->{f.store.unlink(c,OWNER,17,101);f.store.attach(c,OWNER,17,101);return null;});
            eq(p.dependencies(),f.prepare().dependencies());
            held(Reason.STALE,()->f.execute(p));f.assertState(false,2,0,3);
        }
    }
    static void testExpiryAndBackupEvidenceAreRevalidated()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare());f.clock.advance(300);
            held(Reason.EXPIRED,()->f.execute(p));f.assertState(false,2,0,1);
        }
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare());f.tx(c->{f.store.invalidateBackup(c,OWNER,17);return null;});
            held(Reason.STALE,()->f.execute(p));
            Plan fresh=f.prepare();eq(null,fresh.backup());held(Reason.NO_BACKUP,()->f.approve(fresh));
            f.assertState(false,2,0,2);
        }
    }
    static void testReceiptConstraintFailureRollsBackEveryLocalWrite()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare());
            f.sql("ALTER TABLE receipts ADD CONSTRAINT fixture_fail CHECK (removed_count < 0)");
            SQLException error=expect(SQLException.class,()->f.execute(p));eq("23514",error.getSQLState());
            eq(State.APPROVED,f.inspect(p).state());f.assertState(false,2,0,1);
            f.sql("ALTER TABLE receipts DROP CONSTRAINT fixture_fail");
            eq(Outcome.APPLIED,f.execute(p).outcome());f.assertState(true,0,1,2);
        }
    }
    static void testConcurrentAttachFirstBlocksThenInvalidatesApprovedPlan()throws Exception{
        try(var f=new Fixture();Connection first=f.connection();var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Plan p=f.approve(f.prepare());
            f.store.attach(first,OWNER,17,103);int blocker=pid(first);
            var waiting=new CompletableFuture<Integer>();
            Future<Reason> second=pool.submit(()->{
                try(Connection c=f.connection()){
                    waiting.complete(pid(c));
                    try{f.store.execute(c,OWNER,p.id(),p.digest());c.rollback();throw new AssertionError("expected stale");}
                    catch(Held h){c.rollback();return h.reason;}
                }
            });
            try{actualBlocked(f,waiting.get(4,TimeUnit.SECONDS),blocker);first.commit();eq(Reason.STALE,second.get(6,TimeUnit.SECONDS));}
            finally{first.rollback();}
            f.assertState(false,3,0,2);
        }
    }
    static void testConcurrentDestroyFirstBlocksThenDeniesAttach()throws Exception{
        try(var f=new Fixture();Connection first=f.connection();var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Plan p=f.approve(f.prepare());
            eq(Outcome.APPLIED,f.store.execute(first,OWNER,p.id(),p.digest()).outcome());int blocker=pid(first);
            var waiting=new CompletableFuture<Integer>();
            Future<Reason> second=pool.submit(()->{
                try(Connection c=f.connection()){
                    waiting.complete(pid(c));
                    try{f.store.attach(c,OWNER,17,103);c.rollback();throw new AssertionError("expected destroyed");}
                    catch(Held h){c.rollback();return h.reason;}
                }
            });
            try{actualBlocked(f,waiting.get(4,TimeUnit.SECONDS),blocker);first.commit();eq(Reason.DESTROYED,second.get(6,TimeUnit.SECONDS));}
            finally{first.rollback();}
            f.assertState(true,0,1,2);
        }
    }
    static void testConcurrentExactExecuteProducesOneReceipt()throws Exception{
        try(var f=new Fixture();Connection first=f.connection();var pool=Executors.newVirtualThreadPerTaskExecutor()){
            Plan p=f.approve(f.prepare());
            eq(Outcome.APPLIED,f.store.execute(first,OWNER,p.id(),p.digest()).outcome());int blocker=pid(first);
            var waiting=new CompletableFuture<Integer>();
            Future<Receipt> second=pool.submit(()->{
                try(Connection c=f.connection()){
                    waiting.complete(pid(c));Receipt out=f.store.execute(c,OWNER,p.id(),p.digest());c.commit();return out;
                }
            });
            try{actualBlocked(f,waiting.get(4,TimeUnit.SECONDS),blocker);first.commit();
                Receipt replay=second.get(6,TimeUnit.SECONDS);eq(Outcome.REPLAY,replay.outcome());eq(2,replay.removedCount());}
            finally{first.rollback();}
            f.assertState(true,0,1,2);
        }
    }
    static void testChangedPlanBytesFailEvenWithOldApprovalDigest()throws Exception{
        try(var f=new Fixture()){
            Plan p=f.approve(f.prepare()); // synthetic stored data corruption, NOT a granted write path
            f.sql("UPDATE impact_plans SET dependency_roster='101' WHERE id='"+p.id()+"'");
            held(Reason.INVALID_PLAN,()->f.execute(p));f.assertState(false,2,0,1);
        }
    }

    private static final List<String> EXPECTED=List.of(
        "testPrepareAndInspectExactBlastRadiusWithoutEffect","testUnlinkPreservesDataAndOtherDependency",
        "testDestroyRequiresSeparateApprovalAndExactDigest","testForeignTenantAndOtherOwnerCannotInspectApproveExecute",
        "testApprovedPlanAppliesExactLocalEffectAndReplayAfterReopen","testNewDependencyAfterApprovalBlocksExecution",
        "testUnlinkAndReattachSameRosterStillChangesVersion","testExpiryAndBackupEvidenceAreRevalidated",
        "testReceiptConstraintFailureRollsBackEveryLocalWrite","testConcurrentAttachFirstBlocksThenInvalidatesApprovedPlan",
        "testConcurrentDestroyFirstBlocksThenDeniesAttach","testConcurrentExactExecuteProducesOneReceipt",
        "testChangedPlanBytesFailEvenWithOldApprovalDigest");
    public static void main(String[] args)throws Exception{
        Set<String> observed=new HashSet<>();
        for(Method m:PostgresContracts.class.getDeclaredMethods())
            if(m.getName().startsWith("test")&&Modifier.isStatic(m.getModifiers())&&m.getParameterCount()==0)observed.add(m.getName());
        eq(EXPECTED.size(),observed.size());eq(Set.copyOf(EXPECTED),observed);
        for(String name:EXPECTED){
            try{PostgresContracts.class.getDeclaredMethod(name).invoke(null);}
            catch(InvocationTargetException e){throw new AssertionError(name,e.getCause());}
            System.out.println("PASS "+name);
        }
        System.out.println("AI_S51_POSTGRES_PASS "+EXPECTED.size());
    }
}
