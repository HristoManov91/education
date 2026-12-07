package bg.hristomanov.education.sdd.api;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import bg.hristomanov.education.sdd.application.Reservations;
import static bg.hristomanov.education.sdd.domain.StayPolicy.*;
import java.util.List;

@RestController
public final class ReservationApi {
    private final Reservations service;
    public ReservationApi(Reservations service){this.service=service;}
    // Synthetic identity adapter ONLY; a production app needs real authentication.
    static Actor actor(String token){
        return switch(token==null?"":token){
            case "a-alice"->new Actor("hotel-a","alice");
            case "a-bob"->new Actor("hotel-a","bob");
            case "b-eve"->new Actor("hotel-b","eve");
            default->throw new Violation(Failure.UNAUTHENTICATED);
        };
    }
    @GetMapping("/rooms")
    public List<String> search(@RequestHeader(value="X-Fixture-Actor",required=false) String identity,
            @RequestParam(required=false) String checkIn,@RequestParam(required=false) String checkOut,@RequestParam(defaultValue="0") int guests){
        return service.search(actor(identity),checkIn,checkOut,guests);
    }
    public record BookRequest(String roomId,String checkIn,String checkOut,int guests){}
    @PostMapping("/bookings")
    public ResponseEntity<Booking> reserve(@RequestHeader(value="X-Fixture-Actor",required=false) String identity,@RequestBody BookRequest request){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.reserve(actor(identity),request.roomId(),request.checkIn(),request.checkOut(),request.guests()));
    }
    @PostMapping("/bookings/{id}/cancel")
    public Booking cancel(@RequestHeader(value="X-Fixture-Actor",required=false) String identity,@PathVariable long id){
        return service.cancel(actor(identity),id);
    }
    public record Problem(String reason){}
    @ExceptionHandler(Violation.class)
    public ResponseEntity<Problem> failure(Violation error){
        HttpStatus status=switch(error.reason()){
            case INVALID->HttpStatus.BAD_REQUEST;case NOT_FOUND->HttpStatus.NOT_FOUND;
            case UNAVAILABLE->HttpStatus.CONFLICT;case UNAUTHENTICATED->HttpStatus.UNAUTHORIZED;
        };
        return ResponseEntity.status(status).body(new Problem(error.reason().name()));
    }
}
