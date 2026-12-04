package bg.hristomanov.education.aisecurity.sandbox;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static bg.hristomanov.education.aisecurity.BoundaryPolicies.DataClass;
import static bg.hristomanov.education.aisecurity.sandbox.ArtifactHandoff.*;
import static org.junit.jupiter.api.Assertions.*;

class ArtifactHandoffTest {
    private static final byte[] CONTENT = "abc".getBytes(StandardCharsets.UTF_8);
    private static final String HASH = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private Metadata meta(String task, String producer, String recipient, String design, String head, DataClass label) {
        return new Metadata(task, producer, recipient, design, head, HASH, label);
    }

    private Metadata expected() { return meta("T1", "worker-a", "reviewer", "design-v2", "head-2", DataClass.INTERNAL); }

    @Test void exactApprovedArtifactAcceptedAtReceiverBoundary() {
        Metadata expected = expected();
        assertTrue(accepts(new Receipt(expected, DataClass.INTERNAL, 3), expected, CONTENT));
    }

    @Test void staleHeadDesignOrDifferentTaskRejectedEvenWithSameBytes() {
        Receipt receipt = new Receipt(expected(), DataClass.INTERNAL, 3);
        for (Metadata value : java.util.List.of(
                meta("T2", "worker-a", "reviewer", "design-v2", "head-2", DataClass.INTERNAL),
                meta("T1", "worker-a", "reviewer", "design-v1", "head-2", DataClass.INTERNAL),
                meta("T1", "worker-a", "reviewer", "design-v2", "head-1", DataClass.INTERNAL))) {
            assertFalse(accepts(receipt, value, CONTENT));
        }
    }

    @Test void unapprovedProducerOrRecipientRejected() {
        Receipt receipt = new Receipt(expected(), DataClass.INTERNAL, 3);
        assertFalse(accepts(receipt, meta("T1", "other", "reviewer", "design-v2", "head-2", DataClass.INTERNAL), CONTENT));
        assertFalse(accepts(receipt, meta("T1", "worker-a", "other", "design-v2", "head-2", DataClass.INTERNAL), CONTENT));
    }

    @Test void changedBytesMissingMetadataAndOversizedArtifactRejected() {
        Receipt receipt = new Receipt(expected(), DataClass.INTERNAL, 3);
        assertFalse(accepts(receipt, expected(), "abd".getBytes(StandardCharsets.UTF_8)));
        assertFalse(accepts(receipt, expected(), "abcd".getBytes(StandardCharsets.UTF_8)));
        assertFalse(accepts(receipt, null, CONTENT));
        assertFalse(accepts(receipt, expected(), null));
        assertFalse(accepts(new Receipt(expected(), DataClass.INTERNAL, 2), expected(), CONTENT));
    }

    @Test void classificationCannotBeDowngradedBySenderAndRecipientCeilingEnforced() {
        Receipt receipt = new Receipt(expected(), DataClass.PUBLIC, 3);
        assertFalse(accepts(receipt, expected(), CONTENT));
        assertFalse(accepts(receipt, meta("T1", "worker-a", "reviewer", "design-v2", "head-2", DataClass.PUBLIC), CONTENT));
    }
}
