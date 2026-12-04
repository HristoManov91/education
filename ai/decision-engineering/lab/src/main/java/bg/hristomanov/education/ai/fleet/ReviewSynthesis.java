package bg.hristomanov.education.ai.fleet;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Merge claims by invariant/location key, never by model majority. */
public final class ReviewSynthesis {
    private ReviewSynthesis() {}

    public enum Severity { LOW, HIGH, CRITICAL }
    public enum Verdict { VERIFIED, REJECTED, UNKNOWN }
    public record Finding(String key, String reviewer, String head, Severity severity, String evidence) {
        public Finding { text(key); text(reviewer); text(head); text(evidence); Objects.requireNonNull(severity); }
    }
    public record Decision(String head, Verdict verdict, String evidence) {
        public Decision { text(head); Objects.requireNonNull(verdict); text(evidence); }
    }
    public record Summary(Set<String> blocking, Set<String> unresolved, Set<String> followUp,
                          Set<String> rejected, Map<String, Integer> agreement) {
        public boolean ready() { return blocking.isEmpty() && unresolved.isEmpty(); }
    }

    public static Summary synthesize(String head, List<Finding> findings, Map<String, Decision> decisions) {
        text(head);
        Map<String, Set<String>> reviewers = new TreeMap<>();
        Map<String, Severity> maximum = new HashMap<>();
        for (Finding finding : List.copyOf(findings)) {
            if (!head.equals(finding.head())) throw new IllegalArgumentException("Stale review");
            reviewers.computeIfAbsent(finding.key(), ignored -> new HashSet<>()).add(finding.reviewer());
            maximum.merge(finding.key(), finding.severity(), (a, b) -> a.ordinal() >= b.ordinal() ? a : b);
        }
        Set<String> blocking = new HashSet<>();
        Set<String> unresolved = new HashSet<>();
        Set<String> followUp = new HashSet<>();
        Set<String> rejected = new HashSet<>();
        Map<String, Integer> agreement = new TreeMap<>();
        for (String key : reviewers.keySet()) {
            agreement.put(key, reviewers.get(key).size());
            Decision decision = decisions.get(key);
            if (decision == null || !head.equals(decision.head()) || decision.verdict() == Verdict.UNKNOWN) {
                unresolved.add(key);
            } else if (decision.verdict() == Verdict.REJECTED) {
                rejected.add(key);
            } else if (maximum.get(key) == Severity.LOW) {
                followUp.add(key);
            } else {
                blocking.add(key);
            }
        }
        return new Summary(Set.copyOf(blocking), Set.copyOf(unresolved), Set.copyOf(followUp),
                Set.copyOf(rejected), Map.copyOf(agreement));
    }

    private static void text(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Blank evidence");
    }
}
