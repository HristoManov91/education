package bg.hristomanov.education.hperf;

class MappingAuditTest extends MappingAuditContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:orm_mapping_audit"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
