package edu.migration.audit;
import edu.migration.shared.Claim;
import edu.migration.shared.ClaimAccess;
import javax.persistence.EntityManager;
public class AuditBoundary {
    public String decision(EntityManager em,long id){
        Claim claim=ClaimAccess.find(em,id);return claim==null?"MISSING":claim.getDecision();
    }
}
