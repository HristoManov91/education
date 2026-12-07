package edu.cah.demo;

import edu.cah.library.domain.LoanResult;
import edu.cah.library.domain.LoanService;
import java.util.Optional;
import java.util.Set;

/** Thin consumer of a reusable library; no duplicated loan state. */
public final class LibraryEndpoint {
    private final LoanService loans;

    public LibraryEndpoint(Set<String> catalog) {
        loans = new LoanService(catalog);
    }

    public LoanResult borrow(String book, String member) {
        return loans.borrow(book, member);
    }

    public Optional<String> borrower(String book) {
        return loans.borrower(book);
    }
}
