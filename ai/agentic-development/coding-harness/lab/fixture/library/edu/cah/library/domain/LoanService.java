package edu.cah.library.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class LoanService {
    private final Set<String> catalog;
    private final Map<String, String> active = new HashMap<>();

    public LoanService(Set<String> catalog) {
        this.catalog = Set.copyOf(catalog);
    }

    public LoanResult borrow(String book, String member) {
        if (!catalog.contains(book)) return LoanResult.UNKNOWN_BOOK;
        if (member == null || member.isBlank()) return LoanResult.INVALID_MEMBER;
        if (active.containsKey(book)) return LoanResult.UNAVAILABLE;
        active.put(book, member);
        return LoanResult.BORROWED;
    }

    public Optional<String> borrower(String book) {
        return Optional.ofNullable(active.get(book));
    }
}
