package bg.hristomanov.education.agentic;

import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Local durable business effect and outbox in one transaction. Identity is authenticated upstream. */
public final class ApprovalWorkflow {
    public enum Status { WAITING, ACCEPTED, REJECTED }
    public enum Outcome { APPLIED, REPLAY, STALE, DENIED }
    public record Identity(String tenant, String user) {
        public Identity { required(tenant); required(user); }
    }
    public record Checkpoint(String tenant, String id, String owner, long revision, long cents, Status status) {}
    public record Approval(String eventId, long revision, long cents, boolean accepted) {
        public Approval {
            required(eventId);
            if (revision < 1 || cents < 0) throw new IllegalArgumentException("Invalid proposal");
        }
    }

    private final JdbcTemplate db;
    private final TransactionTemplate tx;

    public ApprovalWorkflow(JdbcTemplate db, TransactionTemplate tx) {
        this.db = Objects.requireNonNull(db);
        this.tx = Objects.requireNonNull(tx);
    }

    public void create(Identity actor, String id, long revision, long cents) {
        required(id);
        if (revision < 1 || cents < 0) throw new IllegalArgumentException("Invalid checkpoint");
        db.update("INSERT INTO aa_workflow(tenant,id,owner_id,revision,cents,status) VALUES (?,?,?,?,?,'WAITING')",
                actor.tenant(), id, actor.user(), revision, cents);
    }

    public Checkpoint load(Identity actor, String id) {
        Checkpoint checkpoint = find(actor.tenant(), id, false);
        if (checkpoint == null || !checkpoint.owner().equals(actor.user())) {
            throw new SecurityException("Workflow unavailable");
        }
        return checkpoint;
    }

    // tag::durable-approval[]
    public Outcome approve(Identity actor, String id, Approval approval) {
        return Objects.requireNonNull(tx.execute(transaction -> {
            Checkpoint checkpoint = find(actor.tenant(), id, true);
            if (checkpoint == null || !checkpoint.owner().equals(actor.user())) return Outcome.DENIED;
            List<Approval> prior = db.query("""
                    SELECT event_id,revision,cents,accepted FROM aa_inbox
                    WHERE tenant=? AND workflow_id=? AND event_id=?
                    """, (rs, row) -> new Approval(rs.getString(1), rs.getLong(2), rs.getLong(3), rs.getBoolean(4)),
                    actor.tenant(), id, approval.eventId());
            if (!prior.isEmpty()) return prior.getFirst().equals(approval) ? Outcome.REPLAY : Outcome.DENIED;
            if (checkpoint.status() != Status.WAITING || checkpoint.revision() != approval.revision()
                    || checkpoint.cents() != approval.cents()) return Outcome.STALE;
            db.update("INSERT INTO aa_inbox VALUES (?,?,?,?,?,?)",
                    actor.tenant(), id, approval.eventId(), approval.revision(), approval.cents(), approval.accepted());
            if (approval.accepted()) {
                db.update("INSERT INTO aa_effect VALUES (?,?,?)", actor.tenant(), id, checkpoint.cents());
            }
            Status status = approval.accepted() ? Status.ACCEPTED : Status.REJECTED;
            db.update("UPDATE aa_workflow SET status=? WHERE tenant=? AND id=?",
                    status.name(), actor.tenant(), id);
            db.update("INSERT INTO aa_outbox VALUES (?,?,?,?)", actor.tenant(), id, approval.eventId(), status.name());
            return Outcome.APPLIED;
        }));
    }
    // end::durable-approval[]

    private Checkpoint find(String tenant, String id, boolean lock) {
        List<Checkpoint> found = db.query("""
                SELECT tenant,id,owner_id,revision,cents,status FROM aa_workflow WHERE tenant=? AND id=?
                """ + (lock ? " FOR UPDATE" : ""), (rs, row) -> new Checkpoint(
                rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4), rs.getLong(5),
                Status.valueOf(rs.getString(6))), tenant, id);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static void required(String value) {
        if (value == null || value.isBlank() || value.length() > 80) {
            throw new IllegalArgumentException("Invalid identifier");
        }
    }
}
