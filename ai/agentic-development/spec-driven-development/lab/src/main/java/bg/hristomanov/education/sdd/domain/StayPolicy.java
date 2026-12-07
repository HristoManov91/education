package bg.hristomanov.education.sdd.domain;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public final class StayPolicy {
    private StayPolicy(){}
    public record Stay(LocalDate checkIn,LocalDate checkOut,int guests){}
    public record Actor(String tenant,String owner){
        public Actor {if(tenant==null||tenant.isBlank()||owner==null||owner.isBlank())throw new IllegalArgumentException("Invalid actor");}
    }
    public record Booking(long id,String status){}
    public enum Failure { INVALID, NOT_FOUND, UNAVAILABLE, UNAUTHENTICATED }
    public static final class Violation extends RuntimeException {
        private final Failure reason;
        public Violation(Failure reason){super(reason.name());this.reason=reason;}
        public Failure reason(){return reason;}
    }
    public static Stay validate(String in,String out,int guests){
        if(in==null||out==null||guests<1||guests>4)throw new Violation(Failure.INVALID);
        try{
            LocalDate start=LocalDate.parse(in),end=LocalDate.parse(out);
            if (!end.isAfter(start)) throw new Violation(Failure.INVALID);
            return new Stay(start,end,guests);
        }catch(DateTimeParseException e){throw new Violation(Failure.INVALID);}
    }
    public static boolean overlaps(LocalDate a,LocalDate b,LocalDate start,LocalDate end){
        return a.isBefore(end)&&b.isAfter(start);
    }
}
