package edu.drift.consumer;

import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.DefaultConfiguration;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import edu.drift.rules.ReasonCommentCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CommentRuleTest {
    @TempDir Path temp;

    List<AuditEvent> check(String text) throws Exception {
        Path source = temp.resolve("Fixture.java");
        Files.writeString(source, text);
        DefaultConfiguration root = new DefaultConfiguration("Checker");
        DefaultConfiguration walker = new DefaultConfiguration("TreeWalker");
        walker.addChild(new DefaultConfiguration(ReasonCommentCheck.class.getName()));
        root.addChild(walker);
        List<AuditEvent> events = new ArrayList<>();
        Checker checker = new Checker();
        checker.setModuleClassLoader(ReasonCommentCheck.class.getClassLoader());
        checker.addListener(new AuditListener() {
            @Override public void auditStarted(AuditEvent event) {}
            @Override public void auditFinished(AuditEvent event) {}
            @Override public void fileStarted(AuditEvent event) {}
            @Override public void fileFinished(AuditEvent event) {}
            @Override public void addError(AuditEvent event) { events.add(event); }
            @Override public void addException(AuditEvent event, Throwable throwable) {
                throw new AssertionError("checker infrastructure failed", throwable);
            }
        });
        try {
            checker.configure(root);
            int errors = checker.process(List.of(source.toFile()));
            assertEquals(events.size(), errors);
            for (AuditEvent e : events) {
                assertTrue(e.getMessage().contains("DRIFT-C1"), e.getMessage());
                assertEquals(ReasonCommentCheck.class.getName(), e.getSourceName());
                assertEquals(source.toAbsolutePath().toString(), e.getFileName());
            }
            return List.copyOf(events);
        } finally { checker.destroy(); }
    }

    @Test void realLineAndBlockCommentsRequireReasonWithExactLocations() throws Exception {
        var events = check("""
            class Fixture {
                // repeats the code
                int value = 2;
                /* no rationale */
                int other = 3;
                // WHY:
                int empty = 4;
            }
            """);
        assertEquals(List.of(2, 4, 6), events.stream().map(AuditEvent::getLine).sorted().toList());
    }

    @Test void explicitReasonsAndCommentLookingStringsAreAllowed() throws Exception {
        assertTrue(check("""
            class Fixture {
                // WHY: contract uses the historical cutoff
                int value = 2;
                /* WHY: keep stable external semantics */
                String literal = "// not a source comment";
                String another = "/* also just text */";
            }
            """).isEmpty());
    }

    @Test void noCommentsIsAValidControl() throws Exception {
        assertTrue(check("class Fixture { int number = 1; }").isEmpty());
    }
}
