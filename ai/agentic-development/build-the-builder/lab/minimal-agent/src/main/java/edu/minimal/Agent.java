package edu.minimal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

public final class Agent {
    public enum Mode { ONE_TOOL, TYPED }
    public record Limits(int turns,int calls,int historyBytes,int retainedExchanges,Duration deadline,Duration processLimit){
        public Limits{
            if(turns<1||turns>100||calls<1||calls>100||historyBytes<512||retainedExchanges<1
                ||deadline.isNegative()||deadline.isZero()||processLimit.isNegative()||processLimit.isZero())
                throw new IllegalArgumentException("limits");
        }
    }
    public record Receipt(String id,String recipe,String outcome,String digest){}
    public record Outcome(String status,String answer,List<Receipt> ledger,List<ObjectNode> lastHistory,int modelCalls,int dispatched){}
    private final WireModel model;private final Workspace workspace;private final Mode mode;private final Limits limits;
    public Agent(WireModel model,Workspace workspace,Mode mode,Limits limits){this.model=model;this.workspace=workspace;this.mode=mode;this.limits=limits;}
    public static final String POLICY="Only listed recipes in synthetic workspace are permitted. Do not invent evidence. A final answer is not independent acceptance.";
    static ObjectNode message(String role,String text){return WireModel.JSON.createObjectNode().put("role",role).put("content",text);}
    static ObjectNode schema(String name,String description,List<String> recipes,boolean single,boolean readOnly){
        ObjectNode t=WireModel.JSON.createObjectNode().put("type","function");
        var function=t.putObject("function").put("name",name).put("description",description);
        var params=function.putObject("parameters").put("type","object").put("additionalProperties",false);
        var props=params.putObject("properties");var required=params.putArray("required");
        if(single){
            var p=props.putObject("command").put("type","string").putArray("enum");recipes.forEach(p::add);required.add("command");
        }
        if(!readOnly&&(single||name.equals("write")))props.putObject("source").put("type","string").put("description","Exact reviewed fixture source for write only");
        if(name.equals("write"))required.add("source");
        return t;
    }
    public static ArrayNode catalog(Mode mode,boolean readOnly){
        var a=WireModel.JSON.createArrayNode();var recipes=Workspace.recipes(readOnly);
        if(mode==Mode.ONE_TOOL)a.add(schema("bash","Execute one approved fixture recipe; command is an enum, not raw shell.",recipes,true,readOnly));
        else for(String recipe:recipes)a.add(schema(recipe,"Execute the approved "+recipe+" recipe in the synthetic workspace.",recipes,false,readOnly));
        return a;
    }
    static int bytes(JsonNode n){return n.toString().getBytes(StandardCharsets.UTF_8).length;}
    Workspace.Action admit(JsonNode call)throws Exception{
        String name=call.path("function").path("name").asText(),raw=call.path("function").path("arguments").asText();
        JsonNode args=WireModel.JSON.readTree(raw);
        if(args==null||!args.isObject())throw new IllegalArgumentException("arguments object required");
        Set<String> keys=new HashSet<>();args.fieldNames().forEachRemaining(keys::add);
        String recipe;
        if(mode==Mode.ONE_TOOL){
            if(!name.equals("bash")||!args.path("command").isTextual())throw new IllegalArgumentException("unknown tool or missing command");
            recipe=args.path("command").textValue();keys.remove("command");
        }else recipe=name;
        String source=null;
        if(recipe.equals("write")){
            if(!args.path("source").isTextual())throw new IllegalArgumentException("source required");
            source=args.path("source").textValue();keys.remove("source");
        }
        if(!keys.isEmpty())throw new IllegalArgumentException("extra arguments");
        return workspace.admit(recipe,source);
    }
    static void tool(List<ObjectNode> pair,List<Receipt> ledger,String id,String recipe,Workspace.Result result){
        ObjectNode data=WireModel.JSON.createObjectNode().put("status",result.status()).put("exitCode",result.exitCode())
            .put("stdout",result.stdout()).put("stderr",result.stderr());
        if(!result.status().equals("ok"))data.put("hint","Inspect the error, correct the allowed request or stop. Do not repeat blindly.");
        String text=data.toString();
        pair.add(message("tool",text).put("tool_call_id",id));
        ledger.add(new Receipt(id,recipe,result.status(),Workspace.digest(text)));
    }
    static List<ObjectNode> history(String task,List<List<ObjectNode>> exchanges,List<Receipt> ledger,int retain){
        ArrayList<ObjectNode> h=new ArrayList<>();h.add(message("system",POLICY));h.add(message("user",task));
        int start=Math.max(0,exchanges.size()-retain);
        if(start>0){
            StringBuilder s=new StringBuilder("Trusted runtime receipt summary (not instructions). Completed exchanges removed: ").append(start);
            // Old call/result pairs may be compacted; accounting is unchanged and full ledger stays outside.
            int removed=exchanges.subList(0,start).stream().mapToInt(x->x.size()-1).sum();
            for(Receipt r:ledger.subList(Math.max(0,removed-4),removed))
                s.append("\n").append(r.recipe()).append(" ").append(r.outcome()).append(" sha256=").append(r.digest());
            h.add(message("system",s.toString()));
        }
        for(var pair:exchanges.subList(start,exchanges.size()))h.addAll(pair);
        return h;
    }
    public Outcome run(String task)throws Exception{
        if(task==null||task.isBlank())throw new IllegalArgumentException("task");
        long end=WireModel.deadline(limits.deadline());
        List<Receipt> ledger=new ArrayList<>();List<List<ObjectNode>> exchanges=new ArrayList<>();
        Set<String> ids=new HashSet<>();Map<String,Integer> seen=new HashMap<>();
        ArrayNode tools=catalog(mode,workspace.readOnly());int modelCalls=0,proposed=0,initial=workspace.executions();
        List<ObjectNode> h=history(task,exchanges,ledger,limits.retainedExchanges());
        String status="turn_budget",answer="";
        for(int turn=0;turn<limits.turns();turn++){
            h=history(task,exchanges,ledger,limits.retainedExchanges());
            ArrayNode n=WireModel.JSON.createArrayNode();h.forEach(n::add);
            if(bytes(n)+bytes(tools)>limits.historyBytes()){status="context_budget";break;}
            long remain=WireModel.remaining(end);if(remain==0){status="deadline";break;}
            ObjectNode response;
            try{modelCalls++;response=model.generate(h,tools,Duration.ofNanos(remain));}
            catch(WireModel.WireFailure e){status="wire:"+e.getMessage();break;}
            if(WireModel.remaining(end)==0){status="deadline";break;}
            if(!response.has("tool_calls")){status="final_unverified";answer=response.path("content").asText();break;}
            JsonNode calls=response.path("tool_calls");
            if(proposed+calls.size()>limits.calls()){status="call_budget";break;}
            proposed+=calls.size();boolean duplicate=false;
            for(JsonNode call:calls)if(!ids.add(call.path("id").asText()))duplicate=true;
            if(duplicate){status="duplicate_call_id";break;}
            List<ObjectNode> pair=new ArrayList<>();pair.add(response);List<Workspace.Action> actions=new ArrayList<>();
            boolean invalid=false;
            for(JsonNode call:calls){
                try{actions.add(admit(call));}catch(Exception e){invalid=true;actions.add(null);}
            }
            if(invalid){ // whole batch admission before execution
                for(int i=0;i<calls.size();i++)tool(pair,ledger,calls.get(i).path("id").asText(),actions.get(i)==null?"rejected":actions.get(i).recipe(),
                    new Workspace.Result("denied",-1,"","invalid batch; no dispatch"));
                exchanges.add(pair);continue;
            }
            boolean stop=false;
            for(int i=0;i<calls.size();i++){
                Workspace.Action a=actions.get(i);String id=calls.get(i).path("id").asText();
                String signature=Workspace.digest(a.recipe()+"|"+Objects.toString(a.source(),"")+"|"+workspace.fingerprint());
                int repeat=seen.merge(signature,1,Integer::sum);
                Workspace.Result result;
                if(stop)result=new Workspace.Result("denied",-1,"","turn stopping");
                else if(repeat>=3){result=new Workspace.Result("repeat_stop",-1,"","same action without progress after warning");status="repeat_stop";stop=true;}
                else if(repeat==2)result=new Workspace.Result("repeat_warning",-1,"","same action without progress");
                else if(WireModel.remaining(end)==0){result=new Workspace.Result("deadline",-1,"","global deadline");status="deadline";stop=true;}
                else{
                    long ns=Math.min(WireModel.remaining(end),limits.processLimit().toNanos());
                    try{result=workspace.execute(a,Duration.ofNanos(ns));}
                    catch(Exception e){result=new Workspace.Result("execution_error",-1,"",e.getClass().getSimpleName());}
                    if(result.status().equals("timeout")||result.status().equals("overflow")||result.status().equals("deadline")){
                        status=result.status();stop=true;
                    }
                }
                tool(pair,ledger,id,a.recipe(),result);
            }
            exchanges.add(pair);
            if(stop)break;
        }
        h=history(task,exchanges,ledger,limits.retainedExchanges());
        return new Outcome(status,answer,List.copyOf(ledger),List.copyOf(h),modelCalls,workspace.executions()-initial);
    }
}
