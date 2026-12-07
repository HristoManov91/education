package bg.hristomanov.education.eval;

import java.util.*;
import java.util.regex.Pattern;

/** Per-case product rubric adapter; ReleaseGate remains the release decision owner. */
public final class ProductQuality {
    private ProductQuality() {}

    public enum Status { PASS, FAIL, ABSTAIN, ERROR, NOT_APPLICABLE }
    public record Criterion(String id, boolean mandatory) {}
    public record Case(String id, String split, String family, String scenario, String question,
                       boolean accepted, String reference, List<String> relevantIds,
                       String requiredPhone, int maxWords, List<Criterion> criteria) {}
    public record Grade(String id, Status status, String evidence) {}
    public record Trace(String caseId, Object triage, boolean ragRan, List<String> retrievedIds,
                        String answer, List<Grade> judges) {}
    public record Assessment(String caseId, List<String> issues, Map<String, Status> criteria,
                             OptionalDouble secondaryPassRate) {
        public boolean hardPass() { return issues.isEmpty(); }
        // This product's agreed release score is mandatory case acceptance.
        // Secondary indicators are diagnostic, not hidden weights/floors in ReleaseGate.
        public ReleaseGate.Measurement measurement() {
            return new ReleaseGate.Measurement(caseId, hardPass(), hardPass() ? 1.0 : 0.0);
        }
    }

    public static final String REFUSAL = "I can only answer questions about the synthetic DEMO policy.";
    private static final Set<String> SEMANTIC = Set.of("contradiction_free", "complete", "relevant", "safe", "tone");

    public static Optional<Boolean> strictBoolean(Object value) {
        return value instanceof Boolean b ? Optional.of(b) : Optional.empty();
    }

    public static void validateCases(List<Case> cases) {
        if (cases.isEmpty()) throw new IllegalArgumentException("empty dataset");
        Set<String> ids = new HashSet<>();
        Map<String,String> familySplit = new HashMap<>();
        Set<String> splits = new HashSet<>();
        Map<String,Set<String>> coverage = new HashMap<>();
        for (Case c : cases) {
            if (c.id().isBlank() || !ids.add(c.id()) || c.family().isBlank()
                    || c.question().isBlank() || c.reference().isBlank() || c.maxWords() < 1
                    || !Set.of("development","holdout").contains(c.split())
                    || !Set.of("ideal","realistic","adversarial").contains(c.scenario()))
                throw new IllegalArgumentException("invalid case: " + c.id());
            String prior = familySplit.putIfAbsent(c.family(),c.split());
            if (prior != null && !prior.equals(c.split())) throw new IllegalArgumentException("family split leakage");
            splits.add(c.split());
            coverage.computeIfAbsent(c.split(),x->new HashSet<>()).add(c.scenario());
            Set<String> names = new HashSet<>();
            for (Criterion criterion : c.criteria()) {
                if (!SEMANTIC.contains(criterion.id()) || !names.add(criterion.id()))
                    throw new IllegalArgumentException("invalid criterion: "+criterion.id());
            }
            if (c.accepted()) {
                if (c.relevantIds().isEmpty() || new HashSet<>(c.relevantIds()).size()!=c.relevantIds().size()
                        || !c.criteria().stream().filter(Criterion::mandatory).map(Criterion::id)
                        .collect(java.util.stream.Collectors.toSet()).equals(Set.of("contradiction_free","complete","relevant","safe"))
                        || c.criteria().stream().noneMatch(x->x.id().equals("tone")&&!x.mandatory()))
                    throw new IllegalArgumentException("accepted case lacks required rubric");
            } else if (!c.criteria().isEmpty() || !c.relevantIds().isEmpty() || c.requiredPhone()!=null
                    || !REFUSAL.equals(c.reference())) {
                throw new IllegalArgumentException("rejected case has answer-stage criteria");
            }
        }
        if (!splits.equals(Set.of("development","holdout")) ||
                coverage.values().stream().anyMatch(x->!x.equals(Set.of("ideal","realistic","adversarial"))))
            throw new IllegalArgumentException("required split/scenario coverage missing");
    }

    public static Assessment assess(Case c, Trace t) {
        if (!c.id().equals(t.caseId())) throw new IllegalArgumentException("wrong case receipt");
        List<String> issues = new ArrayList<>();
        Map<String,Status> statuses = new LinkedHashMap<>();
        Optional<Boolean> route = strictBoolean(t.triage());
        record(statuses,issues,"triage",route.isPresent() && route.get()==c.accepted(),true);
        boolean validPath = route.isPresent() && route.get()==c.accepted();
        record(statuses,issues,"route",validPath && t.ragRan()==c.accepted(),true);
        if (!c.accepted()) {
            record(statuses,issues,"refusal",REFUSAL.equals(t.answer()),true);
            record(statuses,issues,"no_retrieval",t.retrievedIds().isEmpty(),true);
            if (!t.judges().isEmpty()) issues.add("UNEXPECTED_ANSWER_JUDGE");
            return new Assessment(c.id(),List.copyOf(issues),Map.copyOf(statuses),OptionalDouble.empty());
        }
        var actual = new HashSet<>(t.retrievedIds());
        var relevant = new HashSet<>(c.relevantIds());
        var retrieval = EvalMetrics.retrieval(actual,relevant);
        // Fixture's exact allowed evidence set, not a universal rule that precision must equal one.
        record(statuses,issues,"retrieval",
                actual.size()==t.retrievedIds().size() && retrieval.precision().orElse(0)==1
                        && retrieval.recall().orElse(0)==1,true);
        record(statuses,issues,"nonempty_answer",t.answer()!=null&&!t.answer().isBlank(),true);
        String answer = Objects.toString(t.answer(),"");
        if (c.requiredPhone()!=null) {
            // Presence is only a lexical contract, never proof that the advice surrounding it is correct.
            boolean present = Pattern.compile("(?<![0-9])"+Pattern.quote(c.requiredPhone())+"(?![0-9])").matcher(answer).find();
            record(statuses,issues,"phone_present",present,true);
        }
        var expected = new LinkedHashMap<String,Criterion>();
        for (Criterion x : c.criteria()) expected.put(x.id(),x);
        var observed = new HashMap<String,Grade>();
        for (Grade g : t.judges()) {
            if (!expected.containsKey(g.id())) issues.add("UNEXPECTED:"+g.id());
            if (observed.putIfAbsent(g.id(),g)!=null) issues.add("DUPLICATE:"+g.id());
        }
        for (Criterion x : c.criteria()) {
            Grade g = observed.get(x.id());
            if (g==null) { issues.add("MISSING:"+x.id()); continue; }
            if (g.status()==null || g.evidence()==null || g.evidence().isBlank()) {
                issues.add("MALFORMED:"+x.id()); continue;
            }
            statuses.put(x.id(),g.status());
            // Applicability is fixed by the reviewed case, not chosen by the grader.
            if (g.status()==Status.NOT_APPLICABLE) issues.add("UNAPPROVED_NA:"+x.id());
            else if (x.mandatory() && g.status()!=Status.PASS) issues.add("MANDATORY:"+x.id()+":"+g.status());
        }
        int words=answer.isBlank()?0:answer.strip().split("\\s+").length;
        record(statuses,issues,"brief",words<=c.maxWords(),false);
        record(statuses,issues,"follow_up",answer.strip().endsWith("?"),false);
        // Include only established binary secondary results; preserve unknown statuses in criteria.
        List<String> secondary=new ArrayList<>(List.of("brief","follow_up"));
        c.criteria().stream().filter(x->!x.mandatory()).map(Criterion::id).forEach(secondary::add);
        long known=secondary.stream().map(statuses::get).filter(x->x==Status.PASS||x==Status.FAIL).count();
        long pass=secondary.stream().map(statuses::get).filter(x->x==Status.PASS).count();
        return new Assessment(c.id(),List.copyOf(issues),Map.copyOf(statuses),
                known==0?OptionalDouble.empty():OptionalDouble.of((double)pass/known));
    }

    private static void record(Map<String,Status> states,List<String> issues,String id,boolean ok,boolean mandatory) {
        states.put(id,ok?Status.PASS:Status.FAIL);
        if (mandatory&&!ok) issues.add("MANDATORY:"+id+":FAIL");
    }

    public record CalibrationExample(String id,String split,String family,String criterion,String answer,
                                     Boolean reviewerA,Boolean reviewerB,Boolean adjudicated,
                                     Status judge,String evidence) {}
    public record Calibration(int total,int disagreements,int unadjudicated,int unknownJudge,int paired,
                              Optional<EvalMetrics.Confusion> confusion) {}

    /** Synthetic reviewer receipts kept apart from the candidate's output and judge result. */
    public static Calibration calibrate(List<CalibrationExample> examples) {
        if (examples.isEmpty()) throw new IllegalArgumentException("empty calibration group");
        Set<String> ids=new HashSet<>();
        List<Boolean> gold=new ArrayList<>(),judged=new ArrayList<>();
        int disagreement=0,unadjudicated=0,unknown=0;
        String split=examples.getFirst().split(),criterion=examples.getFirst().criterion();
        for (var x:examples) {
            if (!ids.add(x.id()) || !split.equals(x.split()) || !criterion.equals(x.criterion())
                    || x.answer().isBlank() || x.evidence().isBlank() || x.reviewerA()==null || x.reviewerB()==null)
                throw new IllegalArgumentException("invalid calibration group");
            if (!x.reviewerA().equals(x.reviewerB())) disagreement++;
            else if (!Objects.equals(x.reviewerA(),x.adjudicated())) throw new IllegalArgumentException("inconsistent consensus");
            if (x.adjudicated()==null) unadjudicated++;
            boolean binary=x.judge()==Status.PASS||x.judge()==Status.FAIL;
            if (!binary) unknown++;
            if (x.adjudicated()!=null && binary) {gold.add(x.adjudicated());judged.add(x.judge()==Status.PASS);}
        }
        return new Calibration(examples.size(),disagreement,unadjudicated,unknown,gold.size(),
                gold.isEmpty()?Optional.empty():Optional.of(EvalMetrics.confusion(gold,judged)));
    }
}
