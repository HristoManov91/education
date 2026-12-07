package bg.hristomanov.education.sdd.domain;

import java.util.List;
import static bg.hristomanov.education.sdd.domain.StayPolicy.*;
public interface ReservationPort {
    List<String> available(Actor actor,Stay stay);
    Booking reserve(Actor actor,String room,Stay stay);
    Booking cancel(Actor actor,long id);
}
