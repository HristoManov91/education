package bg.hristomanov.education.algorithms.linear;

import bg.hristomanov.education.algorithms.linear.list.EducationalDoublyLinkedList;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Наличен node handle и числов index са различни входове с различна цена. */
class DoublyLinkedListTest {

    @Test
    void removingAnAlreadyKnownNodeDoesNotTraverseTheList() {
        EducationalDoublyLinkedList<String> values = new EducationalDoublyLinkedList<>();
        values.addLast("A");
        EducationalDoublyLinkedList.Node<String> target = values.addLast("B");
        values.addLast("C");

        values.resetMetrics();
        // Handle е получен при addLast: не търсим B повторно в списъка.
        String removed = values.remove(target);

        assertThat(removed).isEqualTo("B");
        assertThat(values.size()).isEqualTo(2);
        assertThat(values.traversalSteps()).isZero();
        assertThat(values.relinkOperations()).isEqualTo(2);
        System.out.printf("[Known node] removed=%s | size=%d | traversal=%d | relinks=%d%n",
                removed, values.size(), values.traversalSteps(), values.relinkOperations());
        // Проверяваме съседите след unlink; тези reads не са част от отчета за remove.
        assertThat(values.get(0)).isEqualTo("A");
        assertThat(values.get(1)).isEqualTo("C");
    }

    @Test
    void indexedAccessMustTraverseNodes() {
        EducationalDoublyLinkedList<Integer> values = new EducationalDoublyLinkedList<>();
        for (int i = 0; i < 20; i++) {
            values.addLast(i);
        }

        values.resetMetrics();
        // При size 20, index 7 е по-близо до head: точно седем reference hops.
        Integer value = values.get(7);

        assertThat(value).isEqualTo(7);
        assertThat(values.traversalSteps()).isGreaterThan(0);
        assertThat(values.traversalSteps()).isEqualTo(7);
        System.out.printf("[Indexed read] size=%d | index=7 | value=%d | traversal=%d%n",
                values.size(), value, values.traversalSteps());
    }

    @Test
    void removedOrForeignNodeIsNotAValidHandle() {
        EducationalDoublyLinkedList<String> values = new EducationalDoublyLinkedList<>();
        EducationalDoublyLinkedList.Node<String> target = values.addLast("A");
        EducationalDoublyLinkedList<String> foreign = new EducationalDoublyLinkedList<>();
        EducationalDoublyLinkedList.Node<String> other = foreign.addLast("B");
        // Handle е валиден само докато node принадлежи на конкретния списък и е linked.
        assertThatThrownBy(() -> values.remove(other)).isInstanceOf(IllegalArgumentException.class);
        assertThat(values.remove(target)).isEqualTo("A");
        assertThatThrownBy(() -> values.remove(target)).isInstanceOf(IllegalArgumentException.class);
        assertThat(values.size()).isZero();
        assertThat(foreign.size()).isEqualTo(1);
    }
}
