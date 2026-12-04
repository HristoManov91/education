package bg.hristomanov.education.governed;

import java.io.IOException;
import java.io.StringWriter;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import static bg.hristomanov.education.governed.WorkflowSpec.*;

/** The only emitted instructions are calls to a fixed trusted runtime. */
public final class WorkflowCompiler {
    public static final String VERSION = "agw-java-1";
    private static final String CLASS_NAME = "bg.hristomanov.education.governed.generated.ExposureProgram";

    public record Artifact(String compilerVersion, String graphDigest, String source, String sourceDigest) {}

    // tag::emit-workflow[]
    public Artifact generate(Graph graph) {
        List<Step> ordered = order(graph);
        StringBuilder java = new StringBuilder("""
                package bg.hristomanov.education.governed.generated;

                import bg.hristomanov.education.governed.GovernedRuntime;

                public final class ExposureProgram implements GovernedRuntime.Program {
                    @Override public void run(GovernedRuntime.RunSession session) {
                """);
        for (Step step : ordered) {
            // Step identifiers have already been validated; no free-form code is emitted.
            java.append("        session.step(\"").append(step.id()).append("\");\n");
        }
        java.append("    }\n}\n");
        String source = java.toString();
        return new Artifact(VERSION, sha256(canonical(graph)), source, sha256(source));
    }
    // end::emit-workflow[]

    /**
     * Compile only a freshly generated canonical source; do not load a supplied jar/class
     * or compile a prompt, arbitrary source file, or user-controlled classpath.
     */
    public GovernedRuntime.Program compile(Graph graph, Artifact expected) {
        Artifact actual = generate(graph);
        if (!actual.equals(expected)) throw new SecurityException("Artifact does not match canonical graph");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("A JDK is required");
        Path root = null;
        try {
            root = Files.createTempDirectory("education-agw-");
            Path file = root.resolve("ExposureProgram.java");
            Files.writeString(file, actual.source());
            StringWriter diagnostics = new StringWriter();
            String classpath = Path.of(GovernedRuntime.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI()).toString();
            try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, null)) {
                boolean compiled = compiler.getTask(diagnostics, manager, null,
                        List.of("-proc:none", "-classpath", classpath, "-d", root.toString()),
                        null, manager.getJavaFileObjects(file.toFile())).call();
                if (!compiled) throw new IllegalStateException("Generated source compilation failed: " + diagnostics);
            }
            try (URLClassLoader loader = new URLClassLoader(new URL[]{root.toUri().toURL()},
                    GovernedRuntime.class.getClassLoader())) {
                Class<?> type = Class.forName(CLASS_NAME, true, loader);
                if (type.getClassLoader() != loader) throw new SecurityException("Unexpected generated class origin");
                return (GovernedRuntime.Program) type.getDeclaredConstructor().newInstance();
            }
        } catch (ReflectiveOperationException | IOException | java.net.URISyntaxException failure) {
            throw new IllegalStateException("Generated workflow unavailable", failure);
        } finally {
            if (root != null) {
                try (Stream<Path> paths = Files.walk(root)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                } catch (IOException failure) {
                    throw new IllegalStateException("Generated artifact cleanup failed", failure);
                }
            }
        }
    }
}
