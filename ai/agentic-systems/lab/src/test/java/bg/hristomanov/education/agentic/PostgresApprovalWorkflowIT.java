package bg.hristomanov.education.agentic;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import static bg.hristomanov.education.agentic.ApprovalWorkflow.*;
import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class PostgresApprovalWorkflowIT {
    @Container static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static final Identity OWNER = new Identity("tenant-a", "alice");
    private static final Approval ACCEPT = new Approval("event-1", 2, 14900, true);

    @SpringBootConfiguration
    @EnableAutoConfiguration
    public static class App {
        @Bean ApprovalWorkflow workflow(JdbcTemplate db, PlatformTransactionManager manager) {
            return new ApprovalWorkflow(db, new TransactionTemplate(manager));
        }
    }

    private ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(App.class).web(WebApplicationType.NONE).run(
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--spring.main.banner-mode=off", "--spring.sql.init.mode=never");
    }

    @BeforeEach void schema() {
        try (ConfigurableApplicationContext context = start()) {
            JdbcTemplate db = context.getBean(JdbcTemplate.class);
            db.execute("DROP TABLE IF EXISTS aa_outbox, aa_effect, aa_inbox, aa_workflow");
            db.execute("""
                    CREATE TABLE aa_workflow(
                      tenant varchar(80) NOT NULL, id varchar(80) NOT NULL, owner_id varchar(80) NOT NULL,
                      revision bigint NOT NULL CHECK(revision>0), cents bigint NOT NULL CHECK(cents>=0),
                      status varchar(12) NOT NULL CHECK(status IN ('WAITING','ACCEPTED','REJECTED')),
                      PRIMARY KEY(tenant,id))
                    """);
            db.execute("""
                    CREATE TABLE aa_inbox(
                      tenant varchar(80) NOT NULL, workflow_id varchar(80) NOT NULL,
                      event_id varchar(80) NOT NULL, revision bigint NOT NULL, cents bigint NOT NULL,
                      accepted boolean NOT NULL, PRIMARY KEY(tenant,workflow_id,event_id),
                      FOREIGN KEY(tenant,workflow_id) REFERENCES aa_workflow(tenant,id))
                    """);
            db.execute("""
                    CREATE TABLE aa_effect(
                      tenant varchar(80) NOT NULL, workflow_id varchar(80) NOT NULL, cents bigint NOT NULL CHECK(cents>=0),
                      PRIMARY KEY(tenant,workflow_id),
                      FOREIGN KEY(tenant,workflow_id) REFERENCES aa_workflow(tenant,id))
                    """);
            db.execute("""
                    CREATE TABLE aa_outbox(
                      tenant varchar(80) NOT NULL, workflow_id varchar(80) NOT NULL, event_id varchar(80) NOT NULL,
                      status varchar(12) NOT NULL, PRIMARY KEY(tenant,workflow_id,event_id),
                      FOREIGN KEY(tenant,workflow_id,event_id) REFERENCES aa_inbox(tenant,workflow_id,event_id))
                    """);
        }
    }

    @Test void resumesAfterActualSpringContextRestartAndDoesNotApplyDuplicateApproval() {
        try (ConfigurableApplicationContext first = start()) {
            ApprovalWorkflow service = first.getBean(ApprovalWorkflow.class);
            service.create(OWNER, "w1", 2, 14900);
            assertEquals(Status.WAITING, service.load(OWNER, "w1").status());
            assertEquals(0, count(first, "aa_effect"));
        }
        try (ConfigurableApplicationContext second = start()) {
            ApprovalWorkflow service = second.getBean(ApprovalWorkflow.class);
            assertEquals(14900, service.load(OWNER, "w1").cents());
            assertEquals(Outcome.APPLIED, service.approve(OWNER, "w1", ACCEPT));
            assertEquals(Outcome.REPLAY, service.approve(OWNER, "w1", ACCEPT));
            assertEquals(Status.ACCEPTED, service.load(OWNER, "w1").status());
            assertCounts(second, 1, 1, 1);
            assertEquals(14900L, second.getBean(JdbcTemplate.class).queryForObject(
                    "SELECT cents FROM aa_effect", Long.class));
        }
    }

    @Test void duplicateEventWithChangedPayloadIsNotAnIdempotentReplay() {
        try (ConfigurableApplicationContext context = start()) {
            ApprovalWorkflow service = seeded(context);
            assertEquals(Outcome.APPLIED, service.approve(OWNER, "w1", ACCEPT));
            assertEquals(Outcome.DENIED, service.approve(OWNER, "w1", new Approval("event-1", 2, 14900, false)));
            assertCounts(context, 1, 1, 1);
        }
    }

    @Test void staleRevisionAmountAndWrongIdentityCannotCreateSideEffects() {
        try (ConfigurableApplicationContext context = start()) {
            ApprovalWorkflow service = seeded(context);
            assertEquals(Outcome.STALE, service.approve(OWNER, "w1", new Approval("old", 1, 14900, true)));
            assertEquals(Outcome.STALE, service.approve(OWNER, "w1", new Approval("changed", 2, 1, true)));
            assertEquals(Outcome.DENIED, service.approve(new Identity("tenant-b","alice"), "w1", ACCEPT));
            assertEquals(Outcome.DENIED, service.approve(new Identity("tenant-a","bob"), "w1", ACCEPT));
            assertThrows(SecurityException.class, () -> service.load(new Identity("tenant-b","alice"), "w1"));
            assertCounts(context, 0, 0, 0);
            assertEquals(Status.WAITING, service.load(OWNER, "w1").status());
        }
    }

    @Test void competingTerminalDecisionsHaveExactlyOneWinner() throws Exception {
        try (ConfigurableApplicationContext context = start();
             ExecutorService pool = Executors.newFixedThreadPool(2)) {
            ApprovalWorkflow service = seeded(context);
            CountDownLatch start = new CountDownLatch(1);
            Future<Outcome> a = pool.submit(() -> { start.await(); return service.approve(OWNER, "w1", ACCEPT); });
            Future<Outcome> b = pool.submit(() -> { start.await(); return service.approve(OWNER, "w1",
                    new Approval("event-2", 2, 14900, false)); });
            start.countDown();
            Outcome one = a.get(10, TimeUnit.SECONDS);
            Outcome two = b.get(10, TimeUnit.SECONDS);
            assertTrue((one == Outcome.APPLIED && two == Outcome.STALE)
                    || (one == Outcome.STALE && two == Outcome.APPLIED));
            assertCounts(context, 1, one == Outcome.APPLIED ? 1 : 0, 1);
            assertEquals(one == Outcome.APPLIED ? Status.ACCEPTED : Status.REJECTED, service.load(OWNER,"w1").status());
        }
    }

    @Test void databaseFailureRollsBackInboxEffectAndCheckpointTogether() {
        try (ConfigurableApplicationContext context = start()) {
            ApprovalWorkflow service = seeded(context);
            JdbcTemplate db = context.getBean(JdbcTemplate.class);
            // Deliberately fail the final outbox insert, after effect and checkpoint updates.
            db.execute("ALTER TABLE aa_outbox ADD CONSTRAINT fixture_failure CHECK(status <> 'ACCEPTED')");
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                    () -> service.approve(OWNER, "w1", ACCEPT));
            assertCounts(context, 0, 0, 0);
            assertEquals(Status.WAITING, service.load(OWNER, "w1").status());
            db.execute("ALTER TABLE aa_outbox DROP CONSTRAINT fixture_failure");
            assertEquals(Outcome.APPLIED, service.approve(OWNER, "w1", ACCEPT));
            assertCounts(context, 1, 1, 1);
        }
    }

    @Test void rejectedApprovalIsTerminalAndCannotLaterCreateAnEffect() {
        try (ConfigurableApplicationContext context = start()) {
            ApprovalWorkflow service = seeded(context);
            Approval reject = new Approval("reject", 2, 14900, false);
            assertEquals(Outcome.APPLIED, service.approve(OWNER, "w1", reject));
            assertEquals(Outcome.REPLAY, service.approve(OWNER, "w1", reject));
            assertEquals(Outcome.STALE, service.approve(OWNER, "w1", ACCEPT));
            assertCounts(context, 1, 0, 1);
        }
    }

    private ApprovalWorkflow seeded(ConfigurableApplicationContext context) {
        ApprovalWorkflow service = context.getBean(ApprovalWorkflow.class);
        service.create(OWNER, "w1", 2, 14900);
        return service;
    }
    private long count(ConfigurableApplicationContext context, String table) {
        return context.getBean(JdbcTemplate.class).queryForObject("SELECT count(*) FROM " + table, Long.class);
    }
    private void assertCounts(ConfigurableApplicationContext context, long inbox, long effect, long outbox) {
        assertEquals(inbox, count(context, "aa_inbox"));
        assertEquals(effect, count(context, "aa_effect"));
        assertEquals(outbox, count(context, "aa_outbox"));
    }
}
