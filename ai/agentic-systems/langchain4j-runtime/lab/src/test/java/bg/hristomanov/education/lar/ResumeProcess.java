package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.*;
import dev.langchain4j.agentic.internal.SuspendedResponse;
import dev.langchain4j.agentic.scope.*;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.V;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import static bg.hristomanov.education.lar.Fixture.*;

/** Explicit normal process exit at a durable suspension; not an arbitrary crash mid-effect. */
public final class ResumeProcess {
    private static final String ID="tenant-a:alice:P1:1",PENDING="approval-P1-rev1";
    public interface Workflow extends AgenticScopeAccess {
        @Agent String run(@MemoryId String id,@V("product") String product);
    }
    static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    static void record(Path dir,String event){
        try{Files.writeString(dir.resolve("steps.log"),event+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(IOException e){throw new UncheckedIOException(e);}
    }
    static Workflow build(Path dir){
        var validate=AgenticServices.agentAction(scope->{
            trustedProduct(scope.readState("product",""));record(dir,"validate");
            scope.writeState("validated",QUOTE);scope.writeState("owner","alice");scope.writeState("revision","1");
        });
        var approval=AgenticServices.humanInTheLoopBuilder().description("Wait for authorized fixture approval")
            .outputKey("approval").responseProvider(scope->{record(dir,"suspend");return new SuspendedResponse<>(PENDING);}).build();
        var finalize=AgenticServices.agentAction(scope->{
            require(QUOTE.equals(scope.readState("validated","")),"Missing validated quote");
            String decision=scope.readState("approval","");
            if("APPROVED".equals(decision)){record(dir,"proposal");scope.writeState("result",QUOTE);}
            else if("REJECTED".equals(decision)){record(dir,"reject");scope.writeState("result","REJECTED");}
            else throw new IllegalStateException("Untrusted decision");
        });
        return AgenticServices.sequenceBuilder(Workflow.class).name("larDurableQuote").subAgents(validate,approval,finalize).outputKey("result").build();
    }
    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[1]);var store=new FileScopeStore(dir.resolve("scopes"));
        AgenticScopePersister.setStore(store);
        var flow=build(dir);
        if(args[0].equals("start")){
            try{flow.run(ID,PRODUCT);throw new IllegalStateException("Expected suspension");}
            catch(AgenticSystemSuspendedException suspended){
                require(suspended.scope().pendingResponseIds().equals(Set.of(PENDING)),"Missing pending request");
                require(QUOTE.equals(suspended.scope().readState("validated","")),"Missing prior state");
                require(!suspended.scope().hasState("result"),"Premature result");
                require(!store.getAllKeys().isEmpty(),"No persisted checkpoint");
                System.out.println("LAR_PROCESS_SUSPENDED "+ProcessHandle.current().pid());
            }
            return;
        }
        var scope=flow.getAgenticScope(ID);require(scope!=null,"Missing checkpoint in fresh JVM");
        require(scope.pendingResponseIds().equals(Set.of(PENDING)),"Pending response missing");
        require(QUOTE.equals(scope.readState("validated","")),"Lost prior evidence");
        // Trusted application approval envelope; input never supplied by a model.
        String actor=args[2],revision=args[3],decision=args[4];
        if(!actor.equals(scope.readState("owner",""))||!revision.equals(scope.readState("revision",""))
            ||!Set.of("APPROVED","REJECTED").contains(decision)){
            System.out.println("LAR_APPROVAL_DENIED");return;
        }
        require(!scope.completePendingResponse("wrong-id",decision),"Unknown response ID accepted");
        require(scope.completePendingResponse(PENDING,decision),"Could not complete approved response");
        String actual=flow.run(ID,PRODUCT);
        require(actual.equals(decision.equals("APPROVED")?QUOTE:"REJECTED"),"Wrong resume result");
        System.out.println("LAR_PROCESS_RESUMED "+ProcessHandle.current().pid()+" "+actual);
    }
}
