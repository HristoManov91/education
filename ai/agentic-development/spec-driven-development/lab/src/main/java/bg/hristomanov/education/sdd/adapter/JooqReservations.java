package bg.hristomanov.education.sdd.adapter;

import java.util.*;
import org.jooq.*;
import org.jooq.impl.DSL;
import org.springframework.transaction.support.TransactionTemplate;
import bg.hristomanov.education.sdd.domain.ReservationPort;
import static bg.hristomanov.education.sdd.domain.StayPolicy.*;
import static bg.hristomanov.education.sdd.generated.Tables.SD_ROOM;
import static bg.hristomanov.education.sdd.generated.Tables.SD_BOOKING;

public final class JooqReservations implements ReservationPort {
    private final DSLContext db;
    private final TransactionTemplate tx;
    public JooqReservations(DSLContext db,TransactionTemplate tx){this.db=db;this.tx=tx;}
    private Condition occupied(Actor actor,Stay s){
        return SD_BOOKING.TENANT_ID.eq(actor.tenant()).and(SD_BOOKING.STATUS.eq("CONFIRMED"))
            .and(SD_BOOKING.CHECK_IN.lt(s.checkOut())).and(SD_BOOKING.CHECK_OUT.gt(s.checkIn()));
    }
    @Override public List<String> available(Actor actor,Stay s){
        return db.select(SD_ROOM.ROOM_ID).from(SD_ROOM)
            .where(SD_ROOM.TENANT_ID.eq(actor.tenant())).and(SD_ROOM.CAPACITY.ge(s.guests()))
            .andNotExists(DSL.selectOne().from(SD_BOOKING).where(occupied(actor,s))
                .and(SD_BOOKING.ROOM_ID.eq(SD_ROOM.ROOM_ID)))
            .orderBy(SD_ROOM.ROOM_ID.asc()).fetch(SD_ROOM.ROOM_ID);
    }
    @Override public Booking reserve(Actor actor,String room,Stay s){
        return Objects.requireNonNull(tx.execute(status->{
            // UC-002 BR-001: lock common room row before a fresh READ COMMITTED overlap check.
            var capacity=db.select(SD_ROOM.CAPACITY).from(SD_ROOM).where(SD_ROOM.TENANT_ID.eq(actor.tenant()))
                .and(SD_ROOM.ROOM_ID.eq(room)).forUpdate().fetchOne();
            if(capacity==null)throw new Violation(Failure.NOT_FOUND);
            if(capacity.value1()<s.guests()||db.fetchExists(DSL.selectOne().from(SD_BOOKING)
                .where(occupied(actor,s)).and(SD_BOOKING.ROOM_ID.eq(room))))throw new Violation(Failure.UNAVAILABLE);
            var row=db.insertInto(SD_BOOKING).set(SD_BOOKING.TENANT_ID,actor.tenant()).set(SD_BOOKING.OWNER_ID,actor.owner())
                .set(SD_BOOKING.ROOM_ID,room).set(SD_BOOKING.CHECK_IN,s.checkIn()).set(SD_BOOKING.CHECK_OUT,s.checkOut())
                .set(SD_BOOKING.GUESTS,s.guests()).set(SD_BOOKING.STATUS,"CONFIRMED").returning(SD_BOOKING.ID).fetchOne();
            return new Booking(Objects.requireNonNull(row).get(SD_BOOKING.ID),"CONFIRMED");
        }));
    }
    @Override public Booking cancel(Actor actor,long id){
        return Objects.requireNonNull(tx.execute(status->{
            Condition owned=SD_BOOKING.ID.eq(id).and(SD_BOOKING.TENANT_ID.eq(actor.tenant())).and(SD_BOOKING.OWNER_ID.eq(actor.owner()));
            var found=db.select(SD_BOOKING.STATUS).from(SD_BOOKING).where(owned).forUpdate().fetchOne();
            if(found==null)throw new Violation(Failure.NOT_FOUND);
            if("CONFIRMED".equals(found.value1()))db.update(SD_BOOKING).set(SD_BOOKING.STATUS,"CANCELLED").where(owned).execute();
            return new Booking(id,"CANCELLED");
        }));
    }
}
