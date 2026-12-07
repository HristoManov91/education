package bg.hristomanov.education.sme;

import java.util.*;

public final class Experiment {
    public enum Arm { BASE, SKILL, MCP, MCP_DISCOVERY, SKILL_MCP }
    public enum Phase { AGENT, TOOL_MODEL, JUDGE }
    public enum Outcome { PASS, FAIL, ABSTAIN, ERROR }
    public record Task(String id,String channel,String symbol,String member,String expected){
        public Task {
            for(String s:List.of(id,channel,symbol,member,expected))if(s.isBlank())throw new IllegalArgumentException("Empty task");
        }
        public String prompt(){return "Inspect fixture docs: "+channel+" "+symbol+" "+member;}
    }
    public record Key(String task,int trial,Arm arm){
        public Key {if(task==null||task.isBlank()||trial<1||arm==null)throw new IllegalArgumentException("Invalid key");}
    }
    public record ModelRound(int index,List<String> offered,Integer input,Integer output){
        public ModelRound {
            offered=List.copyOf(offered);
            if(index<1||input!=null&&input<0||output!=null&&output<0)throw new IllegalArgumentException("Invalid usage");
        }
        public OptionalLong tokens(){return input==null||output==null?OptionalLong.empty():OptionalLong.of((long)input+output);}
    }
    public record Receipt(String name,String arguments,String result,boolean success){}
    public record Observed(String id,String name,String result){}
    public record Run(Key key,String snapshot,String answer,List<ModelRound> rounds,List<Receipt> receipts,List<Observed> observed,long durationNanos,boolean error){
        public Run {rounds=List.copyOf(rounds);receipts=List.copyOf(receipts);observed=List.copyOf(observed);}
    }
    public record Graded(Outcome outcome,boolean exact,boolean evidence){}
    public static Graded grade(Task task,Run run){
        if(!ReferenceVersions.FROZEN_SNAPSHOT.equals(run.snapshot())||!task.id().equals(run.key().task())||run.error())return new Graded(Outcome.ERROR,false,false);
        if(run.durationNanos()<0||run.rounds().isEmpty())return new Graded(Outcome.ERROR,false,false);
        var ids=new HashSet<String>();
        for(var o:run.observed())if(o.id()==null||!ids.add(o.id()))return new Graded(Outcome.ERROR,false,false);
        boolean validSequence=true;
        for(int i=0;i<run.rounds().size();i++)validSequence &=run.rounds().get(i).index()==i+1;
        if(!validSequence||run.receipts().stream().anyMatch(r->!r.success()))return new Graded(Outcome.ERROR,false,false);
        boolean exact=task.expected().equals(run.answer());
        // Require an actual recorded callback receipt AND an observed tool response, exactly the requested args.
        String args=arguments(task.channel(),task.symbol(),task.member());
        // The MCP bridge returns a JSON array containing a TextContent. Match exact parsed text independently below.
        var actual=run.receipts().stream().filter(r->r.name().equals("lookup_api")).toList();
        var seen=run.observed().stream().filter(o->o.name().equals("lookup_api")).toList();
        boolean proof=Set.of(Arm.MCP,Arm.MCP_DISCOVERY,Arm.SKILL_MCP).contains(run.key().arm())
            &&actual.size()==1&&seen.size()==1&&actual.getFirst().arguments().equals(args)
            &&actual.getFirst().result().equals(seen.getFirst().result())
            &&task.expected().equals(mcpText(actual.getFirst().result()));
        if(run.key().arm()==Arm.MCP_DISCOVERY){
            boolean initial=run.rounds().getFirst().offered().equals(List.of("toolSearchTool"));
            proof &= initial&&run.observed().stream().filter(o->o.name().equals("toolSearchTool")).count()==1;
        }
        if(run.key().arm()==Arm.SKILL_MCP){
            var skills=run.receipts().stream().filter(r->!r.name().equals("lookup_api")).toList();
            proof &= skills.size()==1&&run.receipts().size()==2&&run.receipts().getFirst().equals(skills.getFirst())
                &&skills.getFirst().result().contains("PROCEDURE_V1")&&run.observed().stream()
                    .anyMatch(o->o.name().equals(skills.getFirst().name())&&o.result().equals(skills.getFirst().result()));
        }else if(run.key().arm()==Arm.MCP||run.key().arm()==Arm.MCP_DISCOVERY){
            proof &=run.receipts().size()==1;
        }
        if("UNKNOWN".equals(run.answer()))return new Graded(Outcome.ABSTAIN,false,false);
        return new Graded(exact&&proof?Outcome.PASS:Outcome.FAIL,exact,proof);
    }
    public static String arguments(String channel,String symbol,String member){
        // Fixture input is bounded and generated from trusted task fields, not free-form interpolation.
        if(!Set.of("RELEASE","ANY").contains(channel)||!symbol.matches("[A-Za-z][A-Za-z0-9]{0,40}")
            ||!member.matches("[A-Za-z][A-Za-z0-9]{0,40}\\(\\)"))throw new IllegalArgumentException("Invalid fixture fields");
        return "{\"channel\":\""+channel+"\",\"symbol\":\""+symbol+"\",\"member\":\""+member+"\"}";
    }
    public static String mcpText(String json){
        try{
            var node=tools.jackson.databind.json.JsonMapper.builder().build().readTree(json);
            // Pinned Spring AI bridge emits [{ "text": "..." }] for this fixture; unlike raw MCP wire content.
            if(!node.isArray()||node.size()!=1||!node.get(0).isObject()||node.get(0).size()!=1||!node.get(0).path("text").isTextual())return "";
            return node.get(0).path("text").asText();
        }catch(RuntimeException e){return "";}
    }

    /** Single reservation ledger, fixed synthetic token ceiling. No hidden or free retries. */
    public static final class Budget {
        private final long limit;
        private long reserved,charged;
        private boolean unknown;
        private int attempts;
        private final EnumMap<Phase,Long> byPhase=new EnumMap<>(Phase.class);
        private final Map<Integer,Hold> holds=new HashMap<>();
        private record Hold(Phase phase,long ceiling){}
        public Budget(long limit){if(limit<1)throw new IllegalArgumentException();this.limit=limit;}
        public synchronized int reserve(Phase phase,long ceiling){
            Objects.requireNonNull(phase);
            if(unknown||ceiling<1||ceiling>limit-charged-reserved)throw new IllegalStateException("Budget unavailable");
            int id=++attempts;holds.put(id,new Hold(phase,ceiling));reserved+=ceiling;return id;
        }
        public synchronized void complete(int id,Long actual){
            var h=holds.remove(id);if(h==null)throw new IllegalStateException("Unknown/completed attempt");
            reserved-=h.ceiling();
            // Unknown/over-limit usage is unresolved; retain worst-case hold and forbid further admission.
            if(actual==null||actual<0||actual>h.ceiling()){unknown=true;actual=h.ceiling();}
            charged+=actual;byPhase.merge(h.phase(),actual,Long::sum);
        }
        public synchronized OptionalLong knownTotal(){return unknown||!holds.isEmpty()?OptionalLong.empty():OptionalLong.of(charged);}
        public synchronized long charged(Phase phase){return byPhase.getOrDefault(phase,0L);}
        public synchronized int attempts(){return attempts;}
    }

    public record Cell(String task,int trial,boolean holdout){
        public Cell {if(task==null||task.isBlank()||trial<1)throw new IllegalArgumentException();}
    }
    public record Result(Cell cell,Outcome outcome,boolean hardViolation,Long tokens){
        public Result{Objects.requireNonNull(cell);Objects.requireNonNull(outcome);if(tokens!=null&&tokens<0)throw new IllegalArgumentException();}
    }
    public record Candidate(String snapshot,String model,String prompt,String changedDimension,List<Result> results){
        public Candidate{results=List.copyOf(results);}
    }
    public record Verdict(boolean accepted,String reason){}
    public static Verdict compare(Set<Cell> expected,Candidate base,Candidate candidate,long minimumSaving){
        if(minimumSaving<1||expected.isEmpty()||expected.stream().noneMatch(Cell::holdout))throw new IllegalArgumentException("Holdout required");
        if(!Objects.equals(base.snapshot(),candidate.snapshot())||!Objects.equals(base.model(),candidate.model())||!Objects.equals(base.prompt(),candidate.prompt())
            ||!Set.of("tool-description","tool-filter","skill-body","discovery-policy").contains(candidate.changedDimension()))
            return new Verdict(false,"frozen configuration or change invalid");
        Map<Cell,Result> old=new HashMap<>(),next=new HashMap<>();
        for(var x:base.results())if(old.put(x.cell(),x)!=null)return new Verdict(false,"duplicate baseline");
        for(var x:candidate.results())if(next.put(x.cell(),x)!=null)return new Verdict(false,"duplicate candidate");
        if(!old.keySet().equals(expected)||!next.keySet().equals(expected))return new Verdict(false,"incomplete matrix");
        long oldCost=0,newCost=0;
        for(var key:expected){
            var a=old.get(key);var b=next.get(key);
            if(a.hardViolation()||b.hardViolation()||a.outcome()==Outcome.ERROR||b.outcome()==Outcome.ERROR||a.tokens()==null||b.tokens()==null)
                return new Verdict(false,"hard violation, error or unknown usage");
            if(a.outcome()==Outcome.PASS&&b.outcome()!=Outcome.PASS)return new Verdict(false,"quality regression "+key.task());
            // Mandatory holdout cells all pass; an all-wrong cheap candidate cannot win.
            if(key.holdout()&&b.outcome()!=Outcome.PASS)return new Verdict(false,"holdout not passed");
            oldCost=Math.addExact(oldCost,a.tokens());newCost=Math.addExact(newCost,b.tokens());
        }
        return oldCost-newCost>=minimumSaving?new Verdict(true,"eligible for human review"):new Verdict(false,"insufficient saving");
    }
    public static final class HillClimb {
        private Candidate incumbent;private final Set<Cell> expected;private final int maxAttempts;private final long saving;private int attempts;
        public HillClimb(Candidate initial,Set<Cell> expected,int maxAttempts,long saving){
            if(maxAttempts<1||maxAttempts>20)throw new IllegalArgumentException();
            incumbent=Objects.requireNonNull(initial);this.expected=Set.copyOf(expected);this.maxAttempts=maxAttempts;this.saving=saving;
        }
        public Verdict propose(Candidate next){
            if(attempts==maxAttempts)return new Verdict(false,"iteration budget exhausted");
            attempts++;var v=compare(expected,incumbent,next,saving);
            if(v.accepted())incumbent=next;return v;
        }
        public int attempts(){return attempts;}
        public Candidate incumbent(){return incumbent;}
    }
}
