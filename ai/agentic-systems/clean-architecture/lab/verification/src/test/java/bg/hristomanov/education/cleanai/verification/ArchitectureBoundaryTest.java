package bg.hristomanov.education.cleanai.verification;

import bg.hristomanov.education.cleanai.adapterai.SpringAiRecipeExtractor;
import bg.hristomanov.education.cleanai.adapterjdbc.JdbcRecipeCatalog;
import bg.hristomanov.education.cleanai.domain.Recipe;
import bg.hristomanov.education.cleanai.domain.negative.FrameworkLeak;
import bg.hristomanov.education.cleanai.domain.negative.FileSystemLeak;
import bg.hristomanov.education.cleanai.adapterai.negative.PersistenceLeak;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.*;

class ArchitectureBoundaryTest {
    private static final String ROOT = "bg.hristomanov.education.cleanai";
    @TempDir Path temp;

    private ArchRule coreRule() {
        return noClasses().that().resideInAnyPackage(ROOT + ".domain..", ROOT + ".application..", ROOT + ".port..")
                .should().dependOnClassesThat().resideOutsideOfPackages(
                        "java..", ROOT + ".domain..", ROOT + ".application..", ROOT + ".port..");
    }

    private ArchRule domainRule() {
        return noClasses().that().resideInAPackage(ROOT + ".domain..").should().dependOnClassesThat()
                .resideOutsideOfPackages("java..", ROOT + ".domain..");
    }

    private ArchRule coreEffectsRule() {
        return noClasses().that().resideInAnyPackage(ROOT + ".domain..", ROOT + ".application..", ROOT + ".port..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "java.io..", "java.nio.file..", "java.net..", "java.sql..", "javax.sql..");
    }

    private ArchRule aiRule() {
        return noClasses().that().resideInAPackage(ROOT + ".adapterai..").should().dependOnClassesThat()
                .resideInAnyPackage(ROOT + ".adapterjdbc..", "org.springframework.jdbc..", "jakarta.persistence..");
    }

    @Test void actualProductionBytecodeKeepsFrameworkFreeCoreAndIndependentAdapters() {
        JavaClasses classes = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages(ROOT);
        assertTrue(classes.contain(Recipe.class));
        assertTrue(classes.contain(SpringAiRecipeExtractor.class));
        assertTrue(classes.contain(JdbcRecipeCatalog.class));
        coreRule().check(classes);
        domainRule().check(classes);
        coreEffectsRule().check(classes);
        aiRule().check(classes);
        noClasses().that().resideInAPackage(ROOT + ".adapterjdbc..").should().dependOnClassesThat()
                .resideInAnyPackage(ROOT + ".adapterai..", "org.springframework.ai..", "dev.langchain4j..")
                .check(classes);
    }

    @Test void negativeDomainFixtureActuallyViolatesSameCoreRule() {
        JavaClasses negative = new ClassFileImporter().importClasses(Recipe.class, FrameworkLeak.class);
        AssertionError failure = assertThrows(AssertionError.class, () -> coreRule().check(negative));
        assertTrue(failure.getMessage().contains("FrameworkLeak"));
        assertTrue(failure.getMessage().contains("ChatClient"));
    }

    @Test void negativeJdkFilesystemDependencyFailsCoreEffectsRule() {
        JavaClasses negative = new ClassFileImporter().importClasses(Recipe.class, FileSystemLeak.class);
        AssertionError failure = assertThrows(AssertionError.class, () -> coreEffectsRule().check(negative));
        assertTrue(failure.getMessage().contains("FileSystemLeak"));
        assertTrue(failure.getMessage().contains("java.nio.file.Files"));
    }

    @Test void negativeAiFixtureCannotReachJdbcAdapterThroughPackageConvention() {
        JavaClasses negative = new ClassFileImporter().importClasses(SpringAiRecipeExtractor.class, PersistenceLeak.class);
        AssertionError failure = assertThrows(AssertionError.class, () -> aiRule().check(negative));
        assertTrue(failure.getMessage().contains("PersistenceLeak"));
        assertTrue(failure.getMessage().contains("JdbcRecipeCatalog"));
    }

    @Test void compilerClasspathOfCoreAcceptsDomainButRejectsFrameworkImport() throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "Run with a JDK");
        String core = Path.of(Recipe.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        Path positive = temp.resolve("Good.java");
        Files.writeString(positive, "import " + ROOT + ".domain.Recipe; class Good { Recipe recipe; }");
        Path negative = temp.resolve("Bad.java");
        Files.writeString(negative, "import org.springframework.ai.chat.client.ChatClient; class Bad { ChatClient client; }");
        List<String> options = List.of("-proc:none", "-classpath", core, "-d", temp.toString());
        DiagnosticCollector<JavaFileObject> errors = new DiagnosticCollector<>();
        try (StandardJavaFileManager manager = compiler.getStandardFileManager(errors, null, null)) {
            assertTrue(compiler.getTask(null, manager, errors, options, null,
                    manager.getJavaFileObjects(positive.toFile())).call());
            assertFalse(compiler.getTask(null, manager, errors, options, null,
                    manager.getJavaFileObjects(negative.toFile())).call());
        }
        assertTrue(errors.getDiagnostics().stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR
                && "compiler.err.doesnt.exist".equals(d.getCode())
                && d.getMessage(java.util.Locale.ROOT).contains("org.springframework.ai.chat.client")));
    }
}
