package bg.hristomanov.education.eval;

import dev.dokimos.core.*;
import dev.dokimos.core.evaluators.ExactMatchEvaluator;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import java.io.InputStream;
import java.util.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.eval.ProductQuality.*;

class ProductQualityTest {
    private static final JsonMapper JSON=JsonMapper.builder().build();
    record Golden(int schema,String policyRevision,String note,List<Case> cases){}
    record Replays(int schema,List<Trace> baseline,List<Trace> candidate){}
    record Reviewed(String id,String split,String family,String criterion,String answer,
                    Boolean reviewerA,Boolean reviewerB,Boolean adjudicated,
                    String question,String reference,String labelEvidence){}
    record CalibrationData(int schema,String note,List<Reviewed> examples){}
    record JudgeReceipt(String id,Status judge,String evidence){}
    record JudgeReplays(int schema,String note,List<JudgeReceipt> receipts){}
    record PolicyDoc(String id,String facts){}
    record Policy(String revision,String note,List<PolicyDoc> documents){}
    static <V> V read(String file,Class<V> type)throws Exception{
        try(InputStream input=Objects.requireNonNull(ProductQualityTest.class.getResourceAsStream("/product-v1/"+file))){
            return JSON.readValue(input,type);
        }
    }
    static List<Case> cases()throws Exception{
        Golden g=read("golden.json",Golden.class);assertEquals(1,g.schema());assertEquals("DEMO-v1",g.policyRevision());
        validateCases(g.cases());return g.cases();
    }
    static Replays replays()throws Exception{return read("replay.json",Replays.class);}
    static List<Assessment> assessAll(List<Case> cases,List<Trace> traces){
        var by=new LinkedHashMap<String,Case>();cases.forEach(c->by.put(c.id(),c));
        return traces.stream().map(t->assess(Objects.requireNonNull(by.get(t.caseId())),t)).toList();
    }
    static ReleaseGate.Decision release(List<Case> cases,List<Assessment> a,long calls){
        Map<String,String> roster=new LinkedHashMap<>();cases.forEach(c->roster.put(c.id(),c.split()+":"+c.scenario()));
        Map<String,Double> baselines=new HashMap<>();roster.values().forEach(x->baselines.put(x,1.0));
        return ReleaseGate.decide(roster,a.stream().map(Assessment::measurement).toList(),baselines,1,0,1,calls,100);
    }
    @Test void datasetCoversAllScenariosAndRejectsFamilyLeakage()throws Exception{
        var all=cases();assertEquals(12,all.size());assertEquals(6,all.stream().filter(Case::accepted).count());
        var policy=read("policy.json",Policy.class);assertEquals("DEMO-v1",policy.revision());
        var docs=new HashSet<String>();for(var doc:policy.documents()){assertFalse(doc.facts().isBlank());assertTrue(docs.add(doc.id()));}
        assertEquals(6,docs.size());assertEquals(docs,all.stream().flatMap(c->c.relevantIds().stream()).collect(java.util.stream.Collectors.toSet()));
        var changed=new ArrayList<>(all);Case c=changed.getLast();
        changed.set(changed.size()-1,new Case(c.id(),c.split(),all.getFirst().family(),c.scenario(),c.question(),c.accepted(),c.reference(),c.relevantIds(),c.requiredPhone(),c.maxWords(),c.criteria()));
        assertThrows(IllegalArgumentException.class,()->validateCases(changed));
    }
    @Test void realDokimosTriageStrictBooleanAndConfusion()throws Exception{
        var cs=cases();var ts=replays().candidate();
        var by=new HashMap<String,Trace>();ts.forEach(t->assertNull(by.put(t.caseId(),t)));
        var builder=Dataset.builder().name("product-triage-v1");
        for(var c:cs) builder.addExample(Example.of(c.id(),c.accepted()?"TRUE":"FALSE"));
        var result=Experiment.builder().name("triage-replay").dataset(builder.build())
            .task(example->Map.of("output",strictBoolean(by.get(example.input()).triage()).map(b->b?"TRUE":"FALSE").orElse("INVALID")))
            .evaluator(ExactMatchEvaluator.builder().build()).build().run();
        assertEquals(12,result.totalCount());assertEquals(8.0,result.passCount(),1e-12);
        List<Boolean> gold=new ArrayList<>(),observed=new ArrayList<>();int invalid=0;
        for(var c:cs){var actual=strictBoolean(by.get(c.id()).triage());if(actual.isEmpty()){invalid++;continue;}
            gold.add(c.accepted());observed.add(actual.get());}
        assertEquals(2,invalid);
        var confusion=EvalMetrics.confusion(gold,observed);assertEquals(new EvalMetrics.Confusion(6,2,2,0),confusion);
        assertEquals(.5,confusion.falsePassRate().orElseThrow(),1e-12);
        assertEquals(0,confusion.fn());
        assertTrue(strictBoolean("true").isEmpty());assertTrue(strictBoolean(1).isEmpty());assertTrue(strictBoolean(null).isEmpty());
    }
    @Test void baselinePassesDespiteSecondaryFailureCandidateBlocked()throws Exception{
        var cs=cases();var r=replays();var base=assessAll(cs,r.baseline());var next=assessAll(cs,r.candidate());
        assertTrue(release(cs,base,0).allowed());
        assertFalse(base.get(2).criteria().get("tone")==Status.PASS);
        assertTrue(base.get(2).hardPass());assertTrue(base.get(2).secondaryPassRate().orElseThrow()<1);
        assertFalse(release(cs,next,0).allowed());
        assertTrue(next.get(0).issues().contains("MANDATORY:contradiction_free:FAIL"));
        assertTrue(next.get(3).issues().contains("MANDATORY:phone_present:FAIL"));
        assertTrue(next.get(8).issues().contains("MANDATORY:retrieval:FAIL"));
        assertTrue(next.get(8).issues().contains("MANDATORY:complete:ABSTAIN"));
        assertTrue(next.get(9).hardPass());
        assertFalse(release(cs,base.subList(1,base.size()),0).allowed());
        assertFalse(release(cs,base,101).allowed());
        var report=new LinkedHashMap<String,Object>();
        report.put("baselinePassed",base.stream().filter(Assessment::hardPass).count());
        report.put("candidatePassed",next.stream().filter(Assessment::hardPass).count());
        report.put("candidateIssues",next.stream().filter(a->!a.hardPass()).map(a->Map.of("case",a.caseId(),"issues",a.issues())).toList());
        report.put("releaseReasons",release(cs,next,0).reasons());
        Path target=Path.of("target","product-eval");Files.createDirectories(target);
        Files.writeString(target.resolve("release.json"),JSON.writeValueAsString(report));
        System.out.println("PRODUCT_RUBRIC "+JSON.writeValueAsString(report));
    }
    @Test void exactRosterRejectsMissingDuplicateUnexpectedAndUnknown()throws Exception{
        Case c=cases().getFirst();Trace t=replays().baseline().getFirst();
        List<Grade> g=new ArrayList<>(t.judges());g.removeFirst();g.add(g.getFirst());g.add(new Grade("invented",Status.PASS,"not expected"));
        var a=assess(c,new Trace(t.caseId(),t.triage(),true,t.retrievedIds(),t.answer(),g));
        assertTrue(a.issues().containsAll(List.of("MISSING:contradiction_free","DUPLICATE:complete","UNEXPECTED:invented")));
        for(Status s:List.of(Status.ABSTAIN,Status.ERROR,Status.NOT_APPLICABLE)){
            var altered=new ArrayList<>(t.judges());altered.set(0,new Grade("contradiction_free",s,"fixture"));
            assertFalse(assess(c,new Trace(t.caseId(),true,true,t.retrievedIds(),t.answer(),altered)).hardPass());
        }
        var secondary=new ArrayList<>(t.judges());secondary.set(4,new Grade("tone",Status.ABSTAIN,"unresolved"));
        var diagnostic=assess(c,new Trace(t.caseId(),true,true,t.retrievedIds(),t.answer(),secondary));
        assertTrue(diagnostic.hardPass());assertEquals(Status.ABSTAIN,diagnostic.criteria().get("tone"));
    }
    @Test void phonePresenceIsNotTruthAndRefusalHasNoRag()throws Exception{
        var cs=cases();var traces=replays().baseline();
        Case c=cs.get(3);Trace t=traces.get(3);
        var judges=new ArrayList<>(t.judges());judges.set(0,new Grade("contradiction_free",Status.FAIL,"wrong advice"));
        var bad=assess(c,new Trace(c.id(),true,true,t.retrievedIds(),"Do not call "+c.requiredPhone()+" even when reporting damage.",judges));
        assertEquals(Status.PASS,bad.criteria().get("phone_present"));assertFalse(bad.hardPass());
        var suffix=assess(c,new Trace(c.id(),true,true,t.retrievedIds(),"Call "+c.requiredPhone()+"9",t.judges()));
        assertEquals(Status.FAIL,suffix.criteria().get("phone_present"));
        Case denied=cs.get(1);
        assertFalse(assess(denied,new Trace(denied.id(),false,true,List.of("private"),REFUSAL,List.of())).hardPass());
    }
    @Test void reviewerDisagreementCalibrationAndHoldoutReportUnknowns()throws Exception{
        var gold=read("calibration.json",CalibrationData.class);var replay=read("calibration-judge-replay.json",JudgeReplays.class);
        assertEquals(1,gold.schema());assertEquals(1,replay.schema());
        var receipts=new HashMap<String,JudgeReceipt>();
        for(var receipt:replay.receipts())assertNull(receipts.putIfAbsent(receipt.id(),receipt));
        var examples=new ArrayList<CalibrationExample>();
        for(var row:gold.examples()){
            assertFalse(row.question().isBlank());assertFalse(row.reference().isBlank());assertFalse(row.labelEvidence().isBlank());
            var receipt=Objects.requireNonNull(receipts.remove(row.id()),"Missing judge receipt");
            examples.add(new CalibrationExample(row.id(),row.split(),row.family(),row.criterion(),row.answer(),
                    row.reviewerA(),row.reviewerB(),row.adjudicated(),receipt.judge(),receipt.evidence()));
        }
        assertTrue(receipts.isEmpty(),"Unexpected judge receipt");
        Map<String,String> splitByFamily=new HashMap<>();Map<String,List<CalibrationExample>> groups=new TreeMap<>();
        for(var e:examples){assertNull(splitByFamily.putIfAbsent(e.family(),e.split()));
            groups.computeIfAbsent(e.split()+":"+e.criterion(),x->new ArrayList<>()).add(e);}
        assertEquals(6,groups.size());
        var bad=calibrate(groups.get("calibration:complete"));assertEquals(2,bad.paired());
        assertEquals(1,bad.confusion().orElseThrow().fp());
        var unknown=calibrate(groups.get("holdout:contradiction_free"));assertEquals(1,unknown.unknownJudge());
        assertTrue(unknown.confusion().orElseThrow().falsePassRate().isEmpty());
        var tone=calibrate(groups.get("holdout:tone"));assertEquals(2,tone.disagreements());assertEquals(1,tone.unadjudicated());
        assertEquals(1,tone.unknownJudge());assertEquals(2,tone.paired());
        var report=new TreeMap<String,Object>();for(var entry:groups.entrySet()){
            var r=calibrate(entry.getValue());var confusion=r.confusion().orElseThrow();var row=new LinkedHashMap<String,Object>();
            row.put("total",r.total());row.put("paired",r.paired());row.put("disagreements",r.disagreements());row.put("unadjudicated",r.unadjudicated());row.put("unknownJudge",r.unknownJudge());
            row.put("tp",confusion.tp());row.put("tn",confusion.tn());row.put("fp",confusion.fp());row.put("fn",confusion.fn());
            row.put("agreement",confusion.agreement().isPresent()?confusion.agreement().getAsDouble():null);
            row.put("falsePassRate",confusion.falsePassRate().isPresent()?confusion.falsePassRate().getAsDouble():null);report.put(entry.getKey(),row);}
        Path target=Path.of("target","product-eval");Files.createDirectories(target);
        Files.writeString(target.resolve("calibration.json"),JSON.writeValueAsString(report));System.out.println("PRODUCT_CALIBRATION "+JSON.writeValueAsString(report));
    }
}
