package bg.hristomanov.education.sdd;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
class UC002BookIT extends ApiFixture {
    @UseCase(id="UC-002",scenario="MSS",businessRules={"UC-002 BR-001","UC-002 BR-002","UC-001 BR-002"})
    @Test void createsOwnedBookingAndAllowsAdjacentStay()throws Exception{
        seed("hotel-a","bob","A101","2027-01-08",START,"CONFIRMED");
        long id=created(book(ALICE,"A101",START,END,2));assertEquals(2,count());assertEquals("CONFIRMED",status(id));
        var row=db.queryForMap("SELECT tenant_id,owner_id,room_id,guests FROM sd_booking WHERE id=?",id);
        assertEquals("hotel-a",row.get("tenant_id"));assertEquals("alice",row.get("owner_id"));assertEquals("A101",row.get("room_id"));assertEquals(2,row.get("guests"));
    }
    @UseCase(id="UC-002",scenario="A1",businessRules={"UC-001 BR-001"})
    @Test void invalidStayCannotCreateBooking()throws Exception{
        failure(book(ALICE,"A101",START,START,2),400,"INVALID");failure(book(ALICE,"A101",START,END,5),400,"INVALID");
        failure(request(ALICE,"POST","/bookings","{\"roomId\":\"A101\",\"checkIn\":\"2027-01-10\",\"checkOut\":\"2027-01-12\",\"guests\":2.5}"),400,"INVALID");
        failure(request(ALICE,"POST","/bookings","{\"roomId\":\"A101\",\"checkIn\":\"2027-01-10\",\"checkOut\":\"2027-01-12\",\"guests\":\"2\"}"),400,"INVALID");
        assertEquals(0,count());
    }
    @UseCase(id="UC-002",scenario="A2",businessRules={"UC-002 BR-001","UC-002 BR-002","UC-001 BR-002"})
    @Test void overlapAndCapacityRejectWithoutExtraRow()throws Exception{
        seed("hotel-a","bob","A102",START,END,"CONFIRMED");
        failure(book(ALICE,"A102",START,END,2),409,"UNAVAILABLE");failure(book(ALICE,"A101",START,END,4),409,"UNAVAILABLE");
        assertEquals(1,count());assertEquals(1,confirmed());
    }
    @UseCase(id="UC-002",scenario="A2",businessRules={"UC-002 BR-001"})
    @Test void twoConcurrentHttpReservationsOnlyOneCommits()throws Exception{
        var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2);var lock=db.getDataSource().getConnection()){
            lock.setAutoCommit(false);
            try(var stmt=lock.prepareStatement("SELECT room_id FROM sd_room WHERE room_id=\u0027A102\u0027 FOR UPDATE");var rows=stmt.executeQuery()){assertTrue(rows.next());}
            var a=pool.submit(()->{gate.await();return book(ALICE,"A102",START,END,4);});
            var b=pool.submit(()->{gate.await();return book(BOB,"A102",START,END,4);});
            gate.countDown();
            // Hold the common row until both real HTTP requests are waiting for database locks.
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(7);int waiting=0;
            while(System.nanoTime()<deadline){
                waiting=db.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE pid<>pg_backend_pid() AND wait_event_type=\u0027Lock\u0027 AND lower(query) LIKE \u0027%sd_room%for update%\u0027",Integer.class);
                if(waiting>=2)break;Thread.sleep(25);
            }
            assertTrue(waiting>=2,"Both HTTP requests must wait on the room lock");
            assertFalse(a.isDone());assertFalse(b.isDone());lock.commit();
            System.out.println("SDD_REAL_LOCK_WAIT_PASS "+waiting);
            var replies=List.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));
            assertEquals(List.of(201,409),replies.stream().map(Reply::status).sorted().toList());
            created(replies.stream().filter(r->r.status()==201).findFirst().orElseThrow());
            failure(replies.stream().filter(r->r.status()==409).findFirst().orElseThrow(),409,"UNAVAILABLE");
        }
        assertEquals(1,count());assertEquals(1,confirmed());System.out.println("SDD_CONCURRENT_RESERVATION_PASS");
    }
    @UseCase(id="UC-002",scenario="A3",businessRules={"UC-002 BR-002"})
    @Test void foreignOrMissingRoomNotDisclosed()throws Exception{
        failure(book(ALICE,"B101",START,END,2),404,"NOT_FOUND");failure(book(ALICE,"NONE",START,END,2),404,"NOT_FOUND");assertEquals(0,count());
    }
    @UseCase(id="UC-002",scenario="A4",businessRules={"UC-002 BR-002"})
    @Test void missingIdentityCannotReserve()throws Exception{
        failure(book(null,"A101",START,END,2),401,"UNAUTHENTICATED");assertEquals(0,count());
    }
}
