package edu.drift.rules;

import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.TextFileBasedViolationStore;
import com.tngtech.archunit.library.freeze.ViolationStore;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Independent teaching policy around the actual ArchUnit text store.
 * The caller must supply a trusted copy of the reviewed baseline and mode.
 * Not authentication, atomic publication, or protection against a hostile process.
 */
public final class ReviewedViolationStore extends ViolationStore.Delegate {
    public enum Mode { BOOTSTRAP, READ_ONLY, SHRINK_REVIEW }

    /** Independent policy failure, not an ArchUnit-internal exception. */
    public static final class BaselinePolicyException extends IllegalStateException {
        public BaselinePolicyException(String message) { super(message); }
    }
    private final Properties config;
    private final Mode mode;

    public ReviewedViolationStore(Path directory, Mode mode) {
        super(new TextFileBasedViolationStore());
        this.mode = mode;
        config = new Properties();
        config.setProperty("default.path", directory.toAbsolutePath().normalize().toString());
        config.setProperty("default.allowStoreCreation", Boolean.toString(mode == Mode.BOOTSTRAP));
        config.setProperty("default.allowStoreUpdate", Boolean.toString(mode != Mode.READ_ONLY));
    }

    @Override public void initialize(Properties ignored) {
        if (Boolean.parseBoolean(ArchConfiguration.get().getPropertyOrDefault("freeze.refreeze", "false")))
            throw new BaselinePolicyException("DRIFT-F2 refreeze is forbidden");
        super.initialize(config);
    }

    @Override public void save(ArchRule rule, List<String> proposed) {
        boolean exists = contains(rule);
        if (mode == Mode.READ_ONLY)
            throw new BaselinePolicyException("DRIFT-F2 read-only approved baseline");
        if (mode == Mode.BOOTSTRAP && exists)
            throw new BaselinePolicyException("DRIFT-F2 existing rule cannot be bootstrapped again");
        if (mode == Mode.SHRINK_REVIEW && (!exists || !shrinkOnly(getViolations(rule), proposed)))
            throw new BaselinePolicyException("DRIFT-F2 reviewed ratchet cannot widen or add a rule");
        super.save(rule, proposed);
    }

    public static boolean shrinkOnly(List<String> previous, List<String> proposed) {
        var remaining = new ArrayList<>(previous);
        for (String line : proposed) if (!remaining.remove(line)) return false;
        return true;
    }
}
