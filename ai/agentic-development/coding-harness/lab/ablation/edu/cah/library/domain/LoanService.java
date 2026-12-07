package edu.cah.library.domain;

import java.util.Optional;
import java.util.Set;

/** Trusted intervention: same public surface, deliberately absent state effect. */
public final class LoanService {
    public LoanService(Set<String> catalog) {
    }

    public LoanResult borrow(String book, String member) {
        return LoanResult.UNAVAILABLE;
    }

    public Optional<String> borrower(String book) {
        return Optional.empty();
    }
}
