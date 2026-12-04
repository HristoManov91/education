package bg.hristomanov.education.harness;

import java.util.List;
import java.util.Objects;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.EventQuery;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;

/** Trusted identity is supplied by the application's authenticated boundary. */
public final class SessionBoundary {
    public record Identity(String tenant, String subject) {
        public Identity {
            if (tenant == null || tenant.isBlank() || subject == null || subject.isBlank())
                throw new IllegalArgumentException("Invalid identity");
        }
    }

    private final SessionService sessions;

    public SessionBoundary(SessionService sessions) { this.sessions = Objects.requireNonNull(sessions); }

    public Session create(Identity actor) {
        return sessions.create(CreateSessionRequest.builder()
                .metadata("tenant", actor.tenant()).metadata("subject", actor.subject()).build());
    }

    public List<SessionEvent> recall(Identity actor, String id, String keyword) {
        Session session = sessions.findById(id);
        if (session == null || !actor.tenant().equals(session.metadata().get("tenant"))
                || !actor.subject().equals(session.metadata().get("subject"))) {
            throw new SecurityException("Session unavailable");
        }
        return sessions.searchEvents(id, EventQuery.keyword(keyword));
    }
}
