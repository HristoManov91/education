package bg.hristomanov.education.sdd.application;

import java.util.List;
import java.util.Objects;
import bg.hristomanov.education.sdd.domain.ReservationPort;
import static bg.hristomanov.education.sdd.domain.StayPolicy.*;
public final class Reservations {
    private final ReservationPort store;
    public Reservations(ReservationPort store){this.store=Objects.requireNonNull(store);}
    public List<String> search(Actor actor,String in,String out,int guests){
        return store.available(actor,validate(in,out,guests));
    }
    public Booking reserve(Actor actor,String room,String in,String out,int guests){
        if(room==null||room.isBlank())throw new Violation(Failure.INVALID);
        return store.reserve(actor,room,validate(in,out,guests));
    }
    public Booking cancel(Actor actor,long id){return store.cancel(actor,id);}
}
