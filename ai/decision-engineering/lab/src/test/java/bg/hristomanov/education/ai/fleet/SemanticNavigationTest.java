package bg.hristomanov.education.ai.fleet;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import org.junit.jupiter.api.Test;

import javax.lang.model.element.Element;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** JDK semantic resolution, not an actual LSP transport/server implementation. */
class SemanticNavigationTest {
    private static final String SOURCE = """
            class Api { String find(int id) { return "api"; } }
            class Other { String find(int id) { return "other"; } }
            class Caller {
                String a(Api api) { return api.find(1); }
                String b(Other other) { return other.find(1); }
                String config() { return "Api.find"; }
            }
            """;

    @Test void identicalMethodTextResolvesToDifferentOwners() throws Exception {
        assertEquals(List.of("Api", "Other"), resolveFindOwners(SOURCE));
    }

    @Test void stringBasedRegistrationIsOutsideSemanticMethodReferences() throws Exception {
        assertTrue(SOURCE.contains("\"Api.find\""));
        assertEquals(2, resolveFindOwners(SOURCE).size());
    }

    @Test void brokenClasspathOrSourceCannotProveAbsenceOfReferences() {
        assertThrows(IllegalArgumentException.class,
                () -> resolveFindOwners(SOURCE.replace("String a(Api api)", "String a(Missing api)")));
    }

    private List<String> resolveFindOwners(String source) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "Run with a JDK, not a JRE");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///Fixture.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return source; }
        };
        try (StandardJavaFileManager manager = compiler.getStandardFileManager(diagnostics, null, null)) {
            JavacTask task = (JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("-proc:none"), null, List.of(file));
            Iterable<? extends CompilationUnitTree> units = task.parse();
            task.analyze();
            if (diagnostics.getDiagnostics().stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR)) {
                throw new IllegalArgumentException("Unresolved source; cannot trust references");
            }
            Trees trees = Trees.instance(task);
            List<String> owners = new ArrayList<>();
            for (CompilationUnitTree unit : units) {
                new TreePathScanner<Void, Void>() {
                    @Override public Void visitMethodInvocation(MethodInvocationTree node, Void ignored) {
                        Element element = trees.getElement(getCurrentPath());
                        if (element != null && element.getSimpleName().contentEquals("find")) {
                            owners.add(element.getEnclosingElement().getSimpleName().toString());
                        }
                        return super.visitMethodInvocation(node, ignored);
                    }
                }.scan(unit, null);
            }
            return List.copyOf(owners);
        }
    }
}
