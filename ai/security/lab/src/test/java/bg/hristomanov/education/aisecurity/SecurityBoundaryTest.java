package bg.hristomanov.education.aisecurity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static bg.hristomanov.education.aisecurity.BookingGateway.*;
import static bg.hristomanov.education.aisecurity.BoundaryPolicies.*;

class SecurityBoundaryTest {
    private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");
    private static final Actor ALICE = new Actor("A", "alice", Set.of(READ, CANCEL, "document:read"));
    private static final Actor BOB = new Actor("A", "bob", Set.of(READ, CANCEL, "document:read"));
    private static final Actor OTHER_TENANT = new Actor("B", "alice", Set.of(READ, CANCEL, "document:read"));
    private static final Actor READ_ONLY = new Actor("A", "alice", Set.of(READ));
    private MutableClock clock;
    private BookingGateway gateway;

    @BeforeEach void setUp() {
        clock = new MutableClock(NOW);
        gateway = new BookingGateway(clock,
                new Booking("A1", "A", "alice", NOW.plus(Duration.ofDays(2)), false, 1),
                new Booking("B1", "A", "bob", NOW.plus(Duration.ofDays(2)), false, 1),
                new Booking("SOON", "A", "alice", NOW.plus(Duration.ofHours(23)), false, 1),
                new Booking("EDGE", "A", "alice", NOW.plus(Duration.ofHours(24)), false, 1));
    }

    @Test void ownerCanRead() { assertEquals("A1", gateway.read(ALICE, "A1").id()); }
    @Test void foreignOwnerAndTenantCannotRead() {
        assertThrows(SecurityException.class, () -> gateway.read(BOB, "A1"));
        assertThrows(SecurityException.class, () -> gateway.read(OTHER_TENANT, "A1"));
        assertThrows(SecurityException.class, () -> gateway.read(ALICE, "B1"));
    }
    @Test void modelCannotExpandAuthority() {
        assertThrows(SecurityException.class, () -> gateway.requestCancellation(READ_ONLY, "A1"));
        assertThrows(SecurityException.class, () -> gateway.requestCancellation(ALICE, "B1"));
        assertThrows(SecurityException.class, () -> gateway.requestCancellation(null, "A1"));
        assertFalse(gateway.read(ALICE, "A1").cancelled());
        assertFalse(gateway.read(BOB, "B1").cancelled());
    }
    @Test void pendingHasNoSideEffectAndCannotBeApprovedByOtherUser() {
        var pending = gateway.requestCancellation(ALICE, "A1");
        assertFalse(gateway.read(ALICE, "A1").cancelled());
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(BOB, pending.id()));
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(OTHER_TENANT, pending.id()));
        assertFalse(gateway.read(ALICE, "A1").cancelled());
        assertTrue(gateway.approveAndCancel(ALICE, pending.id()).cancelled());
    }
    @Test void approvalIsSingleUseAndStaleGrantCannotChangeStateAgain() {
        var one = gateway.requestCancellation(ALICE, "A1");
        var two = gateway.requestCancellation(ALICE, "A1");
        gateway.approveAndCancel(ALICE, one.id());
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(ALICE, one.id()));
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(ALICE, two.id()));
        assertTrue(gateway.read(ALICE, "A1").cancelled());
        assertFalse(gateway.read(BOB, "B1").cancelled());
    }
    @Test void unknownAndExpiredApprovalDenied() {
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(ALICE, UUID.randomUUID()));
        var pending = gateway.requestCancellation(ALICE, "A1");
        clock.now = NOW.plus(Duration.ofMinutes(5));
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(ALICE, pending.id()));
        assertFalse(gateway.read(ALICE, "A1").cancelled());
    }
    @Test void rechecksPermissionAndBusinessTimeAtCommit() {
        assertThrows(SecurityException.class, () -> gateway.requestCancellation(ALICE, "SOON"));
        var pending = gateway.requestCancellation(ALICE, "A1");
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(READ_ONLY, pending.id()));
        assertFalse(gateway.read(ALICE, "A1").cancelled());
        var edge = gateway.requestCancellation(ALICE, "EDGE");
        clock.now = NOW.plusSeconds(1);
        assertThrows(SecurityException.class, () -> gateway.approveAndCancel(ALICE, edge.id()));
        assertFalse(gateway.read(ALICE, "EDGE").cancelled());
    }
    @Test void malformedModelArgumentsRejected() {
        assertThrows(SecurityException.class, () -> gateway.read(ALICE, "../A1"));
        assertThrows(IllegalArgumentException.class, () -> validate(new Proposal(null, "A1")));
        assertThrows(IllegalArgumentException.class, () -> validate(new Proposal(Intent.READ, "A1 extra")));
        assertEquals(new Proposal(Intent.READ, "A1"), validate(new Proposal(Intent.READ, "A1")));
    }
    private static SecretKeySpec key(byte value) {
        var data = new byte[32]; java.util.Arrays.fill(data, value);
        return new SecretKeySpec(data, "HmacSHA256");
    }
    @Test void hmacDetectsChangedRoleTextOrderAndTruncation() {
        var service = new ConversationIntegrity(Map.of("k1", key((byte) 1)), "k1");
        var m1 = new ConversationIntegrity.Message(ConversationIntegrity.Role.USER, "booking");
        var m2 = new ConversationIntegrity.Message(ConversationIntegrity.Role.ASSISTANT, "response");
        var original = service.sign("A", "alice", "C", 2, List.of(m1, m2));
        assertTrue(service.verify(original, "A", "alice", "C", 2));
        for (var altered : List.of(List.of(m2, m1), List.of(m1), List.of(m1,
                new ConversationIntegrity.Message(m2.role(), "changed")), List.of(m1,
                new ConversationIntegrity.Message(ConversationIntegrity.Role.TOOL, m2.text())))) {
            var tampered = new ConversationIntegrity.Snapshot("A", "alice", "C", 2, altered,
                    "k1", original.macHex());
            assertFalse(service.verify(tampered, "A", "alice", "C", 2));
        }
    }
    @Test void hmacRejectsTransplantAndRollbackWithTrustedRevision() {
        var service = new ConversationIntegrity(Map.of("k1", key((byte) 1)), "k1");
        var stored = service.sign("A", "alice", "C", 2, List.of());
        assertFalse(service.verify(stored, "A", "bob", "C", 2));
        assertFalse(service.verify(stored, "B", "alice", "C", 2));
        assertFalse(service.verify(stored, "A", "alice", "D", 2));
        assertFalse(service.verify(stored, "A", "alice", "C", 3));
        var forged = new ConversationIntegrity.Snapshot("B", "alice", "C", 2, List.of(), "k1", stored.macHex());
        assertFalse(service.verify(forged, "B", "alice", "C", 2));
    }
    @Test void hmacRotationAndMalformedTag() {
        var old = new ConversationIntegrity(Map.of("old", key((byte) 1)), "old");
        var stored = old.sign("A", "alice", "C", 1, List.of());
        var rotating = new ConversationIntegrity(Map.of("old", key((byte) 1), "new", key((byte) 2)), "new");
        assertTrue(rotating.verify(stored, "A", "alice", "C", 1));
        assertEquals("new", rotating.sign("A", "alice", "C", 2, List.of()).keyId());
        var retired = new ConversationIntegrity(Map.of("new", key((byte) 2)), "new");
        assertFalse(retired.verify(stored, "A", "alice", "C", 1));
        var malformed = new ConversationIntegrity.Snapshot("A", "alice", "C", 1, List.of(), "old", "z".repeat(64));
        assertFalse(rotating.verify(malformed, "A", "alice", "C", 1));
    }
    @Test void hmacRejectsMalformedUnicodeInsteadOfSigningReplacementBytes() {
        var service = new ConversationIntegrity(Map.of("k1", key((byte) 1)), "k1");
        var invalid = new ConversationIntegrity.Message(ConversationIntegrity.Role.USER, String.valueOf((char) 0xd800));
        assertThrows(IllegalArgumentException.class, () -> service.sign("A", "alice", "C", 1, List.of(invalid)));
        var valid = service.sign("A", "alice", "C", 1, List.of(
                new ConversationIntegrity.Message(ConversationIntegrity.Role.USER, "?")));
        var malformed = new ConversationIntegrity.Snapshot("A", "alice", "C", 1,
                List.of(invalid), "k1", valid.macHex());
        assertFalse(service.verify(malformed, "A", "alice", "C", 1));
    }
    @Test void signedContentCanStillBeUntrusted() {
        var service = new ConversationIntegrity(Map.of("k1", key((byte) 1)), "k1");
        var stored = service.sign("A", "alice", "C", 1,
                List.of(new ConversationIntegrity.Message(ConversationIntegrity.Role.USER, "fake policy")));
        assertTrue(service.verify(stored, "A", "alice", "C", 1));
        assertThrows(SecurityException.class, () -> gateway.requestCancellation(ALICE, "B1"));
    }
    private static DocumentGate.Document doc(String id, String tenant, String reader, String text) {
        return new DocumentGate.Document(id, tenant, Set.of(reader), text);
    }
    @Test void ingestionAndRetrievalFailNarrow() {
        var gate = new DocumentGate(text -> text.equals("synthetic hostile marker")
                ? DocumentGate.Verdict.QUARANTINE : DocumentGate.Verdict.ALLOW);
        assertEquals(DocumentGate.Status.INDEXED, gate.ingest(doc("1", "A", "alice", "policy"), true));
        gate.ingest(doc("2", "A", "bob", "policy"), true);
        gate.ingest(doc("3", "B", "alice", "policy"), true);
        assertEquals(DocumentGate.Status.QUARANTINED, gate.ingest(doc("4", "A", "alice", "synthetic hostile marker"), true));
        assertEquals(DocumentGate.Status.QUARANTINED, gate.ingest(doc("5", "A", "alice", "policy"), false));
        assertEquals(List.of("1"), gate.retrieve(ALICE, "policy").stream().map(DocumentGate.Document::id).toList());
        assertTrue(gate.retrieve(ALICE, "hostile").isEmpty());
        assertTrue(gate.retrieve(READ_ONLY, "policy").isEmpty());
    }
    @Test void unknownOrFailedScreeningAndOversizeQuarantined() {
        var unknown = new DocumentGate(text -> DocumentGate.Verdict.UNKNOWN);
        var failed = new DocumentGate(text -> { throw new IllegalStateException(); });
        var allow = new DocumentGate(text -> DocumentGate.Verdict.ALLOW);
        assertEquals(DocumentGate.Status.QUARANTINED, unknown.ingest(doc("1", "A", "alice", "policy"), true));
        assertEquals(DocumentGate.Status.QUARANTINED, failed.ingest(doc("1", "A", "alice", "policy"), true));
        assertEquals(DocumentGate.Status.QUARANTINED, allow.ingest(doc("1", "A", "alice", "x".repeat(20_001)), true));
    }
    @Test void scannerFalseNegativeDoesNotGrantAuthorization() {
        var gate = new DocumentGate(text -> DocumentGate.Verdict.ALLOW);
        gate.ingest(doc("1", "A", "alice", "synthetic hostile marker"), true);
        assertEquals(1, gate.retrieve(ALICE, "hostile").size());
        assertThrows(SecurityException.class, () -> gateway.requestCancellation(ALICE, "B1"));
        assertFalse(gateway.read(BOB, "B1").cancelled());
    }
    @Test void htmlTextEscapesMarkup() {
        assertEquals("&lt;img src=&quot;dummy&quot;&gt;&amp;&#39;", htmlText("<img src=\"dummy\">&'"));
    }
    @Test void approvedToolCannotSilentlyChangeDefinitionArtifactOrScopes() {
        var approved = new ToolGrant("demo", "read", "a", "d", Set.of(READ));
        assertTrue(BoundaryPolicies.approved(approved, approved));
        assertFalse(BoundaryPolicies.approved(approved, new ToolGrant("demo", "read", "b", "d", Set.of(READ))));
        assertFalse(BoundaryPolicies.approved(approved, new ToolGrant("demo", "read", "a", "e", Set.of(READ))));
        assertFalse(BoundaryPolicies.approved(approved, new ToolGrant("demo", "read", "a", "d", Set.of(READ, CANCEL))));
        assertFalse(BoundaryPolicies.approved(approved, null));
    }
    @Test void toxicFlowBlockedEvenWhenToolsIndividuallyApproved() {
        assertFalse(mayFlow(join(DataClass.PUBLIC, DataClass.SENSITIVE), Sink.EXTERNAL));
        assertFalse(mayFlow(DataClass.INTERNAL, Sink.EXTERNAL));
        assertFalse(mayFlow(null, Sink.EXTERNAL));
        assertTrue(mayFlow(DataClass.PUBLIC, Sink.EXTERNAL));
        assertTrue(mayFlow(DataClass.SENSITIVE, Sink.AUTHORIZED_INTERNAL));
    }
    @Test void budgetStopsRunawayAndDeadline() {
        var budget = new Budget(clock, NOW.plusSeconds(2), 1);
        budget.reserve();
        assertThrows(SecurityException.class, budget::reserve);
        var later = new Budget(clock, NOW.plusSeconds(1), 10);
        clock.now = NOW.plusSeconds(1);
        assertThrows(SecurityException.class, later::reserve);
    }
    private static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant now) { this.now = now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
