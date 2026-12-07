package bg.hristomanov.education.rhe;
import org.junit.jupiter.api.*;
import org.postgresql.ds.PGSimpleDataSource;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.rhe.EventContract.*;
import static bg.hristomanov.education.rhe.BankEventProcessor.Outcome.*;

@Timeout(30)
class BankEventIT {
    static PGSimpleDataSource ds;
    static BankEventProcessor processor;
    static final Actor A=new Actor("tenant-a"),B=new Actor("tenant-b");
    @BeforeAll static void start()throws Exception{
        String url=System.getenv("RHE_DB_URL");assertNotNull(url,"Use bounded Compose runner");
        assertTrue(url.matches("jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/rhe"),"Only disposable loopback fixture accepted");
        ds=new PGSimpleDataSource();ds.setURL(url);ds.setUser("rhe");ds.setPassword("rhe-local-fixture");
        processor=new BankEventProcessor(ds);
        try(var c=ds.getConnection();var s=c.createStatement();var rs=s.executeQuery("SHOW server_version")){
            assertTrue(rs.next());assertTrue(rs.getString(1).startsWith("17."));
        }
    }
    @BeforeEach void reset()throws Exception{
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("TRUNCATE rhe_inbox,rhe_account");}
    }
    static String msg(String id,String type,String tenant,String account,long cents){
        return "{\"eventId\":\""+id+"\",\"version\":1,\"type\":\""+type+"\",\"tenant\":\""+tenant+"\",\"account\":\""+account+"\",\"cents\":"+cents+"}";
    }
    static String open(String id,String tenant){return msg(id,"ACCOUNT_OPENED",tenant,"a1",0);}
    static String invest(String id,String tenant,long cents){return msg(id,"FUNDS_INVESTED",tenant,"a1",cents);}
    long scalar(String sql,String...args)throws Exception{
        try(var c=ds.getConnection();var p=c.prepareStatement(sql)){
            for(int i=0;i<args.length;i++)p.setString(i+1,args[i]);
            try(var r=p.executeQuery()){assertTrue(r.next());return r.getLong(1);}
        }
    }
    long balance(String tenant)throws Exception{return scalar("SELECT invested_cents FROM rhe_account WHERE tenant=? AND account_id='a1'",tenant);}
    long inbox()throws Exception{return scalar("SELECT count(*) FROM rhe_inbox");}
    @Test void actualOutsideInAccountThenInvestmentAndReplay()throws Exception{
        assertEquals(APPLIED,processor.handle(A,open("e1","tenant-a")));
        assertEquals(APPLIED,processor.handle(A,invest("e2","tenant-a",15000)));
        assertEquals(REPLAY,processor.handle(A,invest("e2","tenant-a",15000)));
        assertEquals(15000,balance("tenant-a"));assertEquals(2,inbox());
    }
    @Test void conflictingPayloadWithSameIdentityCannotChangeEffect()throws Exception{
        processor.handle(A,open("e1","tenant-a"));processor.handle(A,invest("e2","tenant-a",100));
        assertThrows(IllegalStateException.class,()->processor.handle(A,invest("e2","tenant-a",200)));
        assertEquals(100,balance("tenant-a"));assertEquals(2,inbox());
    }
    @Test void missingAccountRollsBackInboxThenLegitimateRetryWorks()throws Exception{
        String event=invest("e2","tenant-a",15000);
        assertThrows(IllegalStateException.class,()->processor.handle(A,event));assertEquals(0,inbox());
        processor.handle(A,open("e1","tenant-a"));
        assertEquals(APPLIED,processor.handle(A,event));assertEquals(15000,balance("tenant-a"));assertEquals(2,inbox());
    }
    @Test void invalidAndForeignEventsHaveNoEffectAndTenantIdsAreIndependent()throws Exception{
        assertThrows(SecurityException.class,()->processor.handle(A,open("e1","tenant-b")));
        assertThrows(RuntimeException.class,()->processor.handle(A,invest("e2","tenant-a",-1)));assertEquals(0,inbox());
        processor.handle(A,open("e1","tenant-a"));processor.handle(B,open("e1","tenant-b"));
        processor.handle(A,invest("e2","tenant-a",100));processor.handle(B,invest("e2","tenant-b",200));
        assertEquals(100,balance("tenant-a"));assertEquals(200,balance("tenant-b"));assertEquals(4,inbox());
    }
    @Test void concurrentDuplicateCommitsEffectOnlyOnce()throws Exception{
        processor.handle(A,open("e1","tenant-a"));
        var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)){
            var a=pool.submit(()->{gate.await();return processor.handle(A,invest("e2","tenant-a",15000));});
            var b=pool.submit(()->{gate.await();return processor.handle(A,invest("e2","tenant-a",15000));});
            gate.countDown();
            assertEquals(Set.of(APPLIED,REPLAY),Set.of(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS)));
        }
        assertEquals(15000,balance("tenant-a"));assertEquals(2,inbox());
        System.out.println("RHE_PG_DUPLICATE_EFFECT_ONCE");
    }
    @Test void duplicateAccountDifferentEventRollsBackNewInboxClaim()throws Exception{
        processor.handle(A,open("e1","tenant-a"));
        SQLException failure=assertThrows(SQLException.class,()->processor.handle(A,open("e2","tenant-a")));
        assertEquals("23505",failure.getSQLState());assertEquals(1,inbox());assertEquals(0,balance("tenant-a"));
    }
}