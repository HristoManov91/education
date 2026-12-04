package bg.hristomanov.education.governed;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.TransactionConfig;
import org.neo4j.driver.Value;
import org.neo4j.driver.types.Node;
import static bg.hristomanov.education.governed.WorkflowSpec.*;
import static bg.hristomanov.education.governed.GovernedRuntime.*;

/** Fixed parameterized queries. This adapter does not grant authorization; caller and source endpoint must do so. */
public final class Neo4jExposureStore {
    private final Driver driver;
    private static final TransactionConfig BOUNDED = TransactionConfig.builder().withTimeout(Duration.ofSeconds(5)).build();

    public Neo4jExposureStore(Driver driver) { this.driver = Objects.requireNonNull(driver); }

    static String key(String tenant, String id, long revision) {
        identifier(tenant); identifier(id);
        if (revision < 1) throw new IllegalArgumentException("Invalid revision");
        return tenant + "|" + id + "|" + revision;
    }

    // tag::graph-query[]
    private static final String WORKFLOW_QUERY = """
            MATCH (w:AGWWorkflow {key:$key, tenant:$tenant, id:$id, revision:$revision})-[:INCLUDES]->(s)
            RETURN w.owner AS owner, s AS step,
                [(s)-[:USES]->(src) | src] AS sources,
                [(s)-[:INTERPRETED_BY]->(sk) | sk] AS skills,
                [(s)-[:DEPENDS_ON]->(d) | d] AS dependencies
            ORDER BY s.id
            """;
    // end::graph-query[]

    public Graph graph(String tenant, String id, long revision) {
        String graphKey = key(tenant, id, revision);
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"))) {
            return session.executeRead(tx -> {
                List<Record> rows = tx.run(WORKFLOW_QUERY, Map.of("key", graphKey, "tenant", tenant,
                        "id", id, "revision", revision)).list();
                if (rows.isEmpty()) throw new IllegalStateException("Graph revision unavailable");
                Map<String, String> stepIds = new HashMap<>();
                for (Record row : rows) {
                    Node step = row.get("step").asNode();
                    require(step.hasLabel("AGWStep") && graphKey.equals(step.get("graphKey").asString()),
                            "Cross-graph step");
                    String stepId = step.get("id").asString();
                    require(stepIds.putIfAbsent(step.elementId(), stepId) == null, "Duplicate inclusion");
                }
                List<Step> steps = new ArrayList<>();
                for (Record row : rows) {
                    Node step = row.get("step").asNode();
                    Node source = single(row.get("sources"), "AGWSource");
                    Node skill = single(row.get("skills"), "AGWSkill");
                    Source kind = Source.valueOf(source.get("kind").asString());
                    require(kind.system().equals(source.get("system").asString())
                            && kind.capability().equals(source.get("capability").asString())
                            && kind.owner().equals(source.get("owner").asString()), "Unrecognized source contract");
                    List<String> deps = new ArrayList<>();
                    for (Node dependency : row.get("dependencies").asList(Value::asNode)) {
                        require(dependency.hasLabel("AGWStep") && stepIds.containsKey(dependency.elementId()),
                                "Cross-graph or dangling dependency");
                        deps.add(stepIds.get(dependency.elementId()));
                    }
                    steps.add(new Step(step.get("id").asString(), kind, deps,
                            new Skill(skill.get("name").asString(), skill.get("version").asString(),
                                    skill.get("owner").asString(), skill.get("digest").asString())));
                }
                Graph graph = new Graph(tenant, id, revision, rows.getFirst().get("owner").asString(), steps);
                order(graph);
                return graph;
            }, BOUNDED);
        }
    }

    public Evidence evidence(Request request, Source source) {
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"))) {
            return session.executeRead(tx -> {
                List<Record> rows = tx.run("""
                        MATCH (c:AGWCustomer {tenant:$tenant, id:$customer})-[:HAS_EVIDENCE]->
                              (f:AGWFact {tenant:$tenant, customer:$customer, kind:$kind})
                        RETURN f.value AS value, f.sourceRevision AS revision, f.reference AS reference,
                               f.observedAt AS observedAt
                        """, Map.of("tenant", request.tenant(), "customer", request.customer(),
                        "kind", source.name())).list();
                if (rows.size() != 1) throw new IllegalStateException("Missing or ambiguous source evidence");
                Record row = rows.getFirst();
                return new Evidence(request.tenant(), request.customer(), source, row.get("value").asLong(),
                        row.get("revision").asString(), row.get("reference").asString(),
                        Instant.parse(row.get("observedAt").asString()));
            }, BOUNDED);
        }
    }


    /** Actual graph of observed runs, ordered calls and independently labeled evaluations.
     * Missing labels count as UNKNOWN; the graph is not an approval store.
     */
    public List<TrajectoryKnowledge.Trial> trials(TrajectoryKnowledge.Context context) {
        try (Session session = driver.session(SessionConfig.forDatabase("neo4j"))) {
            return session.executeRead(tx -> {
                List<Record> rows = tx.run("""
                        MATCH (r:AGWRun {tenant:$tenant, task:$task, apiVersion:$api, policyVersion:$policy})
                        RETURN r AS run, [(r)-[:HAS_STEP]->(i) | i] AS calls,
                               [(r)-[:EVALUATED_BY]->(e) | e] AS evaluations
                        ORDER BY r.id
                        """, Map.of("tenant", context.tenant(), "task", context.task(),
                        "api", context.apiVersion(), "policy", context.policyVersion())).list();
                List<TrajectoryKnowledge.Trial> trials = new ArrayList<>();
                for (Record row : rows) {
                    Node run = row.get("run").asNode();
                    String id = run.get("id").asString();
                    String runKey = run.get("key").asString();
                    List<Node> calls = row.get("calls").asList(Value::asNode);
                    List<Node> ordered = calls.stream().sorted(java.util.Comparator.comparingLong(
                            n -> n.get("position").asLong())).toList();
                    List<String> operations = new ArrayList<>();
                    for (int position = 0; position < ordered.size(); position++) {
                        Node call = ordered.get(position);
                        require(call.hasLabel("AGWInvocation") && runKey.equals(call.get("runKey").asString())
                                && call.get("position").asLong() == position, "Invalid trajectory step");
                        operations.add(call.get("operation").asString());
                    }
                    List<Node> evals = row.get("evaluations").asList(Value::asNode);
                    require(evals.size() <= 1, "Ambiguous evaluation");
                    TrajectoryKnowledge.Outcome outcome = TrajectoryKnowledge.Outcome.UNKNOWN;
                    String reference = id;
                    if (!evals.isEmpty()) {
                        Node eval = evals.getFirst();
                        require(eval.hasLabel("AGWEvaluation") && runKey.equals(eval.get("runKey").asString()),
                                "Wrong evaluation provenance");
                        outcome = TrajectoryKnowledge.Outcome.valueOf(eval.get("outcome").asString());
                        reference = eval.get("reference").asString();
                    }
                    trials.add(new TrajectoryKnowledge.Trial(id, run.get("caseId").asString(), context,
                            operations, outcome, run.get("tokens").asLong(), reference));
                }
                return List.copyOf(trials);
            }, BOUNDED);
        }
    }

    private static Node single(Value value, String label) {
        List<Node> nodes = value.asList(Value::asNode);
        require(nodes.size() == 1 && nodes.getFirst().hasLabel(label), "Invalid " + label + " link");
        return nodes.getFirst();
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException(reason);
    }
}
