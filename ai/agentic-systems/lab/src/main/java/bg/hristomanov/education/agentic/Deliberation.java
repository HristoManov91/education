package bg.hristomanov.education.agentic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** Deliberation policy examples, without model calls or external effects. */
public final class Deliberation {
    private Deliberation() {}
    public record Beliefs(Set<String> facts) {
        public Beliefs { facts = Set.copyOf(facts); }
    }
    public record Desire(String id, int priority, Set<String> requires, Set<String> satisfiedBy,
                         List<String> intention) {
        public Desire {
            if (id == null || id.isBlank() || satisfiedBy.isEmpty() || intention.isEmpty())
                throw new IllegalArgumentException("Invalid desire");
            requires = Set.copyOf(requires);
            satisfiedBy = Set.copyOf(satisfiedBy);
            intention = List.copyOf(intention);
        }
        boolean viable(Beliefs b) {
            return b.facts().containsAll(requires) && !b.facts().containsAll(satisfiedBy);
        }
    }

    /** At a safe boundary only: choose a viable higher priority desire, else retain commitment. */
    public static Optional<Desire> reconsider(Beliefs beliefs, List<Desire> desires, Optional<Desire> current) {
        List<Desire> catalog = List.copyOf(desires);
        if (catalog.stream().map(Desire::id).distinct().count() != catalog.size()) {
            throw new IllegalArgumentException("Duplicate desire");
        }
        Optional<Desire> best = catalog.stream().filter(d -> d.viable(beliefs))
                .max(Comparator.comparingInt(Desire::priority));
        if (current.isPresent() && !catalog.contains(current.get())) {
            throw new IllegalArgumentException("Unknown current intention");
        }
        if (current.filter(d -> d.viable(beliefs)).isPresent()
                && best.filter(d -> d.priority() > current.get().priority()).isEmpty()) return current;
        return best;
    }

    public enum DebateStop { CONVERGED, ROUND_LIMIT }
    public record Round(List<String> positions) {
        public Round { positions = List.copyOf(positions); }
    }
    public record DebateResult(DebateStop stop, List<Round> rounds, String verdict, boolean verified) {}

    /** Each critic sees the same preceding immutable history, not another critic's same-round output. */
    public static DebateResult debate(List<Function<List<Round>, String>> critics, int maxRounds,
                                      Function<List<Round>, String> judge, Predicate<String> oracle) {
        List<Function<List<Round>, String>> panel = List.copyOf(critics);
        if (panel.size() < 2 || maxRounds < 1) throw new IllegalArgumentException("Invalid debate bounds");
        List<Round> history = new ArrayList<>();
        DebateStop stop = DebateStop.ROUND_LIMIT;
        for (int i = 0; i < maxRounds; i++) {
            List<Round> prior = List.copyOf(history);
            List<String> positions = panel.stream().map(critic -> Objects.requireNonNull(critic.apply(prior))).toList();
            history.add(new Round(positions));
            if (positions.stream().distinct().count() == 1) {
                stop = DebateStop.CONVERGED;
                break;
            }
        }
        List<Round> transcript = List.copyOf(history);
        String verdict = Objects.requireNonNull(judge.apply(transcript));
        return new DebateResult(stop, transcript, verdict, oracle.test(verdict));
    }
}
