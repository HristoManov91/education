package bg.hristomanov.education.sdd;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import bg.hristomanov.education.sdd.bad.domain.BadDomain;
import org.junit.jupiter.api.Test;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.*;

class ArchitectureTest {
    static final ArchRule DOMAIN=noClasses().that().resideInAPackage("..domain..").should().dependOnClassesThat()
        .resideInAnyPackage("org.jooq..","org.springframework..","jakarta.persistence..","..adapter..","..api..","..generated..");
    @Test void actualArchitectureRulesProtectDomainAndApplication(){
        var classes=new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests()).importPackages("bg.hristomanov.education.sdd");
        DOMAIN.check(classes);
        noClasses().that().resideInAPackage("..application..").should().dependOnClassesThat()
            .resideInAnyPackage("..adapter..","..api..","..generated..","org.jooq..","jakarta.persistence..").check(classes);
        noClasses().that().resideInAPackage("..api..").should().dependOnClassesThat()
            .resideInAnyPackage("..adapter..","..generated..","org.jooq..").check(classes);
    }
    @Test void realArchUnitRejectsForbiddenDomainDependency(){
        var bad=new ClassFileImporter().importClasses(BadDomain.class);
        var result=DOMAIN.evaluate(bad);assertTrue(result.hasViolation());assertTrue(result.getFailureReport().toString().contains("DSLContext"));
    }
}
