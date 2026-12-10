package edu.extraction;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Independent labeled source facts are supplied by the trusted fixture review process. */
public final class SourceVerification {
    private SourceVerification(){}
    public record Review(String documentSha256,Map<String,String> facts,String reviewer) {
        public Review {
            if(documentSha256==null || !documentSha256.matches("[0-9a-f]{64}")
                || reviewer==null || reviewer.isBlank() || facts==null || facts.isEmpty())
                throw new IllegalArgumentException("REVIEW_REQUIRED");
            facts=Map.copyOf(facts);
        }
    }
    public record Mirror(boolean bound,boolean roundTrip,Set<String> missing,Set<String> changed,Set<String> unsupported) {
        public Mirror {missing=Set.copyOf(missing);changed=Set.copyOf(changed);unsupported=Set.copyOf(unsupported);}
        public boolean faithful(){return bound && roundTrip && missing.isEmpty() && changed.isEmpty() && unsupported.isEmpty();}
    }
    public static String digest(String document) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(document.getBytes(StandardCharsets.UTF_8)));
        } catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public static Map<String,String> facts(Invoice invoice) {
        // Precondition: structurally and semantically validated normalized candidate.
        Map<String,String> f=new TreeMap<>();
        f.put("invoiceId",invoice.invoiceId());f.put("vendorId",invoice.vendorId());
        f.put("date",invoice.date().toString());f.put("currency",invoice.currency());
        f.put("net",invoice.net().toPlainString());f.put("taxRate",invoice.taxRate().toPlainString());
        f.put("tax",invoice.tax().toPlainString());f.put("total",invoice.total().toPlainString());
        for(var line:invoice.lines()) {
            String prefix="line."+line.lineId()+".";
            if(f.put(prefix+"quantity",Integer.toString(line.quantity()))!=null)
                throw new IllegalArgumentException("DUPLICATE_LINE");
            f.put(prefix+"unitPrice",line.unitPrice().toPlainString());
        }
        return Map.copyOf(f);
    }
    public static String reconstruct(Invoice invoice) {
        StringBuilder text=new StringBuilder();
        new TreeMap<>(facts(invoice)).forEach((key,value)->text.append(key).append('=').append(value).append('\n'));
        return text.toString();
    }
    public static Map<String,String> readMirror(String reconstructed) {
        if(reconstructed==null || reconstructed.length()>StrictInvoiceJson.MAX_BYTES)
            throw new IllegalArgumentException("INVALID_MIRROR");
        Map<String,String> f=new TreeMap<>();
        for(String line:reconstructed.lines().toList()) {
            int split=line.indexOf('=');
            if(split<1 || split==line.length()-1 || line.indexOf('=',split+1)>=0)
                throw new IllegalArgumentException("INVALID_MIRROR");
            String key=line.substring(0,split),value=line.substring(split+1);
            if(!key.matches("[A-Za-z0-9.-]{1,80}") || value.length()>128 || f.put(key,value)!=null)
                throw new IllegalArgumentException("INVALID_MIRROR");
        }
        if(f.isEmpty()) throw new IllegalArgumentException("INVALID_MIRROR");
        return Map.copyOf(f);
    }
    public static Mirror compare(String document,Review review,Invoice candidate,String reconstructed) {
        boolean bound=review!=null && review.documentSha256().equals(digest(document));
        Map<String,String> actual=facts(candidate);
        boolean roundTrip;
        try {roundTrip=readMirror(reconstructed).equals(actual);}
        catch(IllegalArgumentException ex){roundTrip=false;}
        if(!bound) return new Mirror(false,roundTrip,Set.of(),Set.of(),Set.of());
        Map<String,String> expected=review.facts();
        Set<String> missing=new TreeSet<>(expected.keySet());missing.removeAll(actual.keySet());
        Set<String> unsupported=new TreeSet<>(actual.keySet());unsupported.removeAll(expected.keySet());
        Set<String> changed=new TreeSet<>();
        for(var key:expected.keySet()) if(actual.containsKey(key) && !expected.get(key).equals(actual.get(key))) changed.add(key);
        return new Mirror(true,roundTrip,missing,changed,unsupported);
    }
    public static boolean eligible(Mirror mirror,double advisoryScore) {
        // Even a perfect synthetic score cannot compensate for a failed mandatory condition.
        if(!Double.isFinite(advisoryScore) || advisoryScore<0 || advisoryScore>1)
            throw new IllegalArgumentException("INVALID_ADVISORY_SCORE");
        return mirror.faithful(); // purely diagnostic score, not a probability or hard gate
    }
}
