package bg.hristomanov.education.hperf;
class PerformanceAuditTest extends PerformanceAuditContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:orm_performance_audit"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
