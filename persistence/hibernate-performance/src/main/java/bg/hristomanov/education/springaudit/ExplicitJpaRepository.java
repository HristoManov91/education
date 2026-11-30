package bg.hristomanov.education.springaudit;

import jakarta.persistence.EntityManager;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.transaction.annotation.Transactional;

/** For a bounded context whose API explicitly separates create from merge. */
public class ExplicitJpaRepository<T, ID> extends SimpleJpaRepository<T, ID>
        implements ExplicitRepository<T, ID> {
    private final EntityManager entityManager;

    public ExplicitJpaRepository(JpaEntityInformation<T, ?> information, EntityManager entityManager) {
        super(information, entityManager);
        this.entityManager = entityManager;
    }

    @Override @Transactional
    public <S extends T> S persistNew(S entity) {
        entityManager.persist(entity);
        return entity;
    }

    @Override @Transactional
    public <S extends T> S mergeDetached(S entity) {
        return entityManager.merge(entity);
    }
}
