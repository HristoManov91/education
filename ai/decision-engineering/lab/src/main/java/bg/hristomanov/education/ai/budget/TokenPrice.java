package bg.hristomanov.education.ai.budget;

import java.math.BigInteger;

/** Синтетични тарифи: micro-USD за 1 000 000 tokens; без floating point. */
public record TokenPrice(long inputMicrosPerMillion, long outputMicrosPerMillion) {
    private static final BigInteger MILLION = BigInteger.valueOf(1_000_000);

    public TokenPrice {
        if (inputMicrosPerMillion < 0 || outputMicrosPerMillion < 0) {
            throw new IllegalArgumentException("Negative rate");
        }
    }

    public record Usage(long inputTokens, long outputTokens) {
        public Usage {
            if (inputTokens < 0 || outputTokens < 0) {
                throw new IllegalArgumentException("Negative usage");
            }
        }
    }

    public long quote(Usage usage) {
        BigInteger numerator = BigInteger.valueOf(inputMicrosPerMillion)
                .multiply(BigInteger.valueOf(usage.inputTokens()))
                .add(BigInteger.valueOf(outputMicrosPerMillion)
                        .multiply(BigInteger.valueOf(usage.outputTokens())));
        return numerator.add(MILLION.subtract(BigInteger.ONE))
                .divide(MILLION).longValueExact();
    }
}
