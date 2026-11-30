package bg.hristomanov.education.specification.search;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Internal, exclusive seek boundary for ORDER BY createdAt DESC, id ASC.
 * An HTTP token additionally needs scope/filter binding and integrity validation.
 */
public record PaymentCursor(LocalDateTime createdAt, long id) {
    public PaymentCursor {
        Objects.requireNonNull(createdAt, "createdAt");
        if (id <= 0) {
            throw new IllegalArgumentException("Positive payment id required");
        }
    }
}
