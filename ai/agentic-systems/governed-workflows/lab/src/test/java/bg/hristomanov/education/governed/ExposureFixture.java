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
        String name = source.name().toLowerCase(java.util.Locale.ROOT) + "-interpretation";
        String body;
        try (java.io.InputStream input = ExposureFixture.class.getResourceAsStream(
                "/approved-skills/" + name + "/v1.md")) {
            body = new String(java.util.Objects.requireNonNull(input).readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
        return new ApprovedSkill(new Skill(name,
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

    static Release reviewedV1() {
        java.util.Properties p = new java.util.Properties();
        try (java.io.InputStream input = ExposureFixture.class.getResourceAsStream("/reviewed-release-v1.properties")) {
            p.load(java.util.Objects.requireNonNull(input));
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
        Set<Skill> expected = p.stringPropertyNames().stream().filter(k -> k.startsWith("skill."))
                .map(k -> {
                    String[] fields = p.getProperty(k).split("\\|");
                    return new Skill(k.substring(6), fields[0], fields[1], fields[2]);
                }).collect(Collectors.toUnmodifiableSet());
        return new Release(p.getProperty("tenant"), p.getProperty("workflow"),
                Long.parseLong(p.getProperty("revision")), p.getProperty("graphDigest"),
                p.getProperty("compilerVersion"), p.getProperty("sourceDigest"), p.getProperty("reviewer"), expected);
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
