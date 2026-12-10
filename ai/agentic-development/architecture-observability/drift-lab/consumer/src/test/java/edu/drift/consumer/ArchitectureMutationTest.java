package edu.drift.consumer;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchRule;
import edu.drift.rules.ArchitectureRules;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static edu.drift.consumer.FixtureCompiler.*;
import static edu.drift.rules.ArchitectureRules.*;

class ArchitectureMutationTest {
    @TempDir Path temp;

    JavaClasses compiled(String name, Map<String,String> sources) throws Exception {
        return importComplete(temp.resolve(name), sources);
    }
    static void killed(ArchRule rule, JavaClasses classes, String... required) {
        var verdict = rule.evaluate(classes);
        assertTrue(verdict.hasViolation(), () -> "SURVIVED " + rule.getDescription());
        String report = verdict.getFailureReport().toString();
        assertTrue(report.contains(rule.getDescription()), report);
        for (String token : required) assertTrue(report.contains(token), report);
    }

    static void clean(JavaClasses classes) {
        for (ArchRule rule : new ArchRule[]{noLegacyServicePackage(), mediatorPresence(), controllerBoundary(),
            domainBoundary(), fullWiringMarker(), integrationBoundary()}) rule.check(classes);
    }

    @Test void approvedBaselineAndUnitHandlerTestPass() throws Exception {
        clean(compiled("baseline", base()));
    }

    @Test void renameSurvivesNameOnlyRuleButOwnershipRuleDetects() throws Exception {
        var original = base();
        original.put("fixture.service.CancelService", "package fixture.service; public class CancelService { public boolean cancel(){return true;} }");
        var old = compiled("old", original);
        killed(noLegacyServicePackage(), old, "CancelService");
        var renamed = base();
        renamed.put("fixture.application.CancelManager", "package fixture.application; public class CancelManager { public boolean cancel(){return true;} }");
        renamed.put("fixture.api.PolicyController", controller(
            "private final fixture.contract.Mediator mediator; private final fixture.application.CancelManager manager;",
            "public PolicyController(fixture.contract.Mediator m, fixture.application.CancelManager c){mediator=m; manager=c;}",
            "return manager.cancel();"));
        var variant = compiled("rename", renamed);
        noLegacyServicePackage().check(variant);
        mediatorPresence().check(variant);
        killed(controllerBoundary(), variant, "PolicyController", "CancelManager");
    }

    @Test void mediatorPresenceSurvivesDirectRepositoryButBoundaryDetects() throws Exception {
        var source = base();
        source.put("fixture.api.PolicyController", controller(
            "private final fixture.contract.Mediator mediator; private final fixture.persistence.Repository repo;",
            "public PolicyController(fixture.contract.Mediator m, fixture.persistence.Repository r){mediator=m; repo=r;}",
            "return repo.cancel();"));
        var variant = compiled("direct", source);
        mediatorPresence().check(variant);
        killed(controllerBoundary(), variant, "PolicyController", "Repository");
    }

    @Test void unapprovedIntermediateGatewayIsNotAllowed() throws Exception {
        var source = base();
        source.put("fixture.application.Gateway", "package fixture.application; public class Gateway { public boolean cancel(){return new fixture.persistence.Repository().cancel();} }");
        source.put("fixture.api.PolicyController", controller(
            "private final fixture.contract.Mediator mediator; private final fixture.application.Gateway gateway;",
            "public PolicyController(fixture.contract.Mediator m, fixture.application.Gateway g){mediator=m;gateway=g;}",
            "return gateway.cancel();"));
        var variant = compiled("indirect", source);
        mediatorPresence().check(variant);
        killed(controllerBoundary(), variant, "PolicyController", "Gateway");
    }

    @Test void domainInversionCaughtByExactRule() throws Exception {
        var source = base();
        source.put("fixture.domain.Policy", "package fixture.domain; public class Policy { public boolean canCancel(){return new fixture.persistence.Repository().cancel();} }");
        var variant = compiled("inversion", source);
        killed(domainBoundary(), variant, "fixture.domain.Policy", "fixture.persistence.Repository");
    }

    @Test void missingMediatorFailsButEmptySelectionAlsoFails() throws Exception {
        var source = base();
        source.put("fixture.api.PolicyController", controller("", "", "return true;"));
        killed(mediatorPresence(), compiled("missing", source), "PolicyController", "Mediator");
        var empty = base();
        empty.put("fixture.api.PolicyController", "package fixture.api; public class PolicyController {}");
        JavaClasses noControllers = compiled("empty", empty);
        var failure = assertThrows(AssertionError.class, () -> mediatorPresence().check(noControllers));
        assertTrue(failure.getMessage().contains("DRIFT-A1"), failure.getMessage());
    }

    @Test void validHandlerRenamePassesStrongRules() throws Exception {
        var source = base();
        source.remove("fixture.application.CancelHandler");
        source.put("fixture.application.RevokeHandler", "package fixture.application; public class RevokeHandler { public boolean handle(){return true;} }");
        source.put("fixture.unit.HandlerTest", "package fixture.unit; public class HandlerTest { boolean call(){return new fixture.application.RevokeHandler().handle();} }");
        clean(compiled("allowed", source));
    }

    @Test void uncompilableMutationIsInvalidNotKilled() throws Exception {
        var source = base();
        source.put("fixture.api.PolicyController", controller("", "", "return undefinedSymbol;"));
        var outcome = compile(temp.resolve("invalid"), source);
        assertFalse(outcome.success());
        assertTrue(outcome.diagnostics().contains("undefinedSymbol"), outcome.diagnostics());
    }

    @Test void fullWiringMarkerAndDirectHandlerScopeAreSeparate() throws Exception {
        var source = base();
        source.put("fixture.integration.PolicyIT", "package fixture.integration; public class PolicyIT { boolean test(){return new fixture.application.CancelHandler().handle();} }");
        var variant = compiled("integration", source);
        killed(fullWiringMarker(), variant, "PolicyIT");
        killed(integrationBoundary(), variant, "PolicyIT", "CancelHandler");
        var persistence = base();
        persistence.put("fixture.integration.PolicyIT", "package fixture.integration; @fixture.contract.FullWiring public class PolicyIT { boolean test(){return new fixture.persistence.Repository().cancel();} }");
        var direct = compiled("integration-repo", persistence);
        fullWiringMarker().check(direct);
        killed(integrationBoundary(), direct, "PolicyIT", "Repository");
    }
}
