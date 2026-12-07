import javax.persistence.EntityManager;
import edu.migration.shared.ClaimAccess;
final class CrossEra {
    static Object lookup(EntityManager em){return ClaimAccess.find(em,1L);}
}
