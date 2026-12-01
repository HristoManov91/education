package bg.hristomanov.education.systemdesign;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fixed-membership quorum arithmetic for one mutually communicating live component.
 * No election, replicated log, dynamic membership, disk, timing or DB protocol.
 * All required groups having a reachable majority is necessary, not sufficient, for a commit.
 */
public final class QuorumPlacement {
    private QuorumPlacement() {}

    public record VoterGroup(String name, Set<String> voters) {
        public VoterGroup {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Group identity required");
            }
            voters = Set.copyOf(Objects.requireNonNull(voters));
            if (voters.isEmpty() || voters.stream().anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("Nonempty named voting membership required");
            }
        }

        public int majority() {
            return voters.size() / 2 + 1;
        }
    }

    public record GroupReachability(int reachableVoters, int requiredVoters) {
        public boolean hasMajority() {
            return reachableVoters >= requiredVoters;
        }
    }

    public record Assessment(Map<String, GroupReachability> groups) {
        public Assessment {
            groups = Map.copyOf(groups);
        }

        public Set<String> missingMajorities() {
            return groups.entrySet().stream()
                    .filter(entry -> !entry.getValue().hasMajority())
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toUnmodifiableSet());
        }

        public boolean allRequiredMajoritiesReachable() {
            return missingMajorities().isEmpty();
        }
    }

    public static Assessment assess(List<VoterGroup> requiredGroups, Set<String> liveComponent) {
        var groups = List.copyOf(requiredGroups);
        var reachable = Set.copyOf(liveComponent);
        if (groups.isEmpty() || reachable.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Explicit required groups and valid live node IDs required");
        }
        var result = new LinkedHashMap<String, GroupReachability>();
        for (var group : groups) {
            int votes = (int) group.voters().stream().filter(reachable::contains).count();
            if (result.putIfAbsent(group.name(), new GroupReachability(votes, group.majority())) != null) {
                throw new IllegalArgumentException("Duplicate group identity: " + group.name());
            }
        }
        return new Assessment(result);
    }
}
