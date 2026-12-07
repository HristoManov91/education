package bg.hristomanov.education.sdd;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.sdd.generated.Tables.SD_ROOM;
import static bg.hristomanov.education.sdd.generated.Tables.SD_BOOKING;
class PersistenceParityIT extends ApiFixture {
    @Entity(name="RoomRow") @Table(name="sd_room")
    public static class RoomRow {
        @Id @Column(name="room_id") String room;
        @Column(name="tenant_id") String tenant;
        @Column(name="capacity") int capacity;
    }
    @Entity(name="BookingRow") @Table(name="sd_booking")
    public static class BookingRow {
        @Id long id;
        @Column(name="tenant_id") String tenant;
        @Column(name="room_id") String room;
        @Column(name="check_in") LocalDate start;
        @Column(name="check_out") LocalDate end;
        String status;
    }
    @Test void generatedJooqTablesAndActualHibernateHqlAgreeWithIndependentOracle()throws Exception{
        assertEquals("sd_room",SD_ROOM.getName());assertEquals(LocalDate.class,SD_BOOKING.CHECK_IN.getType());
        seed("hotel-a","bob","A101","2027-01-08",START,"CONFIRMED");
        seed("hotel-a","alice","A102",START,END,"CONFIRMED");
        seed("hotel-b","eve","B101",START,END,"CANCELLED");
        var cfg=new Configuration().addAnnotatedClass(RoomRow.class).addAnnotatedClass(BookingRow.class)
            .setProperty("hibernate.connection.url",pg.getJdbcUrl()).setProperty("hibernate.connection.username",pg.getUsername())
            .setProperty("hibernate.connection.password",pg.getPassword()).setProperty("hibernate.hbm2ddl.auto","none");
        try(var sf=cfg.buildSessionFactory()){
            for(var actor:List.of(ALICE,EVE)){
                String tenant=actor.equals(ALICE)?"hotel-a":"hotel-b";
                for(int guests:List.of(2,4)){
                    List<String> expected=actor.equals(EVE)?List.of("B101"):guests==2?List.of("A101"):List.of();
                    List<String> hql=sf.fromTransaction(s->s.createSelectionQuery("""
                        select r.room from RoomRow r where r.tenant=:tenant and r.capacity>=:guests
                          and not exists (select b.id from BookingRow b where b.tenant=r.tenant and b.room=r.room
                            and b.status='CONFIRMED' and b.start<:end and b.end>:start)
                        order by r.room
                        """,String.class).setParameter("tenant",tenant).setParameter("guests",guests)
                        .setParameter("start",LocalDate.parse(START)).setParameter("end",LocalDate.parse(END)).getResultList());
                    assertEquals(expected,hql);rooms(search(actor,START,END,guests),expected.toArray(String[]::new));
                }
            }
        }
        assertEquals(3,count());System.out.println("SDD_JOOQ_HIBERNATE_PARITY_PASS");
    }
}
