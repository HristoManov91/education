package bg.hristomanov.education.governed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import static bg.hristomanov.education.governed.WorkflowSpec.*;

/** Observed experience is not a trusted instruction or release approval. */
public final class TrajectoryKnowledge {
    private TrajectoryKnowledge() {}

    public record Context(String tenant, String task, String apiVersion, String policyVersion) {
        public Context { identifier(tenant); identifier(task); identifier(apiVersion); identifier(policyVersion); }
    }

    public record Memory(String id, Context context, Instant expiresAt, boolean independentlyVerified,
                         String evidenceRef, double similarity) {
        public Memory {
            identifier(id); identifier(evidenceRef);
            Objects.requireNonNull(context); Objects.requireNonNull(expiresAt);
            if (!Double.isFinite(similarity) || similarity < 0 || similarity > 1)
                throw new IllegalArgumentException("Invalid score");
        }
    }

    public static Optional<Memory> recall(Context target, List<Memory> candidates, Instant now) {
        return candidates.stream().filter(m -> m.context().equals(target)
                        && m.independentlyVerified() && now.isBefore(m.expiresAt()))
                .sorted(Comparator.comparingDouble(Memory::similarity).reversed().thenComparing(Memory::id))
                .findFirst();
    }

    public enum Outcome { VERIFIED_SUCCESS, VERIFIED_FAILURE, UNKNOWN }
    public record Trial(String runId, String caseId, Context context, List<String> operations,
                        Outcome outcome, long tokens, String evidenceRef) {
        public Trial {
            identifier(runId); identifier(caseId); identifier(evidenceRef);
            Objects.requireNonNull(context); Objects.requireNonNull(outcome);
            operations = List.copyOf(operations);
            operations.forEach(WorkflowSpec::identifier);
            if (operations.isEmpty() || tokens < 0) throw new IllegalArgumentException("Invalid trial");
        }
    }

    public record Candidate(Context context, List<String> operations, List<String> discoveryRuns,
                            long totalTokens) {
        public Candidate {
            operations = List.copyOf(operations); discoveryRuns = List.copyOf(discoveryRuns);
        }
    }

    /** Count every observed outcome, including failures and unknowns, rather than only successes. */
    public static Optional<Candidate> discover(Context context, List<Trial> discovery, int minSupport) {
        if (minSupport < 2) throw new IllegalArgumentException("Need independent support");
        validateUnique(discovery);
        Map<List<String>, List<Trial>> groups = new HashMap<>();
        for (Trial trial : discovery) {
            if (trial.context().equals(context))
                groups.computeIfAbsent(trial.operations(), ignored -> new ArrayList<>()).add(trial);
        }
        List<Candidate> candidates = new ArrayList<>();
        for (Map.Entry<List<String>, List<Trial>> entry : groups.entrySet()) {
            List<Trial> trials = entry.getValue();
            if (trials.size() < minSupport || trials.stream().anyMatch(t -> t.outcome() != Outcome.VERIFIED_SUCCESS))
                continue;
            long total = trials.stream().map(Trial::tokens).reduce(0L, Math::addExact);
            candidates.add(new Candidate(context, entry.getKey(), trials.stream().map(Trial::runId).sorted().toList(), total));
        }
        // Illustrative objective: shortest observed reliable sequence, then lower average token count.
        // No claim that this is a globally optimal plan.
        return candidates.stream().sorted(Comparator.comparingInt((Candidate c) -> c.operations().size())
                .thenComparingDouble(c -> (double)c.totalTokens() / c.discoveryRuns().size())
                .thenComparing(c -> String.join(",", c.operations()))).findFirst();
    }

    public record Validation(boolean eligibleForReview, List<String> validationRuns) {
        public Validation { validationRuns = List.copyOf(validationRuns); }
    }

    /** Held-out actual replay evidence only. A passing candidate is eligible for human review, never auto-deployed. */
    public static Validation validate(Context context, List<Trial> discovery, List<Trial> holdout,
                                      Candidate candidate, int minDiscovery, int minValidation) {
        if (minValidation < 2 || !discover(context, discovery, minDiscovery).filter(candidate::equals).isPresent())
            throw new IllegalArgumentException("Candidate not derived from discovery set");
        validateUnique(holdout);
        Set<String> runIds = new HashSet<>(), caseIds = new HashSet<>();
        discovery.forEach(t -> { runIds.add(t.runId()); caseIds.add(t.caseId()); });
        for (Trial trial : holdout) {
            if (runIds.contains(trial.runId()) || caseIds.contains(trial.caseId()))
                throw new IllegalArgumentException("Discovery/validation leakage");
        }
        List<Trial> relevant = holdout.stream().filter(t -> t.context().equals(context)).toList();
        boolean eligible = relevant.size() >= minValidation && relevant.stream().allMatch(t ->
                t.operations().equals(candidate.operations()) && t.outcome() == Outcome.VERIFIED_SUCCESS);
        return new Validation(eligible, relevant.stream().map(Trial::runId).sorted().toList());
    }

    private static void validateUnique(List<Trial> trials) {
        Set<String> runs = new HashSet<>(), cases = new HashSet<>();
        for (Trial trial : trials) {
            if (!runs.add(trial.runId()) || !cases.add(trial.caseId()))
                throw new IllegalArgumentException("Duplicate run or independent case");
        }
    }
}
