package bg.hristomanov.education.hperf;
class AuditLifecycleTest extends AuditLifecycleContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:orm_audit_lifecycle"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
