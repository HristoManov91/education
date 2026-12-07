package edu.cah.probes;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ArchitectureSensorTest {
    @Test
    void domainCannotDependOnInfrastructure() {
        var classes = new ClassFileImporter().importPackages("edu.cah.library.domain");
        assertTrue(classes.stream().anyMatch(c -> c.getName().equals("edu.cah.library.domain.LoanService")),
                "architecture sensor did not import the domain");
        noClasses().that().resideInAPackage("..library.domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "java.sql..", "javax.sql..", "..demo..", "..infrastructure..")
                .check(classes);
    }
}
