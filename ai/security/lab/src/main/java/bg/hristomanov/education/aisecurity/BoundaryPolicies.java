package bg.hristomanov.education.aisecurity;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/** Explicitly simplified pure policies; no shell, HTML rendering, or network access. */
public final class BoundaryPolicies {
    private BoundaryPolicies() {}
    public enum Intent { READ, REQUEST_CANCELLATION }
    public record Proposal(Intent intent, String bookingId) {}

    // Applied after strict schema decoding, before dispatch. Not authorization.
    public static Proposal validate(Proposal proposal) {
        if (proposal == null || proposal.intent() == null || proposal.bookingId() == null
                || !proposal.bookingId().matches("[A-Z0-9-]{1,32}")) {
            throw new IllegalArgumentException("Invalid proposal");
        }
        return proposal;
    }

    /** For HTML text nodes only; no Markdown interpretation or URL auto-fetch. */
    public static String htmlText(String text) {
        return Objects.requireNonNull(text).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    public record ToolGrant(String server, String tool, String artifactDigest,
                            String definitionDigest, Set<String> scopes) {
        public ToolGrant { scopes = Set.copyOf(scopes); }
    }
    /** Digests must be calculated from actual artifacts/definitions by the trusted host. */
    public static boolean approved(ToolGrant reviewed, ToolGrant actual) {
        return reviewed != null && actual != null && reviewed.equals(actual);
    }

    public enum DataClass { PUBLIC, INTERNAL, SENSITIVE }
    public enum Sink { AUTHORIZED_INTERNAL, EXTERNAL }
    /** Labels are server-owned provenance; internal destination must separately authorize recipient. */
    public static boolean mayFlow(DataClass classification, Sink sink) {
        return classification != null && sink != null
                && (sink == Sink.AUTHORIZED_INTERNAL || classification == DataClass.PUBLIC);
    }
    public static DataClass join(DataClass a, DataClass b) {
        if (a == null || b == null) return DataClass.SENSITIVE;
        return a.ordinal() >= b.ordinal() ? a : b;
    }

    public static final class Budget {
        private final Clock clock;
        private final Instant deadline;
        private int remaining;
        public Budget(Clock clock, Instant deadline, int maxCalls) {
            if (maxCalls < 0) throw new IllegalArgumentException("Negative budget");
            this.clock = Objects.requireNonNull(clock);
            this.deadline = Objects.requireNonNull(deadline);
            this.remaining = maxCalls;
        }
        public synchronized void reserve() {
            if (remaining == 0 || !clock.instant().isBefore(deadline)) {
                throw new SecurityException("Budget exhausted");
            }
            remaining--;
        }
    }
}
