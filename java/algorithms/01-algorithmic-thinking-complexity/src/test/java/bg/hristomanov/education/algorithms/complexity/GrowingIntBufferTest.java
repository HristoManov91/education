package bg.hristomanov.education.algorithms.complexity;

import bg.hristomanov.education.algorithms.complexity.demo.GrowingIntBuffer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Разграничаваме цената на един resize от общата цена на поредица append операции. */
class GrowingIntBufferTest {

    @Test
    void expensiveResizesStillProduceLinearTotalCopyWorkAcrossManyAppends() {
        GrowingIntBuffer buffer = new GrowingIntBuffer();

        // Точно 1024 append-а запълват capacity; 1+2+4+...+512 е общият copy work.
        for (int i = 0; i < 1_024; i++) {
            buffer.add(i);
        }

        assertThat(buffer.size()).isEqualTo(1_024);
        assertThat(buffer.capacity()).isEqualTo(1_024);
        assertThat(buffer.copiedElements()).isEqualTo(1_023);
        assertThat(buffer.copiedElements()).isLessThan(buffer.size());
        printMetrics(buffer, "Запълнен капацитет");
    }

    @Test
    void oneAppendCanTriggerLinearResizeWithoutChangingTheAmortizedStory() {
        GrowingIntBuffer buffer = new GrowingIntBuffer();

        // Следващото добавяне задейства скъп resize: копират се всички 1024 стари елемента.
        for (int i = 0; i < 1_025; i++) {
            buffer.add(i);
        }

        assertThat(buffer.capacity()).isEqualTo(2_048);
        assertThat(buffer.copiedElements()).isEqualTo(2_047);
        assertThat((double) buffer.copiedElements() / buffer.size()).isLessThan(2.0);
        printMetrics(buffer, "След resize — общата средна цена остава ограничена");
    }
    private void printMetrics(GrowingIntBuffer buffer, String scenario) {
        System.out.printf("[Buffer] %s: size=%d | capacity=%d | total copies=%d | copies/append=%.3f%n",
                scenario, buffer.size(), buffer.capacity(), buffer.copiedElements(),
                (double) buffer.copiedElements() / buffer.size());
        // Средно само за копиранията: самото записване на новия елемент е отделна операция.
    }
}
