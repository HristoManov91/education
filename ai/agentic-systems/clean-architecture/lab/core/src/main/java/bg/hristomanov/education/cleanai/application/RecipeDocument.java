package bg.hristomanov.education.cleanai.application;

import java.util.Objects;

/** A bounded, immutable input. Actual image decoding belongs to an outside adapter. */
public record RecipeDocument(byte[] bytes, String mimeType) {
    public static final int MAX_BYTES = 512 * 1024;

    public RecipeDocument {
        Objects.requireNonNull(bytes);
        if (!"image/png".equals(mimeType) || bytes.length == 0 || bytes.length > MAX_BYTES)
            throw new IllegalArgumentException("Unsupported or oversized document");
        bytes = bytes.clone();
    }

    @Override public byte[] bytes() { return bytes.clone(); }
}
