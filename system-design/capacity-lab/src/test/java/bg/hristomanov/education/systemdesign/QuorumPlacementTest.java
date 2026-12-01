package bg.hristomanov.education.systemdesign;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static bg.hristomanov.education.systemdesign.QuorumPlacement.assess;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuorumPlacementTest {
    private static QuorumPlacement.VoterGroup group(String name, String... voters) {
        return new QuorumPlacement.VoterGroup(name, Set.of(voters));
    }

    @Test void majorityIsBasedOnConfiguredVotersNotSurvivingNodes() {
        assertThat(group("rf1", "a").majority()).isEqualTo(1);
        assertThat(group("rf3", "a", "b", "c").majority()).isEqualTo(2);
        assertThat(group("rf4", "a", "b", "c", "d").majority()).isEqualTo(3);
        assertThat(group("rf5", "a", "b", "c", "d", "e").majority()).isEqualTo(3);
        assertThat(assess(List.of(group("rf4", "a", "b", "c", "d")), Set.of("a", "b"))
                .allRequiredMajoritiesReachable()).isFalse();
    }

    @Test void rf3ToleratesOneButNotTwoUnavailableVoters() {
        var groups = List.of(group("tablet", "a", "b", "c"));
        assertThat(assess(groups, Set.of("a", "b")).allRequiredMajoritiesReachable()).isTrue();
        assertThat(assess(groups, Set.of("a")).missingMajorities()).containsExactly("tablet");
        assertThat(assess(groups, Set.of()).missingMajorities()).containsExactly("tablet");
    }

    @Test void majorityAndMinorityPartitionsCannotBothHaveMajority() {
        var groups = List.of(group("tablet", "a", "b", "c"));
        assertThat(assess(groups, Set.of("a", "b")).allRequiredMajoritiesReachable()).isTrue();
        assertThat(assess(groups, Set.of("c")).allRequiredMajoritiesReachable()).isFalse();
    }

    @Test void sixSurvivingNodesOfNineDoNotRepairALostTabletQuorum() {
        var groups = List.of(group("hot", "a", "b", "c"), group("other", "d", "e", "f"));
        var result = assess(groups, Set.of("c", "d", "e", "f", "g", "h"));
        // Node i also unavailable; 6 of 9 alive, but only one voter for hot.
        assertThat(result.groups().get("hot").reachableVoters()).isEqualTo(1);
        assertThat(result.groups().get("other").hasMajority()).isTrue();
        assertThat(result.missingMajorities()).containsExactly("hot");
    }

    @Test void statusGroupCanBlockTransactionEvenWhenBothDataGroupsHaveMajority() {
        var a = group("a", "n1", "n2", "n3");
        var b = group("b", "n2", "n3", "n4");
        var status = group("status", "n1", "n4", "n5");
        var component = Set.of("n1", "n2", "n3");
        assertThat(assess(List.of(a, b), component).allRequiredMajoritiesReachable()).isTrue();
        assertThat(assess(List.of(a, b, status), component).missingMajorities())
                .containsExactly("status");
    }

    @Test void correlatedZoneLossDependsOnPlacementNotReplicationFactorAlone() {
        var surviving = Set.of("b1", "c1"); // entire zone A fails
        var spread = group("spread", "a1", "b1", "c1");
        var concentrated = group("concentrated", "a1", "a2", "b1");
        assertThat(assess(List.of(spread, concentrated), surviving).missingMajorities())
                .containsExactly("concentrated");
    }

    @Test void everyPairOfFiveVoterMajoritiesIntersects() {
        var names = List.of("a", "b", "c", "d", "e");
        var group = group("rf5", "a", "b", "c", "d", "e");
        var majorities = new java.util.ArrayList<Set<String>>();
        for (int mask = 0; mask < (1 << names.size()); mask++) {
            var members = new HashSet<String>();
            for (int bit = 0; bit < names.size(); bit++) {
                if ((mask & (1 << bit)) != 0) members.add(names.get(bit));
            }
            if (assess(List.of(group), members).allRequiredMajoritiesReachable()) {
                majorities.add(Set.copyOf(members));
            }
        }
        assertThat(majorities).hasSize(16);
        for (var first : majorities) {
            for (var second : majorities) {
                assertThat(first.stream().anyMatch(second::contains)).isTrue();
            }
        }
    }

    @Test void rejectsAmbiguousMembershipAndEmptyRequiredGroupList() {
        assertThatThrownBy(() -> group("empty")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> group(" ", "a")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> group("blank-voter", " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assess(List.of(), Set.of("a"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> assess(List.of(group("same", "a"), group("same", "b")), Set.of("a")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
