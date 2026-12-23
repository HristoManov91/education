package bg.hristomanov.education.algorithms.complexity;

import bg.hristomanov.education.algorithms.complexity.bad.NestedLoopProductValidator;
import bg.hristomanov.education.algorithms.complexity.good.IndexedProductValidator;
import bg.hristomanov.education.algorithms.complexity.model.OrderLine;
import bg.hristomanov.education.algorithms.complexity.model.Product;
import bg.hristomanov.education.algorithms.complexity.model.ValidationResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Оптимизацията трябва да запази бизнес резултата и да намали логическата работа. */
class ProductValidationComplexityTest {

    private final NestedLoopProductValidator badValidator = new NestedLoopProductValidator();
    private final IndexedProductValidator goodValidator = new IndexedProductValidator();

    @Test
    void bothImplementationsPreserveBusinessSemantics() {
        // Покриваме активен, неактивен и липсващ продукт; само активният е валиден.
        List<Product> products = List.of(
                new Product(1, true),
                new Product(2, false),
                new Product(3, true)
        );
        List<OrderLine> orderLines = List.of(
                new OrderLine(1),
                new OrderLine(2),
                new OrderLine(99)
        );

        ValidationResult badResult = badValidator.validate(orderLines, products);
        ValidationResult goodResult = goodValidator.validate(orderLines, products);

        assertThat(badResult.invalidProductIds()).containsExactly(2L, 99L);
        assertThat(goodResult.invalidProductIds()).isEqualTo(badResult.invalidProductIds());
        System.out.printf("[Semantics] nested invalid IDs=%s | indexed invalid IDs=%s%n",
                badResult.invalidProductIds(), goodResult.invalidProductIds());
    }

    @Test
    void indexedLookupChangesGrowthFromProductToSumOfInputSizes() {
        // Всички order IDs липсват: nested scan няма early exit и обхожда m продукта за всяка линия.
        ValidationResult bad100 = badValidator.validate(invalidOrderLines(100), activeProducts(100));
        ValidationResult bad1000 = badValidator.validate(invalidOrderLines(1_000), activeProducts(1_000));

        ValidationResult good100 = goodValidator.validate(invalidOrderLines(100), activeProducts(100));
        ValidationResult good1000 = goodValidator.validate(invalidOrderLines(1_000), activeProducts(1_000));

        assertThat(bad100.comparisons()).isEqualTo(10_000);
        assertThat(bad1000.comparisons()).isEqualTo(1_000_000);
        assertThat(bad1000.comparisons() / bad100.comparisons()).isEqualTo(100);

        assertThat(good100.totalLogicalOperations()).isEqualTo(200);
        assertThat(good1000.totalLogicalOperations()).isEqualTo(2_000);
        assertThat(good1000.totalLogicalOperations() / good100.totalLogicalOperations()).isEqualTo(10);

        printWork(100, 100, bad100, good100);
        printWork(1_000, 1_000, bad1000, good1000);
        System.out.printf("Растеж: nested ×%d; indexed ×%d (логически counters, не CPU време)%n",
                bad1000.comparisons() / bad100.comparisons(),
                good1000.totalLogicalOperations() / good100.totalLogicalOperations());
    }

    private void printWork(int orders, int products, ValidationResult nested, ValidationResult indexed) {
        System.out.printf("[Lookup] n=%d m=%d | comparisons=%d | index build=%d | membership=%d | indexed total=%d%n",
                orders, products, nested.comparisons(), indexed.indexBuildOperations(),
                indexed.membershipChecks(), indexed.totalLogicalOperations());
    }

    private List<Product> activeProducts(int count) {
        List<Product> products = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            products.add(new Product(i, true));
        }
        return products;
    }

    private List<OrderLine> invalidOrderLines(int count) {
        List<OrderLine> orderLines = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            orderLines.add(new OrderLine(-1L - i));
        }
        return orderLines;
    }
}
