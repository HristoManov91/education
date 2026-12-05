package bg.hristomanov.education.cleanai.domain.negative;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Negative control: JDK APIs can leak infrastructure even without an external dependency. */
public final class FileSystemLeak {
    public String load(Path file) throws IOException { return Files.readString(file); }
}
