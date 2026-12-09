package edu.sbx;

import java.util.*;

// A policy teaching model, not an OS sandbox, verifier of signatures, or production product rating.
// All Policy and RuntimeEvidence objects must come from the trusted owner/observer, not the agent.
public final class Admission {
    private Admission() {}
    public enum Capability { PRIVATE_DATA, UNTRUSTED_CONTENT, EXTERNAL_ACTION }
    public enum Layer { COMPUTE, RESOURCES, FILESYSTEM, NETWORK, CREDENTIALS, ACTIONS, AUDIT }
    public enum Strength { NONE, COOPERATIVE, SOFTWARE, KERNEL, STRUCTURAL }
    public enum Result { DISPATCHED, DENIED_TRIAD, DENIED_CAPABILITY, DENIED_RUNTIME, DENIED_REVISION, DENIED_EVIDENCE }

    public record Policy(String revision, Set<Capability> granted, Map<Layer, Strength> minimum) {
        public Policy {
            if (revision == null || revision.isBlank()) throw new IllegalArgumentException("revision required");
            granted = Set.copyOf(granted);
            minimum = Map.copyOf(minimum);
            if (!minimum.keySet().equals(EnumSet.allOf(Layer.class)))
                throw new IllegalArgumentException("exact layer roster required");
        }
    }

    public record Observation(Strength strength, String evidenceId, boolean independent) {
        public Observation {
            Objects.requireNonNull(strength);
            if (evidenceId == null || evidenceId.isBlank()) throw new IllegalArgumentException("evidence ID required");
        }
    }

    public record RuntimeEvidence(String revision, boolean sandboxReady, Map<Layer, Observation> observations) {
        public RuntimeEvidence {
            Objects.requireNonNull(revision);
            observations = Map.copyOf(observations);
        }
    }

    public static boolean riskyCombination(Set<Capability> capabilities) {
        return capabilities.containsAll(EnumSet.allOf(Capability.class));
    }

    // The full effective capability set matters, not only the subset claimed by this request.
    // Conservative local example denies the triad; a real system may allow narrowly approved data
    // release under a separately enforced recipient/operation policy.
    public static Result dispatch(Policy policy, RuntimeEvidence runtime, Set<Capability> requested, Runnable operation) {
        Objects.requireNonNull(policy);
        Objects.requireNonNull(runtime);
        Objects.requireNonNull(requested);
        Objects.requireNonNull(operation);
        if (!runtime.sandboxReady()) return Result.DENIED_RUNTIME;
        if (!policy.revision().equals(runtime.revision())) return Result.DENIED_REVISION;
        if (!policy.granted().containsAll(requested)) return Result.DENIED_CAPABILITY;
        if (riskyCombination(policy.granted())) return Result.DENIED_TRIAD;
        if (!runtime.observations().keySet().equals(policy.minimum().keySet())) return Result.DENIED_EVIDENCE;
        for (var entry : policy.minimum().entrySet()) {
            Observation observed = runtime.observations().get(entry.getKey());
            if (!observed.independent() || observed.strength().ordinal() < entry.getValue().ordinal())
                return Result.DENIED_EVIDENCE;
        }
        operation.run();
        return Result.DISPATCHED;
    }
}
