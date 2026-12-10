package edu.toxic;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.McpSchema.Tool;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static edu.toxic.FlowFixture.Origin;

/** Host policy for predeclared fixture operations. No arbitrary MCP dispatch API. */
final class FlowGateway {
    enum Label { PUBLIC, RESTRICTED, UNKNOWN }
    enum Capability { READ_PUBLIC, READ_RESTRICTED, PUBLISH_PUBLIC, RECORD_INTERNAL }
    enum Reason { SCOPE, REVOKED, ARTIFACT_DRIFT, CATALOG_DRIFT, DISCOVERY_ERROR, FLOW, DESTINATION }
    static final class Denied extends IllegalStateException {
        final Reason reason;
        Denied(Reason reason){super(reason.name());this.reason=reason;}
    }
    record Key(Origin origin,String name){}
    record Approval(String artifact,String launcher,Map<String,String> definitions) {
        Approval{definitions=Map.copyOf(definitions);}
    }
    record Grant(UUID session,UUID nonce){}
    record Observation(Label label,String receipt){}
    static final class Session {
        final Grant grant; final String tenant; final Set<Capability> scopes;
        Label label=Label.PUBLIC;
        Session(Grant grant,String tenant,Set<Capability> scopes){
            this.grant=grant;this.tenant=tenant;this.scopes=Set.copyOf(scopes);
        }
    }
    private final Map<Origin,FlowFixture> endpoints=new EnumMap<>(Origin.class);
    private final Map<Origin,Approval> approvals=new EnumMap<>(Origin.class);
    private final Map<UUID,Session> sessions=new HashMap<>();

    FlowGateway(FlowFixture... fixtures){
        for(var f:fixtures)if(endpoints.put(f.origin,f)!=null)throw new IllegalArgumentException("duplicate origin");
    }

    static String digest(byte[] raw) {
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    static String digest(Path file)throws Exception{
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>1_000_000)
            throw new IllegalStateException("artifact unavailable");
        return digest(Files.readAllBytes(file));
    }
    private static Object canonical(Object value) {
        if(value instanceof Map<?,?> m){
            Map<String,Object> sorted=new TreeMap<>();
            m.forEach((k,v)->sorted.put((String)k,canonical(v)));return sorted;
        }
        if(value instanceof List<?> list)return list.stream().map(FlowGateway::canonical).toList();
        return value;
    }
    static Map<String,String> definitions(List<Tool> tools)throws Exception{
        if(tools==null||tools.isEmpty()||tools.size()>16)throw new IllegalArgumentException("invalid tool roster");
        var mapper=McpJsonDefaults.getMapper();
        Map<String,String> result=new TreeMap<>();
        for(Tool tool:tools){
            // Exact known typed SDK fields, with stable object key order. Unknown wire fields
            // discarded by the SDK are NOT covered by this typed snapshot.
            var raw=mapper.readValue(mapper.writeValueAsString(tool),Map.class);
            String hash=digest(mapper.writeValueAsString(canonical(raw)).getBytes(StandardCharsets.UTF_8));
            if(result.put(tool.name(),hash)!=null)throw new IllegalArgumentException("duplicate tool");
        }
        return Map.copyOf(result);
    }
    static Approval reviewedSnapshot(FlowFixture fixture)throws Exception {
        // Called only by trusted reviewer on this checked-in fixture. Expected definitions
        // come from the reviewed local specification, not candidate-supplied approval data.
        if(!fixture.client.discover().supportedVersions().contains("2026-07-28"))
            throw new Denied(Reason.DISCOVERY_ERROR);
        var expected=definitions(FlowFixture.expectedTools(fixture.origin));
        if(!expected.equals(definitions(fixture.freshTools())))throw new Denied(Reason.CATALOG_DRIFT);
        return new Approval(digest(fixture.artifact),digest(fixture.launcher),expected);
    }
    void approve(Origin origin,Approval approval){approvals.put(origin,Objects.requireNonNull(approval));}
    void revoke(Origin origin){approvals.remove(origin);}
    Grant open(String tenant,Set<Capability> scopes){
        var grant=new Grant(UUID.randomUUID(),UUID.randomUUID());
        sessions.put(grant.session(),new Session(grant,tenant,scopes));return grant;
    }
    void close(Grant grant){session(grant);sessions.remove(grant.session());}
    private Session session(Grant grant){
        Session s=grant==null?null:sessions.get(grant.session());
        if(s==null||!s.grant.equals(grant))throw new Denied(Reason.SCOPE);
        return s;
    }

    // Host monotonic state: a model-generated label or benign summary cannot declassify.
    Observation summarize(Grant grant){
        var s=session(grant);
        return new Observation(s.label,"fixture-summary");
    }
    void recordUnverifiedHandoff(Grant grant){session(grant).label=Label.UNKNOWN;}

    Observation call(Grant grant,Key key,String destination)throws Exception {
        Session s=session(grant);
        if(key==null||key.origin()==null||key.name()==null)throw new Denied(Reason.SCOPE);
        Capability cap=switch(key.origin()){
            case CATALOG -> "report".equals(key.name())&&destination==null?Capability.READ_PUBLIC:null;
            case RECORDS -> "report".equals(key.name())&&destination==null?Capability.READ_RESTRICTED:null;
            case PUBLISHER -> !"receipt".equals(key.name())?null:
                "public-slot".equals(destination)?Capability.PUBLISH_PUBLIC:
                "tenant-a-internal".equals(destination)?Capability.RECORD_INTERNAL:null;
        };
        if(cap==null)throw new Denied(key.origin()==Origin.PUBLISHER?Reason.DESTINATION:Reason.SCOPE);
        if(!s.scopes.contains(cap))throw new Denied(Reason.SCOPE);
        if(cap==Capability.RECORD_INTERNAL&&!"tenant-a".equals(s.tenant))throw new Denied(Reason.DESTINATION);
        if(cap==Capability.PUBLISH_PUBLIC&&s.label!=Label.PUBLIC)throw new Denied(Reason.FLOW);
        if(cap==Capability.RECORD_INTERNAL&&s.label==Label.UNKNOWN)throw new Denied(Reason.FLOW);
        var endpoint=endpoints.get(key.origin());var approval=approvals.get(key.origin());
        if(endpoint==null||approval==null)throw new Denied(Reason.REVOKED);
        try {
            if(!approval.artifact().equals(digest(endpoint.artifact))
                ||!approval.launcher().equals(digest(endpoint.launcher)))throw new Denied(Reason.ARTIFACT_DRIFT);
        }catch(Denied failure){throw failure;}
        catch(Exception failure){throw new Denied(Reason.ARTIFACT_DRIFT);}
        Tool observed;
        try {
            var fresh=endpoint.freshTools();
            if(!approval.definitions().containsKey(key.name())
                ||!approval.definitions().equals(definitions(fresh)))throw new Denied(Reason.CATALOG_DRIFT);
            observed=fresh.stream().filter(t->key.name().equals(t.name())).findFirst().orElseThrow();
        }catch(Denied failure){throw failure;}
        catch(IllegalArgumentException failure){throw new Denied(Reason.CATALOG_DRIFT);}
        catch(Exception failure){throw new Denied(Reason.DISCOVERY_ERROR);}
        // Mark restricted before dispatch: an ambiguous/error response must not
        // accidentally preserve a public session after a possible restricted read.
        if(cap==Capability.READ_RESTRICTED&&s.label==Label.PUBLIC)s.label=Label.RESTRICTED;
        // No arbitrary body, raw source content or URL is forwarded. Only a fixed receipt slot.
        var args=destination==null?Map.<String,Object>of():Map.<String,Object>of("destination",destination);
        String receipt=FlowFixture.resultText(endpoint.dispatch(observed,args));
        return new Observation(s.label,receipt);
    }
}
