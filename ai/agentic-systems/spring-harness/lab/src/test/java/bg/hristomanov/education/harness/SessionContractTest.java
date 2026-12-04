package bg.hristomanov.education.harness;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.EventQuery;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import static org.junit.jupiter.api.Assertions.*;

class SessionContractTest {
    static SessionService memory() {
        return DefaultSessionService.builder().sessionRepository(InMemorySessionRepository.builder().build()).build();
    }

    static void seed(SessionService service, String id) {
        service.create(CreateSessionRequest.builder().id(id).build());
        service.appendMessage(id, new UserMessage("old invoice AX-42"));
        service.appendMessage(id, new AssistantMessage("noted"));
        service.appendMessage(id, new UserMessage("lookup P1"));
        service.appendMessage(id, AssistantMessage.builder().content("").toolCalls(List.of(
                new AssistantMessage.ToolCall("c1", "function", "lookup", "{\"product\":\"P1\"}"))).build());
        service.appendMessage(id, ToolResponseMessage.builder().responses(List.of(
                new ToolResponseMessage.ToolResponse("c1", "lookup", "14900"))).build());
        service.appendMessage(id, new AssistantMessage("EUR 149.00"));
        service.appendMessage(id, new UserMessage("thanks"));
        service.appendMessage(id, new AssistantMessage("welcome"));
    }

    static void compactAndCheck(SessionService service, String id) {
        List<SessionEvent> before = service.getEvents(id);
        assertEquals(8, before.size());
        assertFalse(service.compact(id, new TurnCountTrigger(2),
                WindowCompactionStrategy.builder().lastTurns(2).build()).isUnchanged());
        List<SessionEvent> full = service.getEvents(id);
        assertEquals(before.stream().map(SessionEvent::getId).toList(),
                full.subList(0, 8).stream().map(SessionEvent::getId).toList());
        assertTrue(full.size() > before.size());
        assertEquals(6, service.getActiveMessages(id).size());
        assertEquals("lookup P1", service.getActiveMessages(id).getFirst().getText());
        AssistantMessage assistant = assertInstanceOf(AssistantMessage.class, service.getActiveMessages(id).get(1));
        ToolResponseMessage result = assertInstanceOf(ToolResponseMessage.class, service.getActiveMessages(id).get(2));
        assertEquals(assistant.getToolCalls().getFirst().id(), result.getResponses().getFirst().id());
        assertEquals("old invoice AX-42", service.searchEvents(id, EventQuery.keyword("AX-42"))
                .getFirst().getMessage().getText());
    }

    @Test void turnCompactionPreservesToolPairAndOriginalHistory() {
        SessionService service = memory();
        seed(service, "fixture");
        compactAndCheck(service, "fixture");
    }

    @Test void scopedRecallCannotReadAnotherTenantOrSubject() {
        SessionService service = memory();
        SessionBoundary boundary = new SessionBoundary(service);
        SessionBoundary.Identity owner = new SessionBoundary.Identity("tenant-a", "alice");
        String id = boundary.create(owner).id();
        service.appendMessage(id, new UserMessage("private order 42"));
        assertEquals(1, boundary.recall(owner, id, "42").size());
        assertThrows(SecurityException.class, () -> boundary.recall(
                new SessionBoundary.Identity("tenant-b", "alice"), id, "42"));
        assertThrows(SecurityException.class, () -> boundary.recall(
                new SessionBoundary.Identity("tenant-a", "bob"), id, "42"));
    }

    @Test void staleVersionBatchDoesNotAppend() {
        SessionService service = memory();
        service.create(CreateSessionRequest.builder().id("fixture").build());
        long old = service.getEventVersion("fixture");
        service.appendMessage("fixture", new UserMessage("first"));
        SessionEvent candidate = SessionEvent.builder().id("candidate").sessionId("fixture")
                .message(new AssistantMessage("second")).build();
        assertFalse(service.appendEvents("fixture", List.of(candidate), old));
        assertEquals(1, service.getEvents("fixture").size());
        assertTrue(service.appendEvents("fixture", List.of(candidate), service.getEventVersion("fixture")));
        assertEquals(2, service.getEvents("fixture").size());
    }
}
