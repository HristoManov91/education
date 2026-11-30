package bg.hristomanov.education.springaudit;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;
import java.util.Optional;

/** A deliberately narrow surface: no unbounded findAll(), ambiguous save(), or deleteAll(). */
@NoRepositoryBean
public interface ExplicitRepository<T, ID> extends Repository<T, ID> {
    Optional<T> findById(ID id);
    <S extends T> S persistNew(S entity);
    <S extends T> S mergeDetached(S entity);
}
