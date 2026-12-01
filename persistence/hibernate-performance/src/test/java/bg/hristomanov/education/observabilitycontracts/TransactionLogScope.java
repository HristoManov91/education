package bg.hristomanov.education.observabilitycontracts;

import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.util.UUID;

/**
 * Explicit lexical scope around an owned transaction invocation, not automatic advice,
 * not transaction enlistment and not a commit-outcome tracker.
 */
final class TransactionLogScope implements AutoCloseable {
    static final String OPERATION="edu.operation";
    static final String DB_XID="edu.dbXid";
    private final Thread owner=Thread.currentThread();
    private final String priorOperation=MDC.get(OPERATION);
    private final String priorXid=MDC.get(DB_XID);
    private boolean closed;

    TransactionLogScope() {
        MDC.put(OPERATION,UUID.randomUUID().toString());
        MDC.remove(DB_XID);
    }

    void captureAssignedPostgresXid(DataSource source,JdbcTemplate jdbc) {
        checkOwner();
        if(jdbc.getDataSource()!=source ||
                !TransactionSynchronizationManager.isActualTransactionActive() ||
                !TransactionSynchronizationManager.hasResource(source)) {
            throw new IllegalStateException("Expected active transaction on diagnostic DataSource");
        }
        // Explicit sample only after intended business SQL. This is still an extra SELECT.
        // It must not allocate an XID solely for logging.
        String xid=jdbc.queryForObject("select pg_current_xact_id_if_assigned()::text",String.class);
        replace(DB_XID,xid);
    }

    private void checkOwner() {
        if(closed || owner!=Thread.currentThread()) throw new IllegalStateException("Invalid scope owner");
    }
    private static void replace(String key,String value) {
        if(value==null) MDC.remove(key);
        else MDC.put(key,value);
    }

    @Override public void close() {
        checkOwner();
        replace(DB_XID,priorXid);
        replace(OPERATION,priorOperation);
        closed=true;
    }
}
