package bg.hristomanov.education.governed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import static bg.hristomanov.education.governed.WorkflowSpec.*;
import static bg.hristomanov.education.governed.GovernedRuntime.*;

final class ExposureFixture {
    static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    static final Instant EARLIEST = NOW.minusSeconds(3600);
    static final Request REQUEST = new Request("tenant-a", "analyst", "customer-1");

    static ApprovedSkill skill(Source source) {
        String body = "Interpret " + source.name() + " as a separate exposure dimension.";
        return new ApprovedSkill(new Skill(source.name().toLowerCase(java.util.Locale.ROOT) + "-interpretation",
                "v1", source.owner(), sha256(body)), body);
    }

    static Graph graph(boolean security) {
        List<Step> steps = new ArrayList<>(List.of(
                new Step("services", Source.SERVICES, List.of("incidents"), skill(Source.SERVICES).metadata()),
                new Step("invoices", Source.INVOICES, List.of("contracts"), skill(Source.INVOICES).metadata()),
                new Step("incidents", Source.INCIDENTS, List.of(), skill(Source.INCIDENTS).metadata()),
                new Step("contracts", Source.CONTRACTS, List.of(), skill(Source.CONTRACTS).metadata())));
        if (security) steps.add(new Step("security", Source.SECURITY, List.of("services"), skill(Source.SECURITY).metadata()));
        return new Graph("tenant-a", "exposure", security ? 2 : 1, "revenue-ops", steps);
    }

    static List<ApprovedSkill> skills(Graph graph) {
        return graph.steps().stream().map(s -> skill(s.source())).toList();
    }

    static Release approved(Graph graph, WorkflowCompiler.Artifact artifact) {
        return new Release(graph.tenant(), graph.id(), graph.revision(), artifact.graphDigest(),
                artifact.compilerVersion(), artifact.sourceDigest(), "reviewer",
                graph.steps().stream().map(Step::skill).collect(Collectors.toSet()));
    }

    static Set<String> capabilities(Graph graph) {
        return graph.steps().stream().map(s -> s.source().capability()).collect(Collectors.toSet());
    }

    static long value(Source source) {
        return switch (source) {
            case CONTRACTS -> 900_000L;
            case INVOICES -> 125_000L;
            case INCIDENTS -> 2L;
            case SERVICES -> 3L;
            case SECURITY -> 1L;
        };
    }

    static Evidence evidence(Request request, Source source) {
        return new Evidence(request.tenant(), request.customer(), source, value(source), "source-v1",
                "ref-" + source.name(), NOW.minusSeconds(30));
    }
}
