package bg.hristomanov.education.agentic;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/** Normalized A2A access and retry fixtures; not an A2A transport or OAuth implementation. */
public final class RemoteBoundary {
    private RemoteBoundary() {}
    public enum Operation { SEND, GET, CANCEL }
    public record Interface(URI url, String routingTenant, String protocolVersion) {
        public Interface {
            Objects.requireNonNull(url);
            required(routingTenant);
            required(protocolVersion);
        }
    }
    public record Identity(String principal, String tenant, Set<Operation> scopes) {
        public Identity { required(principal); required(tenant); scopes = Set.copyOf(scopes); }
    }
    public record Task(String id, String owner, String tenant) {
        public Task { required(id); required(owner); required(tenant); }
    }
    private static void required(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing identity or routing value");
    }
    public static boolean permitted(Interface approved, Interface requested, Identity identity,
                                    Task task, Operation operation) {
        return approved != null && approved.equals(requested) && identity != null && task != null
                && operation != null && "https".equals(approved.url().getScheme())
                && approved.url().getHost() != null && approved.url().getRawUserInfo() == null
                && approved.url().getRawFragment() == null
                && Objects.equals(approved.routingTenant(), task.tenant())
                && Objects.equals(identity.tenant(), task.tenant())
                && Objects.equals(identity.principal(), task.owner())
                && identity.scopes().contains(operation);
    }

    public static final class TransientReadFailure extends RuntimeException {
        public TransientReadFailure() { super("Transient read failure"); }
    }
    public record Trace(int attempt, String outcome) {}
    public record ReadResult<T>(T value, List<Trace> trace, boolean fallback) {}

    /** Retry only a known idempotent read; no retry for authorization or unknown write outcome. */
    public static <T> ReadResult<T> read(Supplier<T> read, Supplier<T> fallback, int maxAttempts) {
        if (maxAttempts < 1) throw new IllegalArgumentException("Invalid retry count");
        List<Trace> trace = new ArrayList<>();
        for (int i = 1; i <= maxAttempts; i++) {
            try {
                T value = Objects.requireNonNull(read.get());
                trace.add(new Trace(i, "SUCCESS"));
                return new ReadResult<>(value, List.copyOf(trace), false);
            } catch (TransientReadFailure retryable) {
                trace.add(new Trace(i, "TRANSIENT_FAILURE"));
            }
        }
        trace.add(new Trace(maxAttempts, "FALLBACK"));
        return new ReadResult<>(Objects.requireNonNull(fallback.get()), List.copyOf(trace), true);
    }
}
