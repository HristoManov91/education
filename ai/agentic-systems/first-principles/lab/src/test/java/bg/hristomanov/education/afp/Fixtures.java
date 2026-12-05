package bg.hristomanov.education.afp;

import java.time.*;
import java.util.*;
import static bg.hristomanov.education.afp.MealWorkflow.*;
import static bg.hristomanov.education.afp.ConstraintChecks.*;
final class Fixtures {
    static final Clock CLOCK=Clock.fixed(Instant.parse("2027-01-01T10:00:00Z"),ZoneOffset.UTC);
    static final LocalDate DATE=LocalDate.parse("2027-01-15");
    static final LocalTime TIME=LocalTime.parse("18:00");
    static final Actor ALICE=new Actor("tenant-a","alice"), BOB=new Actor("tenant-a","bob"), OTHER=new Actor("tenant-b","alice");
    static final List<MenuItem> VEGETARIAN=List.of(new MenuItem("MAIN","Lentils",true),new MenuItem("DESSERT","Cake",true));
    static Restaurant restaurant(String id,int min,int max,int capacity,List<MenuItem> menu){
        return new Restaurant(id,min,max,1,15,DATE,TIME,capacity,menu);
    }
    static MealWorkflow workflow(){
        return new MealWorkflow(CLOCK,List.of(restaurant("R1",4000,5500,4,VEGETARIAN),
                restaurant("R2",5000,8000,4,VEGETARIAN),
                restaurant("R3",4000,5000,4,List.of(new MenuItem("MAIN","Unknown",null))),
                restaurant("R4",7000,8000,4,VEGETARIAN),restaurant("R5",4000,5500,0,VEGETARIAN),
                restaurant("R6",3000,5000,8,VEGETARIAN)));
    }
    static Patch full(){return new Patch("2027-01-15","18:00",2,6000,1,20,true,"client dinner",null);}
    static Patch budget(int value){return new Patch(null,null,null,value,null,null,null,null,null);}
    static Patch avoid(String id){return new Patch(null,null,null,null,null,null,null,null,id);}
    static Patch empty(){return new Patch(null,null,null,null,null,null,null,null,null);}
    static Snapshot draft(MealWorkflow w,Actor a,String id){var s=w.open(a,id);return w.edit(a,id,s.revision(),full());}
    static Snapshot confirmed(MealWorkflow w,Actor a,String id){var s=draft(w,a,id);return w.confirm(a,id,s.revision());}
    static Snapshot exploring(MealWorkflow w,Actor a,String id,String rid){
        var s=confirmed(w,a,id);var t=w.beginPlan(a,id,s.revision());
        if(!w.publish(a,t,List.of(rid),Set.of(rid)))throw new AssertionError("Fixture not eligible");
        return w.snapshot(a,id);
    }
    static Approval approval(Snapshot s,String rid,String event){return new Approval(event,s.revision(),s.generation(),rid,s.selectionRevision());}
}
