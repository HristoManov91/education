package bg.hristomanov.education.algorithms.complexity;

import bg.hristomanov.education.algorithms.complexity.demo.OperationGrowth;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Сравняваме детерминистични броячи на logical steps, а не време на процесора. */
class OperationGrowthTest {

    @Test
    void linearWorkGrowsTenTimesWhenInputGrowsTenTimes() {
        // Един проход: 10 пъти повече входни елементи означава 10 пъти повече работа.
        long small = OperationGrowth.linearSteps(100);
        long large = OperationGrowth.linearSteps(1_000);
        assertThat(small).isEqualTo(100);
        assertThat(large).isEqualTo(1_000);
        System.out.printf("[Linear] n=100 → %d steps; n=1000 → %d steps; растеж ×%d%n",
                small, large, large / small);
    }

    @Test
    void quadraticWorkGrowsOneHundredTimesWhenInputGrowsTenTimes() {
        // И двата вложени loop-а растат с n; затова работата се умножава по 10 × 10.
        long small = OperationGrowth.quadraticSteps(100);
        long large = OperationGrowth.quadraticSteps(1_000);

        assertThat(small).isEqualTo(10_000);
        assertThat(large).isEqualTo(1_000_000);
        assertThat(large / small).isEqualTo(100);
        System.out.printf("[Quadratic] n=100 → %d steps; n=1000 → %d steps; растеж ×%d%n",
                small, large, large / small);
    }

    @Test
    void halvingWorkAddsOnlyTenStepsWhenInputGrowsByFactorOf1024() {
        // Степени на две правят броя деления точен; много по-голям вход добавя малко стъпки.
        int small = OperationGrowth.halvingSteps(1_024);
        int large = OperationGrowth.halvingSteps(1_048_576);
        assertThat(small).isEqualTo(10);
        assertThat(large).isEqualTo(20);
        System.out.printf("[Halving] n=1024 → %d steps; n=1048576 → %d steps; само +%d steps%n",
                small, large, large - small);
    }
}
