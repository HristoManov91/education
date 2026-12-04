package bg.hristomanov.education.aisecurity.sandbox;

import bg.hristomanov.education.aisecurity.BoundaryPolicies.DataClass;
import java.util.Objects;

/** Acceptance of bytes at a trusted boundary, not authorization to execute artifact content. */
public final class ArtifactHandoff {
    private ArtifactHandoff() {}
    public record Metadata(String task, String producer, String recipient, String designRevision,
                           String head, String digest, DataClass classification) {
        public Metadata {
            for (String value : new String[]{task, producer, recipient, designRevision, head, digest}) {
                if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing metadata");
            }
            Objects.requireNonNull(classification);
        }
    }
    /** Expected metadata originates from approved design/producer attestation and receiving policy. */
    public record Receipt(Metadata expected, DataClass maximumClass, int maxBytes) {
        public Receipt {
            Objects.requireNonNull(expected); Objects.requireNonNull(maximumClass);
            if (maxBytes < 0) throw new IllegalArgumentException("Invalid bound");
        }
    }

    public static boolean accepts(Receipt receipt, Metadata observed, byte[] content) {
        Objects.requireNonNull(receipt);
        if (observed == null || content == null || content.length > receipt.maxBytes()) return false;
        return receipt.expected().equals(observed)
                && observed.classification().ordinal() <= receipt.maximumClass().ordinal()
                && observed.digest().equals(SandboxAdmission.digest(content));
    }
}
