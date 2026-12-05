package bg.hristomanov.education.aig;

import java.util.*;
/** Trust input is supplied by independently verified registry/provenance process. */
public final class RegistryGate {
    public record Revision(String id,String image,String promptDigest,String toolDigest,String policyDigest){}
    private final Set<String> verifiedImages;
    private final Map<String,Revision> approved=new HashMap<>();
    private final Set<String> usedIds=new HashSet<>();
    public RegistryGate(Set<String> verifiedImages){this.verifiedImages=Set.copyOf(verifiedImages);}
    private static boolean digest(String s){return s!=null&&s.matches("sha256:[a-f0-9]{64}");}
    public synchronized void approve(Revision r){
        if(r==null||r.id()==null||r.id().isBlank()||r.image()==null
                ||!r.image().matches("[A-Za-z0-9./:_-]+@sha256:[a-f0-9]{64}")
                ||!verifiedImages.contains(r.image())||!digest(r.promptDigest())||!digest(r.toolDigest())||!digest(r.policyDigest())
                ||usedIds.contains(r.id()))throw new SecurityException("Unapproved revision");
        approved.put(r.id(),r);usedIds.add(r.id());
    }
    public synchronized Revision start(String id,String currentPolicy){
        var r=approved.get(id);
        if(r==null||!r.policyDigest().equals(currentPolicy))throw new SecurityException("Revision unavailable");
        return r;
    }
    public synchronized boolean eligible(Revision bound,String currentPolicy){
        return bound!=null&&bound.equals(approved.get(bound.id()))&&bound.policyDigest().equals(currentPolicy);
    }
    public synchronized void revoke(String id){approved.remove(id);}
}
