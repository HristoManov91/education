package bg.hristomanov.education.cleanai.adapterai;

import bg.hristomanov.education.cleanai.application.RecipeDocument;
import bg.hristomanov.education.cleanai.port.out.RecipeExtractionPort.ExtractionFailed;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Bounded PNG fixture decoder, not a production image-sanitization sandbox. */
final class PngInput {
    private PngInput() {}

    static void validate(RecipeDocument document) {
        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(
                new ByteArrayInputStream(document.bytes()))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new ExtractionFailed();
            ImageReader reader = readers.next();
            try {
                if (!"png".equalsIgnoreCase(reader.getFormatName())) throw new ExtractionFailed();
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 2048 || height > 2048)
                    throw new ExtractionFailed();
                if (reader.read(0) == null) throw new ExtractionFailed();
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException invalid) {
            throw new ExtractionFailed();
        }
    }
}
