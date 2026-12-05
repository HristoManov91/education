package bg.hristomanov.education.aig;

import java.util.*;

/** Mandatory policy before optional model selection. Amounts are synthetic integer units. */
public final class RoutingPolicy {
    public enum Classification { PUBLIC, INTERNAL, RESTRICTED, UNKNOWN }
    public enum Region { EU, NON_EU }
    public enum Reason { ALLOWED, UNKNOWN_CLASS, UNAPPROVED_ROUTE, RESIDENCY, BUDGET }
    public record Route(String id,Region region,boolean approved,Set<Classification> allowed){
        public Route {
            if(id==null||id.isBlank()||region==null)throw new IllegalArgumentException("Invalid route");
            allowed=Set.copyOf(allowed);
        }
    }
    public record Decision(Reason reason,String route,long reserved){
        public boolean allowed(){return reason==Reason.ALLOWED;}
    }
    private final Map<String,Route> routes;
    private final Map<String,Long> remaining=new HashMap<>();
    public RoutingPolicy(List<Route> routes,Map<String,Long> budgets){
        var map=new HashMap<String,Route>();
        for(var route:routes)if(map.putIfAbsent(route.id(),route)!=null)throw new IllegalArgumentException("Duplicate route");
        this.routes=Map.copyOf(map);
        budgets.forEach((tenant,budget)->{
            if(tenant==null||tenant.isBlank()||budget==null||budget<0)throw new IllegalArgumentException("Invalid budget");
            remaining.put(tenant,budget);
        });
    }
    public synchronized Decision reserve(String tenant,Classification classification,String target,long cost){
        if(cost<=0)throw new IllegalArgumentException("Invalid cost");
        if(classification==null||classification==Classification.UNKNOWN)return deny(Reason.UNKNOWN_CLASS);
        var route=target==null?null:routes.get(target);
        if(route==null||!route.approved()||!route.allowed().contains(classification))return deny(Reason.UNAPPROVED_ROUTE);
        if(classification!=Classification.PUBLIC&&route.region()!=Region.EU)return deny(Reason.RESIDENCY);
        Long left=remaining.get(tenant);
        if(left==null||left<cost)return deny(Reason.BUDGET);
        remaining.put(tenant,left-cost);
        return new Decision(Reason.ALLOWED,route.id(),cost);
    }
    private static Decision deny(Reason reason){return new Decision(reason,null,0);}
    public synchronized long remaining(String tenant){return remaining.getOrDefault(tenant,0L);}
}
