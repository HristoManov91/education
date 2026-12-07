package bg.hristomanov.education.nlq;

import java.util.*;
import static bg.hristomanov.education.nlq.FilterDsl.*;

public final class SearchSession {
    public record Actor(String tenant,String owner){
        public Actor{if(tenant==null||tenant.isBlank()||owner==null||owner.isBlank())throw new IllegalArgumentException("Invalid actor");}
    }
    public enum Engine { SPECIFICATION,QUERYDSL }
    public record Page(List<Long> ids,Long nextAfter){public Page{ids=List.copyOf(ids);}}
    @FunctionalInterface public interface Reader {Page read(Actor actor,Plan plan,Engine engine,long after,int size);}
    public record Ticket(long revision,String prompt){}
    public record Review(long revision,Plan plan){}
    public static final class Approval {
        private final Review review;
        private Approval(Review review){this.review=review;}
        public long revision(){return review.revision();}
    }
    private final Actor actor;
    private long revision;
    private Ticket ticket;
    private Review review;
    private Approval approval;
    public SearchSession(Actor actor){this.actor=Objects.requireNonNull(actor);}
    private void owns(Actor caller){if(!actor.equals(caller))throw new SecurityException("Actor mismatch");}
    private void advance(){revision=Math.incrementExact(revision);ticket=null;review=null;approval=null;}
    public synchronized Ticket begin(Actor caller,String prompt){
        owns(caller);require(prompt!=null&&!prompt.isBlank()&&prompt.length()<=4000,"Invalid message");
        advance();ticket=new Ticket(revision,prompt);return ticket;
    }
    public synchronized Review publish(Actor caller,Ticket submitted,Plan proposal){
        owns(caller);if(submitted==null||ticket!=submitted||proposal==null||proposal.groups().isEmpty())throw new IllegalStateException("Stale or empty proposal");
        ticket=null;review=new Review(revision,proposal);return review;
    }
    /** Explicit trusted UI action, not an LLM intent or missing filter. */
    public synchronized Review browseAll(Actor caller){owns(caller);advance();review=new Review(revision,browse());return review;}
    /** Application endpoint must authenticate an actual human confirmation; fixture uses trusted direct calls. */
    public synchronized Approval confirm(Actor caller,Review shown){
        owns(caller);if(shown==null||shown!=review)throw new IllegalStateException("Stale or foreign review");
        approval=new Approval(shown);return approval;
    }
    public synchronized Page execute(Actor caller,Approval permit,Reader reader,Engine engine,long after,int size){
        owns(caller);if(permit==null||permit!=approval||permit.revision()!=revision)throw new IllegalStateException("Unapproved or stale");
        require(after>=0&&size>=1&&size<=20,"Page budget");
        return Objects.requireNonNull(reader).read(actor,permit.review.plan(),Objects.requireNonNull(engine),after,size);
    }
    public synchronized boolean isCurrent(Actor caller,long value){owns(caller);return value==revision;}
}
