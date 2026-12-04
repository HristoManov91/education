package bg.hristomanov.education.cleanai.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** The recipe policy is owned by the domain, not by an LLM prompt. */
public record Recipe(String title, Kind kind, List<String> ingredients, String directions) {
    public enum Kind { PASTA, PIZZA, OTHER }

    public Recipe {
        title = required(title, 120);
        Objects.requireNonNull(kind);
        ingredients = List.copyOf(ingredients);
        if (ingredients.isEmpty() || ingredients.size() > 32)
            throw new IllegalArgumentException("Invalid ingredient count");
        ingredients = ingredients.stream().map(value -> required(value, 120)).toList();
        directions = required(directions, 2000);
        // Deliberately narrow example business policy, not a universal culinary rule.
        if (kind == Kind.PIZZA && ingredients.stream()
                .map(s -> s.toLowerCase(Locale.ROOT)).anyMatch("pineapple"::equals))
            throw new IllegalArgumentException("Recipe violates the catalog's pizza policy");
    }

    private static String required(String value, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max)
            throw new IllegalArgumentException("Invalid recipe field");
        return value.strip();
    }
}
