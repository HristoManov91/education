package bg.hristomanov.education.hperf;

class TenantAuditTest extends TenantAuditContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:vm32_tenant_audit"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
