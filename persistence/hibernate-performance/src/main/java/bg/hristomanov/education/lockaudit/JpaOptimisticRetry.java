package bg.hristomanov.education.lockaudit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.RollbackException;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * Small resource-local teaching implementation, called outside an ambient transaction.
 * The command must reload its data and be safe to repeat. No external side effects.
 * Production callers supply bounded jitter/backoff and a business-specific conflict policy.
 */
public final class JpaOptimisticRetry {
    private JpaOptimisticRetry() {}

    public static <T> T execute(EntityManagerFactory factory, int maxAttempts,
                                Function<EntityManager, T> command, IntConsumer afterConflict) {
        Objects.requireNonNull(factory);
        Objects.requireNonNull(command);
        Objects.requireNonNull(afterConflict);
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be positive");
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            // Closing the old persistence context is part of the retry boundary.
            try (EntityManager em = factory.createEntityManager()) {
                var tx = em.getTransaction();
                tx.begin();
                try {
                    T result = command.apply(em);
                    tx.commit();
                    return result; // only return after a successful commit
                } catch (RuntimeException failure) {
                    if (tx.isActive()) tx.rollback(); // rollback failure escapes, never retry blindly
                    if (attempt == maxAttempts || !knownConflict(failure)) throw failure;
                } catch (Error failure) {
                    if (tx.isActive()) tx.rollback();
                    throw failure;
                }
            }
            // No failed transaction or EM held during backoff.
            afterConflict.accept(attempt);
        }
        throw new AssertionError("unreachable");
    }

    private static boolean knownConflict(RuntimeException failure) {
        if (failure instanceof OptimisticLockException) return true;
        // JPA may wrap a commit-time optimistic failure in RollbackException.
        if (failure instanceof RollbackException) {
            for (Throwable cause = failure.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof OptimisticLockException) return true;
            }
        }
        return false;
    }
}
