package edu.factory;

import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** Trusted caller of a fixed loopback OPA Data API. No model-supplied endpoint or input authority. */
public final class PolicyClient {
    public static final String REVISION="factory-v1";
    public enum Decision { ALLOW, DENY, UNAVAILABLE }
    public record Actor(String id,String role,Set<String> projects) {
        public Actor {projects=Set.copyOf(projects);Readiness.need(Readiness.id(id),"ACTOR");}
        boolean permitted(String project){return projects.contains(project);}
    }
    // These are host-computed facts; never expose a model-facing raw policy-input API.
    record Input(String action,String actor,String role,String project,boolean projectAuthorized,
                 String item,String specDigest,String configDigest,String policyRevision,String risk,
                 String creator,boolean ready,boolean independentReview,boolean runScoped,String tool,
                 boolean projectOptIn,boolean taskOptIn,boolean exactEvidence) {}
    static Input input(String action,Actor actor,String project,String item,String spec,String config,
                       Readiness.Risk risk,String creator,boolean ready,boolean review,boolean runScoped,
                       String tool,boolean projectOptIn,boolean taskOptIn,boolean exactEvidence){
        return new Input(action,actor.id(),actor.role(),project,actor.permitted(project),item,spec,config,
            REVISION,risk.name(),creator,ready,review,runScoped,tool,projectOptIn,taskOptIn,exactEvidence);
    }
    private final HttpClient client;
    private final URI endpoint;
    private final Duration timeout;
    private final ObjectMapper json=new ObjectMapper(JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(12).maxStringLength(4096).build()).build())
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    public PolicyClient(int port,Duration timeout){
        if(port<1||port>65535||timeout.isZero()||timeout.isNegative()||timeout.compareTo(Duration.ofSeconds(10))>0)
            throw new IllegalArgumentException("FIXTURE_POLICY_ENDPOINT");
        this.timeout=timeout;
        endpoint=URI.create("http://127.0.0.1:"+port+"/v1/data/education/factory/decision");
        client=HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    Decision decide(Input input){
        try{
            byte[] body=json.writeValueAsBytes(Map.of("input",input));
            var request=HttpRequest.newBuilder(endpoint).timeout(timeout).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
            // The approved loopback fixture emits tiny responses. Production requires
            // streaming byte/deadline limits before buffering and authenticated transport.
            var response=client.send(request,HttpResponse.BodyHandlers.ofByteArray());
            if(response.statusCode()!=200||response.body().length>8192)return Decision.UNAVAILABLE;
            JsonNode root=json.readTree(response.body());
            if(root==null||!root.isObject()||root.size()!=1||!root.hasNonNull("result"))return Decision.UNAVAILABLE;
            var result=root.get("result");
            if(!result.isObject()||result.size()!=3||!result.has("allowed")||!result.get("allowed").isBoolean()
                ||!result.has("code")||!result.get("code").isTextual()
                ||!result.has("policyRevision")||!REVISION.equals(result.get("policyRevision").textValue()))
                return Decision.UNAVAILABLE;
            boolean allowed=result.get("allowed").booleanValue();
            String code=result.get("code").textValue();
            if(allowed&&"ALLOW".equals(code))return Decision.ALLOW;
            if(!allowed&&"DENY".equals(code))return Decision.DENY;
            return Decision.UNAVAILABLE;
        }catch(InterruptedException e){Thread.currentThread().interrupt();return Decision.UNAVAILABLE;}
        catch(IOException|RuntimeException e){return Decision.UNAVAILABLE;}
    }
    void require(Input input){if(decide(input)!=Decision.ALLOW)throw new Readiness.Held("POLICY_NOT_ALLOWED");}
}
