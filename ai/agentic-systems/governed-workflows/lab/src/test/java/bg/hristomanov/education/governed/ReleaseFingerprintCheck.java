package bg.hristomanov.education.governed;

import java.util.stream.Collectors;
import static bg.hristomanov.education.governed.WorkflowSpec.*;
import static bg.hristomanov.education.governed.GovernedRuntime.*;
import static bg.hristomanov.education.governed.ExposureFixture.*;
import static org.junit.jupiter.api.Assertions.*;

final class ReleaseFingerprintCheck {
    private ReleaseFingerprintCheck() {}

    static void assertReviewed(Graph graph, WorkflowCompiler.Artifact artifact) {
        Release release = reviewedV1();
        assertEquals(release.tenant(), graph.tenant());
        assertEquals(release.workflow(), graph.id());
        assertEquals(release.revision(), graph.revision());
        assertEquals(release.graphDigest(), artifact.graphDigest());
        assertEquals(release.sourceDigest(), artifact.sourceDigest());
        assertEquals(release.compilerVersion(), artifact.compilerVersion());
        assertEquals(release.skills(), graph.steps().stream().map(Step::skill).collect(Collectors.toSet()));
    }
}
