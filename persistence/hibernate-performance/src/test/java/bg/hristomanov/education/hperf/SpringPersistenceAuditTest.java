package bg.hristomanov.education.hperf;

class SpringPersistenceAuditTest extends SpringPersistenceAuditContract {
    @Override protected String primaryUrl() { return "jdbc:h2:mem:spring_audit_primary;DB_CLOSE_DELAY=-1"; }
    @Override protected String readerUrl() { return "jdbc:h2:mem:spring_audit_reader;DB_CLOSE_DELAY=-1"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
