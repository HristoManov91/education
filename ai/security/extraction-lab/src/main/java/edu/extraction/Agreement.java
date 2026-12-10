package edu.extraction;

import java.util.*;

/** Compare pre-screened proposals, not model authority. All planned participants count. */
public final class Agreement {
    private Agreement(){}
    public enum State { RETURNED, ERROR, DENIED }
    public record Receipt(String participant,State state,String json) {
        public Receipt {
            if(participant==null || participant.isBlank() || state==null
                || (state==State.RETURNED)!=(json!=null))
                throw new IllegalArgumentException("INVALID_RECEIPT");
        }
    }
    public record Report(int expected,int valid,int invalid,int errors,int denied,int missing,
                         int wholeRecordMode,Map<String,Integer> fieldModes,Optional<Invoice> quorum) {
        public Report {
            fieldModes=Map.copyOf(fieldModes);quorum=Objects.requireNonNull(quorum);
            if(expected<=0 || valid+invalid+errors+denied+missing!=expected)
                throw new IllegalArgumentException("INVALID_ACCOUNTING");
        }
        // Observed fractions, not calibrated confidence or probabilities of correctness.
        public double recordAgreement(){return (double)wholeRecordMode/expected;}
        public double fieldAgreement(String key){return (double)fieldModes.getOrDefault(key,0)/expected;}
    }
    public record RunIdentity(String sourceDigest,String modelRevision,String promptRevision,
                              String validatorRevision,String parameterRevision) {
        public RunIdentity {
            if(sourceDigest==null || !sourceDigest.matches("[0-9a-f]{64}")
                || List.of(modelRevision,promptRevision,validatorRevision,parameterRevision)
                    .stream().anyMatch(String::isBlank))
                throw new IllegalArgumentException("INVALID_RUN_IDENTITY");
        }
    }
    public record Trial(RunIdentity identity,Receipt receipt){}

    public static Report compare(List<String> roster,List<Receipt> receipts,Set<String> requiredFacts,
                                 InvoicePolicy policy) {
        if(roster==null || roster.size()<2 || roster.size()>100
            || roster.stream().anyMatch(id->id==null || id.isBlank())
            || new HashSet<>(roster).size()!=roster.size())
            throw new IllegalArgumentException("INVALID_ROSTER");
        Set<String> expected=Set.copyOf(roster);
        Map<String,Receipt> seen=new HashMap<>();
        for(Receipt receipt:receipts) {
            if(!expected.contains(receipt.participant()) || seen.put(receipt.participant(),receipt)!=null)
                throw new IllegalArgumentException("UNKNOWN_OR_DUPLICATE_PARTICIPANT");
        }
        StrictInvoiceJson parser=new StrictInvoiceJson();
        Map<Invoice,Integer> counts=new HashMap<>();
        Map<String,Map<String,Integer>> fields=new TreeMap<>();
        for(String key:requiredFacts) fields.put(key,new HashMap<>());
        int valid=0,invalid=0,errors=0,denied=0,missing=0;
        for(String id:roster) {
            Receipt r=seen.get(id);
            if(r==null){missing++;continue;}
            if(r.state()==State.ERROR){errors++;continue;}
            if(r.state()==State.DENIED){denied++;continue;}
            Invoice invoice;
            try {invoice=parser.parse(r.json());}
            catch(StrictInvoiceJson.Invalid ignored){invalid++;continue;}
            if(!policy.validate(invoice).isEmpty()){invalid++;continue;}
            valid++;
            counts.merge(invoice,1,Integer::sum);
            SourceVerification.facts(invoice).forEach((key,value)->
                fields.computeIfAbsent(key,k->new HashMap<>()).merge(value,1,Integer::sum));
        }
        int mode=counts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        // More than half the entire planned roster; exactly one such candidate is possible.
        Optional<Invoice> quorum=counts.entrySet().stream()
            .filter(e->e.getValue()>roster.size()/2).map(Map.Entry::getKey).findFirst();
        Map<String,Integer> fieldModes=new TreeMap<>();
        fields.forEach((key,values)->fieldModes.put(key,values.values().stream().mapToInt(Integer::intValue).max().orElse(0)));
        return new Report(roster.size(),valid,invalid,errors,denied,missing,mode,fieldModes,quorum);
    }

    /** Repeated trials belong to a frozen source/model/prompt/validator/parameter arm.
     * Parameter changes (including temperature/seed) require a different arm. */
    public static Report stability(RunIdentity frozen,List<String> planned,List<Trial> observations,
                                   Set<String> requiredFacts,InvoicePolicy policy) {
        Objects.requireNonNull(frozen);
        List<Receipt> receipts=new ArrayList<>();
        for(Trial observation:observations){
            if(!frozen.equals(observation.identity())) throw new IllegalArgumentException("MIXED_EXPERIMENT_ARM");
            receipts.add(observation.receipt());
        }
        return compare(planned,receipts,requiredFacts,policy);
    }
}
