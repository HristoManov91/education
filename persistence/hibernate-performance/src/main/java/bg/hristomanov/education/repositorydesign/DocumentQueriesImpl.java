package bg.hristomanov.education.repositorydesign;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Fragment interface name + Impl, not the deprecated repository-interface-name convention. */
public class DocumentQueriesImpl implements DocumentQueries {
    @PersistenceContext private EntityManager em;

    @Override @Transactional(readOnly=true)
    public List<DocumentRow> nextOpenPage(long tenantId,long afterId,int limit) {
        if (tenantId<=0 || afterId<0 || limit<1 || limit>100) {
            throw new IllegalArgumentException("Invalid tenant, cursor or page limit");
        }
        // Tenant identity must originate from a trusted authorization boundary in a real API.
        return em.createQuery("""
            select new bg.hristomanov.education.repositorydesign.DocumentRow(d.id,d.title)
            from DesignDocument d where d.tenantId=:tenant and d.status='OPEN' and d.id>:after
            order by d.id
            """, DocumentRow.class)
            .setParameter("tenant",tenantId).setParameter("after",afterId)
            .setMaxResults(limit).getResultList();
    }
}
