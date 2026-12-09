package edu.drift.consumer;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import com.tngtech.archunit.library.freeze.TextFileBasedViolationStore;
import com.tngtech.archunit.library.freeze.ViolationStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static edu.drift.consumer.FixtureCompiler.*;
import static edu.drift.rules.ArchitectureRules.legacyDebt;
import static org.junit.jupiter.api.Assertions.*;

class FrozenBaselineTest {
    @TempDir Path temp;

    JavaClasses state(String name, boolean old, boolean added) throws Exception {
        var sources = base();
        sources.put("fixture.legacy.Old", "package fixture.legacy; public class Old { public boolean call(){ "
            + (old ? "return new fixture.persistence.Repository().cancel();" : "return true;") + " } }");
        sources.put("fixture.legacy.More", "package fixture.legacy; public class More { public boolean call(){ "
            + (added ? "return new fixture.persistence.Repository().cancel();" : "return true;") + " } }");
        return importComplete(temp.resolve(name), sources);
    }

    // Configure the actual text store via the documented per-instance extension.
    static final class Store extends ViolationStore.Delegate {
        private final Properties config;
        Store(Path directory, boolean create, boolean update) {
            super(new TextFileBasedViolationStore());
            config = new Properties();
            config.setProperty("default.path", directory.toString());
            config.setProperty("default.allowStoreCreation", Boolean.toString(create));
            config.setProperty("default.allowStoreUpdate", Boolean.toString(update));
        }
        @Override public void initialize(Properties ignored) { super.initialize(config); }
    }

    static ArchRule frozen(Path dir, boolean create, boolean update) {
        return FreezingArchRule.freeze(legacyDebt()).persistIn(new Store(dir, create, update));
    }

    static Map<String,String> snapshot(Path dir) throws Exception {
        Map<String,String> files = new TreeMap<>();
        try (var entries = Files.list(dir)) {
            for (Path file : entries.toList()) files.put(file.getFileName().toString(), Files.readString(file));
        }
        return files;
    }

    static List<String> violations(JavaClasses classes) {
        return legacyDebt().evaluate(classes).getFailureReport().getDetails();
    }

    // Separate independent ratchet check: actual named violation multiset, not count.
    static boolean shrinkOnly(List<String> previous, List<String> proposed) {
        var remaining = new ArrayList<>(previous);
        for (String next : proposed) if (!remaining.remove(next)) return false;
        return true;
    }

    @Test void reviewedBootstrapKnownDebtAndNewDebtOnActualStore() throws Exception {
        Path store = temp.resolve("store");
        JavaClasses old = state("old", true, false);
        assertTrue(legacyDebt().evaluate(old).hasViolation());
        frozen(store, true, true).check(old);
        var baseline = snapshot(store);
        assertTrue(baseline.containsKey("stored.rules"));
        assertTrue(baseline.values().stream().anyMatch(x -> x.contains("fixture.legacy.Old")));
        frozen(store, false, false).check(state("known", true, false));
        var error = assertThrows(AssertionError.class,
            () -> frozen(store, false, false).check(state("new", true, true)));
        assertTrue(error.getMessage().contains("fixture.legacy.More"), error.getMessage());
        assertEquals(baseline, snapshot(store));
    }

    @Test void reviewedShrinkAndReintroductionActuallyFail() throws Exception {
        Path store = temp.resolve("store");
        JavaClasses before = state("before", true, false);
        frozen(store, true, true).check(before);
        var prior = snapshot(store);
        JavaClasses repaired = state("repaired", false, false);
        assertTrue(shrinkOnly(violations(before), violations(repaired)));
        frozen(store, false, true).check(repaired);
        assertNotEquals(prior, snapshot(store));
        assertTrue(violations(repaired).isEmpty());
        var error = assertThrows(AssertionError.class,
            () -> frozen(store, false, false).check(state("reintroduced", true, false)));
        assertTrue(error.getMessage().contains("fixture.legacy.Old"), error.getMessage());
    }

    @Test void readOnlyCannotBootstrapOrSilentlyUpdate() throws Exception {
        Path missing = temp.resolve("missing");
        JavaClasses old = state("old", true, false);
        // Tool-specific exceptions (not generic build failures) must indicate store creation/update.
        RuntimeException creation = assertThrows(RuntimeException.class, () -> frozen(missing, false, false).check(old));
        assertTrue(creation.getClass().getName().contains("Store"), creation.toString());
        Path store = temp.resolve("store");
        frozen(store, true, true).check(old);
        var before = snapshot(store);
        JavaClasses fixed = state("fixed", false, false);
        RuntimeException update = assertThrows(RuntimeException.class, () -> frozen(store, false, false).check(fixed));
        assertTrue(update.getClass().getName().contains("Store"), update.toString());
        assertEquals(before, snapshot(store));
    }

    @Test void equalCountReplacementCannotWidenReviewedBaseline() throws Exception {
        var old = violations(state("old", true, false));
        var replacement = violations(state("replacement", false, true));
        assertFalse(old.isEmpty());
        assertEquals(old.size(), replacement.size());
        assertFalse(shrinkOnly(old, replacement));
        assertTrue(shrinkOnly(old, old));
        assertTrue(shrinkOnly(old, List.of()));
    }
}
