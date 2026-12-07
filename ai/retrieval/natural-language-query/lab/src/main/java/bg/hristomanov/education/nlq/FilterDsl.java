package bg.hristomanov.education.nlq;

import java.time.*;
import java.util.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

public final class FilterDsl {
    private FilterDsl(){}
    public static final JsonMapper JSON=JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    public enum Field { CITY,COMPANY,REVENUE_CENTS,LAST_ORDER }
    public enum Op { EQ,IN,CONTAINS,STARTS_WITH,ENDS_WITH,GT,GTE,LT,LTE,BETWEEN,RANGE,PERIOD,IS_NULL,IS_NOT_NULL }
    public record WireCondition(String field,String operator,List<String> values,Boolean negate){}
    public record WireGroup(List<WireCondition> conditions){}
    public record WirePlan(List<WireGroup> groups){}
    public sealed interface Condition permits TextCondition,NumberCondition,DateCondition,NullCondition {}
    public record TextCondition(Field field,Op op,List<String> values,boolean negate) implements Condition {
        public TextCondition{values=List.copyOf(values);}
    }
    public record NumberCondition(Op op,List<Long> values,boolean negate) implements Condition {
        public NumberCondition{values=List.copyOf(values);}
    }
    public record DateCondition(Op op,List<LocalDate> values,boolean negate) implements Condition {
        public DateCondition{values=List.copyOf(values);}
    }
    public record NullCondition(Field field,boolean isNull) implements Condition{}
    /** Only factory/normalizer can construct a plan; empty means explicit trusted browse, never a model proposal. */
    public static final class Plan {
        private final List<List<Condition>> groups;
        private Plan(List<List<Condition>> groups){this.groups=groups.stream().map(List::copyOf).toList();}
        public List<List<Condition>> groups(){return groups;}
        @Override public boolean equals(Object other){return other instanceof Plan p&&groups.equals(p.groups);}
        @Override public int hashCode(){return groups.hashCode();}
        @Override public String toString(){return groups.toString();}
    }
    static Plan browse(){return new Plan(List.of());}
    static void require(boolean valid,String message){if(!valid)throw new IllegalArgumentException(message);}
    public static JsonNode parse(String input){
        require(input!=null&&!input.isBlank()&&input.length()<=12000,"Invalid JSON size");
        try{return JSON.readTree(input);}catch(RuntimeException e){throw new IllegalArgumentException("Invalid JSON",e);}
    }
    static void shape(JsonNode n,Set<String> allowed,boolean all){
        require(n!=null&&n.isObject(),"Object required");
        long count=allowed.stream().filter(n::has).count();
        require(n.size()==count&&(!all||count==allowed.size()),"Unknown or missing property");
    }
    static String text(JsonNode n){
        require(n!=null&&n.isTextual(),"String required");
        return n.asText();
    }
    static String optionalText(JsonNode n){return n==null||n.isNull()?null:text(n);}
    static Boolean optionalBool(JsonNode n){
        if(n==null||n.isNull())return null;
        require(n.isBoolean(),"Boolean required");return n.asBoolean();
    }
    public static WirePlan decode(String json){return decode(parse(json));}
    static WirePlan decode(JsonNode n){
        shape(n,Set.of("groups"),true);var groups=n.get("groups");
        require(groups.isArray()&&groups.size()>=1&&groups.size()<=3,"Invalid groups");
        var gs=new ArrayList<WireGroup>();
        for(JsonNode group:groups){
            shape(group,Set.of("conditions"),true);var conditions=group.get("conditions");
            require(conditions.isArray()&&conditions.size()>=1&&conditions.size()<=8,"Invalid conditions");
            var cs=new ArrayList<WireCondition>();
            for(JsonNode c:conditions){
                shape(c,Set.of("field","operator","values","negate"),true);
                var values=c.get("values");require(values.isArray()&&values.size()<=5,"Invalid values");
                var vs=new ArrayList<String>();for(JsonNode v:values)vs.add(text(v));
                require(c.get("negate").isBoolean(),"Boolean negate required");
                cs.add(new WireCondition(text(c.get("field")),text(c.get("operator")),List.copyOf(vs),c.get("negate").asBoolean()));
            }
            gs.add(new WireGroup(List.copyOf(cs)));
        }
        return new WirePlan(List.copyOf(gs));
    }
    public static Plan normalize(WirePlan wire,LocalDate today){
        require(wire!=null&&wire.groups()!=null&&wire.groups().size()>=1&&wire.groups().size()<=3,"Empty or oversized plan");
        Objects.requireNonNull(today);var groups=new ArrayList<List<Condition>>();int count=0,values=0;
        for(var group:wire.groups()){
            require(group!=null&&group.conditions()!=null&&!group.conditions().isEmpty(),"Empty group");
            var normalized=new ArrayList<Condition>();
            for(var c:group.conditions()){
                require(c!=null&&c.field()!=null&&c.operator()!=null&&c.values()!=null&&c.negate()!=null,"Incomplete condition");
                count++;values+=c.values().size();
                require(count<=8&&values<=20&&c.values().size()<=5,"Filter budget");
                var field=Field.valueOf(c.field());var op=Op.valueOf(c.operator());var v=c.values();boolean neg=c.negate();
                for(String x:v)require(x!=null&&!x.isBlank()&&x.length()<=80&&x.codePoints().noneMatch(Character::isISOControl),"Invalid literal");
                Condition normalizedCondition=switch(op){
                    case IS_NULL,IS_NOT_NULL->{
                        require(!neg&&v.isEmpty()&&(field==Field.CITY||field==Field.LAST_ORDER),"Unsupported null check");
                        yield new NullCondition(field,op==Op.IS_NULL);
                    }
                    default->switch(field){
                        case CITY,COMPANY->{
                            require(Set.of(Op.EQ,Op.IN,Op.CONTAINS,Op.STARTS_WITH,Op.ENDS_WITH).contains(op),"Text operator");
                            require(op==Op.IN?v.size()>=1:v.size()==1,"Text arity");
                            var strings=v.stream().map(x->normalizeText(field,op,x)).toList();
                            require(new HashSet<>(strings).size()==strings.size(),"Duplicate values");
                            yield new TextCondition(field,op,strings,neg);
                        }
                        case REVENUE_CENTS->{
                            require(Set.of(Op.EQ,Op.GT,Op.GTE,Op.LT,Op.LTE,Op.BETWEEN).contains(op),"Number operator");
                            require(v.size()==(op==Op.BETWEEN?2:1),"Number arity");
                            var numbers=v.stream().map(FilterDsl::cents).toList();
                            require(op!=Op.BETWEEN||numbers.get(0)<=numbers.get(1),"Inverted number range");
                            yield new NumberCondition(op,numbers,neg);
                        }
                        case LAST_ORDER->{
                            require(Set.of(Op.EQ,Op.GT,Op.GTE,Op.LT,Op.LTE,Op.RANGE,Op.PERIOD).contains(op),"Date operator");
                            require(v.size()==(op==Op.RANGE?2:1),"Date arity");
                            if(op==Op.PERIOD){
                                var r=DatePeriods.resolve(DatePeriods.Period.valueOf(v.getFirst()),today);
                                yield new DateCondition(Op.RANGE,List.of(r.from(),r.toExclusive()),neg);
                            }
                            var dates=v.stream().map(FilterDsl::date).toList();
                            require(op!=Op.RANGE||dates.get(0).isBefore(dates.get(1)),"Inverted date range");
                            yield new DateCondition(op,dates,neg);
                        }
                    };
                };
                require(!normalized.contains(normalizedCondition),"Duplicate condition");
                normalized.add(normalizedCondition);
            }
            require(!groups.contains(normalized),"Duplicate group");groups.add(normalized);
        }
        return new Plan(groups);
    }
    static String normalizeText(Field field,Op op,String value){
        String s=value.strip().toLowerCase(Locale.ROOT);
        if(field==Field.CITY&&(op==Op.EQ||op==Op.IN)){
            return switch(s){case "münchen","мюнхен"->"munich";case "berlin","берлин"->"berlin";default->s;};
        }
        return s;
    }
    static long cents(String s){require(s.matches("[0-9]{1,12}"),"Integer cents required");return Long.parseLong(s);}
    static LocalDate date(String s){
        require(s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"),"ISO date required");
        LocalDate d=LocalDate.parse(s);require(d.getYear()>=1900&&d.getYear()<=2100,"Date outside fixture bounds");return d;
    }
    public static String likePattern(TextCondition c){
        require(Set.of(Op.CONTAINS,Op.STARTS_WITH,Op.ENDS_WITH).contains(c.op()),"Not LIKE");
        String literal=c.values().getFirst().replace("!","!!").replace("%","!%").replace("_","!_");
        return switch(c.op()){case CONTAINS->"%"+literal+"%";case STARTS_WITH->literal+"%";case ENDS_WITH->"%"+literal;default->throw new IllegalArgumentException();};
    }
    static WireCondition condition(String field,String op,String value,boolean negate){
        return new WireCondition(field,op,List.of(value),negate);
    }
    static WirePlan flat(String city,String minimumCents,String period){
        var cs=new ArrayList<WireCondition>();
        if(city!=null)cs.add(condition("CITY","EQ",city,false));
        if(minimumCents!=null)cs.add(condition("REVENUE_CENTS","GTE",minimumCents,false));
        if(period!=null)cs.add(condition("LAST_ORDER","PERIOD",period,false));
        return new WirePlan(List.of(new WireGroup(cs)));
    }
    static WirePlan extended(String city,String cityOp,Boolean cityNegate,String revenueCents,String revenueOp,Boolean revenueNegate,
                             String orderDate,String orderOp,Boolean orderNegate){
        var cs=new ArrayList<WireCondition>();
        triple(cs,"CITY",city,cityOp,cityNegate);triple(cs,"REVENUE_CENTS",revenueCents,revenueOp,revenueNegate);
        triple(cs,"LAST_ORDER",orderDate,orderOp,orderNegate);
        return new WirePlan(List.of(new WireGroup(cs)));
    }
    private static void triple(List<WireCondition> cs,String f,String v,String op,Boolean neg){
        if(v==null&&op==null&&neg==null)return;
        require(v!=null&&op!=null&&neg!=null,"Incomplete extended triple");
        require(!Set.of("IN","BETWEEN","RANGE","IS_NULL","IS_NOT_NULL").contains(op),"Not representable in scalar tool");
        cs.add(condition(f,op,v,neg));
    }
}
