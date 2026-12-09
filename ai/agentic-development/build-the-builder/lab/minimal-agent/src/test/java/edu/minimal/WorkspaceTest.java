package edu.minimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceTest {
    @TempDir Path temp;
    @Test void actualBashOutputExitEnvironmentAndTimeout()throws Exception{
        var r=Workspace.process(temp,"printf hello; printf problem >&2; exit 7",Duration.ofSeconds(2));
        assertEquals("exit",r.status());assertEquals(7,r.exitCode());assertEquals("hello",r.stdout());assertEquals("problem",r.stderr());
        var env=Workspace.process(temp,"printf '%s' \"$EDUCATION_TEST_SECRET\"; printf '%s' \"$HOME\"",Duration.ofSeconds(2));
        assertEquals(temp.toString(),env.stdout()); // CI sets synthetic secret only in parent
        long start=System.nanoTime();
        var timeout=Workspace.process(temp,"exec /bin/sleep 5",Duration.ofMillis(200));
        assertEquals("timeout",timeout.status());assertTrue(Duration.ofNanos(System.nanoTime()-start).toMillis()<3000);
    }
    @Test void actualLargeStdoutIsBoundedAndProcessStopped()throws Exception{
        var r=Workspace.process(temp,"exec /usr/bin/yes fixture",Duration.ofSeconds(3));
        assertEquals("overflow",r.status());assertEquals(8192,r.stdout().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }
    @Test void arbitraryShellAndSourceDeniedAndStaleClassCannotRun()throws Exception{
        try(var w=new Workspace(false)){
            assertThrows(IllegalArgumentException.class,()->w.admit("list; echo nope",null));
            assertThrows(IllegalArgumentException.class,()->w.admit("write","public class Main {}"));
            assertThrows(IllegalArgumentException.class,()->w.admit("read","unexpected"));
            assertEquals(0,w.executions());
            w.execute(w.admit("write",Workspace.FIXED),Duration.ofSeconds(3));
            assertEquals("ok",w.execute(w.admit("compile",null),Duration.ofSeconds(5)).status());
            w.execute(w.admit("write",Workspace.BROKEN),Duration.ofSeconds(3));
            assertEquals("denied",w.execute(w.admit("run",null),Duration.ofSeconds(3)).status());
        }
    }
    @Test void actualJavacSemanticResolutionDistinguishesHomonyms()throws Exception{
        try(var w=new Workspace(true)){
            var result=w.execute(w.admit("inspect",null),Duration.ofSeconds(5));
            assertEquals("ok",result.status());assertEquals("Alpha.greet\nBeta.greet\n",result.stdout());
        }
    }
}
