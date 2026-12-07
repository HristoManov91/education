package edu.act;

import io.github.markpollack.journal.Journal;
import io.github.markpollack.journal.Run;
import io.github.markpollack.journal.event.ToolCallEvent;
import io.github.markpollack.journal.storage.JsonFileStorage;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JournalRoundTripTest {
    @Test void persistsAndReloadsNamedToolTrajectories() throws Exception {
        Path output = Path.of("target","act-evidence").toAbsolutePath();
        Path store = output.resolve("journal");
        if (Files.exists(store)) {
            try (var paths = Files.walk(store)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        Files.createDirectories(output);
        Map<String,List<String>> expected = new LinkedHashMap<>();
        expected.put("control",List.of("EXPLORE","EXPLORE","WRITE","BUILD","REPAIR","BUILD","VERIFY"));
        expected.put("variant",List.of("EXPLORE","READ","WRITE","BUILD","VERIFY"));
        Map<String,String> ids = new LinkedHashMap<>();
        Journal.reset();
        try {
            Journal.configure(new JsonFileStorage(store));
            for (var entry : expected.entrySet()) {
                try (Run run = Journal.run("act-fixture").name(entry.getKey())
                        .config("variant",entry.getKey()).start()) {
                    ids.put(entry.getKey(),run.id());
                    int i=0;
                    for (String tool : entry.getValue()) {
                        run.logEvent(ToolCallEvent.success(entry.getKey()+"-"+i,tool,
                                Map.of("synthetic",true),Map.of("ok",true),1));
                        i++;
                    }
                }
            }
        } finally { Journal.reset(); }
        var reader = new JsonFileStorage(store);
        var lines = new ArrayList<String>();
        lines.add("run\tordinal\tstate");
        assertNotEquals(ids.get("control"),ids.get("variant"));
        for (var entry : expected.entrySet()) {
            String id = ids.get(entry.getKey());
            assertTrue(reader.loadRun("act-fixture",id).isPresent());
            var events = reader.loadEvents("act-fixture",id).stream().filter(ToolCallEvent.class::isInstance)
                    .map(ToolCallEvent.class::cast).toList();
            assertEquals(entry.getValue(),events.stream().map(ToolCallEvent::toolName).toList());
            for(int i=0;i<events.size();i++) {
                var event=events.get(i);
                assertEquals(entry.getKey()+"-"+i,event.id());
                assertTrue(event.success());
                assertEquals(-1,event.turnIndex()); // no fabricated provider turn
                lines.add(entry.getKey()+"\t"+i+"\t"+event.toolName());
            }
        }
        try (var paths=Files.walk(store)) {
            assertEquals(2,paths.filter(p->p.getFileName().toString().equals("events.jsonl")).count());
        }
        Files.write(output.resolve("events.tsv"),lines);
        Files.write(output.resolve("run-ids.tsv"),ids.entrySet().stream().map(e->e.getKey()+"\t"+e.getValue()).toList());
    }
}
