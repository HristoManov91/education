package bg.hristomanov.education.algorithms.linear;

import bg.hristomanov.education.algorithms.linear.array.EducationalDynamicArray;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Размер, капацитет и цена на преместване: отделяме copy от shift. */
class DynamicArrayTest {

    @Test
    void growsByCopyingWhenCapacityIsExhausted() {
        EducationalDynamicArray<Integer> values = new EducationalDynamicArray<>(2);

        values.add(10);
        values.add(20);
        // Третият append не се побира: копират се двата вече записани елемента.
        values.add(30);

        assertThat(values.size()).isEqualTo(3);
        assertThat(values.capacity()).isEqualTo(4);
        assertThat(values.copiedElements()).isEqualTo(2);
        assertThat(values.get(0)).isEqualTo(10);
        assertThat(values.get(2)).isEqualTo(30);
        System.out.printf("[Array resize] size=%d | capacity=%d | copies=%d%n",
                values.size(), values.capacity(), values.copiedElements());
    }

    @Test
    void middleInsertAndRemoveRequireShifting() {
        EducationalDynamicArray<String> values = new EducationalDynamicArray<>(4);
        values.add("A");
        values.add("C");

        values.resetMetrics();
        // Има свободно място, но C трябва да отстъпи една позиция за B.
        values.insert(1, "B");

        assertThat(values.get(0)).isEqualTo("A");
        assertThat(values.get(1)).isEqualTo("B");
        assertThat(values.get(2)).isEqualTo("C");
        assertThat(values.shiftedElements()).isEqualTo(1);
        System.out.printf("[Array insert] size=%d | shifted=%d | copied=%d%n",
                values.size(), values.shiftedElements(), values.copiedElements());

        values.resetMetrics();
        String removed = values.remove(0);

        assertThat(removed).isEqualTo("A");
        assertThat(values.shiftedElements()).isEqualTo(2);
        System.out.printf("[Array remove] removed=%s | size=%d | shifted=%d%n",
                removed, values.size(), values.shiftedElements());
    }

    @Test
    void invalidIndexCannotChangeArrayState() {
        EducationalDynamicArray<String> values = new EducationalDynamicArray<>(2);
        values.add("A");
        // Insert допуска index==size, но get/remove изискват вече зает index.
        assertThatThrownBy(() -> values.remove(1)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> values.insert(2, "B")).isInstanceOf(IndexOutOfBoundsException.class);
        assertThat(values.size()).isEqualTo(1);
        assertThat(values.get(0)).isEqualTo("A");
    }
}
