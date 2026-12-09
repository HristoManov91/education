package edu.drift.rules;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

public final class ArchitectureRules {
    private ArchitectureRules() {}

    // Deliberately weak controls preserved to demonstrate surviving mutations.
    public static ArchRule noLegacyServicePackage() {
        return noClasses().should().resideInAPackage("fixture.service..")
            .as("DRIFT-W1 no service package (name-only)");
    }
    public static ArchRule mediatorPresence() {
        return classes().that().areAnnotatedWith("fixture.api.ControllerRole")
            .should(new ArchCondition<JavaClass>("declare a Mediator field") {
                @Override public void check(JavaClass item, ConditionEvents events) {
                    boolean found = item.getFields().stream()
                        .anyMatch(field -> field.getRawType().getName().equals("fixture.contract.Mediator"));
                    if (!found) events.add(SimpleConditionEvent.violated(item,
                        item.getName() + " needs a Mediator field; route commands through the approved boundary"));
                }
            }).as("DRIFT-A1 controller requires Mediator field").allowEmptyShould(false);
    }
    public static ArchRule controllerBoundary() {
        return classes().that().areAnnotatedWith("fixture.api.ControllerRole")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("java..", "fixture.api..", "fixture.contract..")
            .as("DRIFT-A2 controller depends only on API and command contract")
            .because("route business access through Mediator, not repositories, handlers or arbitrary gateways")
            .allowEmptyShould(false);
    }
    public static ArchRule domainBoundary() {
        return noClasses().that().resideInAPackage("fixture.domain..").should()
            .dependOnClassesThat().resideInAnyPackage("fixture.api..", "fixture.persistence..", "fixture.application..")
            .as("DRIFT-A3 domain independent of outer layers").allowEmptyShould(false);
    }
    public static ArchRule legacyDebt() {
        return noClasses().that().resideInAPackage("fixture.legacy..").should()
            .dependOnClassesThat().resideInAPackage("fixture.persistence..")
            .as("DRIFT-F1 legacy persistence dependency").allowEmptyShould(false);
    }
    public static ArchRule fullWiringMarker() {
        return classes().that().resideInAPackage("fixture.integration..")
            .should().beAnnotatedWith("fixture.contract.FullWiring")
            .as("DRIFT-T1 integration scope declares full-wiring contract").allowEmptyShould(false);
    }
    public static ArchRule integrationBoundary() {
        return noClasses().that().resideInAPackage("fixture.integration..")
            .should().dependOnClassesThat().resideInAnyPackage("fixture.application..", "fixture.persistence..")
            .as("DRIFT-T2 full-wiring tests enter through contract, not direct handler or persistence")
            .allowEmptyShould(false);
    }
}
