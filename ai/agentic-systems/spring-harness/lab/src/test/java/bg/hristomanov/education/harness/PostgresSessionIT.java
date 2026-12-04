package bg.hristomanov.education.harness;

import bg.hristomanov.education.agentic.ApprovalWorkflow;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolCallConfirmationRequiredException;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallDecision;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.EventQuery;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class PostgresSessionIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private DataSource source() {
        return new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private AnnotationConfigApplicationContext start() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.registerBean(DataSource.class, this::source);
        context.registerBean(SessionService.class, () -> DefaultSessionService.builder()
                .sessionRepository(JdbcSessionRepository.builder().dataSource(context.getBean(DataSource.class)).build())
                .build());
        context.refresh();
        return context;
    }

    @BeforeEach void schema() {
        DataSource ds = source();
        new ResourceDatabasePopulator(new ClassPathResource(
                "org/springframework/ai/session/jdbc/schema-postgresql.sql")).execute(ds);
        new JdbcTemplate(ds).execute("DELETE FROM AI_SESSION");
    }

    @Test void compactionSurvivesActualContextRestartAndRecallRetainsArchivedTurns() {
        try (AnnotationConfigApplicationContext first = start()) {
            SessionService service = first.getBean(SessionService.class);
            SessionContractTest.seed(service, "fixture");
            SessionContractTest.compactAndCheck(service, "fixture");
        }
        try (AnnotationConfigApplicationContext second = start()) {
            SessionService service = second.getBean(SessionService.class);
            assertEquals(6, service.getActiveMessages("fixture").size());
            assertEquals("lookup P1", service.getActiveMessages("fixture").getFirst().getText());
            assertEquals("old invoice AX-42", service.searchEvents("fixture", EventQuery.keyword("AX-42"))
                    .getFirst().getMessage().getText());
            assertEquals(8, service.getMessages("fixture").size());
        }
    }

    @Test void eventIdReplayDoesNotDuplicateOrAdvanceVersionAfterRestart() {
        SessionEvent event = SessionEvent.builder().id("stable-id").sessionId("fixture")
                .message(new UserMessage("one")).build();
        long committed;
        try (AnnotationConfigApplicationContext first = start()) {
            SessionService service = first.getBean(SessionService.class);
            service.create(CreateSessionRequest.builder().id("fixture").build());
            service.appendEvent(event);
            committed = service.getEventVersion("fixture");
        }
        try (AnnotationConfigApplicationContext second = start()) {
            SessionService service = second.getBean(SessionService.class);
            service.appendEvent(event);
            assertEquals(committed, service.getEventVersion("fixture"));
            assertEquals(1, service.getEvents("fixture").size());
        }
    }

    @Test void concurrentVersionCheckedAppendsHaveExactlyOneWinner() throws Exception {
        try (AnnotationConfigApplicationContext context = start();
             ExecutorService executor = Executors.newFixedThreadPool(2)) {
            SessionService service = context.getBean(SessionService.class);
            service.create(CreateSessionRequest.builder().id("fixture").build());
            long expected = service.getEventVersion("fixture");
            CountDownLatch start = new CountDownLatch(1);
            Future<Boolean> one = executor.submit(() -> {
                start.await(); return service.appendEvents("fixture", List.of(SessionEvent.builder()
                        .id("a").sessionId("fixture").message(new UserMessage("A")).build()), expected);
            });
            Future<Boolean> two = executor.submit(() -> {
                start.await(); return service.appendEvents("fixture", List.of(SessionEvent.builder()
                        .id("b").sessionId("fixture").message(new UserMessage("B")).build()), expected);
            });
            start.countDown();
            assertNotEquals(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
            assertEquals(expected + 1, service.getEventVersion("fixture"));
            assertEquals(1, service.getEvents("fixture").size());
        }
    }

    @Test void persistedMetadataIsRecheckedBeforeRecallAfterRestart() {
        SessionBoundary.Identity owner = new SessionBoundary.Identity("tenant-a", "alice");
        String id;
        try (AnnotationConfigApplicationContext first = start()) {
            SessionService service = first.getBean(SessionService.class);
            id = new SessionBoundary(service).create(owner).id();
            service.appendMessage(id, new UserMessage("private fixture"));
        }
        try (AnnotationConfigApplicationContext second = start()) {
            SessionBoundary boundary = new SessionBoundary(second.getBean(SessionService.class));
            assertEquals(1, boundary.recall(owner, id, "fixture").size());
            assertThrows(SecurityException.class, () -> boundary.recall(
                    new SessionBoundary.Identity("tenant-b", "alice"), id, "fixture"));
        }
    }
    public static final class ApprovalTool {
        private final ApprovalWorkflow workflow;
        private final ApprovalWorkflow.Identity actor;
        ApprovalTool(ApprovalWorkflow workflow,
                     ApprovalWorkflow.Identity actor) {
            this.workflow = workflow;
            this.actor = actor;
        }

        @Tool(name = "confirm_quote",
                description = "Apply the stored synthetic approval", requiresConfirmation = true)
        public String confirm(String proposal) {
            if (!"w1".equals(proposal)) throw new IllegalArgumentException("Unexpected proposal");
            // Event ID, revision and amount come from the trusted approval fixture, not model arguments.
            return workflow.approve(actor, proposal,
                    new ApprovalWorkflow.Approval(
                            "approval-event-1", 2, 14900, true)).name();
        }
    }

    private Prompt approvalPrompt(
            UserMessage user, ApprovalTool tool) {
        return new Prompt(List.of(user),
                ToolCallingChatOptions.builder().toolCallbacks(
                        MethodToolCallbackProvider.builder()
                                .toolObjects(tool).build().getToolCallbacks()).build());
    }

    private ChatResponse response(
            AssistantMessage message) {
        return new ChatResponse(List.of(
                new Generation(message)));
    }

    private ApprovalWorkflow approvalWorkflow(DataSource ds) {
        return new ApprovalWorkflow(new JdbcTemplate(ds),
                new TransactionTemplate(
                        new DataSourceTransactionManager(ds)));
    }

    @Test void persistedToolConfirmationResumesThroughExistingTransactionalApprovalWithoutDuplicateEffect() {
        DataSource ds = source();
        JdbcTemplate db = new JdbcTemplate(ds);
        db.execute("DROP TABLE IF EXISTS aa_outbox, aa_effect, aa_inbox, aa_workflow");
        new ResourceDatabasePopulator(new ClassPathResource(
                "education/agentic/approval-schema.sql")).execute(ds);
        ApprovalWorkflow.Identity owner =
                new ApprovalWorkflow.Identity("tenant-a", "alice");
        UserMessage user = new UserMessage("Confirm stored quote");
        AssistantMessage pending =
                AssistantMessage.builder().content("")
                        .toolCalls(List.of(new AssistantMessage.ToolCall(
                                "confirm-1", "function", "confirm_quote", "{\"proposal\":\"w1\"}"))).build();
        try (AnnotationConfigApplicationContext first = start()) {
            SessionService sessions = first.getBean(SessionService.class);
            sessions.create(CreateSessionRequest.builder().id("approval-fixture").build());
            ApprovalWorkflow service =
                    approvalWorkflow(first.getBean(DataSource.class));
            service.create(owner, "w1", 2, 14900);
            ToolCallingManager manager =
                    ToolCallingManager.builder().resolutionFallbackEnabled(false).build();
            assertThrows(ToolCallConfirmationRequiredException.class,
                    () -> manager.executeToolCalls(approvalPrompt(user, new ApprovalTool(service, owner)), response(pending)));
            sessions.appendMessage("approval-fixture", user);
            sessions.appendMessage("approval-fixture", pending);
            assertEquals(0L, db.queryForObject("SELECT count(*) FROM aa_effect", Long.class));
        }
        try (AnnotationConfigApplicationContext second = start()) {
            SessionService sessions = second.getBean(SessionService.class);
            ApprovalWorkflow service =
                    approvalWorkflow(second.getBean(DataSource.class));
            assertThrows(SecurityException.class, () -> service.load(
                    new ApprovalWorkflow.Identity("tenant-b", "alice"), "w1"));
            assertEquals(14900, service.load(owner, "w1").cents());
            List<Message> stored = sessions.getMessages("approval-fixture");
            UserMessage storedUser = assertInstanceOf(UserMessage.class, stored.getFirst());
            AssistantMessage storedReply = assertInstanceOf(
                    AssistantMessage.class, stored.getLast());
            assertEquals("confirm-1", storedReply.getToolCalls().getFirst().id());
            ToolCallDecisions decision =
                    ToolCallDecisions.of(
                            ToolCallDecision.allow("confirm-1"));
            Prompt original = approvalPrompt(storedUser, new ApprovalTool(service, owner));
            for (String expected : List.of("APPLIED", "REPLAY")) {
                ToolExecutionResult result =
                        ToolCallingManager.builder().resolutionFallbackEnabled(false)
                                .build().executeToolCalls(original, response(storedReply), decision);
                ToolResponseMessage last = assertInstanceOf(
                        ToolResponseMessage.class, result.conversationHistory().getLast());
                assertTrue(last.getResponses().getFirst().responseData().contains(expected));
            }
            assertEquals(1L, db.queryForObject("SELECT count(*) FROM aa_effect", Long.class));
            assertEquals(1L, db.queryForObject("SELECT count(*) FROM aa_inbox", Long.class));
            assertEquals(1L, db.queryForObject("SELECT count(*) FROM aa_outbox", Long.class));
            assertEquals(ApprovalWorkflow.Status.ACCEPTED,
                    service.load(owner, "w1").status());
        }
    }

}
