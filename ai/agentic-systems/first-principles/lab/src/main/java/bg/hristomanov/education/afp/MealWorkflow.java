package bg.hristomanov.education.afp;

import java.time.*;
import java.util.*;
import static bg.hristomanov.education.afp.ConstraintChecks.*;

public final class MealWorkflow {
    public enum Phase { GATHERING, CONFIRMING, CONFIRMED, PLANNING, EXPLORING, BOOKED }
    public enum BookingOutcome { APPLIED, REPLAY, DENIED, STALE, UNAVAILABLE }
    public record Actor(String tenant,String user) {
        public Actor { if(tenant==null||tenant.isBlank()||user==null||user.isBlank()) throw new IllegalArgumentException("Invalid actor"); }
    }
    public record Requirements(LocalDate date,LocalTime time,Integer partySize,Integer budgetCents,
                               Integer maxNoise,Integer maxTravel,Boolean vegetarian,String purpose,String avoid) {
        public boolean complete() {
            return date!=null&&time!=null&&partySize!=null&&budgetCents!=null&&maxNoise!=null
                    &&maxTravel!=null&&vegetarian!=null;
        }
    }
    /** Nullable means absent/retain. Empty avoid clears explicit exclusion. */
    public record Patch(String date,String time,Integer partySize,Integer budgetCents,Integer maxNoise,
                        Integer maxTravel,Boolean vegetarian,String purpose,String avoid) {}
    public record Snapshot(String id,long revision,long generation,Phase phase,Requirements requirements,
                           List<String> shortlist,String selected,long selectionRevision) {}
    public record Ticket(String session,long revision,long generation,Requirements requirements) {}
    public record Approval(String eventId,long revision,long generation,String restaurant,long selectionRevision) {
        public Approval { if(eventId==null||!eventId.matches("[A-Za-z0-9_-]{1,80}")||restaurant==null) throw new IllegalArgumentException("Invalid approval"); }
    }
    public record Booking(String session,String restaurant,int partySize,String eventId) {}
    private static final class State {
        final Actor actor; final String id;
        long revision=1,generation=0,selectionRevision=0; Phase phase=Phase.GATHERING;
        Requirements requirements=new Requirements(null,null,null,null,null,null,null,null,null);
        List<String> shortlist=List.of(); String selected; Approval applied;
        State(Actor actor,String id){this.actor=actor;this.id=id;}
        Snapshot view(){return new Snapshot(id,revision,generation,phase,requirements,shortlist,selected,selectionRevision);}
        void clearPlan(){shortlist=List.of();selected=null;}
    }
    private final Clock clock;
    private final Map<String,State> sessions=new HashMap<>();
    private final Map<String,Restaurant> catalog=new LinkedHashMap<>();
    private final Map<String,Integer> remaining=new HashMap<>();
    private final List<Booking> bookings=new ArrayList<>();
    public MealWorkflow(Clock clock,List<Restaurant> restaurants) {
        this.clock=Objects.requireNonNull(clock);
        for(Restaurant r:restaurants) {
            if(catalog.putIfAbsent(r.id(),r)!=null) throw new IllegalArgumentException("Duplicate restaurant");
            remaining.put(r.id(),r.initialCapacity());
        }
    }
    public synchronized Snapshot open(Actor actor,String id) {
        Objects.requireNonNull(actor);
        if(id==null||id.isBlank()||sessions.containsKey(id)) throw new IllegalArgumentException("Invalid session");
        State s=new State(actor,id);sessions.put(id,s);return s.view();
    }
    private State owned(Actor actor,String id) {
        State s=sessions.get(id);
        if(s==null||!s.actor.equals(actor)) throw new SecurityException("Session unavailable");
        return s;
    }
    public synchronized Snapshot snapshot(Actor actor,String id){return owned(actor,id).view();}
    private static <T> T merge(T next,T previous){return next==null?previous:next;}
    private void validate(Requirements r) {
        if(r.date()!=null&&r.date().isBefore(LocalDate.now(clock))) throw new IllegalArgumentException("Past date");
        if(r.date()!=null&&r.time()!=null&&LocalDateTime.of(r.date(),r.time()).isBefore(LocalDateTime.now(clock)))
            throw new IllegalArgumentException("Past date/time");
        if(r.partySize()!=null&&(r.partySize()<1||r.partySize()>20)
                ||r.budgetCents()!=null&&(r.budgetCents()<1||r.budgetCents()>1000000)
                ||r.maxNoise()!=null&&(r.maxNoise()<0||r.maxNoise()>3)
                ||r.maxTravel()!=null&&(r.maxTravel()<1||r.maxTravel()>180)
                ||r.purpose()!=null&&r.purpose().length()>200
                ||r.avoid()!=null&&!catalog.containsKey(r.avoid())) throw new IllegalArgumentException("Invalid requirements");
    }
    public synchronized Snapshot edit(Actor actor,String id,long revision,Patch p) {
        State s=owned(actor,id);
        if(s.revision!=revision||s.phase==Phase.BOOKED) throw new IllegalStateException("Stale or terminal");
        Objects.requireNonNull(p);
        var r=s.requirements;
        var next=new Requirements(p.date()==null?r.date():LocalDate.parse(p.date()),
                p.time()==null?r.time():LocalTime.parse(p.time()),merge(p.partySize(),r.partySize()),
                merge(p.budgetCents(),r.budgetCents()),merge(p.maxNoise(),r.maxNoise()),
                merge(p.maxTravel(),r.maxTravel()),merge(p.vegetarian(),r.vegetarian()),merge(p.purpose(),r.purpose()),
                p.avoid()==null?r.avoid():p.avoid().isEmpty()?null:p.avoid());
        validate(next);
        if(!next.equals(r)){
            s.requirements=next;s.revision++;s.clearPlan();
            s.phase=next.complete()?Phase.CONFIRMING:Phase.GATHERING;
        }
        return s.view(); // unchanged never confirms
    }
    public synchronized Snapshot confirm(Actor actor,String id,long revision) {
        State s=owned(actor,id);
        if(s.revision!=revision||s.phase!=Phase.CONFIRMING||!s.requirements.complete())
            throw new IllegalStateException("Cannot confirm");
        validate(s.requirements);s.phase=Phase.CONFIRMED;return s.view();
    }
    public synchronized Ticket beginPlan(Actor actor,String id,long revision) {
        State s=owned(actor,id);
        if(s.revision!=revision||!Set.of(Phase.CONFIRMED,Phase.PLANNING,Phase.EXPLORING).contains(s.phase))
            throw new IllegalStateException("Not confirmed");
        validate(s.requirements);
        s.generation++;s.clearPlan();s.phase=Phase.PLANNING;
        return new Ticket(id,s.revision,s.generation,s.requirements);
    }
    private boolean current(State s,Ticket t){
        return s.phase==Phase.PLANNING&&s.revision==t.revision()&&s.generation==t.generation()
                &&s.requirements.equals(t.requirements());
    }
    /** Search is read-only and intentionally broad: availability is not fit. */
    synchronized List<String> available(Actor actor,Ticket t) {
        State s=owned(actor,t.session());
        if(!current(s,t)) throw new IllegalStateException("Stale plan");
        var q=t.requirements();
        return catalog.values().stream().filter(r->r.date().equals(q.date())&&r.time().equals(q.time())
                &&remaining.get(r.id())>=q.partySize()).map(Restaurant::id).toList();
    }
    synchronized Evidence check(Actor actor,Ticket t,String rid) {
        State s=owned(actor,t.session());
        if(!current(s,t)) throw new IllegalStateException("Stale plan");
        return evidence(s.requirements,rid);
    }
    private Evidence evidence(Requirements q,String rid){
        Restaurant r=catalog.get(rid);
        if(r==null) throw new IllegalArgumentException("Unknown restaurant");
        return evaluate(q,r,remaining.get(rid));
    }
    synchronized boolean publish(Actor actor,Ticket t,List<String> ids,Set<String> observed) {
        State s=owned(actor,t.session());
        if(!current(s,t)) return false;
        if(ids==null||ids.isEmpty()||ids.size()>5||new HashSet<>(ids).size()!=ids.size()
                ||!observed.containsAll(ids)) return false;
        validate(s.requirements);
        for(String rid:ids) if(!catalog.containsKey(rid)||!evidence(s.requirements,rid).eligible()) return false;
        s.shortlist=List.copyOf(ids);s.phase=Phase.EXPLORING;return true;
    }
    synchronized void abandon(Actor actor,Ticket t) {
        State s=owned(actor,t.session());
        if(current(s,t)){s.clearPlan();s.phase=Phase.CONFIRMED;}
    }
    synchronized boolean isCurrent(Actor actor,Ticket t){return current(owned(actor,t.session()),t);}
    public synchronized List<Restaurant> compare(Actor actor,String id,long revision,long generation) {
        State s=owned(actor,id);
        if(s.revision!=revision||s.generation!=generation||s.phase!=Phase.EXPLORING)
            throw new IllegalStateException("No current shortlist");
        return s.shortlist.stream().map(catalog::get).toList();
    }
    public synchronized Snapshot select(Actor actor,String id,long revision,long generation,String restaurant) {
        State s=owned(actor,id);
        if(s.phase!=Phase.EXPLORING||s.revision!=revision||s.generation!=generation||!s.shortlist.contains(restaurant))
            throw new IllegalStateException("Selection unavailable");
        if(!Objects.equals(s.selected,restaurant)){s.selected=restaurant;s.selectionRevision++;}
        return s.view();
    }
    /** Explicit trusted approval endpoint; one process only. No model is invoked under lock. */
    public synchronized BookingOutcome book(Actor actor,String id,Approval a) {
        State s=owned(actor,id);
        Objects.requireNonNull(a);
        if(s.applied!=null) return s.applied.eventId().equals(a.eventId())
                ?s.applied.equals(a)?BookingOutcome.REPLAY:BookingOutcome.DENIED:BookingOutcome.STALE;
        if(s.phase!=Phase.EXPLORING||s.revision!=a.revision()||s.generation!=a.generation()
                ||s.selectionRevision!=a.selectionRevision()||!Objects.equals(s.selected,a.restaurant())||!s.shortlist.contains(a.restaurant()))
            return BookingOutcome.STALE;
        try{validate(s.requirements);}catch(IllegalArgumentException expired){return BookingOutcome.UNAVAILABLE;}
        if(!evidence(s.requirements,a.restaurant()).eligible()) return BookingOutcome.UNAVAILABLE;
        int guests=s.requirements.partySize();
        remaining.compute(a.restaurant(),(k,v)->v-guests);
        bookings.add(new Booking(id,a.restaurant(),guests,a.eventId()));
        s.applied=a;s.phase=Phase.BOOKED;
        return BookingOutcome.APPLIED;
    }
    public synchronized List<Booking> bookings(Actor actor,String id){
        owned(actor,id);
        return bookings.stream().filter(b->b.session().equals(id)).toList();
    }
    public synchronized int remaining(String restaurant){return remaining.get(restaurant);}
    public Set<String> catalogIds(){return Set.copyOf(catalog.keySet());}
}
