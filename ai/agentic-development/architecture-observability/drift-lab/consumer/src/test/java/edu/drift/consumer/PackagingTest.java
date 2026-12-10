package edu.drift.consumer;
import edu.drift.rules.ArchitectureRules;
import edu.drift.rules.InjectedTime;
import edu.drift.rules.AggregateDecision;
import edu.drift.rules.ReasonCommentCheck;
import edu.drift.rules.ReviewedViolationStore;
import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.jar.JarFile;
import static org.junit.jupiter.api.Assertions.*;

class PackagingTest {
    @Test void allRulesComeFromSeparateVersionedJar() throws Exception {
        var location = ArchitectureRules.class.getProtectionDomain().getCodeSource().getLocation();
        var jar = Path.of(location.toURI());
        assertEquals("guardrail-rules-1.0.0.jar", jar.getFileName().toString());
        for (var type : new Class<?>[]{InjectedTime.class, AggregateDecision.class, ReasonCommentCheck.class, ReviewedViolationStore.class}) {
            assertEquals(location, type.getProtectionDomain().getCodeSource().getLocation());
        }
        try (var file = new JarFile(jar.toFile())) {
            assertNotNull(file.getJarEntry("META-INF/maven/edu.drift/guardrail-rules/pom.properties"));
            assertNotNull(file.getJarEntry("edu/drift/rules/messages.properties"));
        }
    }
}
