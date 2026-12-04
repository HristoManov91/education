package bg.hristomanov.education.aisecurity.sandbox;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Trusted host-side policy model. No real HTTP transport, TLS interception or secret store. */
public final class CredentialBroker {
    public enum Operation { READ_ISSUES, CREATE_ISSUE, CREATE_PR, READ_CI }
    public record Route(String server, String repository, Operation operation, String method, URI uri) {
        public Route {
            required(server); required(repository); Objects.requireNonNull(operation);
            if (!Set.of("GET", "POST").contains(method)) throw new IllegalArgumentException("Invalid method");
            Objects.requireNonNull(uri);
            // Deliberately narrow fixture grammar. Real proxies need DNS/IP/TLS and redirect checks.
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null
                    || !uri.getHost().equals(uri.getHost().toLowerCase(java.util.Locale.ROOT))
                    || (uri.getPort() != -1 && uri.getPort() != 443)
                    || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null || !uri.getRawPath().matches("/[A-Za-z0-9/_-]+")
                    || uri.getRawPath().contains("//") || !uri.normalize().equals(uri)) {
                throw new IllegalArgumentException("Invalid destination");
            }
            if ((operation == Operation.READ_ISSUES || operation == Operation.READ_CI) != method.equals("GET")) {
                throw new IllegalArgumentException("Operation/method mismatch");
            }
        }
    }

    /** Trusted authenticated binding, supplied by host, not a model-selected identity. */
    public record Grant(String session, String task, String repository, Set<Route> routes,
                        Instant expiresAt, int maximumCalls, String credentialId) {
        public Grant {
            required(session); required(task); required(repository); required(credentialId);
            routes = Set.copyOf(routes); Objects.requireNonNull(expiresAt);
            if (maximumCalls < 0 || routes.isEmpty()
                    || routes.stream().anyMatch(r -> !repository.equals(r.repository()))) {
                throw new IllegalArgumentException("Invalid grant");
            }
        }
    }
    public record Session(String id, String task) {}
    public record Proposal(Route route, String body) {}
    public record Outcome(int status) {}
    @FunctionalInterface public interface HostTransport {
        int send(HttpRequest request) throws Exception;
    }
    @FunctionalInterface public interface HostSecrets {
        String resolve(String credentialId);
    }

    private final Clock clock;
    private final HostSecrets secrets;
    private final HostTransport transport;
    private final Map<String, Grant> grants = new HashMap<>();
    private final Map<String, Integer> remaining = new HashMap<>();
    private final Set<String> revoked = new HashSet<>();

    public CredentialBroker(Clock clock, HostSecrets secrets, HostTransport transport, Set<Grant> grants) {
        this.clock = Objects.requireNonNull(clock);
        this.secrets = Objects.requireNonNull(secrets);
        this.transport = Objects.requireNonNull(transport);
        for (Grant grant : Set.copyOf(grants)) {
            if (this.grants.putIfAbsent(grant.session(), grant) != null) {
                throw new IllegalArgumentException("Duplicate session");
            }
            remaining.put(grant.session(), grant.maximumCalls());
        }
    }

    // tag::broker-admission[]
    private synchronized Grant reserve(Session session, Route route) {
        Grant grant = grants.get(session.id());
        if (grant == null || revoked.contains(session.id()) || !grant.task().equals(session.task())
                || !clock.instant().isBefore(grant.expiresAt()) || !grant.routes().contains(route)
                || remaining.get(session.id()) == 0) {
            throw new SecurityException("Capability denied");
        }
        remaining.compute(session.id(), (id, count) -> count - 1);
        return grant;
    }
    // end::broker-admission[]

    public synchronized void revoke(String session) { revoked.add(session); }

    /** Agent receives only a status; caller cannot set any headers, credential ID or follow redirects. */
    public Outcome dispatch(Session trustedSession, Proposal proposal) {
        Objects.requireNonNull(trustedSession);
        Objects.requireNonNull(proposal);
        Route route = Objects.requireNonNull(proposal.route());
        String body = Objects.requireNonNull(proposal.body());
        if (body.length() > 4096 || (route.method().equals("GET") && !body.isEmpty())) {
            throw new SecurityException("Invalid request body");
        }
        Grant grant = reserve(trustedSession, route);
        try {
            String secret = secrets.resolve(grant.credentialId());
            if (secret == null || secret.isBlank()) throw new IllegalStateException("Missing credential");
            HttpRequest.Builder request = HttpRequest.newBuilder(route.uri())
                    .header("Authorization", "Bearer " + secret);
            if (route.method().equals("GET")) request.GET();
            else request.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            int status = transport.send(request.build());
            // No redirect forwarding or response body in this model.
            if (status < 100 || status > 599) throw new IllegalStateException("Invalid status");
            return new Outcome(status);
        } catch (Exception failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            // Never disclose a secret-bearing provider exception to the untrusted caller.
            throw new IllegalStateException("Host operation failed");
        }
    }

    private static void required(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Blank ID");
    }
}
