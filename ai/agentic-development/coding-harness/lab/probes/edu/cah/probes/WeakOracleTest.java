package edu.cah.probes;

import edu.cah.demo.LibraryEndpoint;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Deliberately weak negative control, never part of the acceptance inventory. */
public class WeakOracleTest {
    @Test
    void invokesBorrowTwiceWithoutCheckingOutcome() {
        var app = new LibraryEndpoint(Set.of("A"));
        app.borrow("A", "alice");
        app.borrow("A", "bob");
    }
}
