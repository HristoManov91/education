package bg.hristomanov.education.harness;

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
}
