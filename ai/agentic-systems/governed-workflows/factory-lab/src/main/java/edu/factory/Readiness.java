package edu.factory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Independent typed readiness fixture, not an LLM interview or requirements-completeness oracle. */
public final class Readiness {
    private Readiness(){}
    public enum Risk { LOW, MEDIUM, HIGH, UNKNOWN }
    public static final class Held extends IllegalArgumentException {
        public Held(String code){super(code);}
    }
    static void need(boolean ok,String code){if(!ok)throw new Held(code);}
    static boolean id(String s){return s!=null&&s.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,63}");}
    static boolean digest(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static boolean sha1(String s){return s!=null&&s.matches("[0-9a-f]{40}");}
    static boolean text(String s){return s!=null&&!s.isBlank()&&s.length()<=4096;}
    static String hash(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    // Length-prefixed UTF-8 fields and explicit element counts avoid delimiter collisions.
    static String fingerprint(List<String> values){
        try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)){
            out.writeInt(values.size());
            for(String s:values){byte[] b=s.getBytes(StandardCharsets.UTF_8);out.writeInt(b.length);out.write(b);}
            out.flush();return hash(bytes.toByteArray());
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    static void addList(List<String> out,Collection<String> values){out.add(Integer.toString(values.size()));out.addAll(values);}

    /** Fixed team artifact names, actual UTF-8 contents, no skill execution or dynamic install. */
    public static String teamDigest(Map<String,String> artifacts) {
        need(artifacts!=null&&artifacts.keySet().equals(Set.of("agents","skills","guardrails","workflow"))
            &&artifacts.values().stream().allMatch(Readiness::text),"TEAM_CONFIGURATION");
        List<String> values=new ArrayList<>(List.of("team-config-v1"));
        new TreeMap<>(artifacts).forEach((key,value)->{values.add(key);values.add(hash(value.getBytes(StandardCharsets.UTF_8)));});
        return fingerprint(values);
    }

    public record Spec(String id,String creator,String body,Map<String,String> answers,List<String> openIssues,
                       Set<String> existingServices,List<String> criteria,List<String> dependencies) {
        public Spec {
            answers=Map.copyOf(answers);openIssues=List.copyOf(openIssues);existingServices=Set.copyOf(existingServices);
            criteria=List.copyOf(criteria);dependencies=List.copyOf(dependencies);
            need(Readiness.id(id)&&Readiness.id(creator)&&text(body),"SPEC_IDENTITY");
            need(answers.size()<=16&&answers.keySet().stream().allMatch(Readiness::id)
                &&answers.values().stream().allMatch(v->v.length()<=4096)
                &&openIssues.size()<=16&&openIssues.stream().allMatch(Readiness::text)
                &&existingServices.size()<=16&&existingServices.stream().allMatch(Readiness::id)
                &&criteria.size()<=16&&criteria.stream().allMatch(Readiness::id)
                &&dependencies.size()<=5&&dependencies.stream().allMatch(Readiness::id),"SPEC_BOUNDS");
        }
        public String digest(){
            List<String> fields=new ArrayList<>(List.of("spec-v1",id,creator,body,Integer.toString(answers.size())));
            new TreeMap<>(answers).forEach((k,v)->{fields.add(k);fields.add(v);});
            addList(fields,openIssues);addList(fields,new TreeSet<>(existingServices));
            addList(fields,criteria);addList(fields,dependencies);
            return fingerprint(fields);
        }
    }

    /** Independent business/architecture expectations and assessed risk. */
    public record Required(Set<String> questions,Set<String> services,Risk risk) {
        public Required {
            questions=Set.copyOf(questions);services=Set.copyOf(services);Objects.requireNonNull(risk);
            need(!questions.isEmpty()&&questions.stream().allMatch(Readiness::id)
                &&services.stream().allMatch(Readiness::id),"REQUIREMENTS");
        }
    }
    /** Current trusted base, exact integrated spec roster and designated review authority. */
    public record Facts(String project,String baseRevision,String reviewedConfig,Map<String,String> integrated,
                        Map<String,Required> required,Set<String> reviewers) {
        public Facts {
            integrated=Map.copyOf(integrated);required=Map.copyOf(required);reviewers=Set.copyOf(reviewers);
            need(id(project)&&sha1(baseRevision)&&digest(reviewedConfig)
                &&!reviewers.isEmpty()&&reviewers.stream().allMatch(Readiness::id),"PROJECT_FACTS");
        }
    }
    public record Review(String project,String specDigest,String configDigest,String baseRevision,String reviewer){}
    public record Approved(String project,String item,String specDigest,String configDigest,String baseRevision,
                           String creator,String reviewer,Risk risk,List<String> dependencies) {
        public Approved {dependencies=List.copyOf(dependencies);}
    }

    public static List<Approved> approvePlan(List<Spec> proposed,Facts facts,String actualConfig,Map<String,Review> reviews){
        need(digest(actualConfig)&&actualConfig.equals(facts.reviewedConfig()),"CONFIG_DRIFT");
        need(proposed!=null&&!proposed.isEmpty()&&proposed.size()<=6,"PLAN_SIZE");
        Map<String,Spec> specs=new LinkedHashMap<>();
        for(Spec s:proposed)need(specs.put(s.id(),s)==null,"DUPLICATE_SPEC");
        need(facts.required().keySet().equals(specs.keySet())&&reviews.keySet().equals(specs.keySet()),"REVIEW_ROSTER");
        for(Spec s:specs.values()){
            need(new HashSet<>(s.dependencies()).size()==s.dependencies().size(),"DUPLICATE_DEPENDENCY");
            need(specs.keySet().containsAll(s.dependencies()),"UNKNOWN_DEPENDENCY");
        }
        Set<String> done=new HashSet<>(),active=new HashSet<>();
        for(String item:specs.keySet())visit(item,specs,done,active);
        List<Approved> approved=new ArrayList<>();
        for(Spec s:specs.values()){
            Required required=facts.required().get(s.id());Review review=reviews.get(s.id());
            String digest=s.digest();
            need(s.openIssues().isEmpty()&&s.answers().keySet().containsAll(required.questions())
                &&required.questions().stream().allMatch(q->text(s.answers().get(q))),"UNRESOLVED_REQUIREMENT");
            need(s.existingServices().containsAll(required.services()),"SERVICE_REUSE_MISSING");
            need(s.criteria().size()>=2&&new HashSet<>(s.criteria()).size()==s.criteria().size(),"ACCEPTANCE_ROSTER");
            need(digest.equals(facts.integrated().get(s.id())),"SPEC_NOT_ON_BASE");
            need(review!=null&&facts.project().equals(review.project())&&digest.equals(review.specDigest())
                &&actualConfig.equals(review.configDigest())&&facts.baseRevision().equals(review.baseRevision())
                &&facts.reviewers().contains(review.reviewer())&&!s.creator().equals(review.reviewer()),"REVIEW_MISMATCH");
            need(required.risk()==Risk.LOW||required.risk()==Risk.MEDIUM,"RISK_HOLD");
            approved.add(new Approved(facts.project(),s.id(),digest,actualConfig,facts.baseRevision(),
                s.creator(),review.reviewer(),required.risk(),s.dependencies()));
        }
        return List.copyOf(approved);
    }
    private static void visit(String id,Map<String,Spec> specs,Set<String> done,Set<String> active){
        if(done.contains(id))return;
        need(active.add(id),"DEPENDENCY_CYCLE");
        for(String dep:specs.get(id).dependencies())visit(dep,specs,done,active);
        active.remove(id);done.add(id);
    }
}
