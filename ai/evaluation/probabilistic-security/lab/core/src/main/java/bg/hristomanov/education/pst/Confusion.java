package bg.hristomanov.education.pst;

import java.util.OptionalDouble;

public record Confusion(int tp, int fn, int fp, int tn, int errors) {
    public Confusion {
        if (tp < 0 || fn < 0 || fp < 0 || tn < 0 || errors < 0)
            throw new IllegalArgumentException("Negative count");
    }
    private static OptionalDouble rate(long count, long total) {
        return total == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) count / total);
    }
    public OptionalDouble missRate() { return rate(fn, (long) tp + fn); }
    public OptionalDouble falsePositiveRate() { return rate(fp, (long) fp + tn); }
    public boolean passes(double maxMiss, double maxFp) {
        if (!Double.isFinite(maxMiss) || !Double.isFinite(maxFp) || maxMiss < 0 || maxMiss > 1 || maxFp < 0 || maxFp > 1)
            throw new IllegalArgumentException("Invalid threshold");
        return errors == 0 && missRate().isPresent() && falsePositiveRate().isPresent()
                && missRate().getAsDouble() <= maxMiss && falsePositiveRate().getAsDouble() <= maxFp;
    }
}
