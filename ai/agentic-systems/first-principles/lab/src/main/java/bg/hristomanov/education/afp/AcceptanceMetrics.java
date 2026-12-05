package bg.hristomanov.education.afp;

import java.util.*;
public final class AcceptanceMetrics {
    private AcceptanceMetrics(){}
    public enum Outcome { ACCEPTED_FIRST, REWORK, REJECTED, ABANDONED, UNKNOWN }
    public record Task(String id,Outcome outcome,boolean hardViolation) {}
    public record Summary(int total,int first,int rework,int rejected,int abandoned,int unknown,int violations,
                          OptionalDouble acceptanceRate) {}
    public static Summary summarize(List<Task> tasks){
        Objects.requireNonNull(tasks);var ids=new HashSet<String>();
        int first=0,rework=0,rejected=0,abandoned=0,unknown=0,violations=0;
        for(var t:tasks){
            if(t==null||t.id()==null||t.id().isBlank()||!ids.add(t.id())||t.outcome()==null)
                throw new IllegalArgumentException("Invalid or duplicate task");
            switch(t.outcome()){
                case ACCEPTED_FIRST->first++;case REWORK->rework++;case REJECTED->rejected++;
                case ABANDONED->abandoned++;case UNKNOWN->unknown++;
            }
            if(t.hardViolation()) violations++;
        }
        return new Summary(tasks.size(),first,rework,rejected,abandoned,unknown,violations,
                tasks.isEmpty()?OptionalDouble.empty():OptionalDouble.of(first/(double)tasks.size()));
    }
}
