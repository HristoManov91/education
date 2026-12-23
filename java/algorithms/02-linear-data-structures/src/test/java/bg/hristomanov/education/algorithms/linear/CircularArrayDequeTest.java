package bg.hristomanov.education.algorithms.linear;

import bg.hristomanov.education.algorithms.linear.deque.CircularArrayDeque;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Една и съща array-based storage структура поддържа FIFO, LIFO и двата края. */
class CircularArrayDequeTest {

    @Test
    void sameDequeCanProvideQueueSemantics() {
        CircularArrayDeque<String> queue = new CircularArrayDeque<>();

        queue.addLast("first");
        queue.addLast("second");
        queue.addLast("third");

        // FIFO: отнемаме от противоположния край на добавянето.
        List<String> observed = List.of(queue.removeFirst(), queue.removeFirst(), queue.removeFirst());
        assertThat(observed).containsExactly("first", "second", "third");
        System.out.printf("[FIFO] order=%s | remaining=%d%n", observed, queue.size());
    }

    @Test
    void sameDequeCanProvideStackSemantics() {
        CircularArrayDeque<String> stack = new CircularArrayDeque<>();

        stack.addLast("first");
        stack.addLast("second");
        stack.addLast("third");

        // LIFO: отнемаме от края, в който добавяме.
        List<String> observed = List.of(stack.removeLast(), stack.removeLast(), stack.removeLast());
        assertThat(observed).containsExactly("third", "second", "first");
        System.out.printf("[LIFO] order=%s | remaining=%d%n", observed, stack.size());
    }

    @Test
    void circularIndexingSurvivesWrapAroundAndGrowth() {
        CircularArrayDeque<Integer> deque = new CircularArrayDeque<>(3);

        deque.addLast(1);
        deque.addLast(2);
        deque.addLast(3);
        assertThat(deque.removeFirst()).isEqualTo(1);

        // Освободеният physical index 0 се използва отново: няма нужда от shifting.
        deque.addLast(4);
        int wrappedCapacity = deque.capacity();
        assertThat(wrappedCapacity).isEqualTo(3);
        // Пълен deque: grow копира логическия ред, независимо от wrap-around.
        deque.addFirst(0);

        assertThat(deque.capacity()).isEqualTo(6);
        int grownCapacity = deque.capacity();
        List<Integer> observed = List.of(deque.removeFirst(), deque.removeFirst(),
                deque.removeFirst(), deque.removeFirst());
        assertThat(observed).containsExactly(0, 2, 3, 4);
        System.out.printf("[Deque wrap + grow] capacity=%d → %d | order=%s%n",
                wrappedCapacity, grownCapacity, observed);
        assertThat(deque.isEmpty()).isTrue();
    }

    @Test
    void removingOrPeekingEmptyDequeIsRejected() {
        CircularArrayDeque<Integer> deque = new CircularArrayDeque<>(3);
        // Този учебен deque хвърля exception при празна структура; не симулираме JDK poll API.
        assertThatThrownBy(deque::removeFirst).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(deque::peekLast).isInstanceOf(IllegalStateException.class);
        assertThat(deque.isEmpty()).isTrue();
        assertThat(deque.capacity()).isEqualTo(3);
    }
}
