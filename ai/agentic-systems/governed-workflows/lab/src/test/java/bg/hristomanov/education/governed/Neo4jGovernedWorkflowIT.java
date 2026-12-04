package bg.hristomanov.education.governed;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.Transaction;
import org.neo4j.driver.exceptions.ClientException;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.ChoiceAnswer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import static bg.hristomanov.education.governed.ExposureFixture.*;
import static bg.hristomanov.education.governed.GovernedRuntime.*;
import static bg.hristomanov.education.governed.WorkflowSpec.*;
import static bg.hristomanov.education.governed.TrajectoryKnowledge.*;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class Neo4jGovernedWorkflowIT {
    private static final String PASSWORD = "education-fixture-password";
    @Container
    static final GenericContainer<?> NEO4J = new GenericContainer<>(DockerImageName.parse("neo4j:5.26.34"))
            .withExposedPorts(7687)
            .withEnv("NEO4J_AUTH", "neo4j/" + PASSWORD)
            .withEnv("NEO4J_server_memory_heap_initial__size", "256m")
            .withEnv("NEO4J_server_memory_heap_max__size", "512m")
            .withEnv("NEO4J_server_memory_pagecache_size", "128m")
            .waitingFor(Wait.forLogMessage(".*Started\\..*\\n", 1))
            .withStartupTimeout(Duration.ofMinutes(3));

    private static Driver driver;
    private static Neo4jExposureStore store;
    private final WorkflowCompiler compiler = new WorkflowCompiler();

    @BeforeAll static void connect() {
        driver = GraphDatabase.driver("bolt://" + NEO4J.getHost() + ":" + NEO4J.getMappedPort(7687),
                AuthTokens.basic("neo4j", PASSWORD), Config.builder()
                        .withMaxTransactionRetryTime(5, TimeUnit.SECONDS).build());
        driver.verifyConnectivity();
        store = new Neo4jExposureStore(driver);
        // Fixed fixture DDL, never an externally supplied label or query.
        for (String label : List.of("AGWWorkflow", "AGWStep", "AGWSource", "AGWSkill",
                "AGWCustomer", "AGWFact", "AGWRun", "AGWInvocation", "AGWEvaluation")) {
            write("CREATE CONSTRAINT IF NOT EXISTS FOR (n:" + label + ") REQUIRE n.key IS UNIQUE", Map.of());
        }
    }

    @AfterAll static void close() {
        if (driver != null) driver.close();
    }

    @BeforeEach void clearDisposableDatabase() {
        write("MATCH (n) DETACH DELETE n", Map.of());
    }

    private static void write(String query, Map<String, Object> parameters) {
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"))) {
            session.executeWrite(tx -> { tx.run(query, parameters).consume(); return null; });
        }
    }

    private static List<Record> read(String query, Map<String, Object> parameters) {
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"))) {
            return session.executeRead(tx -> tx.run(query, parameters).list());
        }
    }

    private static void seedGraph(Graph graph) {
        String graphKey = Neo4jExposureStore.key(graph.tenant(), graph.id(), graph.revision());
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"))) {
            session.executeWrite(tx -> {
                tx.run("""
                        CREATE (:AGWWorkflow {key:$key, tenant:$tenant, id:$id,
                                               revision:$revision, owner:$owner})
                        """, Map.of("key", graphKey, "tenant", graph.tenant(), "id", graph.id(),
                        "revision", graph.revision(), "owner", graph.owner())).consume();
                for (Step step : graph.steps()) {
                    Source source = step.source();
                    Skill skill = step.skill();
                    Map<String, Object> parameters = new HashMap<>(Map.of(
                            "graphKey", graphKey, "stepKey", graphKey + "|" + step.id(), "id", step.id(),
                            "kind", source.name(), "system", source.system(), "capability", source.capability(),
                            "sourceOwner", source.owner(), "skillName", skill.name(), "version", skill.version(),
                            "skillOwner", skill.owner()));
                    parameters.put("digest", skill.digest());
                    parameters.put("skillKey", skill.name() + "|" + skill.version() + "|" + skill.owner() + "|" + skill.digest());
                    tx.run("""
                            MATCH (w:AGWWorkflow {key:$graphKey})
                            CREATE (w)-[:INCLUDES]->(s:AGWStep {key:$stepKey, graphKey:$graphKey, id:$id})
                            MERGE (src:AGWSource {key:$kind, kind:$kind, system:$system,
                                                  capability:$capability, owner:$sourceOwner})
                            MERGE (sk:AGWSkill {key:$skillKey, name:$skillName, version:$version,
                                               owner:$skillOwner, digest:$digest})
                            CREATE (s)-[:USES]->(src), (s)-[:INTERPRETED_BY]->(sk)
                            """, parameters).consume();
                }
                for (Step step : graph.steps()) {
                    for (String dependency : step.dependencies()) {
                        tx.run("""
                                MATCH (s:AGWStep {key:$source}), (d:AGWStep {key:$dependency})
                                CREATE (s)-[:DEPENDS_ON]->(d)
                                """, Map.of("source", graphKey + "|" + step.id(),
                                "dependency", graphKey + "|" + dependency)).consume();
                    }
                }
                return null;
            });
        }
    }

    private static void seedEvidence(Request request, Source source, long amount, String ref) {
        String customerKey = request.tenant() + "|" + request.customer();
        write("""
                MERGE (c:AGWCustomer {key:$customerKey, tenant:$tenant, id:$customer})
                CREATE (c)-[:HAS_EVIDENCE]->(:AGWFact {key:$factKey, tenant:$tenant, customer:$customer,
                        kind:$kind, value:$value, sourceRevision:'source-v1', reference:$reference, observedAt:$observedAt})
                """, Map.of("customerKey", customerKey, "tenant", request.tenant(), "customer", request.customer(),
                "factKey", customerKey + "|" + ref, "kind", source.name(), "value", amount,
                "reference", ref, "observedAt", NOW.minusSeconds(30).toString()));
    }

    private static void seedAllEvidence(Request request) {
        for (Source source : Source.values()) seedEvidence(request, source, value(source), "ref-" + source.name());
    }

    private Report execute(Graph current, WorkflowCompiler.Artifact artifact, Release approval, Grants grants,
                           Sources sources, Assessor assessor) {
        return new GovernedRuntime().execute(current, artifact, approval, REQUEST, grants,
                sources, skills(current), EARLIEST, NOW, assessor);
    }

    @Test void databaseGraphCompilesAndExecutesActualFourSourceWorkflow() {
        Graph initial = graph(false);
        seedGraph(initial);
        seedAllEvidence(REQUEST);
        Graph loaded = store.graph(initial.tenant(), initial.id(), initial.revision());
        assertEquals(canonical(initial), canonical(loaded));
        WorkflowCompiler.Artifact artifact = compiler.generate(loaded);
        AtomicInteger calls = new AtomicInteger();
        Report report = execute(loaded, artifact, approved(loaded, artifact),
                (r, c) -> capabilities(loaded).contains(c), store::evidence,
                new DecisionAssessment(prompt -> {
                    calls.incrementAndGet();
                    return DecisionResponse.builder(prompt).answer("recommendation",
                            ChoiceAnswer.builder().value("REVIEW").build()).build();
                }));
        assertEquals(1, calls.get());
        assertEquals(List.of("contracts", "incidents", "invoices", "services"), report.trace());
        assertEquals(125_000, report.unpaidCents());
        assertEquals(900_000, report.contractAtRiskCents());
        assertEquals(List.of("ref-CONTRACTS", "ref-INCIDENTS", "ref-INVOICES", "ref-SERVICES"),
                report.evidence().stream().map(Evidence::reference).toList());
        assertEquals(Verdict.REVIEW, report.recommendation());
    }

    @Test void actualFifthGraphDimensionNeedsNewReleaseAndGrantBeforeReading() {
        Graph initial = graph(false), expanded = graph(true);
        seedGraph(initial);
        seedGraph(expanded);
        seedAllEvidence(REQUEST);
        Graph old = store.graph(initial.tenant(), initial.id(), 1);
        Graph current = store.graph(expanded.tenant(), expanded.id(), 2);
        WorkflowCompiler.Artifact oldArtifact = compiler.generate(old), next = compiler.generate(current);
        AtomicInteger reads = new AtomicInteger();
        Sources sources = (r, s) -> { reads.incrementAndGet(); return store.evidence(r, s); };
        Assessor noModel = (e, k) -> { throw new AssertionError("Unexpected assessment"); };
        assertThrows(SecurityException.class, () -> execute(current, oldArtifact, approved(old, oldArtifact),
                (r, c) -> true, sources, noModel));
        assertThrows(SecurityException.class, () -> execute(current, next, approved(current, next),
                (r, c) -> !c.equals("security:read"), sources, noModel));
        assertEquals(0, reads.get());
        Report report = execute(current, next, approved(current, next),
                (r, c) -> capabilities(current).contains(c), sources, (e, k) -> Verdict.ESCALATE);
        assertEquals(5, reads.get());
        assertEquals("security", report.trace().getLast());
        assertEquals(1L, report.evidence().getLast().value());
    }

    @Test void actualDependencyTraversalShowsSecurityDependsOnServicesAndIncidents() {
        seedGraph(graph(true));
        List<Record> rows = read("""
                MATCH p=(s:AGWStep {key:$key})-[:DEPENDS_ON*1..4]->(d:AGWStep)
                RETURN DISTINCT d.id AS id ORDER BY id
                """, Map.of("key", "tenant-a|exposure|2|security"));
        assertEquals(List.of("incidents", "services"), rows.stream().map(r -> r.get("id").asString()).toList());
        assertThrows(IllegalStateException.class, () -> store.graph("tenant-b", "exposure", 2));
    }

    @Test void graphReaderRejectsCrossRevisionDependenciesAndWrongSourceMetadata() {
        seedGraph(graph(false));
        seedGraph(graph(true));
        write("""
                MATCH (s:AGWStep {key:$step}), (d:AGWStep {key:$other})
                CREATE (s)-[:DEPENDS_ON]->(d)
                """, Map.of("step", "tenant-a|exposure|2|security", "other", "tenant-a|exposure|1|contracts"));
        assertThrows(IllegalStateException.class, () -> store.graph("tenant-a", "exposure", 2));
        write("MATCH (s:AGWSource {key:'CONTRACTS'}) SET s.capability='unapproved:read'", Map.of());
        assertThrows(IllegalStateException.class, () -> store.graph("tenant-a", "exposure", 1));
    }

    @Test void evidenceQueryScopesTenantAndRejectsMissingOrAmbiguousRows() {
        Request other = new Request("tenant-b", "analyst", "customer-1");
        seedEvidence(REQUEST, Source.INVOICES, 125_000, "a-invoice");
        seedEvidence(other, Source.INVOICES, 999_999, "b-invoice");
        assertEquals(125_000, store.evidence(REQUEST, Source.INVOICES).value());
        assertEquals(999_999, store.evidence(other, Source.INVOICES).value());
        assertThrows(IllegalStateException.class, () -> store.evidence(REQUEST, Source.SECURITY));
        seedEvidence(REQUEST, Source.INVOICES, 1, "duplicate-invoice");
        assertThrows(IllegalStateException.class, () -> store.evidence(REQUEST, Source.INVOICES));
        String notAnId = "customer-1' OR true";
        assertTrue(read("MATCH (c:AGWCustomer {id:$id}) RETURN c", Map.of("id", notAnId)).isEmpty());
    }

    @Test void uniqueConstraintAndExplicitRollbackPreserveGraphIntegrity() {
        seedGraph(graph(false));
        assertThrows(ClientException.class, () -> write(
                "CREATE (:AGWWorkflow {key:$key})", Map.of("key", "tenant-a|exposure|1")));
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"));
             Transaction tx = session.beginTransaction()) {
            tx.run("CREATE (:AGWWorkflow {key:'rollback-marker'})").consume();
            tx.rollback();
        }
        assertTrue(read("MATCH (w:AGWWorkflow {key:'rollback-marker'}) RETURN w", Map.of()).isEmpty());
        assertEquals(4, store.graph("tenant-a", "exposure", 1).steps().size());
    }

    private static void seedTrial(Context context, String id, List<String> operations, Outcome outcome) {
        String key = context.tenant() + "|" + id;
        write("""
                CREATE (:AGWRun {key:$key, id:$id, tenant:$tenant, task:$task, apiVersion:$api,
                                 policyVersion:$policy, caseId:$caseId, tokens:$tokens})
                """, Map.of("key", key, "id", id, "tenant", context.tenant(), "task", context.task(),
                "api", context.apiVersion(), "policy", context.policyVersion(), "caseId", "case-" + id,
                "tokens", operations.size() * 20L));
        // Insert in reverse order to demonstrate that explicit position, not insertion order, is authoritative.
        for (int position = operations.size() - 1; position >= 0; position--) {
            write("""
                    MATCH (r:AGWRun {key:$key})
                    CREATE (r)-[:HAS_STEP]->(:AGWInvocation {key:$callKey, runKey:$key,
                            position:$position, operation:$operation})
                    """, Map.of("key", key, "callKey", key + "|" + position,
                    "position", position, "operation", operations.get(position)));
        }
        if (outcome != Outcome.UNKNOWN) write("""
                MATCH (r:AGWRun {key:$key})
                CREATE (r)-[:EVALUATED_BY]->(:AGWEvaluation {key:$evalKey, runKey:$key,
                        outcome:$outcome, reference:$reference})
                """, Map.of("key", key, "evalKey", key + "|evaluation", "outcome", outcome.name(),
                "reference", "eval-" + id));
    }

    @Test void storedTrajectoriesRetainOrderFailuresAndEvaluationProvenance() {
        Context context = new Context("tenant-a", "exposure", "v2", "p2");
        List<String> shortPath = List.of("filter", "search");
        List<String> longPath = List.of("search", "retry", "filter", "search");
        seedTrial(context, "d1", shortPath, Outcome.VERIFIED_SUCCESS);
        seedTrial(context, "d2", shortPath, Outcome.VERIFIED_SUCCESS);
        seedTrial(context, "d3", longPath, Outcome.VERIFIED_SUCCESS);
        seedTrial(context, "d4", longPath, Outcome.VERIFIED_FAILURE);
        seedTrial(context, "d5", longPath, Outcome.UNKNOWN);
        seedTrial(new Context("tenant-b", "exposure", "v2", "p2"), "foreign", shortPath, Outcome.VERIFIED_SUCCESS);
        seedTrial(new Context("tenant-a", "exposure", "v1", "p2"), "old", shortPath, Outcome.VERIFIED_SUCCESS);
        List<Trial> trials = store.trials(context);
        assertEquals(5, trials.size());
        assertEquals(shortPath, trials.getFirst().operations());
        assertEquals("eval-d1", trials.getFirst().evidenceRef());
        assertEquals(Outcome.VERIFIED_FAILURE, trials.get(3).outcome());
        assertEquals(Outcome.UNKNOWN, trials.getLast().outcome());
        assertEquals(List.of("d1", "d2"), discover(context, trials, 2).orElseThrow().discoveryRuns());
    }

    @Test void foreignEvaluationCannotBeUsedAsProofOfSuccessfulRun() {
        Context context = new Context("tenant-a", "exposure", "v2", "p2");
        seedTrial(context, "d1", List.of("filter", "search"), Outcome.UNKNOWN);
        seedTrial(new Context("tenant-b", "exposure", "v2", "p2"), "other",
                List.of("filter", "search"), Outcome.VERIFIED_SUCCESS);
        write("""
                MATCH (r:AGWRun {key:$run}), (e:AGWEvaluation {key:$eval})
                CREATE (r)-[:EVALUATED_BY]->(e)
                """, Map.of("run", "tenant-a|d1", "eval", "tenant-b|other|evaluation"));
        assertThrows(IllegalStateException.class, () -> store.trials(context));
    }
}
