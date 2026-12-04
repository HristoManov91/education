package bg.hristomanov.education.governed;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.ChoiceAnswer;
import org.springframework.ai.decision.answer.RefusalAnswer;
import org.springframework.ai.decision.input.FieldsInput;
import static bg.hristomanov.education.governed.WorkflowSpec.*;
import static bg.hristomanov.education.governed.GovernedRuntime.*;
import static bg.hristomanov.education.governed.ExposureFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class GovernedRuntimeTest {
    private final WorkflowCompiler compiler = new WorkflowCompiler();
    private final GovernedRuntime runtime = new GovernedRuntime();

    private Report run(Graph graph, Grants grants, Sources sources, Assessor assessor) {
        WorkflowCompiler.Artifact artifact = compiler.generate(graph);
        return runtime.execute(graph, artifact, approved(graph, artifact), REQUEST, grants,
                sources, skills(graph), EARLIEST, NOW, assessor);
    }

    @Test void actualGeneratedJavaGathersFourSourcesThenCallsTypedDecisionModelOnce() {
        Graph graph = graph(false);
        List<Source> read = new ArrayList<>();
        AtomicInteger modelCalls = new AtomicInteger();
        DecisionModel model = prompt -> {
            modelCalls.incrementAndGet();
            assertEquals(List.of(Source.CONTRACTS, Source.INCIDENTS, Source.INVOICES, Source.SERVICES), read);
            FieldsInput input = assertInstanceOf(FieldsInput.class, prompt.getInstructions());
            assertEquals(Set.of("evidence", "interpretation"), input.getFields().keySet());
            assertEquals(4, ((List<?>)input.getFields().get("evidence")).size());
            return DecisionResponse.builder(prompt).answer("recommendation",
                    ChoiceAnswer.builder().value("REVIEW").build()).build();
        };
        Report report = run(graph, (r, c) -> capabilities(graph).contains(c),
                (r, s) -> { read.add(s); return evidence(r, s); }, new DecisionAssessment(model));
        assertEquals(1, modelCalls.get());
        assertEquals(125_000L, report.unpaidCents());
        assertEquals(900_000L, report.contractAtRiskCents());
        assertEquals(Verdict.REVIEW, report.recommendation());
        assertEquals(List.of("contracts", "incidents", "invoices", "services"), report.trace());
    }

    @Test void graphDriftRejectsOldReleaseBeforeAnySourceOrModelCall() {
        Graph old = graph(false), current = graph(true);
        WorkflowCompiler.Artifact artifact = compiler.generate(old);
        assertThrows(SecurityException.class, () -> runtime.execute(current, artifact, approved(old, artifact),
                REQUEST, (r, c) -> true, (r, s) -> { throw new AssertionError("Unexpected source"); },
                skills(current), EARLIEST, NOW, (e, k) -> { throw new AssertionError("Unexpected model"); }));
    }

    @Test void missingSecurityGrantBlocksEntirePreflightAndGrantedRevisionRunsFiveSources() {
        Graph graph = graph(true);
        AtomicInteger reads = new AtomicInteger(), calls = new AtomicInteger();
        Sources sources = (r, s) -> { reads.incrementAndGet(); return evidence(r, s); };
        Assessor model = (e, k) -> { calls.incrementAndGet(); return Verdict.REVIEW; };
        assertThrows(SecurityException.class, () -> run(graph, (r, c) -> !c.equals("security:read"), sources, model));
        assertEquals(0, reads.get());
        assertEquals(0, calls.get());
        Report report = run(graph, (r, c) -> capabilities(graph).contains(c), sources, model);
        assertEquals(5, reads.get());
        assertEquals(1, calls.get());
        assertEquals("security", report.trace().getLast());
    }

    @Test void runtimeRevocationBlocksNextSourceAndPreventsPartialReport() {
        Graph graph = graph(false);
        Set<String> grants = new HashSet<>(capabilities(graph));
        List<Source> reads = new ArrayList<>();
        assertThrows(SecurityException.class, () -> run(graph, (r, c) -> grants.contains(c), (r, s) -> {
            reads.add(s);
            grants.remove("incident:read");
            return evidence(r, s);
        }, (e, k) -> { throw new AssertionError("No partial report"); }));
        assertEquals(List.of(Source.CONTRACTS), reads);
    }

    @Test void revokedEarlierSourceGrantBlocksFinalModelDisclosure() {
        Graph graph = graph(false);
        Set<String> grants = new HashSet<>(capabilities(graph));
        assertThrows(SecurityException.class, () -> run(graph, (r, c) -> grants.contains(c), (r, s) -> {
            if (s == Source.SERVICES) grants.remove("crm:read");
            return evidence(r, s);
        }, (e, k) -> { throw new AssertionError("No disclosure after revocation"); }));
    }

    @Test void wrongTenantCustomerOrStaleEvidenceCannotReachDecisionModel() {
        Graph graph = graph(false);
        for (Evidence bad : List.of(
                new Evidence("tenant-b", REQUEST.customer(), Source.CONTRACTS, 1, "v1", "ref", NOW),
                new Evidence(REQUEST.tenant(), "customer-2", Source.CONTRACTS, 1, "v1", "ref", NOW),
                new Evidence(REQUEST.tenant(), REQUEST.customer(), Source.CONTRACTS, 1, "v1", "ref", EARLIEST.minusSeconds(1)),
                evidence(REQUEST, Source.INVOICES))) {
            assertThrows(SecurityException.class, () -> run(graph, (r, c) -> true, (r, s) -> bad,
                    (e, k) -> { throw new AssertionError("Untrusted evidence"); }));
        }
    }

    @Test void incompleteEvidenceStopsWithoutFabricatingZeroExposure() {
        Graph graph = graph(false);
        assertThrows(IllegalStateException.class, () -> run(graph, (r, c) -> true, (r, s) -> {
            if (s == Source.INVOICES) throw new IllegalStateException("ERP unavailable");
            return evidence(r, s);
        }, (e, k) -> { throw new AssertionError("No model on incomplete evidence"); }));
    }

    @Test void unapprovedSkillOrChangedBodyBlocksExecution() {
        Graph graph = graph(false);
        WorkflowCompiler.Artifact artifact = compiler.generate(graph);
        Release approved = approved(graph, artifact);
        List<ApprovedSkill> incomplete = skills(graph).subList(1, skills(graph).size());
        assertThrows(SecurityException.class, () -> runtime.execute(graph, artifact, approved, REQUEST,
                (r, c) -> true, (r, s) -> { throw new AssertionError("No source"); }, incomplete, EARLIEST,
                NOW, (e, k) -> Verdict.REVIEW));
        ApprovedSkill skill = skills(graph).getFirst();
        assertThrows(SecurityException.class, () -> new ApprovedSkill(skill.metadata(), "unreviewed instructions"));
    }

    @Test void typedRefusalOrUnavailableDecisionEscalatesWithoutChoosingNewTools() {
        List<Evidence> facts = List.of(evidence(REQUEST, Source.CONTRACTS));
        List<ApprovedSkill> skills = List.of(skill(Source.CONTRACTS));
        DecisionAssessment refused = new DecisionAssessment(prompt -> DecisionResponse.builder(prompt)
                .answer("recommendation", RefusalAnswer.builder().reason("fixture").build()).build());
        assertEquals(Verdict.ESCALATE, refused.assess(facts, skills));
        assertEquals(Verdict.ESCALATE, new DecisionAssessment(p -> { throw new IllegalStateException("offline"); })
                .assess(facts, skills));
    }

    @Test void permissionRevokedDuringAssessmentBlocksReturningReport() {
        Graph graph = graph(false);
        Set<String> grants = new HashSet<>(capabilities(graph));
        AtomicInteger calls = new AtomicInteger();
        assertThrows(SecurityException.class, () -> run(graph, (r, c) -> grants.contains(c),
                ExposureFixture::evidence, (e, k) -> {
                    calls.incrementAndGet();
                    grants.remove("crm:read");
                    return Verdict.REVIEW;
                }));
        // The assessment already ran; rechecking egress cannot retract that disclosure.
        assertEquals(1, calls.get());
    }
}
