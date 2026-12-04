package bg.hristomanov.education.ai.budget;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Normalized mutually exclusive token buckets; adapters must map provider billing semantics. */
public record CacheTokenPrice(long freshRate, long readRate, long writeRate, long outputRate) {
    private static final BigInteger MILLION = BigInteger.valueOf(1_000_000);

    public CacheTokenPrice {
        if (freshRate < 0 || readRate < 0 || writeRate < 0 || outputRate < 0) {
            throw new IllegalArgumentException("Negative rate");
        }
    }

    public record Usage(long fresh, long read, long write, long output) {
        public Usage {
            if (fresh < 0 || read < 0 || write < 0 || output < 0) throw new IllegalArgumentException("Negative usage");
        }
        public BigInteger input() {
            return BigInteger.valueOf(fresh).add(BigInteger.valueOf(read)).add(BigInteger.valueOf(write));
        }
    }

    /** Cache metadata is an estimate, never proof that the next provider request will hit. */
    public record Key(String endpoint, String scope, String prefixVersion) {
        public Key {
            BudgetLedger.requireText(endpoint);
            BudgetLedger.requireText(scope);
            BudgetLedger.requireText(prefixVersion);
        }
    }

    public record Hint(Key key, Instant expiresAt, long readTokens) {
        public Hint {
            Objects.requireNonNull(key);
            Objects.requireNonNull(expiresAt);
            if (readTokens < 0) throw new IllegalArgumentException("Negative cached tokens");
        }
    }

    public record Plan(CacheTokenPrice price, Usage expected) {
        public Plan {
            Objects.requireNonNull(price);
            Objects.requireNonNull(expected);
        }
        public long expectedCost(TokenPrice.Usage cap) {
            if (expected.input().compareTo(BigInteger.valueOf(cap.inputTokens())) > 0
                    || expected.output() > cap.outputTokens()) {
                throw new IllegalArgumentException("Estimate exceeds task cap");
            }
            return price.quote(expected);
        }
        public long reserveCost(TokenPrice.Usage cap) { return price.worstCase(cap); }
    }

    public long quote(Usage usage) {
        BigInteger amount = product(freshRate, usage.fresh()).add(product(readRate, usage.read()))
                .add(product(writeRate, usage.write())).add(product(outputRate, usage.output()));
        return ceil(amount);
    }

    // tag::cache-cap[]
    public long worstCase(TokenPrice.Usage cap) {
        long maximumInputRate = Math.max(freshRate, Math.max(readRate, writeRate));
        return ceil(product(maximumInputRate, cap.inputTokens())
                .add(product(outputRate, cap.outputTokens())));
    }
    // end::cache-cap[]

    public static Usage estimate(Key key, Instant now, TokenPrice.Usage cap, Optional<Hint> hint) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(now);
        long read = hint.filter(h -> h.key().equals(key) && now.isBefore(h.expiresAt()))
                .map(h -> Math.min(h.readTokens(), cap.inputTokens())).orElse(0L);
        return new Usage(cap.inputTokens() - read, read, 0, cap.outputTokens());
    }

    private static BigInteger product(long rate, long count) {
        return BigInteger.valueOf(rate).multiply(BigInteger.valueOf(count));
    }

    private static long ceil(BigInteger amount) {
        return amount.add(MILLION.subtract(BigInteger.ONE)).divide(MILLION).longValueExact();
    }
}
