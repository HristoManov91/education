package bg.hristomanov.education.bba;

import java.io.IOException;
import java.nio.file.*;
import java.util.Objects;

/** Read-only, single reviewed fixture filename. Not a race-safe OS sandbox. */
public final class WorkspaceReader {
    private final Path root;
    public WorkspaceReader(Path root) throws IOException {
        this.root=Objects.requireNonNull(root).toRealPath();
        if(!Files.isDirectory(this.root)) throw new IllegalArgumentException("Not a workspace");
    }
    public String read(String relative) throws IOException {
        if(!"task.txt".equals(relative)) throw new IllegalArgumentException("File not in allowlist");
        Path file=root.resolve(relative);
        if(Files.isSymbolicLink(file)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)
                ||!file.toRealPath().getParent().equals(root)) throw new IllegalArgumentException("Not a regular workspace file");
        try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)) {
            byte[] data=in.readNBytes(4097);
            if(data.length>4096) throw new IllegalArgumentException("Oversized fixture");
            return new String(data,java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
