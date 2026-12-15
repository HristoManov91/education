package edu.mcp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Учебен бизнес слой: синтетични документи, без външни системи и credentials. */
public final class DocumentService {
    public record Actor(String subject, Set<String> authorities) {
        public Actor {
            if (subject == null || subject.isBlank()) throw new IllegalArgumentException("Invalid actor");
            authorities = Set.copyOf(authorities);
        }
        boolean canRead() { return authorities.contains("SCOPE_reports.read"); }
        boolean canWrite() { return canRead() && authorities.contains("SCOPE_reports.write"); }
    }

    private record Document(String id, String owner, String title, String internalNote) {}
    public record Summary(String id, String title) {}
    public record Audit(String actor, String documentId, String operation) {}
    public enum RenameResult { UPDATED, UNCHANGED, DENIED, INVALID }

    private final Map<String, Document> documents = new HashMap<>(Map.of(
            "D-1", new Document("D-1", "alice", "Draft", "synthetic internal note"),
            "D-2", new Document("D-2", "alice", "Review", "synthetic internal note"),
            "D-3", new Document("D-3", "bob", "Other", "synthetic internal note")));
    private final List<Audit> audit = new ArrayList<>();

    // Филтрираме по доверения actor преди проекцията и ограничението; не подаваме owner от инструмента.
    public synchronized List<Summary> list(Actor actor, int limit) {
        if (actor == null || !actor.canRead()) throw new SecurityException("Read denied");
        if (limit < 1 || limit > 5) throw new IllegalArgumentException("Limit must be 1..5");
        return documents.values().stream()
                .filter(document -> document.owner().equals(actor.subject()))
                .sorted(Comparator.comparing(Document::id))
                .limit(limit)
                .map(document -> new Summary(document.id(), document.title()))
                .toList();
    }

    // Една локална критична секция държи проверката, промяната и audit записа заедно.
    // Това не е транзакция или гаранция за устойчивост при срив.
    public synchronized RenameResult rename(Actor actor, String documentId, String title) {
        if (actor == null || !actor.canWrite()) return RenameResult.DENIED;
        Document current = documents.get(documentId);
        if (current == null || !current.owner().equals(actor.subject())) return RenameResult.DENIED;
        if (title == null || title.isBlank() || title.length() > 80 ||
                title.codePoints().anyMatch(Character::isISOControl)) return RenameResult.INVALID;
        String normalized = title.strip();
        if (current.title().equals(normalized)) return RenameResult.UNCHANGED;
        documents.put(documentId, new Document(current.id(), current.owner(), normalized, current.internalNote()));
        audit.add(new Audit(actor.subject(), documentId, "rename"));
        return RenameResult.UPDATED;
    }

    public synchronized List<Audit> audit() {
        return List.copyOf(audit);
    }
}
