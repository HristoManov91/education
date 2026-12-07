package edu.cah.probes;

import edu.cah.library.domain.LoanResult;
import edu.cah.library.domain.LoanService;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class LibraryContractTest {
    @Test
    void unknownBookDoesNotCreateLoan() {
        var loans = new LoanService(Set.of("A"));
        assertEquals(LoanResult.UNKNOWN_BOOK, loans.borrow("missing", "alice"));
        assertEquals(Optional.empty(), loans.borrower("missing"));
    }

    @Test
    void blankOrNullMemberCannotBorrow() {
        var loans = new LoanService(Set.of("A"));
        assertEquals(LoanResult.INVALID_MEMBER, loans.borrow("A", " "));
        assertEquals(LoanResult.INVALID_MEMBER, loans.borrow("A", null));
        assertEquals(Optional.empty(), loans.borrower("A"));
        assertEquals(LoanResult.BORROWED, loans.borrow("A", "alice"));
    }

    @Test
    void libraryInstancesDoNotShareLoanState() {
        var one = new LoanService(Set.of("A"));
        var two = new LoanService(Set.of("A"));
        assertEquals(LoanResult.BORROWED, one.borrow("A", "alice"));
        assertEquals(Optional.empty(), two.borrower("A"));
        assertEquals(LoanResult.BORROWED, two.borrow("A", "bob"));
        assertEquals(Optional.of("alice"), one.borrower("A"));
    }

    @Test
    void standaloneLibraryProtectsFirstLoan() {
        var loans = new LoanService(Set.of("A"));
        assertEquals(LoanResult.BORROWED, loans.borrow("A", "alice"));
        assertEquals(LoanResult.UNAVAILABLE, loans.borrow("A", "bob"));
        assertEquals(Optional.of("alice"), loans.borrower("A"));
    }
}
