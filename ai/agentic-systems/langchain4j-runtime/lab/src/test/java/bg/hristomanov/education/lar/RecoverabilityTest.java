package bg.hristomanov.education.lar;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import dev.langchain4j.agentic.scope.AgenticScopeKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(90)
class RecoverabilityTest {
    @TempDir Path temp;
    record Run(long pid,String output){}
    static Run child(Path dir,String phase,String... tail)throws Exception{
        Files.createDirectories(dir);
        String cp=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));
        var cmd=new ArrayList<>(List.of(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-cp",cp,ResumeProcess.class.getName(),phase,dir.toString()));
        cmd.addAll(List.of(tail));Path log=Files.createTempFile(dir,"child-",".log");
        Process p=new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try{
            assertTrue(p.waitFor(25,TimeUnit.SECONDS),"Child JVM timed out");String out=Files.readString(log);
            assertEquals(0,p.exitValue(),out);return new Run(p.pid(),out);
        }finally{if(p.isAlive())p.destroyForcibly();}
    }
    @Test void actualSuspendedScopeSurvivesFreshJvmAndCompletedStepsAreNotRepeated()throws Exception{
        Path dir=temp.resolve("approve");
        Run start=child(dir,"start");assertTrue(start.output().contains("LAR_PROCESS_SUSPENDED"),start.output());
        assertEquals(List.of("validate","suspend"),Files.readAllLines(dir.resolve("steps.log")));
        Run wrong=child(dir,"resume","bob","1","APPROVED");assertTrue(wrong.output().contains("LAR_APPROVAL_DENIED"));
        Run stale=child(dir,"resume","alice","0","APPROVED");assertTrue(stale.output().contains("LAR_APPROVAL_DENIED"));
        assertEquals(List.of("validate","suspend"),Files.readAllLines(dir.resolve("steps.log")));
        Run end=child(dir,"resume","alice","1","APPROVED");assertNotEquals(start.pid(),end.pid());
        assertTrue(end.output().contains("LAR_PROCESS_RESUMED")&&end.output().contains(Fixture.QUOTE),end.output());
        assertEquals(List.of("validate","suspend","proposal"),Files.readAllLines(dir.resolve("steps.log")));
        System.out.println("LAR_RESTART_APPROVAL_PASS "+start.pid()+" -> "+end.pid());
    }
    @Test void actualRejectedApprovalAfterRestartNeverPublishesProposal()throws Exception{
        Path dir=temp.resolve("reject");
        assertTrue(child(dir,"start").output().contains("LAR_PROCESS_SUSPENDED"));
        Run end=child(dir,"resume","alice","1","REJECTED");
        assertTrue(end.output().contains("LAR_PROCESS_RESUMED")&&end.output().contains("REJECTED"),end.output());
        assertEquals(List.of("validate","suspend","reject"),Files.readAllLines(dir.resolve("steps.log")));
        System.out.println("LAR_RESTART_REJECTION_PASS");
    }
    @Test void checkpointKeysDoNotCollideAndUnknownKeyDoesNotLoad()throws Exception{
        Path dir=temp.resolve("keys");child(dir,"start");
        var store=new FileScopeStore(dir.resolve("scopes"));
        var keys=store.getAllKeys();assertFalse(keys.isEmpty());
        var key=keys.stream().filter(k->k.memoryId().equals("tenant-a:alice:P1:1")).findFirst().orElseThrow();
        assertTrue(store.load(key).isPresent());
        assertTrue(store.load(new AgenticScopeKey(key.agentId(),"tenant-a:alice:P1:2")).isEmpty());
    }
}
