package bg.hristomanov.education.rhe;

import java.util.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

public final class EventContract {
    private EventContract(){}
    public enum Type { ACCOUNT_OPENED,FUNDS_INVESTED }
    public record Actor(String tenant){
        public Actor{require(validId(tenant),"invalid actor");}
    }
    public record Event(String eventId,int version,Type type,String tenant,String account,long cents){}
    static final JsonMapper JSON=JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    static void require(boolean valid,String message){if(!valid)throw new IllegalArgumentException(message);}
    static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{1,40}");}
    static String string(JsonNode n){require(n!=null&&n.isTextual(),"string required");return n.asText();}
    public static Event decode(Actor actor,String raw){
        Objects.requireNonNull(actor);
        require(raw!=null&&!raw.isBlank()&&raw.length()<=4096,"invalid input size");
        JsonNode node=JSON.readTree(raw);
        require(node!=null&&node.isObject(),"object required");
        Set<String> names=Set.of("eventId","version","type","tenant","account","cents");
        require(node.size()==6&&names.stream().allMatch(node::has),"unknown/missing field");
        require(node.get("version").isIntegralNumber()&&node.get("version").canConvertToInt()&&node.get("version").asInt()==1,"unsupported version");
        String eventId=string(node.get("eventId")),tenant=string(node.get("tenant")),account=string(node.get("account"));
        require(validId(eventId)&&validId(tenant)&&validId(account),"invalid identifiers");
        if(!actor.tenant().equals(tenant))throw new SecurityException("foreign tenant");
        Type type=Type.valueOf(string(node.get("type")));
        var value=node.get("cents");require(value.isIntegralNumber()&&value.canConvertToLong(),"integer cents required");
        long cents=value.asLong();require(type==Type.ACCOUNT_OPENED?cents==0:cents>0&&cents<=1_000_000_000L,"invalid cents");
        return new Event(eventId,1,type,tenant,account,cents);
    }
}
