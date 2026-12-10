package edu.agentready;

import java.util.*;

/** Application-owned classification; metadata is not authority. */
public final class SemanticContracts {
    public enum Strategy { WRAP, RESHAPE, REDESIGN, EXCLUDE }
    public enum Capability {
        INSPECT, DIAGNOSE, RESTART, UNLINK, DESTROY, RAW_EXECUTE
    }
    public record Contract(Capability capability, String purpose, String when, String notWhen,
                           String dependencies, String reversibility, String blastRadius,
                           String completion, String errors, boolean readOnly,
                           boolean highImpact, boolean explicit, boolean scattered, boolean enforceable) {
        public Contract {
            Objects.requireNonNull(capability);
            for (String x : List.of(purpose, when, notWhen, dependencies, reversibility, blastRadius, completion, errors))
                if (x.isBlank()) throw new IllegalArgumentException("semantic field missing");
        }
        public Strategy strategy() {
            if (!enforceable) return Strategy.EXCLUDE;
            if (highImpact || !explicit && !scattered) return Strategy.REDESIGN;
            if (scattered) return Strategy.RESHAPE;
            return Strategy.WRAP;
        }
    }

    private static final Map<Capability, Contract> CATALOG;
    static {
        var c = new EnumMap<Capability, Contract>(Capability.class);
        c.put(Capability.INSPECT, new Contract(Capability.INSPECT,
            "Inspect actual runtime and desired configuration", "one application status",
            "not a restart or diagnosis", "exact tenant/app", "no write", "one application",
            "observed desired/effective versions", "denied or unavailable", true,false,true,false,true));
        c.put(Capability.DIAGNOSE, new Contract(Capability.DIAGNOSE,
            "Diagnose application health", "why unhealthy or incomplete",
            "not repair, restart or secret retrieval", "application identity first, six bounded reads",
            "no write", "one application", "complete, partial or inconsistent evidence",
            "missing/stale evidence is not healthy", true,false,true,true,true));
        c.put(Capability.RESTART, new Contract(Capability.RESTART,
            "Apply desired runtime via restart", "authorized version-bound restart",
            "not status inspection", "current desired revision and idempotency key",
            "not guaranteed; operator recovery", "one application runtime",
            "202 accepted; separate observed runtime verification",
            "unknown holds, no blind replay", false,true,false,false,true));
        c.put(Capability.UNLINK, new Contract(Capability.UNLINK,
            "Detach one relationship only", "remove application association",
            "never destroy resource data", "resource and exact dependency",
            "may reattach under policy", "one relation", "relation absent, resource still present",
            "deny wrong tenant/owner", false,false,true,false,true));
        c.put(Capability.DESTROY, new Contract(Capability.DESTROY,
            "Destroy synthetic resource after impact review", "explicitly approved destruction",
            "never a substitute for unlink", "immutable impact plan, backup evidence, separate approver",
            "irreversible in fixture", "exact resource and all approved relationships",
            "transactional tombstone, data removed, one receipt",
            "stale/expired plan refused", false,true,false,false,true));
        c.put(Capability.RAW_EXECUTE, new Contract(Capability.RAW_EXECUTE,
            "Arbitrary execution", "not offered", "never exposed in this lab",
            "unbounded", "unknown", "unknown", "unknown", "excluded",
            false,true,false,false,false));
        CATALOG = Collections.unmodifiableMap(c);
    }
    public static Contract contract(Capability id) { return CATALOG.get(Objects.requireNonNull(id)); }

    /** Discovery is a projection of a pre-authorized roster, not permission granting. */
    public static List<Contract> discover(Set<Capability> allowed, String term) {
        Objects.requireNonNull(allowed);
        if (term == null || term.length() > 80 || term.isBlank()) throw new IllegalArgumentException("term");
        String q = term.toLowerCase(Locale.ROOT);
        return CATALOG.values().stream().filter(c -> allowed.contains(c.capability()))
            .filter(c -> c.strategy() != Strategy.EXCLUDE)
            .filter(c -> c.purpose().toLowerCase(Locale.ROOT).contains(q)
                    || c.capability().name().toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    /** Restricted typed plan, NOT Code Mode JavaScript, an interpreter or a sandbox. */
    public record Step(Capability capability, int application) {}
    public static List<Step> admitReadPlan(Set<Capability> allowed, int exactApp, List<Step> proposed) {
        if (proposed == null || proposed.isEmpty() || proposed.size() > 3)
            throw new IllegalArgumentException("plan size");
        List<Step> plan = List.copyOf(proposed);
        for (Step s : plan) {
            Contract c = contract(s.capability());
            if (!allowed.contains(s.capability()) || !c.readOnly()
                    || c.strategy() == Strategy.EXCLUDE || s.application() != exactApp)
                throw new SecurityException("plan denied before any call");
        }
        return plan;
    }
}
