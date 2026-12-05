package bg.hristomanov.education.bba;

import com.agentclientprotocol.sdk.client.*;
import com.agentclientprotocol.sdk.client.transport.*;
import com.agentclientprotocol.sdk.spec.AcpSchema.*;
import com.agentclientprotocol.sdk.spec.AcpError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(40)
class AcpContractTest {
    @TempDir Path workspace;
    record Chunk(String session,String text) {}
    final class Peer implements AutoCloseable {
        final List<Chunk> chunks=new CopyOnWriteArrayList<>();
        final AtomicInteger permissions=new AtomicInteger();
        final CountDownLatch waiting=new CountDownLatch(1);
        final AcpSyncClient client;
        Peer(String role,boolean allow) {
            String javaExe=Path.of(System.getProperty("java.home"),"bin","java").toString();
            String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
            var transport=new StdioAcpClientTransport(AgentParameters.builder(javaExe)
                .args("-cp",cp,FixtureAgent.class.getName(),role).inheritEnvironment(false).build());
            client=AcpClient.sync(transport).requestTimeout(Duration.ofSeconds(25))
                .sessionUpdateHandler(n -> {
                    if(n.update() instanceof AgentMessageChunk m && m.content() instanceof TextContent t) {
                        chunks.add(new Chunk(n.sessionId(),t.text()));
                        if("waiting".equals(t.text())) waiting.countDown();
                    }
                }).requestPermissionHandler(r -> {
                    permissions.incrementAndGet();
                    var option=r.options().stream().filter(o -> o.kind().equals(allow?PermissionOptionKind.ALLOW_ONCE:PermissionOptionKind.REJECT_ONCE)).findFirst().orElseThrow();
                    return new RequestPermissionResponse(new PermissionSelected(option.optionId()));
                }).build();
            assertEquals(1,client.initialize().protocolVersion());
        }
        String session() { return client.newSession(new NewSessionRequest(workspace.toAbsolutePath().toString(),List.of())).sessionId(); }
        PromptResponse prompt(String session,String text) { return client.prompt(PromptRequest.text(session,text)); }
        String last(String session) { return chunks.stream().filter(c->c.session().equals(session)).reduce((a,b)->b).orElseThrow().text(); }
        BuilderWorkflow.Reply candidate(String session) {
            int start=chunks.size();
            var response=prompt(session,"candidate");
            String payload=chunks.subList(start,chunks.size()).stream().filter(c->c.session().equals(session))
                .map(Chunk::text).collect(java.util.stream.Collectors.joining());
            return new BuilderWorkflow.Reply(payload,response.stopReason());
        }
        @Override public void close() { client.close(); }
    }

    @Test void actualLifecycleAndStreamedUpdate() {
        try(var p=new Peer("implementer",false)) {
            assertFalse(p.client.getAgentCapabilities().supportsLoadSession());
            String s=p.session();
            assertEquals(StopReason.END_TURN,p.prompt(s,"candidate").stopReason());
            assertEquals("proposal:41",p.last(s));
        }
    }
    @Test void unknownSessionIsProtocolError() {
        try(var p=new Peer("implementer",false)) {
            AcpError error=assertThrows(AcpError.class,()->p.prompt("not-a-session","count"));
            assertEquals(-32002,error.getCode());
        }
    }
    @Test void rejectedPermissionLeavesNoEffect() {
        try(var p=new Peer("implementer",false)) {
            String s=p.session();
            assertEquals(StopReason.REFUSAL,p.prompt(s,"permission").stopReason());
            assertEquals(1,p.permissions.get());
            p.prompt(s,"count"); assertEquals("counter:0",p.last(s));
        }
    }
    @Test void allowedPermissionAndSessionIsolation() {
        try(var p=new Peer("implementer",true)) {
            String a=p.session(), b=p.session(); assertNotEquals(a,b);
            assertEquals(StopReason.END_TURN,p.prompt(a,"permission").stopReason());
            assertEquals("counter:1",p.last(a));
            p.prompt(b,"count"); assertEquals("counter:0",p.last(b));
            assertEquals(1,p.permissions.get());
        }
    }
    @Test void actualCancellationAndFreshTurn() throws Exception {
        try(var p=new Peer("implementer",false); var executor=Executors.newVirtualThreadPerTaskExecutor()) {
            String s=p.session();
            Future<PromptResponse> turn=executor.submit(()->p.prompt(s,"wait"));
            assertTrue(p.waiting.await(10,TimeUnit.SECONDS));
            p.client.cancel(new CancelNotification(s));
            assertEquals(StopReason.CANCELLED,turn.get(10,TimeUnit.SECONDS).stopReason());
            assertEquals(StopReason.END_TURN,p.prompt(s,"count").stopReason());
            assertEquals("counter:0",p.last(s));
        }
    }
    @Test void actualTwoProcessDelegatesAndIndependentRepair() {
        try(var a=new Peer("implementer",false);var b=new Peer("repair",false)) {
            String sa=a.session(),sb=b.session();
            var result=BuilderWorkflow.run(()->a.candidate(sa),()->b.candidate(sb),2);
            assertTrue(result.readyForReview()); assertEquals(2,result.attempts());
            assertEquals(List.of("invalid-candidate"),result.findings());
        }
    }
    @Test void actualInvalidRepairExhaustsBudget() {
        try(var a=new Peer("implementer",false);var b=new Peer("malformed",false)) {
            String sa=a.session(),sb=b.session();
            var result=BuilderWorkflow.run(()->a.candidate(sa),()->b.candidate(sb),2);
            assertFalse(result.readyForReview()); assertEquals(2,result.attempts());
            assertEquals(List.of("invalid-candidate","invalid-candidate"),result.findings());
        }
    }
    @Test void incompleteTurnDoesNotBecomeReadyOrRetry() {
        var result=BuilderWorkflow.run(()->new BuilderWorkflow.Reply("proposal:42",StopReason.CANCELLED),
            ()->{throw new AssertionError("Unexpected repair");},2);
        assertFalse(result.readyForReview());assertEquals(1,result.attempts());
    }
}
