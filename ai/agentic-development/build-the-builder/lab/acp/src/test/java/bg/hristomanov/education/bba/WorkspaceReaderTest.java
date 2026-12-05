package bg.hristomanov.education.bba;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceReaderTest {
    @TempDir Path root;
    @Test void readsOnlyReviewedFixture() throws Exception {
        Files.writeString(root.resolve("task.txt"),"synthetic");
        assertEquals("synthetic",new WorkspaceReader(root).read("task.txt"));
    }
    @Test void traversalAbsoluteAndOtherFilesDenied() throws Exception {
        var reader=new WorkspaceReader(root);
        for(String path:java.util.List.of("../task.txt",root.resolve("task.txt").toString(),"other.txt","./task.txt"))
            assertThrows(IllegalArgumentException.class,()->reader.read(path));
    }
    @Test void symlinkDenied() throws Exception {
        Path outside=Files.writeString(root.resolve("other.txt"),"private-fixture");
        Files.createSymbolicLink(root.resolve("task.txt"),outside);
        assertThrows(IllegalArgumentException.class,()->new WorkspaceReader(root).read("task.txt"));
    }
    @Test void oversizedDenied() throws Exception {
        Files.writeString(root.resolve("task.txt"),"x".repeat(4097));
        assertThrows(IllegalArgumentException.class,()->new WorkspaceReader(root).read("task.txt"));
    }
}
