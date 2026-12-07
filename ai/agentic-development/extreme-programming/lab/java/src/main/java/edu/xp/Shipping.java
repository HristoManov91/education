package edu.xp;

import java.util.Map;
import java.util.function.IntUnaryOperator;

public final class Shipping {
    private Shipping() {}
    public enum Mode { DELIVERY, PICKUP }
    public static int direct(int cents) {
        if (cents < 0) throw new IllegalArgumentException("negative amount");
        return cents < 1000 ? 100 : 0;
    }
    // Intentionally speculative registry: exactly one existing policy.
    public static final class Registry {
        private final Map<String, IntUnaryOperator> policies = Map.of("delivery", Shipping::direct);
        public int fee(int cents) { return policies.get("delivery").applyAsInt(cents); }
    }
    public static int evolved(int cents, Mode mode) {
        if (cents < 0) throw new IllegalArgumentException("negative amount");
        if (mode == null) throw new IllegalArgumentException("mode required");
        return switch (mode) {
            case DELIVERY -> direct(cents);
            case PICKUP -> 0;
        };
    }
}
