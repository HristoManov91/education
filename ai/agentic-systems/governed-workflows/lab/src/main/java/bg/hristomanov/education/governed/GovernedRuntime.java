package bg.hristomanov.education.governed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import static bg.hristomanov.education.governed.WorkflowSpec.*;

/** Read-only teaching workflow. Identity, current grants, approved release and source ports are trusted host inputs. */
public final class GovernedRuntime {
    public record Request(String tenant, String subject, String customer) {
        public Request { identifier(tenant); identifier(subject); identifier(customer); }
    }

    /** Read evidence from authoritative typed sources, not from generated model content. */
    public record Evidence(String tenant, String customer, Source source, long value, String sourceRevision,
                           String reference, Instant observedAt) {
        public Evidence {
            identifier(tenant); identifier(customer); identifier(sourceRevision); identifier(reference);
            Objects.requireNonNull(source); Objects.requireNonNull(observedAt);
            if (value < 0) throw new IllegalArgumentException("Negative evidence");
        }
    }

    public record ApprovedSkill(Skill metadata, String body) {
        public ApprovedSkill {
            Objects.requireNonNull(metadata); Objects.requireNonNull(body);
            if (!metadata.digest().equals(sha256(body))) throw new SecurityException("Skill bytes changed");
        }
    }

    /** In production this record is loaded from authenticated immutable release evidence, not the graph or request. */
    public record Release(String tenant, String workflow, long revision, String graphDigest, String compilerVersion,
                          String sourceDigest, String reviewer, Set<Skill> skills) {
        public Release {
            identifier(tenant); identifier(workflow); identifier(reviewer);
            hash(graphDigest); hash(sourceDigest);
            skills = Set.copyOf(skills);
        }
    }

    @FunctionalInterface public interface Grants { boolean allows(Request request, String capability); }
    @FunctionalInterface public interface Sources { Evidence read(Request request, Source source); }
    @FunctionalInterface public interface Assessor { Verdict assess(List<Evidence> evidence, List<ApprovedSkill> skills); }
    @FunctionalInterface public interface Program { void run(RunSession session); }
    public enum Verdict { REVIEW, NO_ACTION, ESCALATE }
    public record Report(List<Evidence> evidence, List<String> trace, long unpaidCents, long contractAtRiskCents,
                         Verdict recommendation) {
        public Report { evidence = List.copyOf(evidence); trace = List.copyOf(trace); }
    }

    private final WorkflowCompiler compiler = new WorkflowCompiler();

    public Report execute(Graph current, WorkflowCompiler.Artifact artifact, Release approved, Request request,
                          Grants grants, Sources sources, List<ApprovedSkill> currentSkills, Instant notBefore,
                          Instant now, Assessor assessor) {
        Objects.requireNonNull(notBefore); Objects.requireNonNull(now);
        if (now.isBefore(notBefore)) throw new IllegalArgumentException("Invalid evidence interval");
        if (!current.tenant().equals(request.tenant()) || !current.tenant().equals(approved.tenant())
                || !current.id().equals(approved.workflow()) || current.revision() != approved.revision()
                || !artifact.equals(compiler.generate(current))
                || !artifact.graphDigest().equals(approved.graphDigest())
                || !artifact.compilerVersion().equals(approved.compilerVersion())
                || !artifact.sourceDigest().equals(approved.sourceDigest()))
            throw new SecurityException("Stale or unapproved release");
        List<Step> steps = order(current);
        Map<Skill, ApprovedSkill> skills = new LinkedHashMap<>();
        for (ApprovedSkill skill : currentSkills) {
            if (skills.putIfAbsent(skill.metadata(), skill) != null)
                throw new SecurityException("Duplicate current skill");
        }
        for (Step step : steps) {
            if (!approved.skills().contains(step.skill()) || !skills.containsKey(step.skill()))
                throw new SecurityException("Unapproved or unavailable skill");
            requireGrant(grants, request, step.source());
        }
        // Preflight performs zero source calls. Runtime checks repeat at each boundary.
        RunSession session = new RunSession(steps, request, grants, sources, notBefore, now);
        Program program = compiler.compile(current, artifact);
        program.run(session);
        List<Evidence> evidence = session.finish();
        // Recheck egress: a revoked permission must prevent report/model disclosure.
        for (Step step : steps) requireGrant(grants, request, step.source());
        List<ApprovedSkill> orderedSkills = steps.stream().map(s -> skills.get(s.skill())).toList();
        Verdict verdict = Objects.requireNonNull(assessor.assess(evidence, orderedSkills));
        for (Step step : steps) requireGrant(grants, request, step.source());
        long unpaid = evidence.stream().filter(e -> e.source() == Source.INVOICES).findFirst().orElseThrow().value();
        long contract = evidence.stream().filter(e -> e.source() == Source.CONTRACTS).findFirst().orElseThrow().value();
        // These are two potentially overlapping measures; do not add them as total financial exposure.
        return new Report(evidence, session.trace, unpaid, contract, verdict);
    }

    private static void requireGrant(Grants grants, Request request, Source source) {
        if (!grants.allows(request, source.capability())) throw new SecurityException("Capability denied: " + source.capability());
    }

    public static final class RunSession {
        private final List<Step> ordered;
        private final Request request;
        private final Grants grants;
        private final Sources sources;
        private final Instant notBefore, now;
        private final List<Evidence> evidence = new ArrayList<>();
        private final List<String> trace = new ArrayList<>();

        private RunSession(List<Step> ordered, Request request, Grants grants, Sources sources,
                           Instant notBefore, Instant now) {
            this.ordered = ordered; this.request = request; this.grants = grants; this.sources = sources;
            this.notBefore = notBefore; this.now = now;
        }

        public void step(String id) {
            if (trace.size() >= ordered.size() || !ordered.get(trace.size()).id().equals(id))
                throw new SecurityException("Unexpected execution order");
            Step step = ordered.get(trace.size());
            requireGrant(grants, request, step.source());
            Evidence value = Objects.requireNonNull(sources.read(request, step.source()));
            if (!request.tenant().equals(value.tenant()) || !request.customer().equals(value.customer())
                    || value.source() != step.source() || value.observedAt().isBefore(notBefore)
                    || value.observedAt().isAfter(now))
                throw new SecurityException("Evidence scope, type or freshness mismatch");
            evidence.add(value);
            trace.add(id);
        }

        private List<Evidence> finish() {
            if (trace.size() != ordered.size()) throw new IllegalStateException("Incomplete evidence");
            return List.copyOf(evidence);
        }
    }
}
