package bg.hristomanov.education.lar;

import dev.langchain4j.agentic.scope.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** Trusted private fixture directory; single-process writer, atomic replacement, no fsync/ACL claim. */
final class FileScopeStore implements AgenticScopeStore {
    private final Path directory;
    FileScopeStore(Path directory){
        try{this.directory=Files.createDirectories(directory);}catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static String encode(String v){return Base64.getUrlEncoder().withoutPadding().encodeToString(v.getBytes(StandardCharsets.UTF_8));}
    private static String decode(String v){return new String(Base64.getUrlDecoder().decode(v),StandardCharsets.UTF_8);}
    private Path file(AgenticScopeKey key){
        if(!(key.memoryId() instanceof String id)||id.isBlank()||key.agentId().isBlank())throw new IllegalArgumentException("Fixture string keys only");
        return directory.resolve(encode(key.agentId())+"."+encode(id)+".json");
    }
    @Override public boolean save(AgenticScopeKey key,DefaultAgenticScope scope){
        try{
            Path tmp=Files.createTempFile(directory,"checkpoint-",".tmp");
            try{Files.writeString(tmp,AgenticScopeSerializer.toJson(scope));Files.move(tmp,file(key),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            finally{Files.deleteIfExists(tmp);}return true;
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    @Override public Optional<DefaultAgenticScope> load(AgenticScopeKey key){
        try{
            Path path=file(key);if(!Files.exists(path))return Optional.empty();
            var restored=AgenticScopeSerializer.fromJson(Files.readString(path));
            if(!key.memoryId().equals(restored.memoryId()))throw new IllegalStateException("Checkpoint identity mismatch");
            return Optional.of(restored);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    @Override public boolean delete(AgenticScopeKey key){
        try{return Files.deleteIfExists(file(key));}catch(IOException e){throw new UncheckedIOException(e);}
    }
    @Override public Set<AgenticScopeKey> getAllKeys(){
        try(var stream=Files.list(directory)){
            return stream.filter(p->p.getFileName().toString().endsWith(".json")).map(p->{
                String[] parts=p.getFileName().toString().split("\\.");
                if(parts.length!=3)throw new IllegalStateException("Bad checkpoint name");
                return new AgenticScopeKey(decode(parts[0]),decode(parts[1]));
            }).collect(Collectors.toUnmodifiableSet());
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
