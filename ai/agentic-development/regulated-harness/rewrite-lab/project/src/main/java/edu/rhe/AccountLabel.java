package edu.rhe;

public final class AccountLabel {
    private AccountLabel() {}
    public static String label(String id) {
        java.time.LocalDate opened = java.time.LocalDate.of(2026, 12, 7);
        return id + ":" + opened;
    }
}
