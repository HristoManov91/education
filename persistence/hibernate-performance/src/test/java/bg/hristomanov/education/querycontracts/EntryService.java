package bg.hristomanov.education.querycontracts;

import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.function.Consumer;

/** Do not return an open resource-backed Stream or merge a partial read DTO. */
public class EntryService {
    private final EntryRepository repository;

    public EntryService(EntryRepository repository) { this.repository=repository; }

    @Transactional(readOnly=true)
    public void consumePrefix(long tenant,int maxRows,Consumer<EntryRow> sink) {
        if(tenant<=0 || maxRows<1 || maxRows>100) throw new IllegalArgumentException("Invalid scope or cap");
        // A lab-side consumption cap, NOT a SQL LIMIT or network/memory guarantee.
        try(var stream=repository.streamRows(tenant)) {
            stream.limit(maxRows).forEachOrdered(sink);
        }
    }

    public record RenameCommand(long id,long expectedVersion,String title) {}

    @Transactional
    public void rename(long tenant,RenameCommand command) {
        if(tenant<=0 || command.id()<=0 || command.expectedVersion()<0 ||
                command.title()==null || command.title().isBlank() || command.title().length()>100) {
            throw new IllegalArgumentException("Invalid rename command");
        }
        var entry=repository.findByIdAndTenantId(command.id(),tenant)
                .orElseThrow(() -> new IllegalArgumentException("Entry unavailable"));
        if(!Objects.equals(entry.getVersion(),command.expectedVersion())) {
            throw new IllegalStateException("Stale command version");
        }
        // Dirty checking + database version predicate; other columns stay intact.
        entry.rename(command.title());
    }
}
