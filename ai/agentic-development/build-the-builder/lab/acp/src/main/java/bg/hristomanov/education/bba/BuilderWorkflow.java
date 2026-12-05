package bg.hristomanov.education.bba;

import com.agentclientprotocol.sdk.spec.AcpSchema.StopReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Independent toy verifier. No candidate code execution and no agent-provided test verdict. */
public final class BuilderWorkflow {
    public record Reply(String proposal, StopReason stopReason) {}
    @FunctionalInterface public interface Delegate { Reply propose(); }
    public record Result(boolean readyForReview, int attempts, List<String> findings) {}
    public static Result run(Delegate implementer, Delegate repair, int maxAttempts) {
        Objects.requireNonNull(implementer); Objects.requireNonNull(repair);
        if(maxAttempts<1 || maxAttempts>3) throw new IllegalArgumentException("Invalid attempt budget");
        var findings=new ArrayList<String>();
        for(int i=1;i<=maxAttempts;i++) {
            Reply reply;
            try { reply=(i==1?implementer:repair).propose(); }
            catch(RuntimeException e) { findings.add("delegate-error"); return new Result(false,i,List.copyOf(findings)); }
            if(reply==null || !StopReason.END_TURN.equals(reply.stopReason())) {
                findings.add("incomplete-turn");
                return new Result(false,i,List.copyOf(findings));
            }
            if("proposal:42".equals(reply.proposal())) return new Result(true,i,List.copyOf(findings));
            findings.add("invalid-candidate");
        }
        return new Result(false,maxAttempts,List.copyOf(findings));
    }
}
