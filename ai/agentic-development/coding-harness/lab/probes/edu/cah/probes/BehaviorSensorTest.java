package edu.cah.probes;

import edu.cah.demo.LibraryEndpoint;
import edu.cah.library.domain.LoanResult;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BehaviorSensorTest {
    @Test
    void availableBookCanBeBorrowed() {
        // Given one available copy; when Alice borrows; then ownership changes.
        var app = new LibraryEndpoint(Set.of("A", "B"));
        assertEquals(LoanResult.BORROWED, app.borrow("A", "alice"));
        assertEquals(Optional.of("alice"), app.borrower("A"));
    }

    @Test
    void secondBorrowCannotReplaceFirstBorrower() {
        // Given an existing loan; when Bob asks; then refusal AND unchanged state.
        var app = new LibraryEndpoint(Set.of("A"));
        assertEquals(LoanResult.BORROWED, app.borrow("A", "alice"));
        assertEquals(LoanResult.UNAVAILABLE, app.borrow("A", "bob"));
        assertEquals(Optional.of("alice"), app.borrower("A"));
    }

    @Test
    void distinctBooksHaveIndependentLoans() {
        var app = new LibraryEndpoint(Set.of("A", "B"));
        assertEquals(LoanResult.BORROWED, app.borrow("A", "alice"));
        assertEquals(LoanResult.BORROWED, app.borrow("B", "bob"));
        assertEquals(Optional.of("alice"), app.borrower("A"));
        assertEquals(Optional.of("bob"), app.borrower("B"));
    }
}
