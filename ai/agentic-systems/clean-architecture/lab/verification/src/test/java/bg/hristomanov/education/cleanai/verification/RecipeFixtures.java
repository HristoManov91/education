package bg.hristomanov.education.cleanai.verification;

import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.domain.Recipe;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import javax.imageio.ImageIO;

final class RecipeFixtures {
    private RecipeFixtures() {}

    static final Recipe PASTA = new Recipe("Tomato pasta", Recipe.Kind.PASTA,
            List.of("pasta", "tomato"), "Boil pasta. Add tomato.");
    static final Recipe PIZZA = new Recipe("Tomato pizza", Recipe.Kind.PIZZA,
            List.of("dough", "tomato"), "Bake.");
    static final String PASTA_JSON = """
            {"title":"Tomato pasta","kind":"PASTA","ingredients":["pasta","tomato"],
             "directions":"Boil pasta. Add tomato."}
            """;
    static final String PIZZA_JSON = """
            {"directions":"Bake.","ingredients":["dough","tomato"],"kind":"PIZZA","title":"Tomato pizza"}
            """;

    static RecipeDocument image(String label) { return png(480, 80, label); }

    static RecipeDocument png(int width, int height, String label) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, width, height);
            graphics.setColor(Color.BLACK);
            graphics.drawString(label, 10, 25);
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "png", bytes)) throw new IllegalStateException("PNG encoder missing");
            return new RecipeDocument(bytes.toByteArray(), "image/png");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
