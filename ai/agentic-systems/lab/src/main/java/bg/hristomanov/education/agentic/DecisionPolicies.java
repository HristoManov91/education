package bg.hristomanov.education.agentic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Probabilities and quality scores are inputs, not authority. All numbers are fixtures. */
public final class DecisionPolicies {
    private DecisionPolicies() {}

    public enum Specialist { BILLING, SUPPORT, SALES }
    public enum Model { BASE, ENHANCED }
    public enum Stop { QUALITY_REACHED, BUDGET, ITERATIONS }
    public record Label(boolean expected, double probability) {}
    public record Confusion(int tp, int fp, int fn, int tn) {
        public double precision() { return tp + fp == 0 ? Double.NaN : (double) tp / (tp + fp); }
        public double recall() { return tp + fn == 0 ? Double.NaN : (double) tp / (tp + fn); }
    }

    public static List<Specialist> route(Map<Specialist, Double> probabilities,
                                         Set<Specialist> allowed, double threshold) {
        threshold(threshold);
        if (!probabilities.keySet().equals(Set.of(Specialist.values()))) {
            throw new IllegalArgumentException("Missing/extra score");
        }
        probabilities.values().forEach(DecisionPolicies::probability);
        return allowed.stream().filter(s -> probabilities.get(s) >= threshold).sorted().toList();
    }

    public static Confusion evaluate(List<Label> labels, double threshold) {
        threshold(threshold);
        int tp = 0, fp = 0, fn = 0, tn = 0;
        for (Label label : labels) {
            probability(label.probability());
            boolean selected = label.probability() >= threshold;
            if (label.expected() && selected) tp++;
            else if (!label.expected() && selected) fp++;
            else if (label.expected()) fn++;
            else tn++;
        }
        return new Confusion(tp, fp, fn, tn);
    }

    /** Three named, independent fixture dimensions. Scores are tenths, 0..100. */
    public static int sumScores(Map<String, Integer> scores) {
        if (!scores.keySet().equals(Set.of("style", "originality", "engagement"))) {
            throw new IllegalArgumentException("Missing/extra critic");
        }
        int total = 0;
        for (int score : scores.values()) {
            if (score < 0 || score > 100) throw new IllegalArgumentException("Invalid score");
            total += score;
        }
        return total;
    }

    public record Review(int scoreSum, boolean verified) {
        public Review {
            if (scoreSum < 0 || scoreSum > 300) throw new IllegalArgumentException("Invalid score");
        }
    }
    public record EditingResult(Stop stop, List<Model> edits, long spent, Review last) {}

    @FunctionalInterface public interface Editor { Review edit(Model model, int iteration); }

    /**
     * No inference: each fixture edit price covers one entire edit+critique round.
     * Thresholds 7.8 and 8.5 are from the talk, not general recommendations.
     */
    public static EditingResult revise(Review initial, int maxEdits, long budget,
                                       long baseCost, long enhancedCost, Editor editor) {
        if (maxEdits < 0 || budget < 0 || baseCost <= 0 || enhancedCost <= 0) {
            throw new IllegalArgumentException("Invalid limit");
        }
        Review last = java.util.Objects.requireNonNull(initial);
        List<Model> edits = new ArrayList<>();
        long spent = 0;
        while (true) {
            if (last.scoreSum() >= 255 && last.verified()) {
                return new EditingResult(Stop.QUALITY_REACHED, List.copyOf(edits), spent, last);
            }
            if (edits.size() >= maxEdits) return new EditingResult(Stop.ITERATIONS, List.copyOf(edits), spent, last);
            Model model = last.scoreSum() >= 234 ? Model.ENHANCED : Model.BASE;
            long cost = model == Model.BASE ? baseCost : enhancedCost;
            if (cost > budget - spent) return new EditingResult(Stop.BUDGET, List.copyOf(edits), spent, last);
            spent += cost;
            edits.add(model);
            last = java.util.Objects.requireNonNull(editor.edit(model, edits.size()));
        }
    }

    private static void threshold(double value) {
        if (!Double.isFinite(value) || value <= 0 || value >= 1) throw new IllegalArgumentException("Invalid threshold");
    }
    private static void probability(double value) {
        if (!Double.isFinite(value) || value < 0 || value > 1) throw new IllegalArgumentException("Invalid probability");
    }
}
