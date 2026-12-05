package bg.hristomanov.education.pst;

/** Fixed-n one-sided exact binomial upper limit. No claim of IID from IDs alone. */
public final class RiskBounds {
    private RiskBounds() {}
    public static double upper(int failures, int n, double confidence) {
        if (n <= 0 || n > 100_000 || failures < 0 || failures > n
                || !Double.isFinite(confidence) || confidence <= 0 || confidence >= 1)
            throw new IllegalArgumentException("Invalid binomial design");
        if (failures == n) return 1;
        double alpha = 1 - confidence;
        if (failures == 0) return -Math.expm1(Math.log(alpha) / n);
        double lo = 0, hi = 1;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2;
            if (logCdf(failures, n, mid) > Math.log(alpha)) lo = mid;
            else hi = mid;
        }
        return hi;
    }
    // Log-sum-exp recurrence avoids underflow of individual binomial terms.
    static double logCdf(int k, int n, double p) {
        if (p <= 0 || k >= n) return 0;
        if (p >= 1) return Double.NEGATIVE_INFINITY;
        double term = n * Math.log1p(-p), sum = term;
        double odds = Math.log(p) - Math.log1p(-p);
        for (int i = 1; i <= k; i++) {
            term += Math.log(n - i + 1.0) - Math.log(i) + odds;
            double max = Math.max(sum, term);
            sum = max + Math.log1p(Math.exp(Math.min(sum, term) - max));
        }
        return Math.min(0, sum);
    }
    public static int zeroFailureSamples(double risk, double confidence) {
        if (!Double.isFinite(risk) || risk <= 0 || risk >= 1)
            throw new IllegalArgumentException("Invalid risk");
        if (!Double.isFinite(confidence) || confidence <= 0 || confidence >= 1)
            throw new IllegalArgumentException("Invalid confidence");
        double estimate = Math.ceil(Math.log1p(-confidence) / Math.log1p(-risk));
        if (estimate > 100_000) throw new IllegalArgumentException("Design exceeds lab limit");
        int n = Math.max(1, (int) estimate);
        while (upper(0, n, confidence) > risk) n++;
        while (n > 1 && upper(0, n - 1, confidence) <= risk) n--;
        return n;
    }
}
