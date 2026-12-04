package bg.hristomanov.education.governed;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static bg.hristomanov.education.governed.WorkflowSpec.*;
import static bg.hristomanov.education.governed.ExposureFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowCompilerTest {
    private final WorkflowCompiler compiler = new WorkflowCompiler();

    @Test void stableTopologyAndGeneratedSourceMatchReviewedGoldenArtifact() throws Exception {
        Graph graph = graph(false);
        assertEquals(List.of("contracts", "incidents", "invoices", "services"), order(graph).stream().map(Step::id).toList());
        WorkflowCompiler.Artifact artifact = compiler.generate(graph);
        try (InputStream input = getClass().getResourceAsStream("/reviewed-exposure-v1.java.txt")) {
            assertNotNull(input);
            assertEquals(new String(input.readAllBytes(), StandardCharsets.UTF_8), artifact.source());
        }
        List<Step> shuffled = new ArrayList<>(graph.steps());
        Collections.reverse(shuffled);
        assertEquals(artifact, compiler.generate(new Graph(graph.tenant(), graph.id(), graph.revision(), graph.owner(), shuffled)));
        ReleaseFingerprintCheck.assertReviewed(graph, artifact);
        assertNotNull(compiler.compile(graph, artifact));
    }

    @Test void cyclicAndUnknownDependenciesFailBeforeGeneration() {
        Graph original = graph(false);
        List<Step> cyclic = new ArrayList<>(original.steps());
        cyclic.set(3, new Step("contracts", Source.CONTRACTS, List.of("invoices"), skill(Source.CONTRACTS).metadata()));
        assertThrows(IllegalArgumentException.class, () -> compiler.generate(
                new Graph(original.tenant(), original.id(), 1, original.owner(), cyclic)));
        List<Step> unknown = new ArrayList<>(original.steps());
        unknown.set(3, new Step("contracts", Source.CONTRACTS, List.of("missing"), skill(Source.CONTRACTS).metadata()));
        assertThrows(IllegalArgumentException.class, () -> compiler.generate(
                new Graph(original.tenant(), original.id(), 1, original.owner(), unknown)));
    }

    @Test void missingDimensionDuplicateSourceAndInjectedIdentifierAreRejected() {
        Graph original = graph(false);
        assertThrows(IllegalArgumentException.class, () -> compiler.generate(
                new Graph(original.tenant(), original.id(), 1, original.owner(), original.steps().subList(0, 3))));
        List<Step> repeated = new ArrayList<>(original.steps());
        repeated.add(new Step("other-contracts", Source.CONTRACTS, List.of(), skill(Source.CONTRACTS).metadata()));
        assertThrows(IllegalArgumentException.class, () -> compiler.generate(
                new Graph(original.tenant(), original.id(), 1, original.owner(), repeated)));
        assertThrows(IllegalArgumentException.class, () ->
                new Step("bad\"; injected()", Source.CONTRACTS, List.of(), skill(Source.CONTRACTS).metadata()));
    }

    @Test void fifthDimensionChangesGraphAndSourceEvenWhenFourOriginalStepsRemain() {
        WorkflowCompiler.Artifact before = compiler.generate(graph(false));
        WorkflowCompiler.Artifact after = compiler.generate(graph(true));
        assertNotEquals(before.graphDigest(), after.graphDigest());
        assertNotEquals(before.sourceDigest(), after.sourceDigest());
        assertTrue(after.source().contains("session.step(\"security\");"));
        assertThrows(SecurityException.class, () -> compiler.compile(graph(true), before));
    }

    @Test void skillVersionAndGraphOwnerAreBoundEvenIfGeneratedStatementsUnchanged() {
        Graph original = graph(false);
        List<Step> modified = new ArrayList<>(original.steps());
        Step step = modified.getFirst();
        modified.set(0, new Step(step.id(), step.source(), step.dependencies(),
                new Skill(step.skill().name(), "v2", step.skill().owner(), step.skill().digest())));
        WorkflowCompiler.Artifact a = compiler.generate(original);
        WorkflowCompiler.Artifact b = compiler.generate(new Graph(original.tenant(), original.id(), 1, original.owner(), modified));
        assertEquals(a.source(), b.source());
        assertNotEquals(a.graphDigest(), b.graphDigest());
        assertNotEquals(a.graphDigest(), compiler.generate(new Graph(original.tenant(), original.id(), 1,
                "another-owner", original.steps())).graphDigest());
        assertThrows(IllegalArgumentException.class, () -> new Step("contracts", Source.CONTRACTS, List.of(),
                new Skill("wrong", "v1", "finance", sha256("body"))));
    }

    @Test void alteredSourceIsNotCompiledEvenWithRecomputedSourceDigest() {
        WorkflowCompiler.Artifact good = compiler.generate(graph(false));
        String changed = good.source().replace("session.step(\"invoices\");", "");
        WorkflowCompiler.Artifact tampered = new WorkflowCompiler.Artifact(good.compilerVersion(), good.graphDigest(),
                changed, sha256(changed));
        assertThrows(SecurityException.class, () -> compiler.compile(graph(false), tampered));
    }
}
