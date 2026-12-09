package edu.drift.consumer;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import javax.tools.*;
import static org.junit.jupiter.api.Assertions.*;

final class FixtureCompiler {
    record Compiled(boolean success, Path classes, String diagnostics) {}

    static Compiled compile(Path root, Map<String,String> sources) throws Exception {
        Path src = Files.createDirectories(root.resolve("src"));
        Path out = Files.createDirectories(root.resolve("classes"));
        List<Path> paths = new ArrayList<>();
        for (var entry : new TreeMap<>(sources).entrySet()) {
            Path path = src.resolve(entry.getKey().replace('.', '/') + ".java");
            Files.createDirectories(path.getParent());
            Files.writeString(path, entry.getValue());
            paths.add(path);
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "JDK compiler required");
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, null)) {
            var units = manager.getJavaFileObjectsFromPaths(paths);
            boolean ok = Boolean.TRUE.equals(compiler.getTask(null, manager, diagnostics,
                List.of("--release", "25", "-proc:none", "-classpath", out.toString(), "-d", out.toString()),
                null, units).call());
            return new Compiled(ok, out, diagnostics.getDiagnostics().toString());
        }
    }

    static JavaClasses importComplete(Path root, Map<String,String> sources) throws Exception {
        var result = compile(root, sources);
        assertTrue(result.success(), () -> "INVALID mutant compilation: " + result.diagnostics());
        // Require exact declared class roster. No candidate class loading or execution.
        JavaClasses classes = new ClassFileImporter().importPath(result.classes());
        Set<String> imported = classes.stream().map(c -> c.getName()).collect(Collectors.toSet());
        assertEquals(sources.keySet(), imported, "incomplete or unexpected bytecode roster");
        return classes;
    }

    static Map<String,String> base() {
        Map<String,String> files = new LinkedHashMap<>();
        files.put("fixture.api.ControllerRole", """
            package fixture.api;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.CLASS) @Target(ElementType.TYPE)
            public @interface ControllerRole {}
            """);
        files.put("fixture.contract.FullWiring", """
            package fixture.contract;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.CLASS) @Target(ElementType.TYPE)
            public @interface FullWiring {}
            """);
        files.put("fixture.contract.Mediator", """
            package fixture.contract;
            public interface Mediator { boolean cancel(); }
            """);
        files.put("fixture.api.PolicyController", controller(
            "private final fixture.contract.Mediator mediator;",
            "public PolicyController(fixture.contract.Mediator m) { mediator=m; }",
            "return mediator.cancel();"));
        files.put("fixture.domain.Policy", """
            package fixture.domain;
            public class Policy { public boolean canCancel() { return true; } }
            """);
        files.put("fixture.persistence.Repository", """
            package fixture.persistence;
            public class Repository { public boolean cancel() { return true; } }
            """);
        files.put("fixture.application.CancelHandler", """
            package fixture.application;
            public class CancelHandler { public boolean handle() { return true; } }
            """);
        files.put("fixture.integration.PolicyIT", """
            package fixture.integration;
            @fixture.contract.FullWiring public class PolicyIT {
              boolean call(fixture.contract.Mediator mediator) { return mediator.cancel(); }
            }
            """);
        files.put("fixture.unit.HandlerTest", """
            package fixture.unit;
            public class HandlerTest { boolean call() { return new fixture.application.CancelHandler().handle(); } }
            """);
        return files;
    }

    static String controller(String fields, String ctor, String body) {
        return "package fixture.api; @ControllerRole public class PolicyController { "
            + fields + " " + ctor + " public boolean cancel() { " + body + " } }";
    }
}
