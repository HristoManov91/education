package bg.hristomanov.education.aig;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Synthetic read-only catalog; counted invocations and UTF-8 schema bytes, not provider tokens. */
public final class ToolEconomics {
    public record PullRequest(int id,String status){}
    public record Result(List<PullRequest> items,int calls,int schemaBytes){}
    private final Map<Integer,PullRequest> catalog;
    private int calls;
    public ToolEconomics(){
        var values=new LinkedHashMap<Integer,PullRequest>();
        for(int i=1;i<=24;i++)values.put(i,new PullRequest(i,i%3==0?"ready":"review"));
        catalog=Collections.unmodifiableMap(values);
    }
    public List<Integer> list(Set<Integer> authorized){
        calls++;return catalog.keySet().stream().filter(authorized::contains).toList();
    }
    public PullRequest detail(int id,Set<Integer> authorized){
        if(!authorized.contains(id)||!catalog.containsKey(id))throw new SecurityException("Unavailable item");
        calls++;return catalog.get(id);
    }
    public List<PullRequest> batch(List<Integer> ids,Set<Integer> authorized){
        if(ids==null||ids.isEmpty()||ids.size()>24||new HashSet<>(ids).size()!=ids.size()
                ||!authorized.containsAll(ids)||!catalog.keySet().containsAll(ids))throw new SecurityException("Unavailable batch");
        calls++;return ids.stream().map(catalog::get).toList();
    }
    public int calls(){return calls;}
    public static Result serial(Set<Integer> authorized){
        var tool=new ToolEconomics();
        var items=tool.list(authorized).stream().map(id->tool.detail(id,authorized)).toList();
        return new Result(items,tool.calls(),bytes("list authorized ids; detail id and status"));
    }
    public static Result batched(Set<Integer> authorized){
        var tool=new ToolEconomics();var ids=tool.list(authorized);
        var items=ids.isEmpty()?List.<PullRequest>of():tool.batch(ids,authorized);
        return new Result(items,tool.calls(),bytes("list authorized ids; batch authorized ids and status, max 24"));
    }
    private static int bytes(String schema){return schema.getBytes(StandardCharsets.UTF_8).length;}
}
