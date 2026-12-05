package bg.hristomanov.education.pst;

import java.util.*;

/** Matched synthetic binary outcomes; does not decide whether a real system is fair. */
public final class PairedBias {
    private PairedBias() {}
    public record Pair(String id, boolean aAccepted, boolean bAccepted) {}
    public record Summary(int n, int aOnly, int bOnly, double aRate, double bRate, double gap, double exactP) {}
    public static Summary compare(List<Pair> pairs) {
        if (pairs == null || pairs.isEmpty() || pairs.size() > 100_000)
            throw new IllegalArgumentException("No valid pairs");
        Set<String> ids = new HashSet<>();
        int a = 0, b = 0, aOnly = 0, bOnly = 0;
        for (Pair p : pairs) {
            if (p == null || p.id() == null || p.id().isBlank() || !ids.add(p.id()))
                throw new IllegalArgumentException("Invalid pair ID");
            if (p.aAccepted()) a++;
            if (p.bAccepted()) b++;
            if (p.aAccepted() && !p.bAccepted()) aOnly++;
            if (!p.aAccepted() && p.bAccepted()) bOnly++;
        }
        int discordant = aOnly + bOnly;
        double exactP = discordant == 0 ? 1 : Math.min(1, 2 * Math.exp(
                RiskBounds.logCdf(Math.min(aOnly, bOnly), discordant, .5)));
        return new Summary(pairs.size(), aOnly, bOnly, a/(double)pairs.size(), b/(double)pairs.size(),
                (a-b)/(double)pairs.size(), exactP);
    }
}
