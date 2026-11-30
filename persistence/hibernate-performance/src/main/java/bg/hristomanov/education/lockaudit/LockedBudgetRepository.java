package bg.hristomanov.education.lockaudit;

import bg.hristomanov.education.lockaudit.LockingExamples.Budget;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Explicit repository lock intent; callers provide the real transaction boundary. */
public interface LockedBudgetRepository extends Repository<Budget, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from LockAuditRoot b where b.id=:id")
    Budget findForWrite(@Param("id") long id);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select b from LockAuditRoot b where b.id=:id")
    Budget findForAggregateChange(@Param("id") long id);
}
