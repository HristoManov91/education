package bg.hristomanov.education.afp;

import java.time.*;
import java.util.*;
import static bg.hristomanov.education.afp.MealWorkflow.Requirements;

public final class ConstraintChecks {
    private ConstraintChecks() {}
    public enum Status { PASS, FAIL, MAYBE, UNSURE }
    public record MenuItem(String section, String name, Boolean vegetarian) {}
    public record Restaurant(String id, int minimumCents, int maximumCents, int noise, int travelMinutes,
                             LocalDate date, LocalTime time, int initialCapacity, List<MenuItem> menu) {
        public Restaurant {
            if(id==null||!id.matches("R[0-9]+")||minimumCents<0||maximumCents<minimumCents
                    ||noise<0||travelMinutes<0||initialCapacity<0||date==null||time==null)
                throw new IllegalArgumentException("Invalid fixture");
            menu=List.copyOf(menu);
        }
    }
    public record Evidence(Status budget,Status noise,Status travel,Status diet,Status availability,Status exclusion) {
        public boolean eligible() {
            return List.of(budget,noise,travel,diet,availability,exclusion).stream().allMatch(s->s==Status.PASS);
        }
    }
    public static List<MenuItem> mains(Restaurant r) {
        return r.menu().stream().filter(m->"MAIN".equals(m.section())).toList();
    }
    public static Evidence evaluate(Requirements q,Restaurant r,int remaining) {
        if(!q.complete()) throw new IllegalArgumentException("Incomplete requirements");
        Status budget=q.budgetCents()<r.minimumCents()?Status.FAIL
                :q.budgetCents()<r.maximumCents()?Status.MAYBE:Status.PASS;
        List<MenuItem> mains=mains(r);
        Status diet= !q.vegetarian()?Status.PASS : mains.stream().anyMatch(m->Boolean.TRUE.equals(m.vegetarian()))?Status.PASS
                : mains.isEmpty()||mains.stream().anyMatch(m->m.vegetarian()==null)?Status.UNSURE:Status.FAIL;
        return new Evidence(budget,r.noise()<=q.maxNoise()?Status.PASS:Status.FAIL,
                r.travelMinutes()<=q.maxTravel()?Status.PASS:Status.FAIL,diet,
                r.date().equals(q.date())&&r.time().equals(q.time())&&remaining>=q.partySize()?Status.PASS:Status.FAIL,
                r.id().equals(q.avoid())?Status.FAIL:Status.PASS);
    }
    @FunctionalInterface public interface Judge { Status judge(List<String> mainNames,String purpose); }
    /** Soft judgment only. Never used to authorize booking or certify diet. */
    public static Status advisoryFit(Restaurant r,String purpose,Judge judge) {
        var names=mains(r).stream().map(MenuItem::name).toList();
        if(names.isEmpty()||purpose==null||purpose.isBlank()) return Status.UNSURE;
        Status result=judge.judge(names,purpose);
        return result==null?Status.UNSURE:result;
    }
}
