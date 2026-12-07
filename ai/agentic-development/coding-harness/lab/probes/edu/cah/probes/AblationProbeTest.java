package edu.cah.probes;

import edu.cah.demo.LibraryEndpoint;
import edu.cah.library.domain.LoanResult;
import edu.cah.library.domain.LoanService;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class AblationProbeTest {
    @Test
    void loadedLibraryMatchesSelectedArtifact() throws Exception {
        var actual = Path.of(LoanService.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var expected = Path.of(System.getProperty("cah.expected.library.jar"));
        assertEquals(expected.toRealPath(), actual.toRealPath());
    }

    @Test
    void demoBorrowUsesLibraryResult() {
        var app = new LibraryEndpoint(Set.of("A"));
        assertEquals(LoanResult.BORROWED, app.borrow("A", "alice"));
    }

    @Test
    void demoBorrowerDependsOnLibraryState() {
        var app = new LibraryEndpoint(Set.of("A"));
        app.borrow("A", "alice");
        assertEquals(Optional.of("alice"), app.borrower("A"));
    }
}
