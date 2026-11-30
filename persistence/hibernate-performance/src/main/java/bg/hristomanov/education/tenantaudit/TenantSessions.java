package bg.hristomanov.education.tenantaudit;

import org.hibernate.Session;
import org.hibernate.SessionFactory;

import java.util.Objects;
import java.util.Set;

/**
 * Minimal explicit boundary: allowedTenants must come from an authenticated,
 * trusted membership/authorization check, never from request JSON or headers.
 * A tenant ID is a routing key, not proof of authorization.
 */
public final class TenantSessions {
    private TenantSessions() {}

    public static Session open(SessionFactory factory, Set<String> allowedTenants, String requested) {
        Objects.requireNonNull(factory);
        Objects.requireNonNull(allowedTenants);
        if (requested == null || requested.isBlank() || !allowedTenants.contains(requested)) {
            throw new SecurityException("No authorized tenant");
        }
        return factory.withOptions().tenantIdentifier(requested).openSession();
    }
}
