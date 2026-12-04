package bg.hristomanov.education.governed;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/** Declarative metadata is data, never a Java expression or a Cypher query. */
public final class WorkflowSpec {
    private WorkflowSpec() {}

    public enum Source {
        CONTRACTS("crm:read", "crm", "legal"),
        INVOICES("finance:read", "erp", "finance"),
        INCIDENTS("incident:read", "incident-management", "operations"),
        SERVICES("service:read", "service-catalog", "platform"),
        SECURITY("security:read", "security-catalog", "security");
        private final String capability;
        private final String system;
        private final String owner;
        Source(String capability, String system, String owner) {
            this.capability = capability; this.system = system; this.owner = owner;
        }
        public String capability() { return capability; }
        public String system() { return system; }
        public String owner() { return owner; }
    }

    public record Skill(String name, String version, String owner, String digest) {
        public Skill {
            identifier(name); identifier(version); identifier(owner); hash(digest);
        }
    }

    public record Step(String id, Source source, List<String> dependencies, Skill skill) {
        public Step {
            identifier(id);
            Objects.requireNonNull(source);
            Objects.requireNonNull(skill);
            dependencies = List.copyOf(dependencies);
            dependencies.forEach(WorkflowSpec::identifier);
            if (new HashSet<>(dependencies).size() != dependencies.size())
                throw new IllegalArgumentException("Duplicate dependency");
            dependencies = dependencies.stream().sorted().toList();
            if (!skill.owner().equals(source.owner()))
                throw new IllegalArgumentException("Skill must be owned by source team");
        }
    }

    public record Graph(String tenant, String id, long revision, String owner, List<Step> steps) {
        public Graph {
            identifier(tenant); identifier(id); identifier(owner);
            if (revision < 1) throw new IllegalArgumentException("Invalid graph revision");
            steps = List.copyOf(steps);
        }
    }

    /** Stable topological ordering; reject invalid or incomplete graph before code generation. */
    public static List<Step> order(Graph graph) {
        Map<String, Step> byId = new HashMap<>();
        Set<Source> sources = new HashSet<>();
        for (Step step : graph.steps()) {
            if (byId.putIfAbsent(step.id(), step) != null || !sources.add(step.source()))
                throw new IllegalArgumentException("Duplicate step/source");
        }
        if (!sources.containsAll(Set.of(Source.CONTRACTS, Source.INVOICES, Source.INCIDENTS, Source.SERVICES)))
            throw new IllegalArgumentException("Required exposure dimension missing");
        Map<String, Integer> pending = new HashMap<>();
        Map<String, List<String>> successors = new HashMap<>();
        PriorityQueue<String> ready = new PriorityQueue<>();
        for (Step step : byId.values()) {
            pending.put(step.id(), step.dependencies().size());
            if (step.dependencies().isEmpty()) ready.add(step.id());
            for (String dependency : step.dependencies()) {
                if (!byId.containsKey(dependency)) throw new IllegalArgumentException("Unknown dependency");
                successors.computeIfAbsent(dependency, ignored -> new ArrayList<>()).add(step.id());
            }
        }
        List<Step> ordered = new ArrayList<>();
        while (!ready.isEmpty()) {
            String id = ready.remove();
            ordered.add(byId.get(id));
            for (String successor : successors.getOrDefault(id, List.of())) {
                if (pending.merge(successor, -1, Integer::sum) == 0) ready.add(successor);
            }
        }
        if (ordered.size() != byId.size()) throw new IllegalArgumentException("Cyclic workflow");
        return List.copyOf(ordered);
    }

    /** Canonical serialization of validated fields, independent of input node/edge ordering. */
    public static String canonical(Graph graph) {
        StringBuilder text = new StringBuilder("AGW/1\n")
                .append(graph.tenant()).append('|').append(graph.id()).append('|')
                .append(graph.revision()).append('|').append(graph.owner()).append('\n');
        for (Step step : order(graph).stream().sorted(Comparator.comparing(Step::id)).toList()) {
            Skill skill = step.skill();
            text.append(step.id()).append('|').append(step.source().name()).append('|')
                    .append(step.source().system()).append('|').append(step.source().capability()).append('|')
                    .append(String.join(",", step.dependencies())).append('|')
                    .append(skill.name()).append('|').append(skill.version()).append('|')
                    .append(skill.owner()).append('|').append(skill.digest()).append('\n');
        }
        return text.toString();
    }

    public static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static void identifier(String value) {
        if (value == null || !value.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,79}"))
            throw new IllegalArgumentException("Invalid identifier");
    }

    static void hash(String digest) {
        if (digest == null || !digest.matches("[a-f0-9]{64}"))
            throw new IllegalArgumentException("Invalid SHA-256 digest");
    }
}
