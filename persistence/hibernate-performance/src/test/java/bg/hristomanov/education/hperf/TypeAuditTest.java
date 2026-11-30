package bg.hristomanov.education.hperf;
class TypeAuditTest extends TypeAuditContract {
    @Override protected String jdbcUrl() { return "jdbc:h2:mem:orm_type_audit"; }
    @Override protected String username() { return "sa"; }
    @Override protected String password() { return ""; }
}
