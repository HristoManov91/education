package bg.hristomanov.education.aisecurity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Models a controlled ingestion boundary and scoped retrieval, not a vector database. */
public final class DocumentGate {
    public enum Verdict { ALLOW, QUARANTINE, UNKNOWN }
    public enum Status { INDEXED, QUARANTINED }
    @FunctionalInterface public interface Screening { Verdict check(String text); }
    public record Document(String id, String tenant, Set<String> readers, String text) {
        public Document {
            Objects.requireNonNull(id); Objects.requireNonNull(tenant); Objects.requireNonNull(text);
            readers = Set.copyOf(readers);
        }
    }
    private final Map<String, Document> index = new HashMap<>();
    private final Set<String> quarantine = new java.util.HashSet<>();
    private final Screening screening;

    public DocumentGate(Screening screening) { this.screening = Objects.requireNonNull(screening); }

    /** Document identity and ACL must be assigned by trusted ingestion code, not uploaded text. */
    public synchronized Status ingest(Document doc, boolean sourceApproved) {
        var key = doc.id();
        if (index.containsKey(key) || quarantine.contains(key)) {
            throw new IllegalArgumentException("Use a new versioned document ID");
        }
        Verdict verdict = Verdict.UNKNOWN;
        if (sourceApproved && doc.text().length() <= 20_000) {
            try { verdict = screening.check(doc.text()); }
            catch (RuntimeException ignored) { /* fail narrow, record reason in real audit */ }
        }
        if (verdict != Verdict.ALLOW) {
            quarantine.add(key);
            return Status.QUARANTINED;
        }
        index.put(key, doc);
        return Status.INDEXED;
    }
    public synchronized List<Document> retrieve(BookingGateway.Actor actor, String query) {
        if (actor == null || !actor.scopes().contains("document:read") || query == null
                || query.isBlank() || query.length() > 200) return List.of();
        return index.values().stream()
                .filter(d -> d.tenant().equals(actor.tenant()) && d.readers().contains(actor.subject()))
                .filter(d -> d.text().contains(query))
                .sorted(java.util.Comparator.comparing(Document::id))
                .limit(10).toList();
    }
}
