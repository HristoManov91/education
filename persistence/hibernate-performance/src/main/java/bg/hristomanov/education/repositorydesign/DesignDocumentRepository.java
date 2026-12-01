package bg.hristomanov.education.repositorydesign;

import bg.hristomanov.education.springaudit.ExplicitRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface DesignDocumentRepository extends ExplicitRepository<DesignDocument,Long>, DocumentQueries {
    @Transactional(readOnly=true)
    Optional<DesignDocument> findByIdAndTenantId(Long id,long tenantId);

    // Teaching counterexample ONLY: (tenant AND status) OR title leaks another tenant.
    // Never expose this method as an authorized search endpoint.
    @Transactional(readOnly=true)
    List<DesignDocument> findTop20ByTenantIdAndStatusOrTitleOrderByIdAsc(long tenantId,String status,String title);

    @Transactional(readOnly=true)
    @Query("""
        select d from DesignDocument d
        where d.tenantId=:tenant and (d.status=:status or d.title=:title)
        order by d.id
        """)
    List<DesignDocument> findScoped(@Param("tenant") long tenantId,@Param("status") String status,
                                    @Param("title") String title,Pageable page);

    @Transactional(readOnly=true)
    List<DesignDocument> findTop20ByTenantIdAndTitleContainingOrderByIdAsc(long tenantId,String literal);
    @Transactional(readOnly=true)
    List<DesignDocument> findTop20ByTenantIdAndTitleLikeOrderByIdAsc(long tenantId,String pattern);
}
