package bg.hristomanov.education.querycontracts;

import jakarta.persistence.QueryHint;
import org.hibernate.jpa.HibernateHints;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Broad infrastructure interface only for the isolated fixture; not a public API. */
public interface EntryRepository extends JpaRepository<QueryEntry,Long>, JpaSpecificationExecutor<QueryEntry> {
    <T> List<T> findByTenantIdOrderByIdAsc(Long tenantId,Class<T> projection,Pageable pageable);

    Optional<QueryEntry> findByIdAndTenantId(Long id,Long tenantId);

    @Query("""
        select new bg.hristomanov.education.querycontracts.EntryRow(e.id,e.title)
        from QueryEntry e where e.tenantId=:tenant order by e.id
        """)
    List<EntryRow> rows(@Param("tenant") Long tenantId,Pageable pageable);

    // Caller must own the transaction until stream close; no method-local transaction.
    @Query("""
        select new bg.hristomanov.education.querycontracts.EntryRow(e.id,e.title)
        from QueryEntry e where e.tenantId=:tenant order by e.id
        """)
    @QueryHints(@QueryHint(name=HibernateHints.HINT_FETCH_SIZE,value="2"))
    Stream<EntryRow> streamRows(@Param("tenant") Long tenantId);
}
