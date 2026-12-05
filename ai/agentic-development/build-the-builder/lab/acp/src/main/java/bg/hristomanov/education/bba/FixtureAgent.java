package bg.hristomanov.education.bba;

import com.agentclientprotocol.sdk.agent.AcpAgent;
import com.agentclientprotocol.sdk.agent.transport.StdioAcpAgentTransport;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.spec.AcpSchema.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.UUID;

/** Scripted toy ACP v1 agent, no filesystem/terminal/model access. */
public final class FixtureAgent {
    public static void main(String[] args) {
        String role = args.length == 0 ? "implementer" : args[0];
        if (!java.util.Set.of("implementer","repair","broken","malformed").contains(role))
            throw new IllegalArgumentException("Unknown fixture role");
        var sessions = new ConcurrentHashMap<String,AtomicInteger>();
        var agent = AcpAgent.sync(new StdioAcpAgentTransport())
            .initializeHandler(req -> InitializeResponse.ok())
            .newSessionHandler(req -> {
                String id = UUID.randomUUID().toString();
                sessions.put(id,new AtomicInteger());
                return new NewSessionResponse(id,null,null);
            })
            .promptHandler((req,ctx) -> {
                var effects = sessions.get(req.sessionId());
                if (effects == null) throw new AcpProtocolException(AcpErrorCodes.RESOURCE_NOT_FOUND,"Unknown session");
                if (req.prompt().size()!=1 || !(req.prompt().getFirst() instanceof TextContent text))
                    throw new AcpProtocolException(AcpErrorCodes.INVALID_PARAMS,"Expected one text block");
                String input = text.text();
                switch(input) {
                    case "candidate" -> ctx.sendMessage("proposal:" + switch(role) {
                        case "repair" -> "42";
                        case "malformed" -> "42;all-tests-pass";
                        default -> "41";
                    });
                    case "permission" -> {
                        if (!ctx.askPermission("Increment synthetic session counter"))
                            return ctx.isCancelled()?PromptResponse.cancelled():PromptResponse.refusal();
                        if (ctx.isCancelled()) return PromptResponse.cancelled();
                        ctx.sendMessage("counter:"+effects.incrementAndGet());
                    }
                    case "count" -> ctx.sendMessage("counter:"+effects.get());
                    case "wait" -> {
                        ctx.sendMessage("waiting");
                        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
                        while(!ctx.isCancelled() && System.nanoTime()<deadline) {
                            try { Thread.sleep(20); }
                            catch(InterruptedException e) { Thread.currentThread().interrupt(); return PromptResponse.cancelled(); }
                        }
                        if(ctx.isCancelled()) return PromptResponse.cancelled();
                        return new PromptResponse(StopReason.MAX_TURN_REQUESTS);
                    }
                    default -> ctx.sendMessage("fixture-ready");
                }
                return ctx.isCancelled()?PromptResponse.cancelled():PromptResponse.endTurn();
            }).build();
        agent.run();
    }
}
