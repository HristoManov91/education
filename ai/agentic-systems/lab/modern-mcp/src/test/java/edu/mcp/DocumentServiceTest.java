package edu.mcp;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class DocumentServiceTest {
    private static final DocumentService.Actor ALICE_READ =
            new DocumentService.Actor("alice", Set.of("SCOPE_reports.read"));
    private static final DocumentService.Actor ALICE_WRITE =
            new DocumentService.Actor("alice", Set.of("SCOPE_reports.read", "SCOPE_reports.write"));
    private static final DocumentService.Actor BOB_READ =
            new DocumentService.Actor("bob", Set.of("SCOPE_reports.read"));

    @Test void catalogReturnsOnlyBoundedSummaries() {
        DocumentService service = new DocumentService();
        assertEquals(List.of(new DocumentService.Summary("D-1", "Draft")), service.list(ALICE_READ, 1));
        assertEquals(List.of(new DocumentService.Summary("D-1", "Draft"),
                new DocumentService.Summary("D-2", "Review")), service.list(ALICE_READ, 5));
        assertEquals(List.of(new DocumentService.Summary("D-3", "Other")), service.list(BOB_READ, 5));
        assertThrows(IllegalArgumentException.class, () -> service.list(ALICE_READ, 0));
        assertThrows(IllegalArgumentException.class, () -> service.list(ALICE_READ, 6));
        assertThrows(SecurityException.class, () -> service.list(null, 1));
    }

    @Test void writeRequiresScopeAndOwnershipBeforeEffect() {
        DocumentService service = new DocumentService();
        List<DocumentService.Summary> aliceBefore = service.list(ALICE_READ, 5);
        List<DocumentService.Summary> bobBefore = service.list(BOB_READ, 5);
        assertEquals(DocumentService.RenameResult.DENIED, service.rename(ALICE_READ, "D-1", "Approved"));
        assertEquals(DocumentService.RenameResult.DENIED, service.rename(ALICE_WRITE, "D-3", "Approved"));
        assertEquals(aliceBefore, service.list(ALICE_READ, 5));
        assertEquals(bobBefore, service.list(BOB_READ, 5));
        assertTrue(service.audit().isEmpty());

        assertEquals(DocumentService.RenameResult.UPDATED, service.rename(ALICE_WRITE, "D-1", "Approved"));
        assertEquals(new DocumentService.Summary("D-1", "Approved"), service.list(ALICE_READ, 1).getFirst());
        assertEquals(List.of(new DocumentService.Audit("alice", "D-1", "rename")), service.audit());
        assertEquals(DocumentService.RenameResult.UNCHANGED, service.rename(ALICE_WRITE, "D-1", "Approved"));
        assertEquals(1, service.audit().size());
        assertEquals(bobBefore, service.list(BOB_READ, 5));
    }

    @Test void invalidInputLeavesStateUnchanged() {
        DocumentService service = new DocumentService();
        List<DocumentService.Summary> before = service.list(ALICE_READ, 5);
        for (String invalid : List.of("", " ", "x".repeat(81), "line\nbreak")) {
            assertEquals(DocumentService.RenameResult.INVALID, service.rename(ALICE_WRITE, "D-1", invalid));
        }
        assertEquals(DocumentService.RenameResult.INVALID, service.rename(ALICE_WRITE, "D-1", null));
        assertEquals(before, service.list(ALICE_READ, 5));
        assertTrue(service.audit().isEmpty());
    }
}
