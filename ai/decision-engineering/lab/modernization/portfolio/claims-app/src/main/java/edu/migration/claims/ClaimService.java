package edu.migration.claims;
import edu.migration.shared.Claim;
import edu.migration.shared.ClaimAccess;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
@Service
public class ClaimService {
    @PersistenceContext private EntityManager em;
    @Transactional public Claim create(long cents,boolean partner,boolean failAfterFlush){
        Claim claim=ClaimAccess.create(em,cents,partner);
        if(failAfterFlush)throw new IllegalStateException("fixture rollback");
        return claim;
    }
    @Transactional(readOnly=true) public Claim find(long id){return ClaimAccess.find(em,id);}
}
